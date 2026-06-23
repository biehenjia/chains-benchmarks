"""Unified runner: target an expression group, run all backends, capture all diagnostics.

Protocol
--------
For each expression in the chosen group:
  for each backend in {numpy, numba, pycr}:
    time 100 calls at 100 N values linearly spaced from --n-min to --n-max
    capture all applicable diagnostics into the slot's diag/ folder

Output:
  results/<group>/<ts>/
    env.json
    <expr>/<backend>/
      timings.json
      diag/ir_opt.ll  ir_unopt.ll  asm.s  mca.txt  cr_tree.txt  ...

Usage
-----
    python -m benchmarks.runner --group polynomials.deg6
    python -m benchmarks.runner --exprs poly,p6a
    python -m benchmarks.runner --group polynomials --no-diag
"""
from __future__ import annotations

import argparse
import hashlib
import importlib
import json
import os
import platform
import socket
import sys
import time
from pathlib import Path

import numpy as np

from . import layout
from . import diag as _diag_pkg
from .ast_compile import Expression, load_expressions
from .runners import BACKENDS
from .timing import time_callable
# Diags auto-run after each slot are those declaring AUTO_RUN = True.
DIAGS = [d for d in _diag_pkg.DIAGS
         if getattr(importlib.import_module(f"benchmarks.diag.{d}"), "AUTO_RUN", True)]

DEFAULTS = {
    "n_min": 10_000,
    "n_max": 1_000_000,
    "n_samples": 100,
    "spacing": "linear",
    "dtype": "float64",
    "width": 4,
    "warmup": 1,
}


def _env_metadata() -> dict:
    meta: dict = {
        "hostname": socket.gethostname(),
        "platform": platform.platform(),
        "machine": platform.machine(),
        "python": sys.version.split()[0],
        "numpy": np.__version__,
    }
    for mod_name in ("numba", "pycr"):
        try:
            meta[mod_name] = importlib.import_module(mod_name).__version__
        except Exception as e:
            meta[mod_name] = f"unavailable: {e}"
    for k in ("OMP_NUM_THREADS", "MKL_NUM_THREADS", "OPENBLAS_NUM_THREADS",
              "NUMBA_NUM_THREADS", "CPU_PIN", "MCA_CPU"):
        if k in os.environ:
            meta[k] = os.environ[k]
    try:
        with open("/proc/cpuinfo") as f:
            for line in f:
                head = line.split(":", 1)[0].strip()
                if head in ("model name", "Hardware") and "cpu_model" not in meta:
                    meta["cpu_model"] = line.split(":", 1)[1].strip()
                elif head in ("flags", "Features") and "cpu_features" not in meta:
                    meta["cpu_features"] = line.split(":", 1)[1].strip()
    except OSError:
        pass
    return meta


def _env_hash(env: dict) -> str:
    blob = json.dumps(env, sort_keys=True).encode()
    return "sha256:" + hashlib.sha256(blob).hexdigest()[:16]


def _ns(spacing: str, n_min: int, n_max: int, n_samples: int) -> list[int]:
    if spacing == "linear":
        arr = np.linspace(n_min, n_max, n_samples)
    elif spacing == "log":
        arr = np.logspace(np.log10(n_min), np.log10(n_max), n_samples)
    else:
        raise SystemExit(f"unknown spacing: {spacing!r}")
    seen, out = set(), []
    for x in arr:
        v = max(1, int(round(float(x))))
        if v not in seen:
            seen.add(v)
            out.append(v)
    return out


def _select_exprs(target: str | None, all_exprs: list[Expression],
                  source: str) -> tuple[str, list[Expression]]:
    """Resolve `target` to (run_label, expressions). target may be:
    - None: run all exprs (label "all")
    - a group name like 'polynomials.deg6'
    - an expression name
    - a comma-list of expression names
    """
    if not target:
        if not all_exprs:
            raise SystemExit(f"{source} is empty")
        return "all", list(all_exprs)

    by_group = [e for e in all_exprs if target in e.groups]
    if by_group:
        return target, by_group
    names = [s.strip() for s in target.split(",") if s.strip()]
    by_name = [e for e in all_exprs if e.name in names]
    missing = sorted(set(names) - {e.name for e in by_name})
    if by_name and not missing:
        label = "exprs__" + "_".join(sorted(names)) if len(names) > 1 else names[0]
        return label, by_name
    raise SystemExit(
        f"{target!r} matched no group and no expression(s) in {source}")


def _run_backend(backend_name: str, expr: Expression, *,
                 ns: list[int], dtype: np.dtype, width: int,
                 warmup: int, slot: Path, group_label: str,
                 ts: str, env_hash: str) -> None:
    mod = BACKENDS[backend_name]
    slot.mkdir(parents=True, exist_ok=True)
    kwargs = {"width": width} if backend_name == "pycr" else {}

    trials: list[dict] = []
    skip_reason = mod.supports(expr)
    if skip_reason:
        trials = [{"n": int(n), "status": "skipped", "reason": skip_reason}
                  for n in ns]
        print(f"   {backend_name:<5} {expr.name:<14} skipped: {skip_reason}")
    else:
        bar_at = max(1, len(ns) // 10)
        t_start = time.perf_counter()
        for i, n in enumerate(ns):
            try:
                call, _ = mod.prepare(expr, dtype=dtype, n=int(n), **kwargs)
                t = time_callable(call, warmup=warmup, repeats=1)[0]
                trials.append({"n": int(n), "status": "ok",
                               "time": t, "throughput_meps": n / t / 1e6})
            except Exception as e:
                trials.append({"n": int(n), "status": "error",
                               "error": f"{type(e).__name__}: {e}"})
            if (i + 1) % bar_at == 0 or i == len(ns) - 1:
                ok = sum(1 for t in trials if t["status"] == "ok")
                sys.stdout.write(
                    f"\r   {backend_name:<5} {expr.name:<14} "
                    f"[{i+1:>3}/{len(ns)}] ok={ok}")
                sys.stdout.flush()
        elapsed = time.perf_counter() - t_start
        print(f"   wall={elapsed:5.1f}s")

    (slot / "timings.json").write_text(json.dumps({
        "slot": {
            "group": group_label,
            "ts": ts,
            "expr": expr.name,
            "backend": backend_name,
            "source": expr.source,
            "dtype": str(dtype),
            "width": width if backend_name == "pycr" else None,
            "n_min": min(ns),
            "n_max": max(ns),
            "n_samples": len(ns),
            "warmup": warmup,
        },
        "env_hash": env_hash,
        "trials": trials,
    }, indent=2))


def _run_diags(slot: Path) -> None:
    meta = layout.read_slot_meta(slot)
    if not any(t.get("status") == "ok" for t in meta.get("trials", [])):
        return  # nothing to diagnose
    backend = meta["slot"]["backend"]
    for name in DIAGS:
        diag = importlib.import_module(f"benchmarks.diag.{name}")
        if backend not in diag.SUPPORTED_BACKENDS:
            continue
        try:
            out = diag.run(slot, meta, [])
            print(f"      diag {name:<10} -> {out.name}")
        except SystemExit as e:
            print(f"      diag {name:<10} skipped: {e}")
        except Exception as e:
            print(f"      diag {name:<10} ERROR: {type(e).__name__}: {e}")


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(
        prog="benchmarks.runner",
        description="Run the benchmark pipeline against an expression group, "
                    "a comma-list of expression names, or (with no target) "
                    "every expression in expressions.txt.")
    p.add_argument("target", nargs="?",
                   help="group name (e.g. polynomials.deg6), a single expression "
                        "name, or a comma-list of names. Omit to run all.")
    p.add_argument("--expressions", default="expressions.txt")
    p.add_argument("--backends", default=",".join(BACKENDS),
                   help="comma-separated subset of " + ",".join(BACKENDS))
    p.add_argument("--n-min", type=int, default=DEFAULTS["n_min"])
    p.add_argument("--n-max", type=int, default=DEFAULTS["n_max"])
    p.add_argument("--n-samples", type=int, default=DEFAULTS["n_samples"])
    p.add_argument("--spacing", choices=("linear", "log"),
                   default=DEFAULTS["spacing"])
    p.add_argument("--dtype", default=DEFAULTS["dtype"])
    p.add_argument("--width", type=int, default=DEFAULTS["width"])
    p.add_argument("--warmup", type=int, default=DEFAULTS["warmup"])
    p.add_argument("--out", default="results")
    p.add_argument("--no-diag", action="store_true")
    args = p.parse_args(argv)

    backends = [b.strip() for b in args.backends.split(",") if b.strip()]
    for b in backends:
        if b not in BACKENDS:
            raise SystemExit(f"unknown backend: {b!r}")

    all_exprs = load_expressions(args.expressions)
    group_label, target = _select_exprs(args.target, all_exprs, args.expressions)
    ns = _ns(args.spacing, args.n_min, args.n_max, args.n_samples)
    dtype = np.dtype(args.dtype)
    ts = layout.new_ts()
    out_root = Path(args.out).resolve()
    env = _env_metadata()
    env_h = _env_hash(env)

    run_root = layout.run_dir(out_root, group_label, ts)
    run_root.mkdir(parents=True, exist_ok=True)
    (run_root / "env.json").write_text(json.dumps(env, indent=2))
    (run_root / "manifest.json").write_text(json.dumps({
        "group": group_label,
        "ts": ts,
        "backends": backends,
        "exprs": [e.name for e in target],
        "n_min": min(ns), "n_max": max(ns),
        "n_samples": len(ns), "spacing": args.spacing,
        "dtype": str(dtype), "width": args.width,
        "warmup": args.warmup,
        "diag": (not args.no_diag),
    }, indent=2))

    print(f"group:    {group_label}")
    print(f"exprs:    {[e.name for e in target]}")
    print(f"backends: {backends}")
    print(f"N:        {len(ns)} samples {args.spacing} [{min(ns)}, {max(ns)}]")
    print(f"out:      {run_root}\n")

    for expr in target:
        print(f"--- {expr.name}: {expr.source}")
        for backend_name in backends:
            slot = layout.slot_dir(out_root, group_label, ts, expr.name, backend_name)
            _run_backend(backend_name, expr,
                         ns=ns, dtype=dtype, width=args.width,
                         warmup=args.warmup, slot=slot,
                         group_label=group_label, ts=ts, env_hash=env_h)
            if not args.no_diag:
                _run_diags(slot)

    print(f"\ndone -> {run_root}")


if __name__ == "__main__":
    main()

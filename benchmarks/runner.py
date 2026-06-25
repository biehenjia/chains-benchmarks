"""Unified runner: target an expression group, run all backends, capture diagnostics.

For each expression in the chosen target, for each backend in {numpy, numba, pycr},
time the call across `n_samples` problem sizes between `n_min` and `n_max`, and
capture applicable diagnostics into the slot's diag/ folder.

Output layout:
  results/<group>/<ts>/
    env.json
    <expr>/<backend>/
      timings.json
      diag/ir_opt.ll  ir_unopt.ll  asm.s  mca.txt  cr_tree.txt  ...

Usage (notebook / Python):
    from benchmarks import run
    run("polynomials.deg6")
    run(target="p3a,p6a", diag=False)
"""
from __future__ import annotations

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
        raise ValueError(f"unknown spacing: {spacing!r}")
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
            raise ValueError(f"{source} is empty")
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
    raise ValueError(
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


def run(
    target: str | None = None,
    *,
    backends: list[str] | tuple[str, ...] | None = None,
    expressions: str = "expressions.txt",
    n_min: int = DEFAULTS["n_min"],
    n_max: int = DEFAULTS["n_max"],
    n_samples: int = DEFAULTS["n_samples"],
    spacing: str = DEFAULTS["spacing"],
    dtype: str = DEFAULTS["dtype"],
    width: int = DEFAULTS["width"],
    warmup: int = DEFAULTS["warmup"],
    out: str | Path = "results",
    diag: bool = True,
) -> Path:
    """Run the benchmark pipeline. Returns the run directory.

    `target` selects expressions: a group name (e.g. "polynomials.deg6"),
    a single expression name, a comma-list of names, or None for all.
    """
    backends = list(backends) if backends is not None else list(BACKENDS)
    for b in backends:
        if b not in BACKENDS:
            raise ValueError(f"unknown backend: {b!r}")

    all_exprs = load_expressions(expressions)
    group_label, target_exprs = _select_exprs(target, all_exprs, expressions)
    ns = _ns(spacing, n_min, n_max, n_samples)
    dtype_obj = np.dtype(dtype)
    ts = layout.new_ts()
    out_root = Path(out).resolve()
    env = _env_metadata()
    env_h = _env_hash(env)

    run_root = layout.run_dir(out_root, group_label, ts)
    run_root.mkdir(parents=True, exist_ok=True)
    (run_root / "env.json").write_text(json.dumps(env, indent=2))
    (run_root / "manifest.json").write_text(json.dumps({
        "group": group_label,
        "ts": ts,
        "backends": backends,
        "exprs": [e.name for e in target_exprs],
        "n_min": min(ns), "n_max": max(ns),
        "n_samples": len(ns), "spacing": spacing,
        "dtype": str(dtype_obj), "width": width,
        "warmup": warmup,
        "diag": diag,
    }, indent=2))

    print(f"group:    {group_label}")
    print(f"exprs:    {[e.name for e in target_exprs]}")
    print(f"backends: {backends}")
    print(f"N:        {len(ns)} samples {spacing} [{min(ns)}, {max(ns)}]")
    print(f"out:      {run_root}\n")

    for expr in target_exprs:
        print(f"--- {expr.name}: {expr.source}")
        for backend_name in backends:
            slot = layout.slot_dir(out_root, group_label, ts, expr.name, backend_name)
            _run_backend(backend_name, expr,
                         ns=ns, dtype=dtype_obj, width=width,
                         warmup=warmup, slot=slot,
                         group_label=group_label, ts=ts, env_hash=env_h)
            if diag:
                _run_diags(slot)

    print(f"\ndone -> {run_root}")
    return run_root

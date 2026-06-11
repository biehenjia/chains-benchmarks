"""Benchmark runner.

Layout: results/<Backend>/<expr-slug>__<dtype>[__w<width>]__<timestamp>/
        ├── expression.txt
        ├── cr_tree.txt        (CR only)
        ├── opt_ir.txt         (CR + Numba)
        ├── llvm_mca.txt       (CR + Numba, if llc/llvm-mca available)
        └── timings.json       (one entry per N)
"""
from __future__ import annotations

import argparse
import datetime as dt
import importlib
import json
import os
import platform
import shutil
import socket
import subprocess
import sys
from pathlib import Path
from typing import Any

import numpy as np

from .ast_compile import Expression, load_expressions
from .timing import time_callable

BACKENDS = {
    "numpy": ("benchmarks.backends.numpy_backend", "NumPy"),
    "numba": ("benchmarks.backends.numba_backend", "Numba"),
    "pycr":  ("benchmarks.backends.pycr_backend",  "CR"),
}


def _env_metadata() -> dict[str, Any]:
    meta: dict[str, Any] = {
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
              "NUMBA_NUM_THREADS", "CPU_PIN"):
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


def _slug(s: str) -> str:
    return "".join(c if c.isalnum() or c in "-_" else "_" for c in s)


def _host_cpu() -> str:
    """Best guess at the running CPU for llc/llvm-mca targeting.

    Override via env var ``MCA_CPU`` (e.g. MCA_CPU=apple-m2)."""
    if os.environ.get("MCA_CPU"):
        return os.environ["MCA_CPU"]
    try:
        import llvmlite.binding as llvm
        name = llvm.get_host_cpu_name()
        if name and name != "generic":
            return name
    except Exception:
        pass
    # LLVM 14's llvmlite under Linux/aarch64 reports "generic" on Apple Silicon
    # because /proc/cpuinfo doesn't expose the Apple chip identity. LLVM 14
    # does know `apple-m1` as a target — use it as the aarch64 default.
    if platform.machine() in ("aarch64", "arm64"):
        return "apple-m1"
    return "native"


_LABEL_LINE_RE = __import__("re").compile(r"^([.\w][\w.$]*):\s*(?://.*)?$")


def _extract_loops(asm: str) -> list[tuple[str, str]]:
    """For each backward branch in ``asm``, return ``(name, snippet)`` where
    snippet contains only the loop body — label, instructions, backedge — and
    nothing else (no prologue, no preheader, no ret). Each snippet is fed
    standalone to llvm-mca, which then detects the backedge from the
    branch target instead of needing # LLVM-MCA-BEGIN/END markers.

    Nesting works naturally: each backedge produces its own snippet. The
    outermost loop's snippet contains the inner loop's label + body; the
    inner loop's snippet contains just the inner body. Both are analyzed."""
    lines = asm.splitlines()
    label_pos: dict[str, int] = {}
    backedges: list[tuple[int, int, str]] = []
    for i, line in enumerate(lines):
        m = _LABEL_LINE_RE.match(line)
        if m:
            label_pos[m.group(1)] = i
            continue
        s = line.strip()
        if not s or s.startswith(("//", ";", "#")):
            continue
        tail = s.replace(",", " ").split()[-1]
        if tail in label_pos:
            backedges.append((label_pos[tail], i, tail))
    backedges.sort(key=lambda t: (t[0], -t[1]))
    out: list[tuple[str, str]] = []
    for idx, (lpos, bpos, label) in enumerate(backedges):
        name = f"loop_{idx}_{label.lstrip('.')}"
        body = "\n".join(lines[lpos : bpos + 1]) + "\n"
        out.append((name, body))
    return out


def _try_llvm_mca(ir_text: str, out_path: Path) -> None:
    """Lower IR -> asm via llc, then run llvm-mca. Skip silently if missing."""
    llc = shutil.which("llc-14") or shutil.which("llc")
    mca = shutil.which("llvm-mca-14") or shutil.which("llvm-mca")
    if not llc or not mca:
        return
    # Strip attributes llc-14 doesn't grok (e.g. LLVM 16+ `memory(...)` syntax).
    import re as _re
    ir_text = _re.sub(r"\s*memory\([^)]*\)", "", ir_text)
    cpu = _host_cpu()
    try:
        asm = subprocess.run(
            [llc, "-opaque-pointers", "-O3", f"-mcpu={cpu}", "-mattr=+neon",
             "-filetype=asm", "-o", "-"],
            input=ir_text, capture_output=True, text=True, timeout=30, check=True,
        ).stdout
        (out_path.parent / "asm.txt").write_text(asm)
        loops = _extract_loops(asm)
        if not loops:
            out_path.write_text(
                f"; mca target cpu: {cpu}\n"
                "; NO BACKEDGE FOUND in asm — no loop to analyze.\n"
            )
            return
        sections: list[str] = [
            f"; mca target cpu: {cpu}\n"
            f"; found {len(loops)} loop(s): {', '.join(n for n, _ in loops)}\n"
        ]
        for name, body in loops:
            report = subprocess.run(
                [mca, f"-mcpu={cpu}", "-mattr=+neon", "-iterations=100",
                 "--bottleneck-analysis", "--timeline"],
                input=body, capture_output=True, text=True, timeout=30, check=True,
            ).stdout
            sections.append(f"\n;{'='*72}\n; region: {name}\n;{'='*72}\n{body}\n{report}")
            (out_path.parent / f"asm.{name}.txt").write_text(body)
        out_path.write_text("".join(sections))
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as e:
        out_path.write_text(f"llvm-mca failed (cpu={cpu}): {e}\nstderr:\n{getattr(e, 'stderr', '')}\n")


def _run_one(backend: str, expr: Expression, dtype: np.dtype, n_values: list[int],
             width: int, warmup: int, repeats: int, out_root: Path,
             stamp: str) -> Path:
    mod_name, backend_label = BACKENDS[backend]
    mod = importlib.import_module(mod_name)

    parts = [_slug(expr.name), dtype.name]
    opts: dict[str, Any] = {}
    if backend == "pycr":
        parts.append(f"w{width}")
        opts["width"] = width
        opts["threads"] = 1
    parts.append(stamp)
    run_dir = out_root / backend_label / "__".join(parts)
    run_dir.mkdir(parents=True, exist_ok=True)
    (run_dir / "expression.txt").write_text(f"{expr.name}: {expr.source}\n")

    print(f"[{backend_label}] {expr.name} dtype={dtype.name}" + (f" width={width}" if backend == "pycr" else ""))
    print(f"   -> {run_dir}")

    entries: list[dict[str, Any]] = []
    artifacts_written = False
    for n in n_values:
        print(f"   n={n:>11d}", end="", flush=True)
        try:
            call, artifacts = mod.prepare(expr, dtype=dtype, n=n, **opts)
            tr = time_callable(call, warmup=warmup, repeats=repeats)
            entries.append({
                "n": n,
                "status": "ok",
                "min": tr.min, "median": tr.median, "stddev": tr.stddev,
                "times": tr.times,
                "throughput_meps": n / tr.min / 1e6,
            })
            print(f"   min={tr.min*1e3:9.3f} ms   thru={n/tr.min/1e6:7.1f} ME/s")
            if not artifacts_written and artifacts:
                if "cr_tree" in artifacts:
                    (run_dir / "cr_tree.txt").write_text(artifacts["cr_tree"] + "\n")
                if "opt_ir" in artifacts:
                    (run_dir / "opt_ir.txt").write_text(artifacts["opt_ir"])
                    _try_llvm_mca(artifacts["opt_ir"], run_dir / "llvm_mca.txt")
                artifacts_written = True
        except Exception as e:
            print(f"   error: {e.__class__.__name__}: {e}")
            entries.append({"n": n, "status": "error",
                            "error": f"{e.__class__.__name__}: {e}"})
        (run_dir / "timings.json").write_text(json.dumps({
            "backend": backend_label,
            "expression": expr.name,
            "source": expr.source,
            "dtype": dtype.name,
            "width": width if backend == "pycr" else None,
            "warmup": warmup,
            "repeats": repeats,
            "env": _env_metadata(),
            "results": entries,
        }, indent=2))

    return run_dir


def _parse_list(spec: str, cast):
    return [cast(x) for x in spec.split(",") if x]


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser()
    p.add_argument("--backend", required=True, choices=list(BACKENDS))
    p.add_argument("--expressions", default="expressions.txt")
    p.add_argument("--n", default="1000,10000,100000,1000000,10000000",
                   help="comma-separated input sizes")
    p.add_argument("--dtype", default="float64",
                   help="comma-separated numpy dtypes, e.g. float32,float64")
    p.add_argument("--width", default="4",
                   help="comma-separated SIMD widths (CR only; ignored otherwise)")
    p.add_argument("--warmup", type=int, default=1)
    p.add_argument("--repeats", type=int, default=7)
    p.add_argument("--out", default="results")
    args = p.parse_args(argv)

    n_values = _parse_list(args.n, int)
    dtypes = [np.dtype(d) for d in _parse_list(args.dtype, str)]
    widths = _parse_list(args.width, int) if args.backend == "pycr" else [0]

    out_root = Path(args.out).resolve()
    out_root.mkdir(parents=True, exist_ok=True)
    stamp = dt.datetime.utcnow().strftime("%Y%m%dT%H%M%SZ")

    exprs = load_expressions(args.expressions)
    for expr in exprs:
        for dtype in dtypes:
            for width in widths:
                _run_one(args.backend, expr, dtype, n_values, width,
                         args.warmup, args.repeats, out_root, stamp)


if __name__ == "__main__":
    main()

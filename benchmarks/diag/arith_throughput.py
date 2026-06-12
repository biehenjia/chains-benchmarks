"""Arithmetic-throughput diagnostic (pycr only).

Strips every `store` in the inner loop block of the slot's optimized IR,
re-JITs the patched IR skipping the PassBuilder optimize pass (so the
store-removal sticks — a full opt pipeline would DCE the now-side-effect-free
loop), and times the resulting kernel. What's left is the pure arithmetic
throughput of the loop body, absent memory traffic.
"""
from __future__ import annotations

import argparse
import ctypes
import json
import re
import time
from pathlib import Path

import numpy as np

from .. import layout
from . import _common

SUPPORTED_BACKENDS = {"pycr"}
DESCRIPTION = "Pure-arithmetic throughput: strip stores from inner loop, re-JIT, time."
DEPENDS_ON: tuple[str, ...] = ("ir_opt",)
AUTO_RUN = False  # measurement, not a static artifact — opt-in only
OUTPUT = "arith_throughput.json"

_LABEL_RE = re.compile(r"^([A-Za-z_.][\w.]*):\s*(?:;.*)?$")


def patch_loop_stores(ir: str, loop_label: str) -> tuple[str, list[str]]:
    lines = ir.splitlines()
    out: list[str] = []
    removed: list[str] = []
    inside = False
    found = False
    for line in lines:
        m = _LABEL_RE.match(line.strip())
        if m:
            inside = (m.group(1) == loop_label)
            if inside:
                found = True
        if inside and line.lstrip().startswith("store "):
            removed.append(line)
            continue
        out.append(line)
    if not found:
        raise SystemExit(f"label {loop_label!r} not found in IR")
    if not removed:
        raise SystemExit(f"no store instructions found in {loop_label!r}")
    return "\n".join(out) + "\n", removed


def _jit(ir: str, symbol: str):
    """opt=3 codegen, skip PassBuilder so store-removal isn't DCE'd."""
    import llvmlite.binding as llvm
    llvm.initialize_native_target()
    llvm.initialize_native_asmprinter()
    mod = llvm.parse_assembly(ir)
    mod.verify()
    cpu = llvm.get_host_cpu_name()
    tm = llvm.Target.from_default_triple().create_target_machine(cpu=cpu, opt=3)
    engine = llvm.create_mcjit_compiler(mod, tm)
    engine.finalize_object()
    engine.run_static_constructors()
    addr = engine.get_function_address(symbol)
    if not addr:
        raise SystemExit(f"symbol {symbol!r} not found after JIT")
    cfunc = ctypes.CFUNCTYPE(
        None, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_int64)(addr)
    return cfunc, engine


def run(slot: Path, meta: dict, rest: list[str]) -> Path:
    p = argparse.ArgumentParser(prog="diag arith_throughput")
    p.add_argument("--n", type=int, default=None,
                   help="loop trip count (default: slot's largest N)")
    p.add_argument("--warmup", type=int, default=1)
    p.add_argument("--repeats", type=int, default=7)
    p.add_argument("--loop-label", default="loop.b")
    p.add_argument("--symbol", default="kernel")
    args = p.parse_args(rest)

    ctx = _common.slot_context(meta)
    n = args.n if args.n is not None else ctx.n
    ir_path = _common.ensure(slot, meta, "ir_opt")
    ir = ir_path.read_text()
    patched, removed = patch_loop_stores(ir, args.loop_label)
    (layout.diag_path(slot, "arith_throughput.patched_ir.ll")).write_text(patched)

    fn, _engine = _jit(patched, args.symbol)
    out_buf = np.zeros(1024, dtype=np.uint8)
    seeds_buf = np.zeros(4096, dtype=np.uint8)

    for _ in range(args.warmup):
        fn(out_buf.ctypes.data, seeds_buf.ctypes.data, n)
    times: list[float] = []
    for _ in range(args.repeats):
        t0 = time.perf_counter()
        fn(out_buf.ctypes.data, seeds_buf.ctypes.data, n)
        times.append(time.perf_counter() - t0)

    result = {
        "source_ir": str(ir_path),
        "n": n,
        "warmup": args.warmup,
        "repeats": args.repeats,
        "removed_stores": removed,
        "timings": times,
        "min": min(times),
        "median": sorted(times)[len(times) // 2],
        "throughput_meps": n / min(times) / 1e6,
    }
    out = layout.diag_path(slot, OUTPUT)
    out.write_text(json.dumps(result, indent=2))
    print(f"  min={result['min']*1e3:.3f} ms  thru={result['throughput_meps']:.1f} ME/s")
    return out

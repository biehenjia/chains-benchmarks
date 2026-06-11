"""Arithmetic-throughput harness.

Takes an existing optimized-IR artifact (results/CR/.../opt_ir.txt) produced by a
CR run, deletes the inner-loop store (and any other store inside loop.b), then
re-JITs the patched IR with *no further LLVM optimization* so the deletion
sticks. Times the resulting kernel — what's left is the pure arithmetic
throughput of the loop body.

Usage:
    python -m benchmarks.arith_throughput --ir results/CR/<run>/opt_ir.txt \\
        --n 10000000 --repeats 7

Output is written next to the IR as ``arith_throughput.json``.
"""
from __future__ import annotations

import argparse
import ctypes
import json
import re
import time
from pathlib import Path

import numpy as np


_LABEL_RE = re.compile(r"^([A-Za-z_.][\w.]*):\s*(?:;.*)?$")


def patch_loop_stores(ir: str, loop_label: str = "loop.b") -> tuple[str, list[str]]:
    """Strip every `store ...` instruction inside the block labeled `loop_label`.

    Returns (patched_ir, removed_lines). Raises if the label is not found."""
    lines = ir.splitlines()
    out: list[str] = []
    removed: list[str] = []
    inside = False
    found_label = False
    for line in lines:
        m = _LABEL_RE.match(line.strip())
        if m:
            inside = (m.group(1) == loop_label)
            if inside:
                found_label = True
        if inside and line.lstrip().startswith("store "):
            removed.append(line)
            continue
        out.append(line)
    if not found_label:
        raise SystemExit(f"label {loop_label!r} not found in IR")
    if not removed:
        raise SystemExit(f"no store instructions found in {loop_label!r}")
    return "\n".join(out) + "\n", removed


def jit_kernel(ir: str, symbol: str = "kernel"):
    """Compile IR with opt_level=0 and return a callable (out_ptr, seeds_ptr, n)."""
    import llvmlite.binding as llvm
    llvm.initialize_native_target()
    llvm.initialize_native_asmprinter()
    mod = llvm.parse_assembly(ir)
    mod.verify()
    # opt=3 on the target machine gives codegen-level scheduling and regalloc.
    # We deliberately skip the PassBuilder optimize() step so the store-removal
    # sticks (a full opt pipeline would DCE the now-side-effect-free loop).
    cpu = llvm.get_host_cpu_name()
    tm = llvm.Target.from_default_triple().create_target_machine(cpu=cpu, opt=3)
    engine = llvm.create_mcjit_compiler(mod, tm)
    engine.finalize_object()
    engine.run_static_constructors()
    fn_addr = engine.get_function_address(symbol)
    if not fn_addr:
        raise SystemExit(f"symbol {symbol!r} not found after JIT")
    cfunc = ctypes.CFUNCTYPE(None, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_int64)(fn_addr)
    # Keep engine alive — return both so the closure holds the reference.
    return cfunc, engine


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser()
    p.add_argument("--ir", required=True, help="path to opt_ir.txt from a CR run")
    p.add_argument("--n", type=int, default=10_000_000,
                   help="loop trip count (upper bound on the i64 loop var)")
    p.add_argument("--warmup", type=int, default=1)
    p.add_argument("--repeats", type=int, default=7)
    p.add_argument("--loop-label", default="loop.b")
    p.add_argument("--symbol", default="kernel")
    args = p.parse_args(argv)

    ir_path = Path(args.ir).resolve()
    ir = ir_path.read_text()
    patched, removed = patch_loop_stores(ir, args.loop_label)

    out_dir = ir_path.parent
    (out_dir / "arith_throughput.patched_ir.txt").write_text(patched)
    print(f"patched IR written to {out_dir/'arith_throughput.patched_ir.txt'}")
    print(f"removed {len(removed)} store(s) from {args.loop_label!r}:")
    for line in removed:
        print(f"   {line}")

    fn, _engine = jit_kernel(patched, args.symbol)

    # Output buffer ignored (store removed); seeds buffer just needs to be readable.
    out_buf = np.zeros(1024, dtype=np.uint8)
    seeds_buf = np.zeros(4096, dtype=np.uint8)

    for _ in range(args.warmup):
        fn(out_buf.ctypes.data, seeds_buf.ctypes.data, args.n)

    times: list[float] = []
    for _ in range(args.repeats):
        t0 = time.perf_counter()
        fn(out_buf.ctypes.data, seeds_buf.ctypes.data, args.n)
        times.append(time.perf_counter() - t0)

    result = {
        "source_ir": str(ir_path),
        "n": args.n,
        "warmup": args.warmup,
        "repeats": args.repeats,
        "removed_stores": removed,
        "min": min(times),
        "median": sorted(times)[len(times) // 2],
        "times": times,
        "throughput_meps": args.n / min(times) / 1e6,
    }
    (out_dir / "arith_throughput.json").write_text(json.dumps(result, indent=2))
    print(f"min: {result['min']*1e3:.3f} ms   thru: {result['throughput_meps']:.1f} ME/s")
    print(f"wrote {out_dir/'arith_throughput.json'}")


if __name__ == "__main__":
    main()

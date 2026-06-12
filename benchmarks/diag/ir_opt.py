"""Optimized IR diagnostic.

pycr: recompile with debug=True, extract the 'optimized IR (kernel)' section.
numba: recompile kernel, dump inspect_llvm() output.
"""
from __future__ import annotations

from pathlib import Path

from .. import layout
from . import _common

SUPPORTED_BACKENDS = {"pycr", "numba"}
DESCRIPTION = "Optimized LLVM IR for the inner kernel."
DEPENDS_ON: tuple[str, ...] = ()
AUTO_RUN = True
OUTPUT = "ir_opt.ll"


def run(slot: Path, meta: dict, rest: list[str]) -> Path:
    backend = meta["slot"]["backend"]
    ctx = _common.slot_context(meta)

    if backend == "pycr":
        _, body = _common.pycr_debug_section(ctx, "optimized IR (kernel)")
        if not body:
            raise SystemExit(
                "could not find 'optimized IR (kernel)' section in pycr debug output")
        out = layout.diag_path(slot, OUTPUT)
        out.write_text(body)
        return out

    if backend == "numba":
        from ..runners import numba as numba_runner
        jit_kernel, _, _ = numba_runner.compile_kernel(
            ctx.expr, dtype=ctx.dtype, n=ctx.n)
        chunks = [f"; --- signature: {sig} ---\n{ir}"
                  for sig, ir in jit_kernel.inspect_llvm().items()]
        out = layout.diag_path(slot, OUTPUT)
        out.write_text("\n\n".join(chunks))
        return out

    raise SystemExit(f"unsupported backend: {backend}")

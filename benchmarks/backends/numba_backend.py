"""Numba backend: njit a scalar function and run it over a loop."""
from __future__ import annotations

from typing import Any, Callable

import numpy as np
import numba

from ..ast_compile import Expression, to_python_source

NAME = "numba"

_SCALAR_NS_SRC = (
    "from math import sin, cos, tan, exp, log, sqrt\n"
    "from builtins import abs\n"
)


def _build_scalar(expr: Expression):
    args = ", ".join(expr.free_vars) if expr.free_vars else ""
    src = (
        _SCALAR_NS_SRC
        + f"def _scalar({args}):\n"
        + f"    return {to_python_source(expr.tree)}\n"
    )
    ns: dict = {}
    exec(src, ns)
    return ns["_scalar"]


def prepare(
    expr: Expression,
    dtype: np.dtype,
    n: int,
    *,
    parallel: bool = False,
    fastmath: bool = True,
    **_: object,
) -> tuple[Callable[[], np.ndarray], dict[str, Any]]:
    scalar = _build_scalar(expr)
    jit_scalar = numba.njit(fastmath=fastmath, cache=False)(scalar)

    if len(expr.free_vars) == 1:
        def kernel(out, a):
            for i in numba.prange(out.shape[0]):
                out[i] = jit_scalar(a[i])
    elif len(expr.free_vars) == 2:
        def kernel(out, a, b):
            for i in numba.prange(out.shape[0]):
                out[i] = jit_scalar(a[i], b[i])
    elif len(expr.free_vars) == 3:
        def kernel(out, a, b, c):
            for i in numba.prange(out.shape[0]):
                out[i] = jit_scalar(a[i], b[i], c[i])
    else:
        def kernel(out):
            v = jit_scalar()
            for i in numba.prange(out.shape[0]):
                out[i] = v

    jit_kernel = numba.njit(parallel=parallel, fastmath=fastmath, cache=False)(kernel)
    inputs = [np.linspace(0.0, 1.0, n, dtype=dtype) for _ in expr.free_vars]
    out = np.empty(n, dtype=dtype)

    # Trigger compilation so inspect_llvm has something to show.
    jit_kernel(out, *inputs)

    ir_chunks = []
    try:
        for sig, ir in jit_kernel.inspect_llvm().items():
            ir_chunks.append(f"; --- signature: {sig} ---\n{ir}")
    except Exception as e:
        ir_chunks.append(f"; inspect_llvm failed: {e}")

    def call():
        jit_kernel(out, *inputs)
        return out

    return call, {"opt_ir": "\n\n".join(ir_chunks)}

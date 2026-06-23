"""numba backend: njit a scalar, loop with prange over preallocated buffers."""
from __future__ import annotations

from typing import Any, Callable

import numpy as np
import numba

from ..ast_compile import Expression, to_python_source
from ._common import make_inputs

NAME = "numba"


def supports(expr: Expression) -> str | None:
    return None

_SCALAR_NS_SRC = (
    "from math import sin, cos, tan, exp, log, sqrt\n"
    "from builtins import abs\n"
)


def _build_scalar(expr: Expression):
    args = ", ".join(expr.free_vars) if expr.free_vars else ""
    src = (_SCALAR_NS_SRC
           + f"def _scalar({args}):\n"
           + f"    return {to_python_source(expr.tree)}\n")
    ns: dict = {}
    exec(src, ns)
    return ns["_scalar"]


def compile_kernel(expr: Expression, *, dtype: np.dtype, n: int,
                   parallel: bool = False, fastmath: bool = True):
    """Build, compile, and warm up a numba kernel. Returns
    (jit_kernel, out_buf, input_bufs)."""
    scalar = _build_scalar(expr)
    jit_scalar = numba.njit(fastmath=fastmath, cache=False)(scalar)

    nv = len(expr.free_vars)
    if nv == 1:
        def kernel(out, a):
            for i in numba.prange(out.shape[0]):
                out[i] = jit_scalar(a[i])
    elif nv == 2:
        def kernel(out, a, b):
            for i in numba.prange(out.shape[0]):
                out[i] = jit_scalar(a[i], b[i])
    elif nv == 3:
        def kernel(out, a, b, c):
            for i in numba.prange(out.shape[0]):
                out[i] = jit_scalar(a[i], b[i], c[i])
    else:
        def kernel(out):
            v = jit_scalar()
            for i in numba.prange(out.shape[0]):
                out[i] = v

    jit_kernel = numba.njit(parallel=parallel, fastmath=fastmath, cache=False)(kernel)
    inputs = make_inputs(expr, dtype, n)
    out = np.empty(n, dtype=dtype)
    jit_kernel(out, *inputs)  # trigger compilation
    return jit_kernel, out, inputs


def prepare(expr: Expression, *, dtype: np.dtype, n: int, **_: object
            ) -> tuple[Callable[[], np.ndarray], dict[str, Any]]:
    jit_kernel, out, inputs = compile_kernel(expr, dtype=dtype, n=n)

    def call():
        jit_kernel(out, *inputs)
        return out

    return call, {"jit_kernel": jit_kernel}

"""Numpy backend: compiles to a Python lambda over a numpy namespace."""
from __future__ import annotations

from typing import Any, Callable

import numpy as np

from ..ast_compile import Expression, expand_int_powers, to_python_source

NAME = "numpy"

_NS = {
    "sin": np.sin, "cos": np.cos, "tan": np.tan,
    "exp": np.exp, "log": np.log, "sqrt": np.sqrt, "abs": np.abs,
}


def prepare(
    expr: Expression, dtype: np.dtype, n: int, **_: object
) -> tuple[Callable[[], np.ndarray], dict[str, Any]]:
    # numpy's pow ufunc routes integer exponents through libm pow(),
    # ~100x slower than multiplies — expand so numpy gets the same
    # polynomial-as-polynomial treatment numba/pycr give it.
    tree = expand_int_powers(expr.tree)
    src = to_python_source(tree)
    args = ", ".join(expr.free_vars) if expr.free_vars else ""
    fn = eval(f"lambda {args}: {src}", {**_NS, "__builtins__": {}})
    inputs = [np.linspace(0.0, 1.0, n, dtype=dtype) for _ in expr.free_vars]
    if not expr.free_vars:
        const = np.asarray(fn(), dtype=dtype)
        out = np.full(n, const, dtype=dtype)
        return (lambda: out), {}
    return (lambda: fn(*inputs)), {}

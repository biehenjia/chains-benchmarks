"""numpy backend: compile an expression to a lambda over a numpy namespace."""
from __future__ import annotations

from typing import Any, Callable

import numpy as np

from ..ast_compile import Expression, expand_int_powers, to_python_source
from ._common import make_inputs

NAME = "numpy"


def supports(expr: Expression) -> str | None:
    return None

_NS = {
    "sin": np.sin, "cos": np.cos, "tan": np.tan,
    "exp": np.exp, "log": np.log, "sqrt": np.sqrt, "abs": np.abs,
}


def prepare(expr: Expression, *, dtype: np.dtype, n: int, **_: object
            ) -> tuple[Callable[[], np.ndarray], dict[str, Any]]:
    # numpy's ** routes integer exponents through libm pow(), ~100x slower than
    # multiplies. Expand so numpy gets the same treatment numba/pycr already do.
    tree = expand_int_powers(expr.tree)
    src = to_python_source(tree)
    args = ", ".join(expr.free_vars) if expr.free_vars else ""
    fn = eval(f"lambda {args}: {src}", {**_NS, "__builtins__": {}})
    inputs = make_inputs(expr, dtype, n)
    if not expr.free_vars:
        const = np.asarray(fn(), dtype=dtype)
        out = np.full(n, const, dtype=dtype)
        return (lambda: out), {}
    return (lambda: fn(*inputs)), {}

"""pycr backend: lower AST -> pycr CR expression, compile, bind, run."""
from __future__ import annotations

from typing import Any, Callable

import numpy as np

from ..artifacts import capture_stdio
from ..ast_compile import BinOp, Call, Expression, Num, UnaryOp, Var

NAME = "pycr"


def supports(expr: Expression) -> str | None:
    """Return None if the backend can run this expression, else a reason."""
    if not expr.free_vars:
        return "pycr requires at least one bound variable"
    return None


class Unsupported(Exception):
    pass


def lower_to_pycr(tree: object, pycr_mod):
    if isinstance(tree, Num):
        return pycr_mod.CRnum(tree.value)
    if isinstance(tree, Var):
        return pycr_mod.parse(tree.name)
    if isinstance(tree, BinOp):
        l = lower_to_pycr(tree.left, pycr_mod)
        r = lower_to_pycr(tree.right, pycr_mod)
        if tree.op == "+": return l + r
        if tree.op == "-": return l + (pycr_mod.CRnum(-1.0) * r)
        if tree.op == "*": return l * r
        if tree.op == "**": return l ** r
        raise Unsupported(f"pycr: binop {tree.op} not supported")
    if isinstance(tree, UnaryOp) and tree.op == "neg":
        return pycr_mod.CRnum(-1.0) * lower_to_pycr(tree.operand, pycr_mod)
    if isinstance(tree, Call):
        fn = getattr(pycr_mod, tree.func, None)
        if fn is not None:
            return fn(lower_to_pycr(tree.arg, pycr_mod))
        from ..ast_compile import to_python_source
        return pycr_mod.parse(f"{tree.func}({to_python_source(tree.arg)})")
    raise Unsupported(f"pycr: node {type(tree).__name__} not supported")


def compile_with_debug(expr: Expression, *, dtype: np.dtype, width: int,
                       threads: int = 1):
    """Compile and return (fn, debug_text). Captures C-level stdio."""
    import pycr
    cr_expr = lower_to_pycr(expr.tree, pycr)
    with capture_stdio() as get_text:
        fn = pycr.compile(cr_expr, dtype=dtype, width=width,
                          threads=threads, debug=True)
        debug_text = get_text()
    return fn, debug_text


def prepare(expr: Expression, *, dtype: np.dtype, n: int,
            width: int = 4, threads: int = 1, **_: object
            ) -> tuple[Callable[[], np.ndarray], dict[str, Any]]:
    fn, debug_text = compile_with_debug(expr, dtype=dtype, width=width,
                                        threads=threads)
    if not expr.free_vars:
        raise Unsupported("pycr: constant expression has no bound variables")
    nvars = len(expr.free_vars)
    n_per = max(1, int(round(n ** (1.0 / nvars))))
    binds = {v: (0.0, 1.0, n_per) for v in expr.free_vars}
    bound = fn.bind(**binds)

    def call():
        bound()
        return bound.result

    return call, {"debug_text": debug_text, "fn": fn}

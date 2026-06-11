"""pycr backend: lower our AST into a pycr CR expression, compile, bind, run."""
from __future__ import annotations

from typing import Any, Callable

import numpy as np

from ..artifacts import capture_stdio, extract_section
from ..ast_compile import BinOp, Call, Expression, Num, UnaryOp, Var

NAME = "pycr"


class Unsupported(Exception):
    pass


def _lower_to_pycr(tree: object, pycr_mod):
    if isinstance(tree, Num):
        return pycr_mod.CRnum(tree.value)
    if isinstance(tree, Var):
        return pycr_mod.parse(tree.name)
    if isinstance(tree, BinOp):
        l = _lower_to_pycr(tree.left, pycr_mod)
        r = _lower_to_pycr(tree.right, pycr_mod)
        if tree.op == "+":
            return l + r
        if tree.op == "-":
            return l + (pycr_mod.CRnum(-1.0) * r)
        if tree.op == "*":
            return l * r
        if tree.op == "**":
            return l ** r
        raise Unsupported(f"pycr: binop {tree.op} not supported")
    if isinstance(tree, UnaryOp) and tree.op == "neg":
        return pycr_mod.CRnum(-1.0) * _lower_to_pycr(tree.operand, pycr_mod)
    if isinstance(tree, Call):
        raise Unsupported(f"pycr: function {tree.func!r} not supported")
    raise Unsupported(f"pycr: node {type(tree).__name__} not supported")


def prepare(
    expr: Expression,
    dtype: np.dtype,
    n: int,
    *,
    width: int = 4,
    threads: int = 1,
    **_: object,
) -> tuple[Callable[[], np.ndarray], dict[str, Any]]:
    import pycr

    cr_expr = _lower_to_pycr(expr.tree, pycr)

    with capture_stdio() as get_text:
        fn = pycr.compile(cr_expr, dtype=dtype, width=width, threads=threads, debug=True)
        debug_text = get_text()

    binds = {v: (0.0, 1.0, n) for v in expr.free_vars}
    if not binds:
        raise Unsupported("pycr: constant expression has no bound variables")
    bound = fn.bind(**binds)

    def call():
        bound()
        return bound.result

    artifacts: dict[str, Any] = {
        "opt_ir": extract_section(debug_text, "optimized IR (kernel)") or "",
        "cr_tree": str(fn.program.cr),
    }
    return call, artifacts

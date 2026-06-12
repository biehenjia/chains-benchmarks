"""Parse expression strings into a small, backend-neutral AST."""
from __future__ import annotations

import ast
from dataclasses import dataclass
from typing import Iterable

ALLOWED_FUNCS = {"sin", "cos", "tan", "exp", "log", "sqrt", "abs"}
ALLOWED_VARS = ("x", "y", "z")


@dataclass(frozen=True)
class Num:
    value: float


@dataclass(frozen=True)
class Var:
    name: str


@dataclass(frozen=True)
class BinOp:
    op: str  # '+', '-', '*', '/', '**'
    left: object
    right: object


@dataclass(frozen=True)
class UnaryOp:
    op: str  # 'neg'
    operand: object


@dataclass(frozen=True)
class Call:
    func: str
    arg: object


@dataclass(frozen=True)
class Expression:
    name: str
    source: str
    tree: object
    free_vars: tuple[str, ...]
    groups: tuple[str, ...] = ()   # parent chain, e.g. ('polynomials', 'polynomials.deg6')


_BIN = {
    ast.Add: "+",
    ast.Sub: "-",
    ast.Mult: "*",
    ast.Div: "/",
    ast.Pow: "**",
}


def _lower(node: ast.AST) -> object:
    if isinstance(node, ast.Expression):
        return _lower(node.body)
    if isinstance(node, ast.Constant) and isinstance(node.value, (int, float)):
        return Num(float(node.value))
    if isinstance(node, ast.Name):
        if node.id not in ALLOWED_VARS:
            raise ValueError(f"unknown variable: {node.id}")
        return Var(node.id)
    if isinstance(node, ast.BinOp):
        op = _BIN.get(type(node.op))
        if op is None:
            raise ValueError(f"unsupported binop: {type(node.op).__name__}")
        return BinOp(op, _lower(node.left), _lower(node.right))
    if isinstance(node, ast.UnaryOp) and isinstance(node.op, ast.USub):
        return UnaryOp("neg", _lower(node.operand))
    if isinstance(node, ast.UnaryOp) and isinstance(node.op, ast.UAdd):
        return _lower(node.operand)
    if isinstance(node, ast.Call):
        if not isinstance(node.func, ast.Name) or node.func.id not in ALLOWED_FUNCS:
            raise ValueError(f"unsupported call: {ast.dump(node)}")
        if len(node.args) != 1 or node.keywords:
            raise ValueError(f"{node.func.id} expects one positional arg")
        return Call(node.func.id, _lower(node.args[0]))
    raise ValueError(f"unsupported syntax: {ast.dump(node)}")


def _collect_vars(tree: object, out: set[str]) -> None:
    if isinstance(tree, Var):
        out.add(tree.name)
    elif isinstance(tree, BinOp):
        _collect_vars(tree.left, out)
        _collect_vars(tree.right, out)
    elif isinstance(tree, UnaryOp):
        _collect_vars(tree.operand, out)
    elif isinstance(tree, Call):
        _collect_vars(tree.arg, out)


def parse_expression(line: str, *, groups: tuple[str, ...] = ()) -> Expression:
    """Parse a single line. Supports optional 'name: expr' prefix."""
    if ":" in line:
        head, _, rest = line.partition(":")
        head = head.strip()
        rest = rest.strip()
        # Treat as name only if head is a bare identifier-ish token.
        if head and all(c.isalnum() or c == "_" for c in head):
            name, source = head, rest
        else:
            name, source = line.strip(), line.strip()
    else:
        name = source = line.strip()
    tree = _lower(ast.parse(source, mode="eval"))
    free = set()
    _collect_vars(tree, free)
    return Expression(
        name=name,
        source=source,
        tree=tree,
        free_vars=tuple(v for v in ALLOWED_VARS if v in free),
        groups=groups,
    )


def _parent_chain(section: str) -> tuple[str, ...]:
    """'polynomials.deg6' -> ('polynomials', 'polynomials.deg6')."""
    parts = section.split(".")
    return tuple(".".join(parts[:i + 1]) for i in range(len(parts)))


def load_expressions(path: str) -> list[Expression]:
    """Parse expressions.txt. Sections defined by ``[name]`` or ``[name.sub]``
    headers tag every following expression until the next header. Expressions
    before any header have empty groups.
    """
    out: list[Expression] = []
    section: tuple[str, ...] = ()
    with open(path) as f:
        for raw in f:
            line = raw.split("#", 1)[0].strip()
            if not line:
                continue
            if line.startswith("[") and line.endswith("]"):
                section = _parent_chain(line[1:-1].strip())
                continue
            out.append(parse_expression(line, groups=section))
    return out


def to_python_source(tree: object) -> str:
    """Render the AST back into a Python source string (used by numpy/numba)."""
    if isinstance(tree, Num):
        return repr(tree.value)
    if isinstance(tree, Var):
        return tree.name
    if isinstance(tree, BinOp):
        return f"({to_python_source(tree.left)} {tree.op} {to_python_source(tree.right)})"
    if isinstance(tree, UnaryOp):
        return f"(-{to_python_source(tree.operand)})"
    if isinstance(tree, Call):
        return f"{tree.func}({to_python_source(tree.arg)})"
    raise TypeError(type(tree))


def expand_int_powers(tree: object, max_power: int = 32) -> object:
    """Rewrite ``X ** k`` (integer 0 <= k <= max_power) into a chain of
    multiplications using repeated squaring.

    Why: numpy's ``arr ** k`` goes through libm's ``pow`` ufunc which is
    ~100x slower than the equivalent multiplies. numba/pycr already handle
    integer powers natively; expanding here just removes a numpy artifact.
    """
    if isinstance(tree, BinOp):
        l = expand_int_powers(tree.left, max_power)
        r = expand_int_powers(tree.right, max_power)
        if tree.op == "**" and isinstance(r, Num):
            k = r.value
            if k.is_integer() and 0 <= int(k) <= max_power:
                return _pow_by_squaring(l, int(k))
        return BinOp(tree.op, l, r)
    if isinstance(tree, UnaryOp):
        return UnaryOp(tree.op, expand_int_powers(tree.operand, max_power))
    if isinstance(tree, Call):
        return Call(tree.func, expand_int_powers(tree.arg, max_power))
    return tree


def _pow_by_squaring(base: object, k: int) -> object:
    if k == 0:
        return Num(1.0)
    if k == 1:
        return base
    if k % 2 == 0:
        half = _pow_by_squaring(base, k // 2)
        return BinOp("*", half, half)
    return BinOp("*", base, _pow_by_squaring(base, k - 1))


def uses_only(tree: object, allowed_funcs: Iterable[str]) -> bool:
    allowed = set(allowed_funcs)
    if isinstance(tree, Call):
        if tree.func not in allowed:
            return False
        return uses_only(tree.arg, allowed)
    if isinstance(tree, BinOp):
        return uses_only(tree.left, allowed) and uses_only(tree.right, allowed)
    if isinstance(tree, UnaryOp):
        return uses_only(tree.operand, allowed)
    return True

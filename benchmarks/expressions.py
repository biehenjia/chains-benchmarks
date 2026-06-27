import ast
from dataclasses import dataclass
from pathlib import Path

@dataclass(frozen=True)
class Expression:
    name: str
    source: str
    free_vars: tuple[str, ...]

def _free_vars(tree: ast.AST) -> tuple[str, ...]:
    called = {n.func.id for n in ast.walk(tree)
              if isinstance(n, ast.Call) and isinstance(n.func, ast.Name)}
    names = []
    seen = set()
    for n in ast.walk(tree):
        if isinstance(n, ast.Name) and n.id not in called and n.id not in seen:
            seen.add(n.id)
            names.append(n.id)
    return tuple(sorted(names))

class _ExpandPow(ast.NodeTransformer):
    def visit_BinOp(self, node: ast.BinOp) -> ast.AST:
        self.generic_visit(node)
        if (isinstance(node.op, ast.Pow) and isinstance(node.right, ast.Constant)
                and isinstance(node.right.value, int) and 2 <= node.right.value <= 32):
            out = node.left
            for _ in range(node.right.value - 1):
                out = ast.BinOp(left=out, op=ast.Mult(), right=node.left)
            return ast.copy_location(out, node)
        return node

def expand_int_powers(source: str) -> str:
    tree = ast.parse(source, mode="eval")
    return ast.unparse(_ExpandPow().visit(tree))

def load(path: str | Path) -> list[Expression]:
    out = []
    for raw in Path(path).read_text().splitlines():
        line = raw.split("#", 1)[0].strip()
        if not line or line.startswith("["):
            continue
        name, source = (s.strip() for s in line.split(":", 1))
        out.append(Expression(name, source, _free_vars(ast.parse(source, mode="eval"))))
    return out

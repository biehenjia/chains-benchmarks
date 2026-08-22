"""Parse expressions/corpus.txt into a flat list of (section, id, expr).

Format (copied from ../benchmarks/expressions.txt):
    # comment
    [section]           or  [section.subsection]
    id: expression
"""
from __future__ import annotations
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class Expr:
    section: str
    id: str
    src: str


def parse(path: str | Path) -> list[Expr]:
    out: list[Expr] = []
    section = ""
    for raw in Path(path).read_text().splitlines():
        line = raw.split("#", 1)[0].strip()
        if not line:
            continue
        if line.startswith("[") and line.endswith("]"):
            section = line[1:-1].strip()
            continue
        if ":" not in line:
            continue
        ident, src = line.split(":", 1)
        out.append(Expr(section=section, id=ident.strip(), src=src.strip()))
    return out


if __name__ == "__main__":
    import sys
    root = Path(__file__).resolve().parent.parent
    exprs = parse(root / "expressions" / "corpus.txt")
    for e in exprs:
        print(f"{e.section:20s}  {e.id:15s}  {e.src}")
    print(f"\n{len(exprs)} expressions", file=sys.stderr)

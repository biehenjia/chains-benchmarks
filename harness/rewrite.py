"""Rewrite canonical expressions (sympy-style, `**` for power) into engine dialects."""
from __future__ import annotations
import re


def free_vars(expr: str) -> list[str]:
    """Return the sorted set of {x,y,z} that appear as identifiers in expr."""
    found = set(re.findall(r"\b([xyzt])\b", expr))
    return sorted(found)


def rewrite(expr: str, dialect: str) -> str:
    if dialect == "sympy":
        return expr
    if dialect == "mcr":
        # MCR uses `^` for power. sympy uses `**`.
        # Both MCR_1999 and mcrcompiler parsers are space-sensitive — strip whitespace.
        return expr.replace("**", "^").replace(" ", "")
    raise ValueError(f"unknown dialect: {dialect}")

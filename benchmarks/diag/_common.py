"""Helpers shared across diagnostics."""
from __future__ import annotations

import importlib
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import numpy as np

from .. import layout
from ..artifacts import extract_section
from ..ast_compile import Expression, parse_expression


@dataclass(frozen=True)
class SlotContext:
    expr: Expression
    dtype: np.dtype
    width: int
    n: int


def slot_context(meta: dict) -> SlotContext:
    """Bundle everything a diag typically needs from a slot's timings.json."""
    slot = meta["slot"]
    expr = parse_expression(f"{slot['expr']}: {slot['source']}")
    dtype = np.dtype(slot["dtype"])
    w = slot.get("width")
    width = int(w) if w is not None else 4

    ok = [t["n"] for t in meta.get("trials", []) if t.get("status") == "ok"]
    if ok:
        n = max(ok)
    else:
        any_n = [t["n"] for t in meta.get("trials", [])]
        n = max(any_n) if any_n else 1_000_000
    return SlotContext(expr=expr, dtype=dtype, width=width, n=n)


def pycr_debug_section(ctx: SlotContext, header: str) -> tuple[Any, str | None]:
    """Compile via pycr with debug=True and return (fn, section_body).
    section_body is None if the named section isn't present."""
    from ..runners import pycr as pycr_runner
    fn, debug_text = pycr_runner.compile_with_debug(
        ctx.expr, dtype=ctx.dtype, width=ctx.width)
    return fn, extract_section(debug_text, header)


def ensure(slot: Path, meta: dict, name: str) -> Path:
    """Run diag `name` if its primary output file isn't already on disk.
    Returns the path to that file. Used to express diag dependencies."""
    mod = importlib.import_module(f"benchmarks.diag.{name}")
    out_path = layout.diag_path(slot, mod.OUTPUT)
    if not out_path.exists():
        mod.run(slot, meta, [])
    return out_path

"""Chain-of-recurrences tree dump (pycr only)."""
from __future__ import annotations

from pathlib import Path

from .. import layout
from . import _common

SUPPORTED_BACKENDS = {"pycr"}
DESCRIPTION = "pycr's lowered CR-form tree for the expression."
DEPENDS_ON: tuple[str, ...] = ()
AUTO_RUN = True
OUTPUT = "cr_tree.txt"


def run(slot: Path, meta: dict, rest: list[str]) -> Path:
    ctx = _common.slot_context(meta)
    fn, _ = _common.pycr_debug_section(ctx, "cr tree")  # section name unused
    out = layout.diag_path(slot, OUTPUT)
    out.write_text(str(fn.program.cr) + "\n")
    return out

"""Unoptimized / pre-opt IR diagnostic.

pycr: looks for 'unoptimized IR (kernel)' (or related) sections in the debug
dump. If none is found, writes a manifest of section names so you can update
the header constant. numba doesn't expose a pre-opt IR dump cleanly, so it's
not supported here.
"""
from __future__ import annotations

import re
from pathlib import Path

from .. import layout
from . import _common

SUPPORTED_BACKENDS = {"pycr"}
DESCRIPTION = "Pre-optimization LLVM IR (pycr debug dump)."
DEPENDS_ON: tuple[str, ...] = ()
AUTO_RUN = True
OUTPUT = "ir_unopt.ll"

# Try these section headers in order.
CANDIDATE_HEADERS = [
    "unoptimized IR (kernel)",
    "raw IR (kernel)",
    "IR (kernel)",
    "unoptimized IR",
    "raw IR",
]


def run(slot: Path, meta: dict, rest: list[str]) -> Path:
    ctx = _common.slot_context(meta)
    debug_text = None
    for hdr in CANDIDATE_HEADERS:
        fn, body = _common.pycr_debug_section(ctx, hdr)
        if debug_text is None:
            # Cache the full debug text via a second call only if we need to
            # dump the section index below; pycr_debug_section doesn't expose
            # it directly, so re-import for the fallback path.
            pass
        if body:
            out = layout.diag_path(slot, OUTPUT)
            out.write_text(f"; section: {hdr}\n{body}")
            return out

    # No known header matched — re-run with debug to grab the full text and
    # dump the section index so the user can extend CANDIDATE_HEADERS.
    from ..runners import pycr as pycr_runner
    _, debug_text = pycr_runner.compile_with_debug(
        ctx.expr, dtype=ctx.dtype, width=ctx.width)
    headers = re.findall(r"^=== (.+?) ===$", debug_text, flags=re.MULTILINE)
    out = layout.diag_path(slot, "ir_unopt.missing.txt")
    out.write_text(
        "No known unoptimized-IR header matched. Sections present in pycr "
        "debug output:\n  - " + "\n  - ".join(headers or ["(none)"]) + "\n"
    )
    raise SystemExit(f"no unopt IR section found; wrote manifest to {out}")

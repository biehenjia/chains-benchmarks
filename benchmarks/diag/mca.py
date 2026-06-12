"""llvm-mca diagnostic.

Reads the slot's asm.s, finds backward branches as loop backedges, isolates
each loop body, and runs llvm-mca on each region.
"""
from __future__ import annotations

import argparse
import re
import shutil
import subprocess
from pathlib import Path

from .. import layout
from . import _common
from . import asm as asm_diag

SUPPORTED_BACKENDS = {"pycr", "numba"}
DESCRIPTION = "llvm-mca pipeline analysis on each loop in the assembly."
DEPENDS_ON: tuple[str, ...] = ("asm",)
AUTO_RUN = True
OUTPUT = "mca.txt"

_LABEL_RE = re.compile(r"^([.\w][\w.$]*):\s*(?://.*)?$")


def _extract_loops(asm: str) -> list[tuple[str, str]]:
    """Return (name, body) per backward branch. Body includes the label,
    loop body, and the backedge instruction — llvm-mca detects the
    backedge from the branch target, so no BEGIN/END markers needed."""
    lines = asm.splitlines()
    label_pos: dict[str, int] = {}
    backedges: list[tuple[int, int, str]] = []
    for i, line in enumerate(lines):
        m = _LABEL_RE.match(line)
        if m:
            label_pos[m.group(1)] = i
            continue
        s = line.strip()
        if not s or s.startswith(("//", ";", "#")):
            continue
        tail = s.replace(",", " ").split()[-1]
        if tail in label_pos:
            backedges.append((label_pos[tail], i, tail))
    backedges.sort(key=lambda t: (t[0], -t[1]))
    out: list[tuple[str, str]] = []
    for idx, (lpos, bpos, label) in enumerate(backedges):
        name = f"loop_{idx}_{label.lstrip('.')}"
        body = "\n".join(lines[lpos:bpos + 1]) + "\n"
        out.append((name, body))
    return out


def run(slot: Path, meta: dict, rest: list[str]) -> Path:
    p = argparse.ArgumentParser(prog="diag mca")
    p.add_argument("--cpu", default=None)
    p.add_argument("--iterations", type=int, default=100)
    args = p.parse_args(rest)

    mca = shutil.which("llvm-mca-14") or shutil.which("llvm-mca")
    if not mca:
        raise SystemExit("llvm-mca not found; install LLVM toolchain")

    asm_path = _common.ensure(slot, meta, "asm")
    asm_text = asm_path.read_text()
    cpu = args.cpu or asm_diag.host_cpu()

    loops = _extract_loops(asm_text)
    out = layout.diag_path(slot, OUTPUT)
    if not loops:
        out.write_text(f"; mca cpu={cpu}\n; NO BACKEDGE FOUND — nothing to analyze.\n")
        return out

    sections: list[str] = [
        f"; mca cpu={cpu}\n"
        f"; found {len(loops)} loop(s): {', '.join(n for n, _ in loops)}\n"
    ]
    diag_dir = layout.diag_dir(slot)
    for name, body in loops:
        report = subprocess.run(
            [mca, f"-mcpu={cpu}", "-mattr=+neon", f"-iterations={args.iterations}",
             "--bottleneck-analysis", "--timeline"],
            input=body, capture_output=True, text=True, timeout=30,
        )
        if report.returncode != 0:
            sections.append(f"\n; region {name} FAILED:\n{report.stderr}\n")
            continue
        (diag_dir / f"asm.{name}.s").write_text(body)
        sections.append(
            f"\n;{'='*72}\n; region: {name}\n;{'='*72}\n{body}\n{report.stdout}"
        )
    out.write_text("".join(sections))
    return out

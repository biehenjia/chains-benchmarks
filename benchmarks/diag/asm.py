"""Assembly diagnostic.

Lowers the slot's optimized IR (diag/ir_opt.ll) through llc to produce
diag/asm.s. Override target CPU with `--cpu <name>` or env MCA_CPU.
"""
from __future__ import annotations

import argparse
import os
import platform
import re
import shutil
import subprocess
from pathlib import Path

from .. import layout
from . import _common

SUPPORTED_BACKENDS = {"pycr", "numba"}
DESCRIPTION = "Native assembly produced by llc -O3 from the optimized IR."
DEPENDS_ON: tuple[str, ...] = ("ir_opt",)
AUTO_RUN = True
OUTPUT = "asm.s"

_VEC_TY_RE = re.compile(r"<(\d+) x ([^>]+)>")
_SPLAT_RE = re.compile(r"splat \(([^)]+)\)")


def _expand_splat(line: str) -> str:
    if "splat" not in line:
        return line
    m = _VEC_TY_RE.search(line)
    if not m:
        return line
    n = int(m.group(1))

    def repl(sm: re.Match) -> str:
        body = sm.group(1).strip()
        return "<" + ", ".join([body] * n) + ">"

    return _SPLAT_RE.sub(repl, line)


def host_cpu() -> str:
    if os.environ.get("MCA_CPU"):
        return os.environ["MCA_CPU"]
    try:
        import llvmlite.binding as llvm
        name = llvm.get_host_cpu_name()
        if name and name != "generic":
            return name
    except Exception:
        pass
    if platform.machine() in ("aarch64", "arm64"):
        return "apple-m1"
    return "native"


def run(slot: Path, meta: dict, rest: list[str]) -> Path:
    p = argparse.ArgumentParser(prog="diag asm")
    p.add_argument("--cpu", default=None)
    args = p.parse_args(rest)

    llc = shutil.which("llc-14") or shutil.which("llc")
    if not llc:
        raise SystemExit("llc not found; install LLVM toolchain")

    ir_path = _common.ensure(slot, meta, "ir_opt")
    ir_text = ir_path.read_text()
    # Strip attribute syntax newer than LLVM 14:
    #   memory(...)          LLVM 16+
    #   range(<ty> N, M)     LLVM 17+   (numba emits this on i32 status returns)
    #   nofpclass(...)       LLVM 16+
    #   initializes(...)     LLVM 18+
    for pat in (r"\s*memory\([^)]*\)",
                r"\s*range\([^,)]+,[^)]+\)",
                r"\s*nofpclass\([^)]*\)",
                r"\s*initializes\(\([^)]*\)\)"):
        ir_text = re.sub(pat, "", ir_text)
    # Expand LLVM 18+ `splat (T val)` constant-expression syntax.
    ir_text = "\n".join(_expand_splat(line) for line in ir_text.splitlines())
    layout.diag_path(slot, "asm.input.ll").write_text(ir_text)
    cpu = args.cpu or host_cpu()

    proc = subprocess.run(
        [llc, "-opaque-pointers", "-O3", f"-mcpu={cpu}", "-mattr=+neon",
         "-filetype=asm", "-o", "-"],
        input=ir_text, capture_output=True, text=True, timeout=30,
    )
    if proc.returncode != 0:
        raise SystemExit(f"llc failed (cpu={cpu}):\n{proc.stderr}")

    out = layout.diag_path(slot, OUTPUT)
    out.write_text(f"; llc cpu={cpu}\n{proc.stdout}")
    return out

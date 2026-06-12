"""Diagnostic dispatcher.

Usage:
    python -m benchmarks.diag list
    python -m benchmarks.diag <name> <slot_dir> [diag-specific args...]

A diagnostic reads one slot directory (results/<sweep>/<expr>/<slot>/) and
writes its artifact into <slot>/diag/. Diagnostics are opt-in: choose what
you want to look at, when. There is no "run all" mode by design.
"""
from __future__ import annotations

import argparse
import importlib
import sys
from pathlib import Path

from .. import layout

DIAGS = [
    "ir_unopt",
    "ir_opt",
    "asm",
    "mca",
    "cr_tree",
    "arith_throughput",
]


def _load(name: str):
    return importlib.import_module(f".{name}", __package__)


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(prog="benchmarks.diag")
    p.add_argument("name", choices=DIAGS + ["list"])
    p.add_argument("slot", nargs="?",
                   help="slot directory (results/<sweep>/<expr>/<slot>/)")
    p.add_argument("rest", nargs=argparse.REMAINDER,
                   help="diagnostic-specific args (prefix with --)")
    args = p.parse_args(argv)

    if args.name == "list":
        for n in DIAGS:
            m = _load(n)
            backends = sorted(m.SUPPORTED_BACKENDS)
            print(f"  {n:<18} backends={backends}  {m.DESCRIPTION}")
        return

    if not args.slot:
        p.error("slot directory required")

    slot = Path(args.slot).resolve()
    meta = layout.read_slot_meta(slot)
    backend = meta["slot"]["backend"]
    mod = _load(args.name)
    if backend not in mod.SUPPORTED_BACKENDS:
        sys.exit(f"diag {args.name!r} supports {sorted(mod.SUPPORTED_BACKENDS)}, "
                 f"slot is {backend!r}")
    rest = [a for a in args.rest if a != "--"]
    out = mod.run(slot, meta, rest)
    print(f"wrote {out}")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""mcr_1999 adapter.

Invocation: adapter.py <job.json> <outdir>

Shells out to the sibling ``cmcr_dump`` binary, which writes
``values.f64`` and ``timings.json`` into ``<outdir>``. This script
composes the CLI, runs the binary, and translates its timings into the
harness-standard ``result.json``.
"""

from __future__ import annotations

import json
import os
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
BINARY = HERE / "cmcr_dump"


def engine_version() -> str:
    # MCR_1999 is vendored into this image (engines/mcr_1999/vendor/upstream/)
    # from a local-only source tree with no git history to inspect.
    return "vendored, no upstream VCS"


def write_failure(outdir: Path, engine: str, expr_id: str, msg: str) -> int:
    outdir.mkdir(parents=True, exist_ok=True)
    (outdir / "result.json").write_text(json.dumps({
        "engine": engine, "expr_id": expr_id, "ok": False, "error": msg,
    }, indent=2))
    print(msg, file=sys.stderr)
    return 1


def main(argv: list[str]) -> int:
    if len(argv) != 3:
        print(f"usage: {argv[0]} <job.json> <outdir>", file=sys.stderr)
        return 2

    job_path = Path(argv[1])
    outdir = Path(argv[2])
    outdir.mkdir(parents=True, exist_ok=True)

    job = json.loads(job_path.read_text())
    engine  = job.get("engine", "mcr_1999")
    expr_id = job.get("expr_id", "")
    expr    = job["expr_src"]
    domain  = job["domain"]         # dict: name -> [start, step, length]
    repeats = int(job.get("repeats", 1))

    if not BINARY.exists():
        return write_failure(outdir, engine, expr_id,
                             f"cmcr_dump binary missing at {BINARY}; run build.sh")

    # Validate variable names are single characters (MCR requirement).
    for name in domain:
        if len(name) != 1:
            return write_failure(outdir, engine, expr_id,
                                 f"mcr_1999 requires 1-char var names, got {name!r}")

    cli_args = [str(BINARY), str(outdir), str(repeats), expr, str(len(domain))]
    shape = []
    for name, (start, step, length) in domain.items():
        cli_args.extend([name, repr(float(start)), repr(float(step)), str(int(length))])
        shape.append(int(length))

    proc = subprocess.run(cli_args, capture_output=True, text=True)
    if proc.returncode != 0:
        return write_failure(outdir, engine, expr_id,
                             f"cmcr_dump failed (rc={proc.returncode}): {proc.stderr.strip()}")

    timings_path = outdir / "timings.json"
    if not timings_path.exists():
        return write_failure(outdir, engine, expr_id, "cmcr_dump did not write timings.json")

    t = json.loads(timings_path.read_text())

    result = {
        "engine": engine,
        "expr_id": expr_id,
        "ok": True,
        "shape": shape,
        "dtype": "float64",
        "timings_ns": {
            "parse":       int(t["parse"]),
            "compile":     int(t["prep"]),
            "bind":        0,
            "eval_min":    int(t["eval_min"]),
            "eval_median": int(t["eval_median"]),
            "eval_all":    [int(x) for x in t["eval_all"]],
        },
        "meta": {
            "engine_version": engine_version(),
            "notes": ("MCR_1999 via cmcr_dump. StepNum=length-1 (inclusive endpoints). "
                      "Grid order: row-major, first-registered var outermost — matches contract. "
                      "One warmup EvalCR before timed loop."),
            "stage_timings_ns": {
                "parse":       int(t["parse"]),
                "prep":        int(t["prep"]),
                "eval_min":    int(t["eval_min"]),
                "eval_median": int(t["eval_median"]),
                "eval_all":    [int(x) for x in t["eval_all"]],
            },
        },
    }

    (outdir / "result.json").write_text(json.dumps(result, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))

#!/usr/bin/env python3
"""chains++ adapter: shells out to bench_dump, produces contract-shaped result.json."""

from __future__ import annotations

import json
import os
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
BENCH_DUMP = HERE / "bench_dump"
CHAINSPP_SRC = HERE.parent.parent.parent / "chains++"


def engine_version() -> str:
    try:
        r = subprocess.run(
            ["git", "-C", str(CHAINSPP_SRC), "rev-parse", "--short", "HEAD"],
            capture_output=True, text=True, timeout=5,
        )
        if r.returncode == 0:
            return r.stdout.strip()
    except Exception:
        pass
    return "unknown"


def write_error(outdir: Path, engine: str, expr_id: str, msg: str) -> int:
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

    try:
        job = json.loads(job_path.read_text())
    except Exception as e:
        return write_error(outdir, "chains++", "?", f"job.json load failed: {e}")

    engine = job.get("engine", "chains++")
    expr_id = job.get("expr_id", "?")
    expr_src = job["expr_src"]
    repeats = int(job.get("repeats", 1))
    domain = job["domain"]  # OrderedDict-like: name -> [start, step, length]

    if not BENCH_DUMP.exists():
        return write_error(outdir, engine, expr_id,
                           f"bench_dump binary missing at {BENCH_DUMP}; run build.sh")

    # Build CLI: <outdir> <repeats> <expr> <nvars> [name start step length]...
    cli = [str(BENCH_DUMP), str(outdir), str(repeats), expr_src, str(len(domain))]
    shape = []
    for name, (start, step, length) in domain.items():
        cli += [name, repr(float(start)), repr(float(step)), str(int(length))]
        shape.append(int(length))

    try:
        proc = subprocess.run(cli, capture_output=True, text=True)
    except Exception as e:
        return write_error(outdir, engine, expr_id, f"bench_dump exec failed: {e}")

    if proc.returncode != 0:
        return write_error(
            outdir, engine, expr_id,
            f"bench_dump exit={proc.returncode}\nstderr:\n{proc.stderr}"
        )

    timings_path = outdir / "timings.json"
    if not timings_path.exists():
        return write_error(outdir, engine, expr_id,
                           f"bench_dump did not produce timings.json\nstderr:\n{proc.stderr}")
    stage = json.loads(timings_path.read_text())

    # Verify values.f64 size.
    expected_bytes = 8
    for s in shape:
        expected_bytes *= s
    vpath = outdir / "values.f64"
    if not vpath.exists() or vpath.stat().st_size != expected_bytes:
        return write_error(
            outdir, engine, expr_id,
            f"values.f64 size mismatch: got {vpath.stat().st_size if vpath.exists() else 'missing'}, "
            f"expected {expected_bytes}",
        )

    result = {
        "engine": engine,
        "expr_id": expr_id,
        "ok": True,
        "shape": shape,
        "dtype": job.get("dtype", "float64"),
        "timings_ns": {
            "parse":   int(stage["parse"]) + int(stage["crmake"]),
            "compile": int(stage["plan"]) + int(stage["materialize"]),
            "bind":    0,
            "eval_min":    int(stage["eval_min"]),
            "eval_median": int(stage["eval_median"]),
            "eval_all":    [int(x) for x in stage["eval_all"]],
        },
        "meta": {
            "engine_version": engine_version(),
            "notes": "chains++ interpreter (crmake + shift plan + eval_head); "
                     "one warmup dump before timed repeats.",
            "stage_timings_ns": {
                "parse":       int(stage["parse"]),
                "crmake":      int(stage["crmake"]),
                "plan":        int(stage["plan"]),
                "materialize": int(stage["materialize"]),
            },
            "tape_slots": int(stage.get("tape_slots", 0)),
            "points":     int(stage.get("points", 0)),
        },
    }
    (outdir / "result.json").write_text(json.dumps(result, indent=2))
    # Timings intermediate file left in place for debugging; harmless.
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))

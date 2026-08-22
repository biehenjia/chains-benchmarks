#!/usr/bin/env python3
"""mcrcompiler adapter (BCEL bytecode + java-source backends).

Invocation: adapter.py <job.json> <outdir>

Shells out to the sibling `MCRAdapter` Java driver, which writes
`values.f64` and `timings.json` into <outdir>. This script composes the CLI,
runs the JVM, and translates its timings into the harness-standard
`result.json`.

Engine slots:
  - mcrcompiler_byte  -> lang="byte"  (BCEL bytecode backend)
  - mcrcompiler_java  -> lang="java"  (Java-source backend; JIT loop)
  - mcrcompiler       -> defaults to "byte"
"""
from __future__ import annotations

import json
import re
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
CLASSES = HERE / "classes"
BCEL = HERE / "lib" / "bcel.jar"
LANG3 = HERE / "lib" / "commons-lang3-3.17.0.jar"
JAVA = "java"  # resolved via PATH inside the container


def engine_version() -> str:
    # mcrcompiler is vendored into this image (engines/mcrcompiler/vendor/upstream/)
    # from a local-only source tree with no git history to inspect.
    return "vendored, no upstream VCS"


def jvm_version() -> str:
    try:
        out = subprocess.run([JAVA, "-version"], capture_output=True, text=True, timeout=5)
        # `-version` prints to stderr
        line = (out.stderr or out.stdout).strip().splitlines()
        return line[0] if line else "unknown"
    except Exception:
        return "unknown"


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
    engine  = job.get("engine", "mcrcompiler_byte")
    expr_id = job.get("expr_id", "")
    expr    = job["expr_src"]
    domain  = job["domain"]      # dict: name -> [start, step, length]
    repeats = int(job.get("repeats", 1))

    # Engine slot -> (backend, type) tokens.
    #   mcrcompiler_byte              -> byte, double
    #   mcrcompiler_java              -> java, double
    #   mcrcompiler_byte_interval     -> byte, interval
    #   mcrcompiler_java_interval     -> java, interval
    #   mcrcompiler                   -> byte, double  (default)
    if engine.startswith("mcrcompiler_java"):
        backend = "java"
    else:
        backend = "byte"
    numtype = "interval" if engine.endswith("_interval") else "double"

    if numtype == "interval" and backend == "byte":
        return write_failure(outdir, engine, expr_id,
            "byte backend does not populate rescr* (upstream limitation); "
            "use mcrcompiler_java_interval for interval arithmetic")

    if not CLASSES.exists():
        return write_failure(outdir, engine, expr_id,
                             f"classes dir missing at {CLASSES}; run build.sh")
    if not BCEL.exists():
        return write_failure(outdir, engine, expr_id, f"bcel.jar missing at {BCEL}")

    notes = []

    # Validate variable names are single-char (MCR requirement).
    for name in domain:
        if len(name) != 1 or not name.isalpha():
            return write_failure(outdir, engine, expr_id,
                                 f"mcrcompiler requires 1-char alpha var names, got {name!r}")

    # Rewrite `**` to `^` transparently for MCR's parser.
    orig_expr = expr
    if "**" in expr:
        expr = expr.replace("**", "^")
        notes.append(f"rewrote '**' -> '^' (orig: {orig_expr!r})")

    cp = f"{CLASSES}:{BCEL}:{LANG3}"
    # Interval mode allocates a RealInterval per grid point plus intermediates;
    # 20M-point workloads easily need multi-GB heap. Bump when interval, keep
    # modest for double so we don't spuriously reserve address space.
    import os
    xmx = os.environ.get("MCRC_XMX", "12g" if numtype == "interval" else "2g")
    cli = [JAVA, f"-Xmx{xmx}", "-cp", cp, "MCRAdapter",
           str(outdir), backend, numtype, str(repeats), expr, str(len(domain))]
    shape = []
    for name, (start, step, length) in domain.items():
        cli.extend([name, repr(float(start)), repr(float(step)), str(int(length))])
        shape.append(int(length))

    proc = subprocess.run(cli, capture_output=True, text=True)
    if proc.returncode != 0:
        return write_failure(outdir, engine, expr_id,
            f"MCRAdapter failed (rc={proc.returncode}):\n"
            f"STDOUT: {proc.stdout}\nSTDERR: {proc.stderr}")

    timings_path = outdir / "timings.json"
    if not timings_path.exists():
        return write_failure(outdir, engine, expr_id, "MCRAdapter did not write timings.json")

    t = json.loads(timings_path.read_text())

    notes.append(f"backend={backend}")
    notes.append(f"type={numtype}")
    notes.append(f"jvm: {jvm_version()}")
    notes.append("warmup: 1 discard eval before timed loop")
    if numtype == "interval":
        notes.append("interval outputs at values_lo.f64 / values_hi.f64; values.f64 holds midpoints")

    result = {
        "engine": engine,
        "expr_id": expr_id,
        "ok": True,
        "shape": shape,
        "dtype": "float64",
        "timings_ns": {
            "parse":       0,
            "compile":     int(t["build"]),   # MCR bundles parse+compile in constructor
            "bind":        0,
            "eval_min":    int(t["eval_min"]),
            "eval_median": int(t["eval_median"]),
            "eval_all":    [int(x) for x in t["eval_all"]],
        },
        "meta": {
            "engine_version": engine_version(),
            "notes": " | ".join(notes),
            "stage_timings_ns": {
                "build":        int(t["build"]),
                "eval_min":     int(t["eval_min"]),
                "eval_median":  int(t["eval_median"]),
                "eval_all":     [int(x) for x in t["eval_all"]],
                "mcr_internal": t.get("meta_stage_timings_ns"),
            },
        },
    }

    (outdir / "result.json").write_text(json.dumps(result, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))

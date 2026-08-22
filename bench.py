#!/usr/bin/env python3
"""One-shot benchmark: dispatch adapters → cross-engine → symbolic → combined CSV.

Populate `expressions/corpus.txt` (or `--expressions <file>`) then:

    ./bench.py                            # run everything, default label
    ./bench.py --exprs poly5t1,exp2       # a subset
    ./bench.py --engines pycr_engine,chains++ --label quick
    ./bench.py --sections poly_2d --repeats 3

Passes through to `harness/run.py` for dispatch, then runs `compare.py`,
`reference.py`, `combined.py`, and `timings.py --md` in sequence. Prints the
path to the final run directory + combined.csv at the end.
"""
from __future__ import annotations
import argparse
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
HARNESS = HERE / "harness"
# Output root for run artifacts. Fresh/initially-empty dir under this repo
# (not related to the sibling ../results/ project this harness was ported
# from) — also mounted into every engine container at /work.
RUNS = HERE / "results" / "runs"


def run_step(desc: str, cmd: list[str]) -> int:
    print(f"\n\033[1;36m>>> {desc}\033[0m")
    print(f"    {' '.join(cmd)}")
    return subprocess.call(cmd)


def latest_run_dir(before: set[Path]) -> Path | None:
    after = {p for p in RUNS.iterdir() if p.is_dir()}
    new = after - before
    if not new:
        return None
    return max(new, key=lambda p: p.stat().st_mtime)


def main() -> int:
    ap = argparse.ArgumentParser(
        formatter_class=argparse.RawDescriptionHelpFormatter,
        description=__doc__,
    )
    ap.add_argument("--engines", help="comma-separated engine slots (default: all)")
    ap.add_argument("--exprs", help="comma-separated expression ids")
    ap.add_argument("--sections", help="comma-separated corpus sections")
    ap.add_argument("--domain", action="append", default=[],
                    help="NAME=start,step,length (repeat for multi-var)")
    ap.add_argument("--repeats", type=int, default=7)
    ap.add_argument("--dtype", default="float64")
    ap.add_argument("--label", default="bench")
    ap.add_argument("--samples", type=int, default=5,
                    help="symbolic reference samples per axis (default 5)")
    ap.add_argument("--tol", type=float, default=1e-9,
                    help="tolerance for symbolic reference agreement")
    ap.add_argument("--skip", action="append", default=[],
                    choices=["compare", "reference", "combined", "timings"],
                    help="skip a downstream analysis step (repeatable)")
    ap.add_argument("--expressions",
                    help="path to corpus.txt (default: expressions/corpus.txt)")
    args = ap.parse_args()

    corpus = Path(args.expressions) if args.expressions else HERE / "expressions" / "corpus.txt"
    if not corpus.exists():
        print(f"error: corpus not found: {corpus}", file=sys.stderr)
        return 2

    # If user supplied a non-default corpus, copy/symlink it into place so
    # run.py + reference.py (which hardcode expressions/corpus.txt) see it.
    default_corpus = HERE / "expressions" / "corpus.txt"
    swapped = False
    backup = None
    if corpus.resolve() != default_corpus.resolve():
        default_corpus.parent.mkdir(parents=True, exist_ok=True)
        if default_corpus.exists():
            backup = default_corpus.with_suffix(".bak")
            shutil.copy2(default_corpus, backup)
        shutil.copy2(corpus, default_corpus)
        swapped = True
        print(f"\033[33mnote: using {corpus} (swapped into {default_corpus})\033[0m")

    try:
        before = {p for p in RUNS.iterdir() if p.is_dir()} if RUNS.exists() else set()

        # 1. dispatch
        run_cmd = [str(HARNESS / "run.py"),
                   "--repeats", str(args.repeats),
                   "--dtype", args.dtype,
                   "--label", args.label]
        if args.engines:  run_cmd += ["--engines", args.engines]
        if args.exprs:    run_cmd += ["--exprs", args.exprs]
        if args.sections: run_cmd += ["--sections", args.sections]
        for d in args.domain: run_cmd += ["--domain", d]

        rc = run_step("dispatch adapters (harness/run.py)", run_cmd)
        if rc != 0:
            return rc

        run_dir = latest_run_dir(before)
        if run_dir is None:
            print("error: could not identify newly-created run dir", file=sys.stderr)
            return 3

        # 2. cross-engine
        if "compare" not in args.skip:
            run_step("pairwise cross-engine comparison (compare.py)",
                     [str(HARNESS / "compare.py"), str(run_dir)])

        # 3. symbolic reference
        if "reference" not in args.skip:
            run_step("symbolic ground-truth reference (reference.py)",
                     [str(HARNESS / "reference.py"), str(run_dir),
                      "--samples", str(args.samples), "--tol", str(args.tol)])

        # 4. combined wide CSV
        if "combined" not in args.skip:
            run_step("combined per-(engine,expr) CSV (combined.py)",
                     [str(HARNESS / "combined.py"), str(run_dir)])

        # 5. timings pivot + markdown report
        if "timings" not in args.skip:
            run_step("timings pivot + markdown (timings.py --md)",
                     [str(HARNESS / "timings.py"), str(run_dir), "--md"])

        # summary
        print(f"\n\033[1;32m=== done ===\033[0m")
        print(f"run dir:  {run_dir}")
        for name in ("manifest.json", "summary.csv", "compare.csv",
                     "reference.csv", "combined.csv", "report.md"):
            p = run_dir / name
            if p.exists():
                print(f"  {name:<15} {p}")
        return 0

    finally:
        if swapped and backup is not None:
            shutil.move(backup, default_corpus)
        elif swapped:
            default_corpus.unlink()


if __name__ == "__main__":
    raise SystemExit(main())

"""Compile an expression with pycr (debug=True) and dump the optimized IR."""
import argparse, io, sys
from contextlib import redirect_stdout
from pathlib import Path

import numpy as np
import pycr

from benchmarks.artifacts import extract_section


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("--expr", required=True)
    p.add_argument("--out", required=True)
    p.add_argument("--width", type=int, default=4)
    args = p.parse_args()

    buf = io.StringIO()
    with redirect_stdout(buf):
        pycr.compile(args.expr, dtype=np.float32, width=args.width, threads=1, debug=True)
    opt_ir = extract_section(buf.getvalue(), "optimized IR (kernel)")
    if not opt_ir:
        print("could not find 'optimized IR (kernel)' section", file=sys.stderr)
        sys.exit(1)
    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    Path(args.out).write_text(opt_ir)
    print(f"wrote {args.out}")


if __name__ == "__main__":
    main()

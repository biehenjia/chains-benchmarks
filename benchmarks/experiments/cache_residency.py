"""Cache-residency sweep for the degree-7 polynomial kernel.

Compiles the poly expression via pycr (float32, width=4, threads=1), then for
a series of output buffer sizes measures throughput while reusing the same
buffer across iterations. Threads=1 means Bound calls the cfunc directly.

Sizes span L1 / L2 / DRAM regimes. Output:
    results/experiments/cache_residency/<ts>/cache_residency.json
"""
from __future__ import annotations

import ctypes
import json
import time
from pathlib import Path

import numpy as np

from .. import layout
from ..timing import time_callable

POLY = "6*x**7 + 13*x**6 + 12*x**5 + 6*x**4 + 3*x**3 + 8*x**2 + 17*x+1"
SIZES = [2**10, 2**14, 2**17, 2**20, 2**22, 2**24, 10_000_000]

# Apple M1 P-core defaults; tweak via the constants below if needed.
L1_BYTES = 128 * 1024
L2_BYTES = 12 * 1024 * 1024


def regime(buf_bytes: int) -> str:
    if buf_bytes <= L1_BYTES: return "L1"
    if buf_bytes <= L2_BYTES: return "L2"
    return "DRAM"


def _bound_cfunc(bound):
    """Reach into pycr's Bound to get the raw cfunc, so we can drive it
    directly with ctypes pointers and avoid per-call Python overhead.

    PRIVATE pycr API — if pycr renames `_call._cfunc`, fix here only."""
    return bound._call._cfunc


def main() -> None:
    import pycr

    kernel = pycr.compile(POLY, dtype=np.float32, width=4, threads=1)

    rows = []
    target_seconds = 0.075

    print(f"{'N':>12} {'MB':>8} {'regime':>6} {'iters':>7} {'ms/call':>9} {'ME/s':>10}")
    print("-" * 60)

    for n in SIZES:
        bound = kernel.bind(x=(0.0, 1.0 / max(n - 1, 1), n))
        cfunc = _bound_cfunc(bound)
        out_ptr = bound.out.ctypes.data_as(ctypes.c_void_p)
        tape_ptr = bound.tape.ctypes.data_as(ctypes.c_void_p)
        n_arg = ctypes.c_int64(bound.out.shape[0])
        call = lambda: cfunc(out_ptr, tape_ptr, n_arg)

        # Calibrate iteration count from a single warm call.
        single = time_callable(call, warmup=3, repeats=1)[0]
        iters = max(10, int(target_seconds / max(single, 1e-9)))

        t0 = time.perf_counter()
        for _ in range(iters):
            cfunc(out_ptr, tape_ptr, n_arg)
        total = time.perf_counter() - t0

        per_call = total / iters
        meps = n / per_call / 1e6
        buf_bytes = bound.out.nbytes
        reg = regime(buf_bytes)
        rows.append({
            "n": n, "bytes": buf_bytes, "mb": buf_bytes / 1024 / 1024,
            "regime": reg, "iters": iters,
            "ms_per_call": per_call * 1e3, "meps": meps,
        })
        print(f"{n:>12} {buf_bytes/1024/1024:>8.3f} {reg:>6} {iters:>7} "
              f"{per_call*1e3:>9.4f} {meps:>10.1f}")

    out_dir = Path("results/experiments/cache_residency") / layout.new_ts()
    out_dir.mkdir(parents=True, exist_ok=True)
    out_path = out_dir / "cache_residency.json"
    out_path.write_text(json.dumps({
        "expression": POLY,
        "dtype": "float32",
        "width": 4,
        "threads": 1,
        "l1_bytes": L1_BYTES,
        "l2_bytes": L2_BYTES,
        "rows": rows,
    }, indent=2))
    print(f"\nwrote {out_path}")


if __name__ == "__main__":
    main()

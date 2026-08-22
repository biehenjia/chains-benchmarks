#!/usr/bin/env python3
"""pycr_engine adapter — see ../../harness/CONTRACT.md"""
import sys
import os
import json
import time
import traceback


def main():
    job_path = sys.argv[1]
    outdir = sys.argv[2]
    os.makedirs(outdir, exist_ok=True)

    # Load job early so we can echo engine/expr_id on failure result.
    with open(job_path, "r") as f:
        job = json.load(f)
    engine = job.get("engine", "pycr_engine")
    expr_id = job.get("expr_id", "?")

    result_path = os.path.join(outdir, "result.json")
    values_path = os.path.join(outdir, "values.f64")

    try:
        import numpy as np
        import pycr

        expr_src = job["expr_src"]
        dtype_str = job["dtype"]
        domain = job["domain"]
        repeats = int(job["repeats"])

        if dtype_str == "float32":
            np_dtype = np.float32
        elif dtype_str == "float64":
            np_dtype = np.float64
        else:
            raise ValueError(f"unsupported dtype: {dtype_str}")

        # 1) parse
        t0 = time.perf_counter_ns()
        cr = pycr.parse(expr_src)
        t_parse = time.perf_counter_ns() - t0

        # 2) compile
        t0 = time.perf_counter_ns()
        kernel = pycr.compile(cr, dtype=np_dtype)
        t_compile = time.perf_counter_ns() - t0

        # 3) validate symbol set
        symbol_names = list(kernel.symbol_names)
        if set(domain.keys()) != set(symbol_names):
            raise ValueError(
                f"domain vars {sorted(domain.keys())} != kernel symbols {sorted(symbol_names)}"
            )

        # 4) build grids in kernel-symbol order (as tuples)
        grids = {}
        for name in symbol_names:
            start, step, length = domain[name]
            grids[name] = (float(start), float(step), int(length))

        # 5) bind
        t0 = time.perf_counter_ns()
        bound = kernel.bind(**grids)
        t_bind = time.perf_counter_ns() - t0

        # 6) warmup
        bound()

        # 7) timed loop
        eval_all = []
        for _ in range(repeats):
            bound.reseed(**grids)
            t0 = time.perf_counter_ns()
            bound()
            eval_all.append(time.perf_counter_ns() - t0)

        eval_min = min(eval_all)
        eval_sorted = sorted(eval_all)
        n = len(eval_sorted)
        if n % 2 == 1:
            eval_median = eval_sorted[n // 2]
        else:
            eval_median = (eval_sorted[n // 2 - 1] + eval_sorted[n // 2]) // 2

        # 8) dump values as float64 little-endian
        arr = np.asarray(bound.result)
        arr64 = arr.astype(np.float64)
        # ensure little-endian on disk (macOS arm64 is native LE, but be explicit)
        if arr64.dtype.byteorder == ">":
            arr64 = arr64.byteswap().newbyteorder()
        arr64.tofile(values_path)

        shape = list(arr.shape)

        # engine version
        engine_version = getattr(pycr, "__version__", "unknown")

        result = {
            "engine": engine,
            "expr_id": expr_id,
            "ok": True,
            "shape": shape,
            "dtype": dtype_str,
            "timings_ns": {
                "parse": int(t_parse),
                "compile": int(t_compile),
                "bind": int(t_bind),
                "eval_min": int(eval_min),
                "eval_median": int(eval_median),
                "eval_all": [int(x) for x in eval_all],
            },
            "meta": {
                "engine_version": str(engine_version),
                "notes": "one warmup eval before timed repeats; reseed between calls",
            },
        }
        with open(result_path, "w") as f:
            json.dump(result, f, indent=2)
        sys.exit(0)

    except Exception as e:
        sys.stderr.write(traceback.format_exc())
        # Best-effort failure record. Do NOT write values.f64.
        try:
            if os.path.exists(values_path):
                os.remove(values_path)
        except Exception:
            pass
        fail = {
            "engine": engine,
            "expr_id": expr_id,
            "ok": False,
            "error": str(e),
        }
        try:
            with open(result_path, "w") as f:
                json.dump(fail, f, indent=2)
        except Exception:
            pass
        sys.exit(1)


if __name__ == "__main__":
    main()

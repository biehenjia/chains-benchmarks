# Adapter contract

Every engine adapter is an executable that reads a **job spec** and writes a
**result bundle**. This is the sole coupling between the harness and any engine.

## Invocation

```
<adapter-cmd> <job.json path> <output dir>
```

- Adapter reads `job.json` from arg 1.
- Adapter writes `result.json` + `values.f64` into the directory at arg 2.
- Exit code: 0 on success, non-zero on any error (with a diagnostic on stderr).

## job.json (input, written by harness)

```json
{
  "engine": "pycr_engine",
  "expr_id": "poly5t1",
  "expr_src": "2*x**5",
  "dtype": "float64",
  "domain": {
    "x": [0.0, 0.01, 100]
  },
  "repeats": 7
}
```

**Domain semantics** (canonical, harness-owned):
- `length` = number of points along that axis.
- Grid values are `start + i*step` for `i in [0, length)`.
- Adapters translate to native form:
  - pycr: pass `(start, step, length)` directly.
  - mcr_1999: pass `StepNum = length - 1` (its convention is inclusive endpoints).
  - chains++: pass `(name, start, step, count)` where count = length.
  - mcrcompiler: pass `"x,start,step,numSteps"` where `numSteps = length - 1`.

## result.json (output)

```json
{
  "engine": "pycr_engine",
  "expr_id": "poly5t1",
  "ok": true,
  "shape": [100],
  "dtype": "float64",
  "timings_ns": {
    "parse":   123456,
    "compile": 234567,
    "bind":    12345,
    "eval_min":     987,
    "eval_median": 1023,
    "eval_all":  [990, 987, 1020]
  },
  "meta": {
    "engine_version": "...",
    "notes": "..."
  }
}
```

On failure:
```json
{ "engine": "...", "expr_id": "...", "ok": false, "error": "message" }
```

## values.f64

Raw little-endian IEEE-754 doubles (float64), `∏ lengths` values, row-major
over domain vars in job.json insertion order (outer var first). Adapter
always casts to float64 for the dumped file, regardless of the engine's
internal `dtype`.

## Timing conventions

- All times in **nanoseconds** (`time.perf_counter_ns()` or equivalent).
- If a stage doesn't apply (no separate compile), emit `0` — don't omit.
- `eval_all` has exactly `repeats` entries.
- JVM/JIT engines: one discard-eval before the `repeats` loop, note in `meta.notes`.

## Standalone test

Every adapter runs directly:
```
adapter <job.json> <outdir>
```
Harness invocation is identical.

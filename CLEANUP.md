# Cleanup backlog

Status of each item from the 2026-06-11 taste review. Everything below the
"Open" section is resolved.

## Open

### 12. Timing: `repeats=1` vs paper-grade numbers
The runner takes one timed call per N. README has been corrected to describe
this honestly ("one warmed-up call at each of 100 N values"). For
paper-grade numbers, bump `--warmup` and add a `--repeats` knob that records
`min(times)` per N. Current `time_callable` already supports `repeats>1`
and returns `list[float]`, so this is a runner-side change only:

- Add `--repeats N` (default 1) to runner.py argparse.
- Change `time_callable(..., repeats=1)[0]` to take the min of returned list.
- Record `repeats` in the per-trial dict so the dashboard can show error bars.

Cost: ~5x wall time per run at `repeats=5`. Don't enable by default.

## Resolved

### 1. Dead TimingResult properties
`timing.py` slimmed; `time_callable` now returns `list[float]`. (2026-06-11)

### 2. `datetime.utcnow()` deprecation
Replaced with `datetime.now(dt.UTC)`; centralized in `layout.new_ts()`. (2026-06-11)

### 3. `DIAGS` constant duplicated
Runner now imports `DIAGS` from `benchmarks.diag` and filters by each
module's `AUTO_RUN` flag. (2026-06-11)

### 4. Stale `expressions.txt` content
Removed `setups.py` reference; uncommented `p15_headline` so the
`[polynomials.deg15]` section has a real entry. (2026-06-11)

### 5. `cache_residency.py` reaches into pycr internals
Isolated `_call._cfunc` access in `_bound_cfunc(bound)` helper with a
PRIVATE-API comment; one place to fix on a pycr rename. (2026-06-11)

### 6. `dashboard.loader.slot_dir` name clash with `layout.slot_dir`
Renamed to `slot_path`. (2026-06-11)

### 7. `artifacts.capture_fd` tuple-trick
Replaced with a plain `read_text()` inner function. (2026-06-11)

### 8. docker-compose `dev` service near-duplicate
Investigated: YAML merge keys cannot append to a list, so the three-volume
restatement is required. Added a comment explaining why; no code change. (2026-06-11)

### 9. Two sources of truth for the pycr pin
Dropped `pycr @ git+...` from `pyproject.toml`; Dockerfile is now the
canonical install path. Added a comment in pyproject explaining how to
re-enable local `pip install -e .`. (2026-06-11)

### 10. `mca.md` mislabeled
Renamed `mca.md` -> `CLAUDE.md` (auto-loaded by Claude Code). (2026-06-11)

### 11. Runner's three overlapping target flags
Removed `--group` and `--exprs`; positional `target` is the only knob.
README updated. (2026-06-11)

### 13. Tracked `__pycache__` clutter
Swept; already covered by .gitignore. (2026-06-11)

### Diag refactor (new in 2026-06-11 second pass)
- Added `SlotContext` dataclass in `benchmarks/diag/_common.py`; replaces
  4 helper calls per diag with one.
- Each diag module declares `DEPENDS_ON`, `AUTO_RUN`, `OUTPUT`. Generic
  `_common.ensure(slot, meta, name)` resolves the dependency chain and
  replaces the duplicate `ensure_ir` / `ensure_asm` helpers.
- `pycr_debug_section(ctx, header)` collapses the compile+extract pattern
  shared by ir_opt (pycr branch) and ir_unopt.
- Runner filters auto-run diags by `AUTO_RUN` attribute (no hardcoded list).

### Runner-shared helpers (new in 2026-06-11 second pass)
- `runners/_common.make_inputs(expr, dtype, n)` replaces the duplicated
  linspace list comprehension in numpy and numba runners.
- `runners/__init__.py` exposes `BACKENDS` registry; runner.py imports it
  instead of declaring its own dict.
- `layout.new_ts()` centralizes the run-dir timestamp format.
- `cache_residency.py` now uses `time_callable` for warmup/calibration.

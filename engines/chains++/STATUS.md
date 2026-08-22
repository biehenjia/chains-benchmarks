> DEFERRED — chains++ is currently being fixed upstream; not wired into docker-compose.yml yet. Files below carried over inert for when it's ready.

# chains++

- **Source**: `../../../chains++/`
- **Language**: C++20 (CMake)
- **Deps**: SymEngine (`brew install symengine`), C++20 compiler
- **Already built**: `build-mod/` contains `libchains.a` + `cmcr_numeric` binary

## Architecture
- String → SymEngine parse → `Symbolic` → `crmake(interner, expr, vars)` → `Interner`
- `build_shift_plan()` → `materialize()` → tape (`std::vector<double>`) built once
- Per grid point: `reset()` / `shift()` / `eval_head(arena, plan, root_id)` → double
- No LLVM codegen yet (`.docs/codegen-plan.md` mentions it as planned)
- Interpreter-based; ~25ns per point on reference workload per recon

## Existing driver
`build-mod/cmcr_numeric` — takes expression string + axis specs, prints a
short stdout summary (first/last/sum/count). **Insufficient for equivalence
checks** — we need full arrays.

## Adapter strategy
Two options, choose during implementation:

1. **Patch `cmcr_numeric`** to add a `--dump=<path>` flag that writes the
   full flat array as raw doubles. Small diff, keeps stdout clean.
2. **Write a tiny sibling driver** `bench_dump.cpp` under `chains++/` (or
   here) that links `libchains.a` and dumps values to a file.

Recommendation: **option 2** — keeps our benchmarking-specific I/O out of
chains++'s public driver, avoids modifying upstream.

Then the Python adapter shells out to that driver with a job.json and
consumes a values.bin (raw f64) + result.json (timings).

## Expression syntax
Same as SymEngine: `x**2`, `pow(x,2)`, `sin/cos/tan/cot/log`, standard ops.

## Timing hooks
| stage | measure |
|---|---|
| `t_parse`       | SymEngine::parse |
| `t_crmake`      | `crmake(...)` |
| `t_plan`        | `build_shift_plan` |
| `t_materialize` | `materialize()` |
| `t_eval`        | grid loop over `shift + eval_head` |

## Gotchas
- Interner is stateful; new per expression
- Variable IDs are `uint8_t` — 256-var cap
- `build-mod/` was noted as "dirty" — may want a clean `build/` for benchmarking
- SymEngine linked from `/opt/homebrew/lib/cmake/symengine`

## Status
- [x] Recon complete
- [ ] Build sibling `bench_dump` driver
- [ ] `adapter.py` implementation

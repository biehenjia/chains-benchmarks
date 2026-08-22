# chains benchmarks

Multi-engine benchmark harness comparing four CR (chains-of-recurrences)
implementations on a shared expression corpus, containerized as one Docker
image per engine toolchain.

Ported from the host-native harness at `../results/` (sibling project in the
`chains/` monorepo) — same adapter contract, same corpus, same downstream
analysis tools, but each engine now runs in its own container instead of
directly on the host.

## Engines

| slot                        | container image        | language / backend                  |
|------------------------------|------------------------|--------------------------------------|
| `pycr_engine`                 | `pycr_engine`           | Python + LLVM (llvmlite)             |
| `mcr_1999`                    | `mcr_1999`               | C (plain interpreter)                |
| `mcrcompiler_byte`            | `mcrcompiler`            | Java, BCEL bytecode                  |
| `mcrcompiler_java`            | `mcrcompiler`            | Java, emit-source + javac            |
| `mcrcompiler_java_interval`   | `mcrcompiler`            | Java, interval arithmetic (ia_math)  |

`chains++` is vendored but **inert** — its upstream is currently being fixed,
so it has no Dockerfile and isn't wired into `docker-compose.yml` or
`harness/registry.py`. Its files live at `engines/chains++/` for when it's
ready; see `engines/chains++/STATUS.md`.

## Layout

```
benchmarks/
  README.md
  pyproject.toml            # host-side coordinator deps (numpy/sympy/mpmath)
  bench.py                  # one-shot: dispatch -> compare -> reference -> combined -> timings
  expressions/
    corpus.txt               # canonical expression corpus
  harness/
    CONTRACT.md               # the adapter contract (must-read)
    registry.py                # engine slot -> docker-compose service + dialect
    rewrite.py                 # canonical -> engine-dialect expression rewriter
    parse_corpus.py            # expressions/corpus.txt reader
    run.py                     # dispatcher: docker compose run per (engine, expr)
    compare.py                 # pairwise cross-engine values comparison
    reference.py                # symbolic ground truth (sympy + mpmath)
    combined.py                 # wide per-(engine,expr) join
    timings.py                  # timings pivot + markdown report
  engines/
    pycr_engine/{adapter.py, Dockerfile}
    mcr_1999/{adapter.py, cmcr_dump.c, vendor/upstream/{core.c,core.h}, Dockerfile}
    mcrcompiler/{adapter.py, MCRAdapter.java, vendor/{upstream,ia_math}, lib/*.jar, Dockerfile}
    chains++/{STATUS.md, adapter.py, bench_dump.cpp, CMakeLists.txt}   # inert, no Dockerfile
  docker/
    coordinator.Dockerfile     # thin python image for analysis steps
    entrypoint.sh               # optional taskset CPU-pinning wrapper
  docker-compose.yml
  results/                    # OUTPUT root (fresh/empty), mounted at /work in
                                # every engine container. runs/<ts>_<label>/...
```

`results/` here is just the run-artifacts output directory this harness
writes into — unrelated to the sibling `../results/` project it was ported
from.

## Building

```sh
docker compose build
```

Builds three independent engine images (`pycr_engine`, `mcr_1999`,
`mcrcompiler`) plus the `coordinator` image. Each engine's toolchain (LLVM,
gcc, JDK) is fully contained in its own image — no shared base beyond the
adapter contract.

## Running

`bench.py` and `harness/run.py` run **on the host** (stdlib-only) and
dispatch each engine via `docker compose run --rm -T <service> <job> <outdir>`,
reproducing the adapter contract exactly. `./results` is mounted at `/work`
inside every engine container so job.json / result.json / values.f64 are
visible on both sides.

```bash
./bench.py                                          # full corpus x all engines
./bench.py --exprs poly5t1,exp2                     # subset by id
./bench.py --engines pycr_engine,mcr_1999            # subset by engine
./bench.py --sections poly_2d --repeats 3            # subset by section
./bench.py --exprs poly5t1 --domain 'x=0.0,0.001,10000'
```

`bench.py` runs `harness/{run,compare,reference,combined,timings}.py` in
sequence and emits `results/runs/<ts>_<label>/{summary,compare,reference,combined}.csv`
+ `report.md`. Skip a step with `--skip compare` / `--skip reference` etc.

**Individual tools** (call directly on the host, or via the coordinator
container if you don't have numpy/sympy/mpmath installed locally):

```bash
harness/run.py --label myrun
harness/compare.py results/runs/<ts>_myrun
harness/reference.py results/runs/<ts>_myrun
harness/combined.py results/runs/<ts>_myrun
harness/timings.py results/runs/<ts>_myrun --md

# equivalently, via the coordinator image:
docker compose run --rm coordinator harness/compare.py /app/results/runs/<ts>_myrun
```

## Expression dialects

Canonical corpus form is sympy-style: `**` for power, `sin/cos/tan/cot/exp/log`,
free vars `x`, `y`, `z`, `t`. Per-engine rewrites live in `harness/rewrite.py`:

- `sympy` dialect (pycr_engine): passthrough
- `mcr` dialect (mcr_1999, both mcrcompiler slots): `**` -> `^`, whitespace stripped

## Python API

For interactive/ad-hoc use (notebook, REPL) without going through `bench.py`'s
CLI pipeline, `harness/api.py` builds a job, dispatches it via the active
backend, and returns the parsed `result.json` directly:

```python
from harness.api import run_engine, run_many, load_values

r = run_engine("pycr_engine", "sin(x)**2 + cos(x)**2", domain={"x": (0.0, 0.01, 1000)})
r["timings_ns"]["eval_median"]

# same expression against several engines at once
results = run_many(["pycr_engine", "mcr_1999"], "2*x**5", domain={"x": (0.0, 0.01, 100)})

# load the raw values.f64 for one of them
values = load_values(r, r["_outdir"])
```

If `domain` is omitted, free vars are inferred from the expression (via
`harness/rewrite.py::free_vars`) and a small default grid is used. Artifacts
are written under `results/runs/<ts>_api/<slot>/<synthetic expr id>/`, the
same layout `harness/run.py` uses, so they're inspectable with
`harness/compare.py` etc. exactly like a normal run.

## Cluster (Slurm + Apptainer)

The same adapters also run as Apptainer containers dispatched via Slurm, for
use on Nibi or another Alliance cluster (no Docker daemon there). See
`cluster/README.md` for one-time setup (`cluster/build_sifs.sh`) and job
submission (`sbatch cluster/submit.sbatch --exprs ... --engines ...`).
Backend selection is via the `BENCH_BACKEND` env var (`docker` | `apptainer`,
auto-detected if unset) — see `harness/backend.py`.

## Output layout

```
results/runs/<ts>_<label>/
  manifest.json
  summary.csv
  compare.csv          # after harness/compare.py
  reference.csv        # after harness/reference.py
  combined.csv          # after harness/combined.py
  report.md             # after harness/timings.py --md
  <engine_slot>/<expr_id>/
    job.json
    result.json
    values.f64
    stderr.log
```

See `../results/harness/CONTRACT.md` (copied here as `harness/CONTRACT.md`)
for the full adapter contract, and `../results/README.md` for background on
the metrics collected and known engine quirks (space-sensitive MCR parsers,
mcrcompiler's `exp_q1` divergence, etc.) — those notes still apply verbatim
since the adapters themselves are unchanged, just re-hosted in containers.

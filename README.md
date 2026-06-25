# chains_benchmarks

Single-command throughput comparison of **numpy**, **numba**, and
[**pycr**](https://github.com/biehenjia/chains) on scalar math expressions,
with all compiler-level diagnostics (LLVM IR, assembly, llvm-mca, pycr's
CR tree) captured automatically for every slot.

## Quick start

```sh
docker compose build
docker compose up notebook        # Jupyter on http://localhost:8888
# in a notebook cell:
from benchmarks import run
run()                              # everything in expressions.txt
run("polynomials.deg6")           # one group
run("polynomials")                # group + subgroups (prefix match)
run("p3a,p6a")                    # explicit comma list
```

Results land under `results/<group_or_label>/<ts>/`. To invoke the API outside
a notebook:

```sh
docker compose run --rm py -c "from benchmarks import run; run('polynomials.deg6')"
```

Compose services:

| service    | what runs                                   |
|------------|---------------------------------------------|
| `notebook` | Jupyter Lab (primary entry point)           |
| `py`       | bare `python` for ad-hoc API calls          |
| `diag`     | `python -m benchmarks.diag`                 |
| `shell`    | interactive bash                            |

## How it works

One run targets one **expression group** (a section from `expressions.txt`).
For each expression in the group, for each backend, the runner times **one
warmed-up call at each of 100 N values linearly spaced from 10⁴ to 10⁶**,
then captures every diagnostic the backend supports.

You get a complete throughput-vs-N curve per (expression, backend), plus the
IR / asm / mca / CR-tree artifacts that explain it.

## Output layout

```
results/<group>/<ts>/
  env.json            # machine + library env, captured once per run
  manifest.json       # run parameters (backends, N grid, dtype, etc.)
  <expr>/
    numpy/
      timings.json    # 100 trials (one per N): {n, time, throughput_meps}
      diag/           # diagnostics that apply to numpy
    numba/
      timings.json
      diag/
        ir_opt.ll
        asm.s
        mca.txt
    pycr/
      timings.json
      diag/
        ir_unopt.ll
        ir_opt.ll
        asm.s
        mca.txt
        cr_tree.txt
```

## API

```python
from benchmarks import run

run()                                        # all exprs
run("polynomials.deg6")                      # one group
run("p3a,p6a")                               # comma list of expr names
run("polynomials.deg6", backends=["pycr"], diag=False)
```

`run()` returns the run directory path.

| parameter     | default       | what it does                              |
|---------------|---------------|-------------------------------------------|
| `target`      | `None` (all)  | group name, expression name, or comma-list |
| `backends`    | all three     | subset of `["numpy", "numba", "pycr"]`    |
| `n_min`       | `10_000`      | smallest N in the sweep                   |
| `n_max`       | `1_000_000`   | largest N                                 |
| `n_samples`   | `100`         | number of sample Ns                       |
| `spacing`     | `"linear"`    | `"linear"` or `"log"`                     |
| `dtype`       | `"float64"`   | numpy dtype string                        |
| `width`       | `4`           | pycr SIMD width                           |
| `warmup`      | `1`           | warmup calls before each timed call       |
| `diag`        | `True`        | run auto-diagnostics after each slot      |
| `expressions` | `"expressions.txt"` | path to expression file             |
| `out`         | `"results"`   | results root                              |

## Expressions and groups

`expressions.txt` uses `[group.subgroup]` section headers. An expression
under `[polynomials.deg6]` belongs to both `polynomials` and
`polynomials.deg6`, so `bench polynomials` selects all degrees.

```
[polynomials.deg3]
p3a: 3*x**3 + 2*x + 1

[polynomials.deg6]
p6a: 6*x**6 + 5*x**5 + ... + 1
p6b: x**6 + x**3
```

Free variables: `x`, `y`, `z` (each bound to `linspace(0, 1, N)`).
Allowed functions: `sin cos tan exp log sqrt abs`. All three backends
support these; pycr lowers them via `getattr(pycr, <name>)`.

## Diagnostics (after-the-fact)

The runner captures diagnostics automatically. To re-run one against an
existing slot:

```
python -m benchmarks.diag list                       # what's available
python -m benchmarks.diag <name> <slot_dir> [args]
```

| diagnostic         | backends     | what it produces                                     |
|--------------------|--------------|------------------------------------------------------|
| `ir_opt`           | pycr, numba  | optimized LLVM IR for the inner kernel               |
| `ir_unopt`         | pycr         | pre-optimization IR (from pycr's debug dump)         |
| `asm`              | pycr, numba  | native asm via `llc -O3` (auto-runs `ir_opt`)        |
| `mca`              | pycr, numba  | llvm-mca pipeline analysis per loop (auto-runs `asm`)|
| `cr_tree`          | pycr         | pycr's lowered chain-of-recurrences tree             |
| `arith_throughput` | pycr         | strip stores, re-JIT, time pure-arith throughput     |

Note: `arith_throughput` is *not* auto-run (it's a specialized measurement
diagnostic, not a static artifact). Invoke explicitly when wanted.

## Dashboard

After a run finishes, launch Jupyter Lab against the results:

```sh
docker compose up notebook              # http://localhost:8888  (no token)
# open notebooks/dashboard.ipynb in the browser, Run All
```

The notebook auto-loads the most recent run dir under `results/`. Override
`RUN_DIR` in the first code cell to inspect a specific run. Four views:

1. Throughput vs N per expression (one subplot per expr, lines per backend)
2. Speedup ratios pycr vs others
3. Bar chart at the largest N
4. Inline diagnostic inspector (CR tree, IR snippet, mca header) for a chosen slot

The loader is a real module (`benchmarks/dashboard/loader.py`) so you can
reuse it from other notebooks or scripts:

```python
from benchmarks.dashboard import loader
df = loader.load_run('results/polynomials.deg6/<ts>')
```

## Experiments

One-offs that don't fit the expr×N shape live under `benchmarks/experiments/`:

```sh
python -m benchmarks.experiments.cache_residency
# -> results/experiments/cache_residency/<ts>/cache_residency.json
```

## Reproducibility

The Docker image pins each backend to single-threaded execution
(`OMP_NUM_THREADS=1`, `NUMBA_NUM_THREADS=1`, …) and the entrypoint uses
`taskset -c $CPU_PIN` to bind the process to one core. `docker-compose.yml`
restricts the container to one core via `cpuset`. For tightest numbers on
the host:

```sh
echo 0 | sudo tee /sys/devices/system/cpu/intel_pstate/no_turbo
# and consider isolcpus=<n> on the kernel cmdline
```

## Project layout

```
benchmarks/
  ast_compile.py       # expression parser, AST, int-power expansion, [groups]
  timing.py            # one timer used everywhere
  artifacts.py         # stdio capture, section extraction
  layout.py            # path conventions for results/
  runner.py            # the run() entry point (importable; no CLI)
  runners/
    numpy.py  numba.py  pycr.py   # backend prepare() functions
  diag/
    __init__.py        # dispatcher
    ir_unopt.py  ir_opt.py
    asm.py  mca.py
    cr_tree.py
    arith_throughput.py
  experiments/
    cache_residency.py
docker/
  Dockerfile
  entrypoint.sh
docker-compose.yml
expressions.txt
```

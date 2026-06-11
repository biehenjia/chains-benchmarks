# chains_benchmarks

Reproducible benchmarks comparing **numpy**, **numba**, and
[**pycr**](https://github.com/biehenjia/chains) on the same scalar math
expressions. All runs happen inside a Docker container pinned to a single CPU
so numbers are normalized across hosts.

## Quick start

```sh
docker compose build
docker compose run --rm bench --setup smoke --plot
ls results/smoke/*/
```

## Adding expressions

Edit `expressions.txt`. One expression per line. Optional `name:` prefix:

```
poly_quad: x**2 + 2*x
sin(x) + cos(2*x)        # name defaults to the source text
```

Free variables are `x`, `y`, `z` (each bound to `linspace(0, 1, N)`). Allowed
functions: `sin cos tan exp log sqrt abs`. pycr will report `unsupported` for
anything outside polynomial/CR territory; that is expected behaviour, not an
error.

## Setups

Defined in `benchmarks/setups.py`. Pick one with `--setup`:

| name         | what it sweeps                                       |
|--------------|------------------------------------------------------|
| `smoke`      | single tiny config, sanity check                     |
| `size_sweep` | N from 1e3 to 1e8, float64, all three backends       |
| `pycr_gym`   | pycr width/threads/dtype matrix at N=1e7             |
| `dtype_sweep`| float32 vs float64 for all backends at N=1e7         |

Add a new sweep by adding a list of points to `SETUPS` in `setups.py`.

## What gets written

Each run creates `results/<setup>/<UTC-timestamp>/`:

- `raw.json` — every trial with all per-call timings + env metadata.
- `summary.csv` — flat table: expression, backend, n, dtype, min/median/stddev.
- `verify.log` — numpy ↔ numba ↔ pycr equivalence check at the smallest N.
- `plots/` — one PNG per expression (log-log size sweep, or bar chart).

Regenerate plots from an existing CSV: `python -m benchmarks.plot results/<setup>/<ts>`.

## Reproducibility notes

The Docker image pins each backend to single-threaded execution via env vars
(`OMP_NUM_THREADS=1`, `NUMBA_NUM_THREADS=1`, …) and the entrypoint uses
`taskset -c $CPU_PIN` to bind the process to one core. `docker-compose.yml`
restricts the container itself to one core via `cpuset`.

For the tightest numbers also do this on the host:

```sh
echo 0 | sudo tee /sys/devices/system/cpu/intel_pstate/no_turbo
# and consider isolcpus=<n> on the kernel cmdline
```

Without these the container still gives bounded, comparable numbers — they
just have a slightly wider noise floor.

## Layout

```
benchmarks/
  ast_compile.py        # parse expressions.txt -> backend-neutral AST
  timing.py             # one timer used by all backends
  setups.py             # named sweep configs
  runner.py             # CLI entry point
  plot.py               # matplotlib summaries
  backends/
    numpy_backend.py
    numba_backend.py
    pycr_backend.py
docker/
  Dockerfile            # multi-stage builder + runtime
  entrypoint.sh         # taskset CPU pin + dispatch
docker-compose.yml
expressions.txt
```

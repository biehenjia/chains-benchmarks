# Running on Nibi (Slurm + Apptainer)

This directory supports running the same `pycr_engine` / `mcr_1999` /
`mcrcompiler` adapters used by the Docker path (`docker-compose.yml`) as
Apptainer containers, dispatched via Slurm on Nibi or any other Digital
Research Alliance of Canada cluster. `chains++` is deferred there too, same
as in the Docker path (see the repo root README).

Nibi's login and compute nodes have no Docker daemon; Apptainer (formerly
Singularity) is the standard HPC container runtime and ships as an
environment module (`module load apptainer`). Login nodes have internet
access and support `apptainer build --fakeroot`, so images are built once,
locally on the cluster, from the `.def` files in `cluster/defs/` -- there is
no container registry and nothing binary is pushed via git.

## Layout

```
cluster/
  defs/
    pycr_engine.def       # Apptainer translation of engines/pycr_engine/Dockerfile
    mcr_1999.def           # Apptainer translation of engines/mcr_1999/Dockerfile
    mcrcompiler.def        # Apptainer translation of engines/mcrcompiler/Dockerfile
  sifs/                   # built .sif images land here (NOT committed to git)
  build_sifs.sh           # one-time build script, run on the login node
  submit.sbatch           # sbatch template for bench.py runs
  README.md               # this file
```

## One-time setup

```bash
git clone <this repo>   # or `git pull` if already cloned
cd benchmarks
./cluster/build_sifs.sh
```

This builds `cluster/sifs/{pycr_engine,mcr_1999,mcrcompiler}.sif` from the
`.def` files. Re-run it any time the vendored engine sources or `.def` files
change -- `apptainer build` overwrites, so it's idempotent. `.sif` files are
binaries (hundreds of MB) and are **not** committed to git; `cluster/sifs/*.sif`
is in `.gitignore`. Every machine that runs jobs (i.e. every cluster you use)
needs its own local build.

## Submitting a job

```bash
sbatch cluster/submit.sbatch --exprs poly5t1,exp2 --engines pycr_engine,mcr_1999
```

Args after `submit.sbatch` are forwarded verbatim to `./bench.py`, so any
`bench.py` flag works (`--sections`, `--repeats`, `--domain`, `--label`, ...).

Edit `cluster/submit.sbatch` before your first submission: fill in
`#SBATCH --account=def-CHANGEME` with your Alliance account/RAPI, and adjust
`--time` / `--cpus-per-task` / `--mem` for your workload. The script sets
`BENCH_BACKEND=apptainer` so `harness/backend.py` dispatches adapters via
`apptainer exec` against `cluster/sifs/<service>.sif` instead of `docker
compose run`.

`submit.sbatch` writes its Slurm log to `%x-%j.out` in the submission
directory (not a `logs/` subdirectory) -- Slurm requires the `--output` path's
parent directory to exist *before* the job is scheduled, and creating it
inside the job script itself doesn't help since Slurm resolves `--output` at
submission time. If you'd rather keep logs out of the repo root, change
`--output` in `submit.sbatch` to `logs/%x-%j.out` and run `mkdir -p logs`
once beforehand.

## Checking output

Same artifact layout as the Docker path -- `results/runs/<ts>_<label>/` under
the repo root, plus the Slurm stdout/stderr file (`chains-bench-<jobid>.out`
by default). `job.json` / `result.json` / `values.f64` per
`harness/CONTRACT.md` are produced identically regardless of backend.

## Scope

Only `pycr_engine`, `mcr_1999`, and `mcrcompiler` are wired up here, matching
the Docker path. `chains++` remains deferred (upstream being fixed) on both
paths.

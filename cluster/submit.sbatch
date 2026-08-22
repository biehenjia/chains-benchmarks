#!/bin/bash
#SBATCH --account=def-CHANGEME       # your Alliance rapi/account, e.g. def-someuser
#SBATCH --time=01:00:00
#SBATCH --cpus-per-task=4
#SBATCH --mem=8G
#SBATCH --job-name=chains-bench
#SBATCH --output=%x-%j.out           # written to $SLURM_SUBMIT_DIR; run `mkdir -p logs`
                                      # and change this to logs/%x-%j.out if you want
                                      # logs tucked away (see cluster/README.md)

set -euo pipefail
cd "$SLURM_SUBMIT_DIR"
module load apptainer

export BENCH_BACKEND=apptainer

# Trailing args to `sbatch cluster/submit.sbatch ...` are forwarded here as
# "$@" and passed straight through to bench.py, e.g.:
#   sbatch cluster/submit.sbatch --exprs poly5t1,exp2 --engines pycr_engine,mcr_1999
./bench.py "$@"

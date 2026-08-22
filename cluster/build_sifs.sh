#!/usr/bin/env bash
# Build all three engine .sif images from cluster/defs/*.def. Run once on the
# Nibi (or any Apptainer-capable Alliance) login node after `git clone`/`git
# pull` -- login nodes have internet access and support `--fakeroot` builds.
#
#   ./cluster/build_sifs.sh
#
# Idempotent: `apptainer build` overwrites an existing .sif, so re-running is
# safe after pulling code changes.
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"   # repo root
cd "$HERE"

module load apptainer 2>/dev/null || true   # no-op if not on a module-based cluster

mkdir -p cluster/sifs

for name in pycr_engine mcr_1999 mcrcompiler; do
    echo ">>> building $name.sif"
    apptainer build --fakeroot "cluster/sifs/$name.sif" "cluster/defs/$name.def"
done

echo "done: cluster/sifs/*.sif"

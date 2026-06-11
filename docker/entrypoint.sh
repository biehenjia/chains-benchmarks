#!/bin/sh
# Pin the benchmark process to a single CPU so wall-time measurements are
# not perturbed by scheduler migration. CPU_PIN is the core id (string for
# taskset -c). Override via the container env if you need a different core.
set -e

CPU_PIN="${CPU_PIN:-0}"

if command -v taskset >/dev/null 2>&1; then
    exec taskset -c "$CPU_PIN" python -m benchmarks.runner "$@"
else
    echo "warning: taskset not available, running unpinned" >&2
    exec python -m benchmarks.runner "$@"
fi

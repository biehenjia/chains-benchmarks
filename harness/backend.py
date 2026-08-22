"""Pluggable dispatch backend: docker (compose) or apptainer (Nibi/Slurm).

Both `harness/run.py::run_one()` and `harness/api.py` call `dispatch()` here
instead of building an engine-invocation command inline. The adapter contract
(harness/CONTRACT.md) and the job/outdir path layout under results/ are
identical regardless of backend — only *how* the adapter process gets started
differs.

Backend selection:
    BENCH_BACKEND=docker|apptainer   env var, if set, wins outright.
    otherwise: auto-detect - prefer apptainer if an apptainer/singularity
    binary is on PATH and docker is NOT, else default to docker.
"""
from __future__ import annotations
import os
import shutil
import subprocess
from pathlib import Path

from registry import Engine

ROOT = Path(__file__).resolve().parent.parent
SIF_DIR = ROOT / "cluster" / "sifs"
CONTAINER_ROOT = "/work"


def sif_path_for(service: str) -> Path:
    """Resolve the .sif image path for a given docker-compose service name.
    Produced once by `cluster/build_sifs.sh` on the cluster login node."""
    return SIF_DIR / f"{service}.sif"


def _detect_backend() -> str:
    env = os.environ.get("BENCH_BACKEND")
    if env:
        env = env.strip().lower()
        if env not in ("docker", "apptainer"):
            raise ValueError(f"BENCH_BACKEND must be 'docker' or 'apptainer', got {env!r}")
        return env
    has_apptainer = shutil.which("apptainer") is not None or shutil.which("singularity") is not None
    has_docker = shutil.which("docker") is not None
    if has_apptainer and not has_docker:
        return "apptainer"
    return "docker"


def active_backend() -> str:
    return _detect_backend()


def _build_cmd(engine: Engine, container_job: str, container_outdir: str, backend: str) -> list[str]:
    if backend == "docker":
        return ["docker", "compose", "run", "--rm", "-T", engine.service,
                container_job, container_outdir]
    if backend == "apptainer":
        sif = sif_path_for(engine.service)
        if not sif.exists():
            raise FileNotFoundError(
                f"apptainer image not found: {sif}\n"
                f"Build it once on the cluster login node with: cluster/build_sifs.sh"
            )
        return ["apptainer", "exec", "--bind", f"{ROOT / 'results'}:{CONTAINER_ROOT}",
                str(sif), "python3", "/app/adapter.py", container_job, container_outdir]
    raise ValueError(f"unknown backend: {backend}")


def dispatch(engine: Engine, container_job: str, container_outdir: str, *,
             cwd: Path, timeout: int, stderr_file) -> subprocess.CompletedProcess:
    """Run one adapter invocation for `engine`. `stderr_file` is an open
    writable file object (binary mode) that stderr is redirected into,
    matching harness/run.py's existing behavior. Raises subprocess.TimeoutExpired
    on timeout, same as the previous inline implementation."""
    backend = _detect_backend()
    cmd = _build_cmd(engine, container_job, container_outdir, backend)
    return subprocess.run(cmd, stderr=stderr_file, cwd=cwd, timeout=timeout)

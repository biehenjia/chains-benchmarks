# syntax=docker/dockerfile:1.6

# ---------- Stage 1: builder ----------
FROM python:3.11-slim-bookworm AS builder

ENV DEBIAN_FRONTEND=noninteractive \
    PIP_DISABLE_PIP_VERSION_CHECK=1 \
    PIP_NO_CACHE_DIR=1

RUN apt-get update && apt-get install -y --no-install-recommends \
        build-essential git ca-certificates \
        llvm-14-dev libllvm14 \
    && rm -rf /var/lib/apt/lists/*

ENV LLVM_CONFIG=/usr/bin/llvm-config-14

RUN python -m venv /opt/venv
ENV PATH="/opt/venv/bin:${PATH}"

RUN pip install --upgrade pip setuptools wheel

# Pinning core scientific stack roughly; let numba pick a compatible llvmlite.
RUN pip install \
        "numpy>=1.26,<2.2" \
        "numba>=0.59" \
        "matplotlib>=3.8" \
        "sympy>=1.12" \
        "mpmath>=1.3" \
        "pandas>=2.1" \
        "jupyterlab>=4.0"

# pycr from git (its build will pull a compatible llvmlite if needed)
RUN pip install "git+https://github.com/biehenjia/chains"

# ---------- Stage 2: runtime ----------
FROM python:3.11-slim-bookworm AS runtime

ENV DEBIAN_FRONTEND=noninteractive \
    PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PYTHONHASHSEED=0 \
    PATH="/opt/venv/bin:${PATH}" \
    OMP_NUM_THREADS=1 \
    MKL_NUM_THREADS=1 \
    OPENBLAS_NUM_THREADS=1 \
    NUMBA_NUM_THREADS=1

RUN apt-get update && apt-get install -y --no-install-recommends \
        util-linux procps libllvm14 llvm-14 \
    && rm -rf /var/lib/apt/lists/*

COPY --from=builder /opt/venv /opt/venv

WORKDIR /app
COPY benchmarks/ /app/benchmarks/
COPY notebooks/ /app/notebooks/
COPY expressions.txt /app/expressions.txt
COPY pyproject.toml /app/pyproject.toml
COPY docker/entrypoint.sh /usr/local/bin/entrypoint.sh
RUN chmod +x /usr/local/bin/entrypoint.sh

ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
CMD ["python", "-m", "benchmarks.runner", "--help"]

# syntax=docker/dockerfile:1.6
#
# Coordinator image: thin Python environment for the analysis steps in
# harness/{compare,reference,combined,timings}.py (numpy/sympy/mpmath only —
# no pandas, no LLVM/pycr/JVM/gcc toolchains).
#
# NOTE: bench.py and harness/run.py are NOT meant to run inside this image —
# they dispatch adapters via `docker compose run`, which requires access to
# the Docker socket/CLI on the host. Run bench.py / harness/run.py directly
# on the host (they only need stdlib). This image is for the downstream
# analysis steps (compare.py / reference.py / combined.py / timings.py),
# which are pure computation over already-written run artifacts, and for an
# interactive `shell` service if useful.
FROM python:3.11-slim-bookworm

ENV DEBIAN_FRONTEND=noninteractive \
    PIP_DISABLE_PIP_VERSION_CHECK=1 \
    PIP_NO_CACHE_DIR=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

RUN pip install --upgrade pip && pip install \
        "numpy>=1.26,<2.2" \
        "sympy>=1.12" \
        "mpmath>=1.3"

WORKDIR /app
COPY bench.py /app/bench.py
COPY harness/ /app/harness/
COPY expressions/ /app/expressions/
RUN chmod +x /app/bench.py /app/harness/*.py

ENTRYPOINT ["python3"]

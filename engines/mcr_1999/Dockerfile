# syntax=docker/dockerfile:1.6
#
# mcr_1999 adapter image (C interpreter, vendored core.c/core.h + cmcr_dump.c
# driver). Build context must be the repo root (benchmarks/).

# ---------- Stage 1: builder ----------
FROM debian:bookworm-slim AS builder

RUN apt-get update && apt-get install -y --no-install-recommends \
        build-essential \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /build
COPY engines/mcr_1999/cmcr_dump.c ./cmcr_dump.c
COPY engines/mcr_1999/vendor/upstream/core.c engines/mcr_1999/vendor/upstream/core.h ./

# NOTE: upstream build.sh uses `-O3 -march=native`. -march=native pins to the
# BUILD machine's CPU features, which breaks portability/reproducibility
# across build vs run hosts in a container (and across arm64/amd64) — dropped
# in favor of plain -O3 here.
RUN gcc -O3 -Wall -Wno-unused-result \
        -I. cmcr_dump.c core.c \
        -o cmcr_dump -lm

# ---------- Stage 2: runtime ----------
FROM python:3.11-slim-bookworm AS runtime

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

WORKDIR /app
COPY --from=builder /build/cmcr_dump /app/cmcr_dump
COPY engines/mcr_1999/adapter.py /app/adapter.py
RUN chmod +x /app/adapter.py /app/cmcr_dump

ENTRYPOINT ["python3", "/app/adapter.py"]

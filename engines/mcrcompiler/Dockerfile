# syntax=docker/dockerfile:1.6
#
# mcrcompiler adapter image (Java, BCEL bytecode + java-source backends).
# Build context must be the repo root (benchmarks/).

# ---------- Stage 1: builder ----------
FROM eclipse-temurin:21-jdk AS builder

WORKDIR /build
COPY engines/mcrcompiler/vendor/ia_math ./vendor/ia_math
COPY engines/mcrcompiler/vendor/upstream ./vendor/upstream
COPY engines/mcrcompiler/lib ./lib
COPY engines/mcrcompiler/MCRAdapter.java ./MCRAdapter.java

RUN mkdir -p classes

# Step 1: vendored interval library (package net.sourceforge.interval.ia_math)
RUN javac -d classes vendor/ia_math/*.java

# Step 2: vendored upstream mcrcompiler (package mcrcompiler), GUI/CUP files
# already excluded when vendoring (see engines/mcrcompiler/vendor/upstream/).
RUN javac -Xlint:none -nowarn -d classes \
        -cp "classes:lib/bcel.jar:lib/commons-lang3-3.17.0.jar" \
        vendor/upstream/*.java

# Step 3: MCRAdapter driver
RUN javac -d classes \
        -cp "classes:lib/bcel.jar:lib/commons-lang3-3.17.0.jar" \
        MCRAdapter.java

# ---------- Stage 2: runtime ----------
# eclipse-temurin's JRE image doesn't ship Python3, and adapter.py (Python)
# shells out to `java`; installing python3 via apt on the JRE base is the
# simpler option vs. building a custom Python+JRE image from scratch.
FROM eclipse-temurin:21-jre AS runtime

RUN apt-get update && apt-get install -y --no-install-recommends \
        python3 \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=builder /build/classes /app/classes
COPY engines/mcrcompiler/lib /app/lib
COPY engines/mcrcompiler/adapter.py /app/adapter.py
RUN chmod +x /app/adapter.py

ENTRYPOINT ["python3", "/app/adapter.py"]

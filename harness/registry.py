"""Engine registry: slot name -> docker-compose service + expression dialect.

Unlike the host-native version this was ported from, each engine here runs
in its own container (own image, own toolchain). `service` is the
docker-compose service name; the harness dispatches via
`docker compose run --rm -T <service> <job.json> <outdir>` with job/outdir
paths already translated to the shared `/work` mount inside the container
(see harness/run.py).

mcrcompiler_byte / mcrcompiler_java / mcrcompiler_java_interval all map to
the SAME `mcrcompiler` service/image — only `job.json["engine"]` differs,
exactly like in the host-native harness.
"""
from __future__ import annotations
from dataclasses import dataclass


@dataclass(frozen=True)
class Engine:
    slot: str
    service: str             # docker-compose service name
    dialect: str              # "sympy" (** for power) | "mcr" (^ for power, single-char vars)


REGISTRY: dict[str, Engine] = {
    "pycr_engine":               Engine("pycr_engine",               "pycr_engine",  "sympy"),
    "mcr_1999":                  Engine("mcr_1999",                  "mcr_1999",     "mcr"),
    "mcrcompiler_byte":          Engine("mcrcompiler_byte",          "mcrcompiler",  "mcr"),
    "mcrcompiler_java":          Engine("mcrcompiler_java",          "mcrcompiler",  "mcr"),
    # Interval arithmetic only supported by the java backend upstream —
    # the byte backend never populates rescr*, only resd*. So no byte_interval slot.
    "mcrcompiler_java_interval": Engine("mcrcompiler_java_interval", "mcrcompiler",  "mcr"),
    # chains++ is deferred (upstream being fixed) — intentionally not registered
    # here, so it can't be selected until it's wired into docker-compose.yml.
}

ALL_SLOTS = list(REGISTRY.keys())

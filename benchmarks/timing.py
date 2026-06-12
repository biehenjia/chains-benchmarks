"""Single timer used by all backends."""
from __future__ import annotations

import time
from typing import Callable


def time_callable(fn: Callable[[], object], *, warmup: int = 1, repeats: int = 1) -> list[float]:
    """Run fn after `warmup` warmups, then time it `repeats` times.
    Returns the per-call wall times in seconds."""
    for _ in range(warmup):
        fn()
    times: list[float] = []
    for _ in range(repeats):
        t0 = time.perf_counter()
        fn()
        times.append(time.perf_counter() - t0)
    return times

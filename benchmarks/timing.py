"""Single timer used by all backends."""
from __future__ import annotations

import statistics
import time
from dataclasses import dataclass
from typing import Callable


@dataclass
class TimingResult:
    repeats: int
    times: list[float]  # seconds, per call

    @property
    def min(self) -> float:
        return min(self.times)

    @property
    def median(self) -> float:
        return statistics.median(self.times)

    @property
    def stddev(self) -> float:
        return statistics.pstdev(self.times) if len(self.times) > 1 else 0.0


def time_callable(fn: Callable[[], object], *, warmup: int = 1, repeats: int = 7) -> TimingResult:
    for _ in range(warmup):
        fn()
    times: list[float] = []
    for _ in range(repeats):
        t0 = time.perf_counter()
        fn()
        times.append(time.perf_counter() - t0)
    return TimingResult(repeats=repeats, times=times)

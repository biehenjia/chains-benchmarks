import json
import time
from pathlib import Path
from typing import Any
import numpy as np
from .methods import Emit, Method
_COMPILE_CACHE: dict[tuple, tuple[Any, float]] = {}
def _make_emit(slot_dir: Path) -> Emit:
    art_dir = slot_dir / "artifacts"
    def emit(name: str, payload: bytes | str) -> None:
        path = art_dir / name
        if isinstance(payload, bytes):
            path.write_bytes(payload)
        else:
            path.write_text(payload)
    return emit
def _compile(method: Method, expr: Any, dtype: np.dtype, emit: Emit, opts: dict[str, Any]) -> tuple[Any, float]:
    key = (method.NAME, expr.source, str(dtype), tuple(sorted(opts.items())))
    if key not in _COMPILE_CACHE:
        t0 = time.perf_counter()
        kernel = method.compile(expr, dtype=dtype, emit=emit, **opts)
        _COMPILE_CACHE[key] = (kernel, time.perf_counter() - t0)
    return _COMPILE_CACHE[key]
def run_slot(method: Method, expr: Any, ns: list[int], dtype: np.dtype, slot_dir: Path, **opts: Any) -> Path:
    emit = _make_emit(slot_dir)
    kernel, compile_time = _compile(method, expr, dtype, emit, opts)
    trials = []
    for n in ns:
        t0 = time.perf_counter()
        bound = method.bind(kernel, n)
        bind_time = time.perf_counter() - t0
        out = np.empty(n, dtype=dtype)
        t0 = time.perf_counter()
        method.execute(bound, out)
        execute_time = time.perf_counter() - t0
        trials.append({"n": n, "bind_time": bind_time, "execute_time": execute_time})
    (slot_dir / "timings.json").write_text(json.dumps({
        "slot": {"method": method.NAME, "expr": expr.name, "dtype": str(dtype), "opts": opts},
        "compile_time": compile_time,
        "trials": trials,
    }, indent=2))
    return slot_dir

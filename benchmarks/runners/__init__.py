"""Backend registry. Each runner module exposes `prepare(expr, *, dtype, n, ...)`
returning (callable, meta). BACKENDS is the canonical name -> module mapping."""
from __future__ import annotations

from . import numba as _numba, numpy as _numpy, pycr as _pycr

BACKENDS = {
    "numpy": _numpy,
    "numba": _numba,
    "pycr":  _pycr,
}

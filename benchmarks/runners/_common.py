"""Shared helpers for backend runners."""
from __future__ import annotations

import numpy as np

from ..ast_compile import Expression


def make_inputs(expr: Expression, dtype: np.dtype, n: int) -> list[np.ndarray]:
    """One linspace(0, 1, n) array per bound variable, in declared order."""
    return [np.linspace(0.0, 1.0, n, dtype=dtype) for _ in expr.free_vars]

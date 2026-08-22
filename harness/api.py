"""Normalized Python API for interactive/ad-hoc use (notebook, REPL).

Builds a job, dispatches it via the active backend (harness/backend.py), and
returns the parsed result.json dict -- without going through bench.py's
CLI/subprocess-per-step pipeline. Job/output layout and job.json schema are
identical to harness/run.py::run_one() (see harness/CONTRACT.md); artifacts
land under the same results/runs/<ts>_<label>/<slot>/<expr_id>/ tree so they
remain inspectable with the same downstream tools (compare.py, etc.).

Example:
    from harness.api import run_engine, run_many, load_values
    r = run_engine("pycr_engine", "sin(x)**2 + cos(x)**2",
                    domain={"x": (0.0, 0.01, 1000)})
    r["timings_ns"]["eval_median"]
"""
from __future__ import annotations
import datetime as dt
import json
import re
import subprocess
import sys
from pathlib import Path

import numpy as np

# harness/ has no __init__.py (it's used both as a flat script directory --
# see run.py -- and, here, as an importable `harness.api` namespace-package
# module). Make sure sibling modules (backend/registry/rewrite) resolve as
# flat imports the same way they do when run.py executes directly, since
# Python only auto-adds a script's own directory to sys.path for the
# __main__ script, not for modules imported as a package member.
HERE = Path(__file__).resolve().parent
if str(HERE) not in sys.path:
    sys.path.insert(0, str(HERE))

import backend as backend_mod
from registry import REGISTRY, Engine
from rewrite import free_vars, rewrite

ROOT = HERE.parent
OUTPUT_ROOT = ROOT / "results"
RUNS = OUTPUT_ROOT / "runs"
CONTAINER_ROOT = "/work"

DEFAULT_DOMAIN = {
    "x": (0.0, 0.01, 100),
    "y": (0.0, 0.01, 100),
    "z": (0.0, 0.01, 100),
    "t": (0.0, 0.01, 100),
}

_SLUG_RE = re.compile(r"[^a-zA-Z0-9_]+")


def _to_container_path(host_path: Path) -> str:
    rel = host_path.resolve().relative_to(OUTPUT_ROOT.resolve())
    return f"{CONTAINER_ROOT}/{rel.as_posix()}"


def _synthetic_expr_id(expr_src: str) -> str:
    """A short, filesystem-safe id derived from the expression source, so
    ad-hoc API calls get a stable, inspectable directory name without
    requiring a corpus entry."""
    slug = _SLUG_RE.sub("_", expr_src.strip()).strip("_").lower()
    return (slug[:40] or "expr")


def _resolve_domain(expr_src: str, domain: dict[str, tuple[float, float, int]] | None
                     ) -> dict[str, tuple[float, float, int]]:
    if domain is not None:
        return domain
    vars_used = free_vars(expr_src)
    if not vars_used:
        vars_used = ["x"]
    return {v: DEFAULT_DOMAIN[v] for v in vars_used if v in DEFAULT_DOMAIN} or {"x": DEFAULT_DOMAIN["x"]}


def run_engine(slot: str, expr_src: str,
               domain: dict[str, tuple[float, float, int]] | None = None,
               *, repeats: int = 1, dtype: str = "float64", label: str = "api",
               out_root: Path | None = None, timeout: int = 120) -> dict:
    """Build a job for one engine, dispatch it via the active backend, and
    return the parsed result.json dict.

    If `domain` is None, free vars are inferred from `expr_src` (via
    harness.rewrite.free_vars) and a small default grid is used per axis.
    Writes job.json/result.json/values.f64 under
    results/runs/<ts>_<label>/<slot>/<synthetic expr id>/, the same layout
    harness/run.py uses, so outputs are inspectable the same way (e.g. with
    harness/compare.py, harness/combined.py against that run dir).
    """
    if slot not in REGISTRY:
        raise ValueError(f"unknown engine slot: {slot!r}. known: {list(REGISTRY)}")
    engine: Engine = REGISTRY[slot]

    resolved_domain = _resolve_domain(expr_src, domain)
    expr_id = _synthetic_expr_id(expr_src)

    output_root = out_root or OUTPUT_ROOT
    ts = dt.datetime.now().strftime("%Y%m%d_%H%M%S_%f")
    run_dir = output_root / "runs" / f"{ts}_{label}"
    engine_dir = run_dir / slot / expr_id
    engine_dir.mkdir(parents=True, exist_ok=True)

    dialect_src = rewrite(expr_src, engine.dialect)
    job = {
        "engine": engine.slot,
        "expr_id": expr_id,
        "expr_src": dialect_src,
        "dtype": dtype,
        "domain": {k: [v[0], v[1], v[2]] for k, v in resolved_domain.items()},
        "repeats": repeats,
    }
    (engine_dir / "job.json").write_text(json.dumps(job, indent=2))

    container_job = _to_container_path(engine_dir / "job.json")
    container_outdir = _to_container_path(engine_dir)

    stderr_path = engine_dir / "stderr.log"
    try:
        with stderr_path.open("wb") as errf:
            proc = backend_mod.dispatch(engine, container_job, container_outdir,
                                         cwd=ROOT, timeout=timeout, stderr_file=errf)
        rc = proc.returncode
    except subprocess.TimeoutExpired:
        return {"engine": slot, "expr_id": expr_id, "ok": False,
                "error": f"timeout({timeout}s)"}

    result_path = engine_dir / "result.json"
    if result_path.exists():
        try:
            result = json.loads(result_path.read_text())
        except Exception as e:
            return {"engine": slot, "expr_id": expr_id, "ok": False,
                    "error": f"result.json invalid: {e}"}
    else:
        result = {"engine": slot, "expr_id": expr_id, "ok": False,
                  "error": f"no result.json; exit={rc}"}

    result.setdefault("engine", slot)
    result.setdefault("expr_id", expr_id)
    result["_outdir"] = str(engine_dir)
    return result


def load_values(result: dict, outdir: Path) -> np.ndarray:
    """Read values.f64 per CONTRACT.md's layout (raw little-endian float64,
    row-major over domain vars) and reshape it using result['shape']."""
    values_path = Path(outdir) / "values.f64"
    arr = np.fromfile(values_path, dtype="<f8")
    shape = result.get("shape")
    if shape:
        arr = arr.reshape(shape)
    return arr


def run_many(slots: list[str], expr_src: str,
             domain: dict[str, tuple[float, float, int]] | None = None,
             **kw) -> dict[str, dict]:
    """run_engine() for multiple slots against the same expression; a
    convenience for quick cross-engine comparisons. Returns {slot: result}."""
    return {slot: run_engine(slot, expr_src, domain, **kw) for slot in slots}

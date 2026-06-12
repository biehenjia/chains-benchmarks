"""Path conventions for results/.

Layout:
    results/<group>/<ts>/
        env.json
        <expr>/<backend>/
            timings.json
            diag/<diag_name>...
"""
from __future__ import annotations

import datetime as dt
import json
from pathlib import Path


def new_ts() -> str:
    """UTC timestamp in the run-directory naming convention."""
    return dt.datetime.now(dt.UTC).strftime("%Y%m%dT%H%M%SZ")


def run_dir(root: Path, group: str, ts: str) -> Path:
    return Path(root) / group / ts


def slot_dir(root: Path, group: str, ts: str, expr: str, backend: str) -> Path:
    return run_dir(root, group, ts) / expr / backend


def diag_dir(slot: Path) -> Path:
    d = Path(slot) / "diag"
    d.mkdir(parents=True, exist_ok=True)
    return d


def diag_path(slot: Path, name: str) -> Path:
    return diag_dir(slot) / name


def read_slot_meta(slot: Path) -> dict:
    return json.loads((Path(slot) / "timings.json").read_text())

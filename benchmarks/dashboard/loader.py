"""Load a single benchmark run dir into a pandas DataFrame for analysis.

A run dir is `results/<group>/<ts>/`. Under it: `<expr>/<backend>/timings.json`
plus `env.json`, `manifest.json`, and per-slot `diag/` artifacts.
"""
from __future__ import annotations

import json
from pathlib import Path
from typing import Iterable

import pandas as pd


def find_runs(results_root: str | Path = "results") -> list[Path]:
    """Every <group>/<ts>/ that looks like a run (has a manifest.json)."""
    root = Path(results_root)
    return sorted(root.glob("*/*/manifest.json"))


def latest_run(results_root: str | Path = "results",
               group: str | None = None) -> Path:
    """Most recent run dir, optionally restricted to a group."""
    root = Path(results_root)
    pat = f"{group}/*/manifest.json" if group else "*/*/manifest.json"
    manifests = sorted(root.glob(pat))
    if not manifests:
        raise FileNotFoundError(f"no runs under {root}"
                                + (f" for group {group!r}" if group else ""))
    return manifests[-1].parent


def load_manifest(run_dir: str | Path) -> dict:
    return json.loads((Path(run_dir) / "manifest.json").read_text())


def load_env(run_dir: str | Path) -> dict:
    return json.loads((Path(run_dir) / "env.json").read_text())


def load_run(run_dir: str | Path) -> pd.DataFrame:
    """Load every slot in a run dir into one tidy DataFrame.

    Columns: group, ts, expr, backend, dtype, width, source, n, time,
             throughput_meps, status, error.
    """
    run = Path(run_dir).resolve()
    rows: list[dict] = []
    for tj in run.glob("*/*/timings.json"):
        blob = json.loads(tj.read_text())
        slot = blob["slot"]
        for trial in blob["trials"]:
            rows.append({
                "group":   slot["group"],
                "ts":      slot["ts"],
                "expr":    slot["expr"],
                "backend": slot["backend"],
                "dtype":   slot["dtype"],
                "width":   slot.get("width"),
                "source":  slot["source"],
                "n":       trial["n"],
                "status":  trial["status"],
                "time":    trial.get("time"),
                "throughput_meps": trial.get("throughput_meps"),
                "error":   trial.get("error"),
            })
    if not rows:
        raise FileNotFoundError(f"no timings.json under {run}")
    df = pd.DataFrame(rows)
    df.attrs["run_dir"] = str(run)
    return df


def slot_path(run_dir: str | Path, expr: str, backend: str) -> Path:
    return Path(run_dir) / expr / backend


def load_diag(run_dir: str | Path, expr: str, backend: str,
              name: str) -> str | None:
    """Read a diag artifact text. Returns None if missing.

    name examples: 'ir_opt.ll', 'asm.s', 'mca.txt', 'cr_tree.txt',
                   'ir_unopt.ll'.
    """
    p = slot_path(run_dir, expr, backend) / "diag" / name
    return p.read_text() if p.exists() else None


def list_diags(run_dir: str | Path, expr: str, backend: str) -> list[str]:
    """Names of diag artifacts present in a slot."""
    d = slot_path(run_dir, expr, backend) / "diag"
    return sorted(p.name for p in d.glob("*")) if d.exists() else []


def speedup(df: pd.DataFrame, base: str, vs: Iterable[str] | None = None
            ) -> pd.DataFrame:
    """Return long-form DataFrame of `base/other` throughput ratios per (expr, n).

    base, vs: backend names. By default `vs` is every other backend in `df`.
    """
    ok = df[df["status"] == "ok"]
    backends = set(ok["backend"].unique())
    if base not in backends:
        raise ValueError(f"base backend {base!r} not in {sorted(backends)}")
    others = list(vs) if vs is not None else sorted(backends - {base})

    pivot = ok.pivot_table(index=["expr", "n"], columns="backend",
                           values="throughput_meps")
    out_rows = []
    for other in others:
        if other not in pivot.columns:
            continue
        ratio = pivot[base] / pivot[other]
        for (expr, n), r in ratio.items():
            out_rows.append({"expr": expr, "n": n,
                             "vs": other, "speedup": r})
    return pd.DataFrame(out_rows)

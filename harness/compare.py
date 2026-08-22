#!/usr/bin/env python3
"""Pairwise cross-engine comparison over a run.

Loads every engine's values.f64 for every expression in a run and computes
pairwise abs/rel error against a chosen reference (default: first engine
in the manifest's engines list). Writes compare.csv into the run dir.

Usage:
    compare.py <run_dir> [--reference engine_slot]
"""
from __future__ import annotations
import argparse
import csv
import json
import math
import sys
from pathlib import Path

import numpy as np


def load_values(engine_dir: Path) -> np.ndarray | None:
    p = engine_dir / "values.f64"
    if not p.exists():
        return None
    return np.fromfile(p, dtype="<f8")


def summarize_diff(a: np.ndarray, b: np.ndarray) -> dict:
    if a.shape != b.shape:
        return {"agree": False, "reason": f"shape mismatch {a.shape} vs {b.shape}",
                "max_abs": "", "max_rel": "", "n": ""}
    diff = np.abs(a - b)
    denom = np.maximum(np.abs(a), np.abs(b))
    with np.errstate(divide="ignore", invalid="ignore"):
        rel = np.where(denom > 0, diff / denom, 0.0)
    max_abs = float(diff.max()) if diff.size else 0.0
    max_rel = float(rel.max()) if rel.size else 0.0
    # bitwise-identical check
    bit_equal = bool(np.array_equal(a, b))
    return {
        "agree": bit_equal or max_rel < 1e-12,
        "bit_equal": bit_equal,
        "max_abs": max_abs,
        "max_rel": max_rel,
        "n": int(a.size),
    }


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("run_dir")
    ap.add_argument("--reference", help="engine slot to compare against (default: first in manifest)")
    args = ap.parse_args()

    run_dir = Path(args.run_dir).resolve()
    manifest = json.loads((run_dir / "manifest.json").read_text())
    engines: list[str] = manifest["engines"]
    expr_ids: list[str] = manifest["expr_ids"]

    ref = args.reference or engines[0]
    if ref not in engines:
        raise SystemExit(f"reference {ref} not in run's engines {engines}")

    rows: list[dict] = []
    for expr_id in expr_ids:
        ref_vals = load_values(run_dir / ref / expr_id)
        for eng in engines:
            if eng == ref:
                continue
            other_vals = load_values(run_dir / eng / expr_id)
            if ref_vals is None or other_vals is None:
                rows.append({
                    "expr_id": expr_id, "ref": ref, "engine": eng,
                    "agree": False, "bit_equal": False,
                    "max_abs": "", "max_rel": "", "n": "",
                    "reason": ("no ref values.f64" if ref_vals is None else "no engine values.f64"),
                })
                continue
            d = summarize_diff(ref_vals, other_vals)
            rows.append({
                "expr_id": expr_id, "ref": ref, "engine": eng, **d,
                "reason": d.get("reason", ""),
            })

    out = run_dir / "compare.csv"
    fields = ["expr_id", "ref", "engine", "agree", "bit_equal", "max_abs", "max_rel", "n", "reason"]
    with out.open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        for r in rows:
            w.writerow({k: r.get(k, "") for k in fields})

    # console summary
    print(f"\nreference: {ref}")
    print(f"{'expr_id':<15} {'engine':<20} {'agree':<6} {'bit=':<5} {'max_abs':<12} {'max_rel':<12}")
    for r in rows:
        agree = "yes" if r.get("agree") else "NO"
        bit = "yes" if r.get("bit_equal") else "no"
        ma = f"{r['max_abs']:.3e}" if isinstance(r["max_abs"], float) else "-"
        mr = f"{r['max_rel']:.3e}" if isinstance(r["max_rel"], float) else "-"
        print(f"{r['expr_id']:<15} {r['engine']:<20} {agree:<6} {bit:<5} {ma:<12} {mr:<12}")
    print(f"\nwrote: {out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

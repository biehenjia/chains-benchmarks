#!/usr/bin/env python3
"""Closed-form reference values sampled across the domain grid.

For each expression in a run, samples K equally-spaced indices per axis
(default K=5, always including the two endpoints), evaluates the canonical
sympy form at each sampled multi-index using mpmath (50 decimal digits),
and compares every engine's value at the corresponding flat grid index.

For a 2D expression with K=5 that's 25 checks per engine; for 3D, 125.
Corners are always included (indices 0 and length-1 per axis).

Emits reference.csv into the run dir. Default tolerance: 1e-9 relative.

Usage:
    reference.py <run_dir> [--tol 1e-9] [--samples 5]
"""
from __future__ import annotations
import argparse
import csv
import itertools
import json
import sys
from pathlib import Path

import numpy as np
import sympy as sp
import mpmath

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from parse_corpus import parse as parse_corpus  # noqa: E402

CORPUS = HERE.parent / "expressions" / "corpus.txt"

mpmath.mp.dps = 50
SYMBOLS = {name: sp.Symbol(name) for name in ("x", "y", "z", "t")}


def sampled_indices(length: int, k: int) -> list[int]:
    """Return up to k equally-spaced indices in [0, length), always including
    0 and length-1. Deduplicated + sorted."""
    if length <= 1:
        return [0]
    if k >= length:
        return list(range(length))
    # Linear interpolation between 0 and length-1; round to nearest int.
    idxs = {int(round(i * (length - 1) / (k - 1))) for i in range(k)}
    return sorted(idxs)


def flat_index(multi: tuple[int, ...], shape: tuple[int, ...]) -> int:
    """Row-major flat index of `multi` in a `shape`-shaped array."""
    idx = 0
    for m, s in zip(multi, shape):
        idx = idx * s + m
    return idx


def sympy_at(expr_src: str, subs: dict[str, float]) -> float:
    """Symbolic eval at exact rational substitutions → float64."""
    e = sp.sympify(expr_src)
    for name, val in subs.items():
        e = e.subs(SYMBOLS[name], sp.Rational(val).limit_denominator(10**12))
    return float(mpmath.mpf(sp.N(e, 50)))


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("run_dir")
    ap.add_argument("--tol", type=float, default=1e-9)
    ap.add_argument("--samples", type=int, default=5,
                    help="samples per axis (>=2, corners always included)")
    args = ap.parse_args()
    if args.samples < 2:
        raise SystemExit("--samples must be >= 2")

    run_dir = Path(args.run_dir).resolve()
    manifest = json.loads((run_dir / "manifest.json").read_text())
    engines: list[str] = manifest["engines"]
    expr_ids: list[str] = manifest["expr_ids"]

    corpus = {e.id: e for e in parse_corpus(CORPUS)}

    rows: list[dict] = []
    for expr_id in expr_ids:
        if expr_id not in corpus:
            continue
        expr_src = corpus[expr_id].src

        sample_job = None
        for eng in engines:
            jp = run_dir / eng / expr_id / "job.json"
            if jp.exists():
                sample_job = json.loads(jp.read_text())
                break
        if sample_job is None:
            continue

        domain = sample_job["domain"]
        domain_order = list(domain.keys())
        shape = tuple(int(domain[n][2]) for n in domain_order)

        # Sampled index grid per axis (list of lists, one per axis).
        per_axis_idxs = [sampled_indices(shape[d], args.samples)
                         for d in range(len(shape))]

        # Precompute symbolic references at each sampled multi-index.
        # Key: multi-index tuple. Value: (subs_dict, ref_float).
        symbolic: dict[tuple[int, ...], tuple[dict[str, float], float]] = {}
        for multi in itertools.product(*per_axis_idxs):
            subs = {}
            for name, mi in zip(domain_order, multi):
                start, step, _ = domain[name]
                subs[name] = start + mi * step
            try:
                ref = sympy_at(expr_src, subs)
            except Exception as e:
                rows.append({"expr_id": expr_id, "engine": "-",
                             "multi_idx": ",".join(map(str, multi)),
                             "subs": ";".join(f"{k}={v:g}" for k, v in subs.items()),
                             "ref": "", "engine_val": "", "abs_err": "",
                             "rel_err": "", "agree": False, "reason": f"sympy: {e}"})
                continue
            symbolic[multi] = (subs, ref)

        # Compare each engine's grid at every sampled index.
        for eng in engines:
            vpath = run_dir / eng / expr_id / "values.f64"
            if not vpath.exists():
                rows.append({"expr_id": expr_id, "engine": eng,
                             "multi_idx": "-", "subs": "-",
                             "ref": "", "engine_val": "", "abs_err": "",
                             "rel_err": "", "agree": False, "reason": "no values.f64"})
                continue
            arr = np.fromfile(vpath, dtype="<f8")
            for multi, (subs, ref) in symbolic.items():
                fi = flat_index(multi, shape)
                if fi >= arr.size:
                    rows.append({"expr_id": expr_id, "engine": eng,
                                 "multi_idx": ",".join(map(str, multi)),
                                 "subs": ";".join(f"{k}={v:g}" for k, v in subs.items()),
                                 "ref": f"{ref:.17g}",
                                 "engine_val": "", "abs_err": "",
                                 "rel_err": "", "agree": False,
                                 "reason": f"flat_idx {fi} >= arr.size {arr.size}"})
                    continue
                val = float(arr[fi])
                abs_err = abs(val - ref)
                denom = max(abs(ref), abs(val))
                rel_err = abs_err / denom if denom > 0 else 0.0
                agree = rel_err < args.tol
                rows.append({
                    "expr_id": expr_id, "engine": eng,
                    "multi_idx": ",".join(map(str, multi)),
                    "subs": ";".join(f"{k}={v:g}" for k, v in subs.items()),
                    "ref": f"{ref:.17g}",
                    "engine_val": f"{val:.17g}",
                    "abs_err": f"{abs_err:.3e}",
                    "rel_err": f"{rel_err:.3e}",
                    "agree": agree,
                    "reason": "" if agree else "diverges",
                })

    out = run_dir / "reference.csv"
    fields = ["expr_id", "engine", "multi_idx", "subs", "ref", "engine_val",
              "abs_err", "rel_err", "agree", "reason"]
    with out.open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        for r in rows:
            w.writerow(r)

    # Console: aggregate pass/fail per (expr, engine), then list disagreements
    agg: dict[tuple[str, str], list[int]] = {}
    bads: list[dict] = []
    for r in rows:
        if r["engine"] == "-" or r.get("multi_idx") == "-":
            continue
        key = (r["expr_id"], r["engine"])
        agg.setdefault(key, [0, 0])
        agg[key][0] += 1
        if r["agree"]:
            agg[key][1] += 1
        else:
            bads.append(r)

    total = sum(v[0] for v in agg.values())
    passed = sum(v[1] for v in agg.values())
    print(f"symbolic reference: {passed}/{total} checks pass (tol={args.tol}, samples={args.samples}/axis)")
    if bads:
        print(f"\ndisagreements ({len(bads)} rows):")
        print(f"  {'expr_id':<15} {'engine':<20} {'multi_idx':<10} {'abs_err':<12} {'rel_err':<12} subs")
        for r in bads:
            print(f"  {r['expr_id']:<15} {r['engine']:<20} {r['multi_idx']:<10} {r['abs_err']:<12} {r['rel_err']:<12} {r['subs']}")
    print(f"\nwrote: {out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

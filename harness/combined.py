#!/usr/bin/env python3
"""Fat per-(engine, expression) CSV combining every metric collected in a run.

Joins summary.csv + reference.csv (if present) + compare.csv (if present) with
each engine's first/last values (read directly from values.f64) into one wide
row per (engine, expression). Writes combined.csv into the run dir.

Usage:
    combined.py <run_dir>
"""
from __future__ import annotations
import argparse
import csv
import json
import struct
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from parse_corpus import parse as parse_corpus  # noqa: E402

CORPUS = HERE.parent / "expressions" / "corpus.txt"


def first_last(vpath: Path) -> tuple[float | None, float | None]:
    if not vpath.exists() or vpath.stat().st_size < 8:
        return None, None
    with vpath.open("rb") as f:
        first = struct.unpack("<d", f.read(8))[0]
        f.seek(-8, 2)
        last = struct.unpack("<d", f.read(8))[0]
    return first, last


def load_csv(path: Path) -> list[dict]:
    if not path.exists():
        return []
    with path.open() as f:
        return list(csv.DictReader(f))


def ns_to_us(v: str | None) -> str:
    if v in (None, "", "None"):
        return ""
    try:
        return f"{float(v) / 1e3:.3f}"
    except Exception:
        return ""


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("run_dir")
    args = ap.parse_args()

    run_dir = Path(args.run_dir).resolve()
    manifest = json.loads((run_dir / "manifest.json").read_text())
    engines: list[str] = manifest["engines"]
    expr_ids: list[str] = manifest["expr_ids"]
    dtype = manifest.get("dtype", "float64")
    repeats = manifest.get("repeats", "")

    corpus = {e.id: e for e in parse_corpus(CORPUS)}
    summary = load_csv(run_dir / "summary.csv")
    reference = load_csv(run_dir / "reference.csv")
    compare = load_csv(run_dir / "compare.csv")

    # Index summary by (engine, expr_id).
    summary_idx = {(r["engine"], r["expr_id"]): r for r in summary}

    # Index reference by (engine, expr_id) -> first/last symbolic ref + err.
    ref_idx: dict[tuple[str, str], dict[str, dict]] = {}
    for r in reference:
        key = (r["engine"], r["expr_id"])
        # multi_idx encodes the sampled index; the two corners are all-zeros and (L-1,..).
        if not r.get("subs") or r.get("subs") in ("-", ""):
            continue
        ref_idx.setdefault(key, {})[r["multi_idx"]] = r

    # Index compare by (engine, expr_id) -> pairwise-vs-reference-engine stats.
    compare_idx: dict[tuple[str, str], dict] = {(r["engine"], r["expr_id"]): r for r in compare}

    # Determine the "first" and "last" multi_idx strings per expression.
    # (First is always "0,0,...,0"; last is (L1-1),(L2-1),...(Ln-1). Read from shape.)
    def corner_multi_strs(engine: str, expr_id: str) -> tuple[str, str] | tuple[None, None]:
        jp = run_dir / engine / expr_id / "job.json"
        if not jp.exists():
            return None, None
        job = json.loads(jp.read_text())
        dom = job["domain"]
        lens = [int(dom[k][2]) for k in dom]
        first = ",".join(["0"] * len(lens))
        last = ",".join(str(L - 1) for L in lens)
        return first, last

    # Per-engine metadata pulled from result.json.
    def result_meta(engine: str, expr_id: str) -> dict:
        rp = run_dir / engine / expr_id / "result.json"
        if not rp.exists():
            return {}
        try:
            return json.loads(rp.read_text())
        except Exception:
            return {}

    fields = [
        "section", "expr_id", "expr_src", "n_vars", "shape", "n_points",
        "engine", "engine_version", "dtype", "repeats", "ok", "error",
        "t_parse_us", "t_compile_us", "t_bind_us",
        "eval_min_us", "eval_median_us",
        "first_val", "last_val",
        "ref_first", "ref_last",
        "first_abs_err", "first_rel_err",
        "last_abs_err", "last_rel_err",
        "vs_pycr_max_abs", "vs_pycr_max_rel", "vs_pycr_bit_equal", "vs_pycr_agree",
    ]

    rows_out: list[dict] = []
    for expr_id in expr_ids:
        cinfo = corpus.get(expr_id)
        for engine in engines:
            s = summary_idx.get((engine, expr_id), {})
            meta = result_meta(engine, expr_id)
            shape = meta.get("shape") or []
            n_points = 1
            for d in shape:
                n_points *= int(d)
            fp, lp = first_last(run_dir / engine / expr_id / "values.f64")

            first_multi, last_multi = corner_multi_strs(engine, expr_id)
            refs = ref_idx.get((engine, expr_id), {})
            fref = refs.get(first_multi or "", {})
            lref = refs.get(last_multi or "", {})

            cmp = compare_idx.get((engine, expr_id), {})

            rows_out.append({
                "section": cinfo.section if cinfo else "",
                "expr_id": expr_id,
                "expr_src": cinfo.src if cinfo else "",
                "n_vars": len(shape) if shape else "",
                "shape": "x".join(str(d) for d in shape),
                "n_points": n_points if shape else "",
                "engine": engine,
                "engine_version": (meta.get("meta") or {}).get("engine_version", ""),
                "dtype": dtype,
                "repeats": repeats,
                "ok": s.get("ok", ""),
                "error": s.get("error", ""),
                "t_parse_us":    ns_to_us(s.get("t_parse_ns")),
                "t_compile_us":  ns_to_us(s.get("t_compile_ns")),
                "t_bind_us":     ns_to_us(s.get("t_bind_ns")),
                "eval_min_us":   ns_to_us(s.get("eval_min_ns")),
                "eval_median_us": ns_to_us(s.get("eval_median_ns")),
                "first_val": f"{fp:.17g}" if fp is not None else "",
                "last_val":  f"{lp:.17g}" if lp is not None else "",
                "ref_first": fref.get("ref", ""),
                "ref_last":  lref.get("ref", ""),
                "first_abs_err": fref.get("abs_err", ""),
                "first_rel_err": fref.get("rel_err", ""),
                "last_abs_err":  lref.get("abs_err", ""),
                "last_rel_err":  lref.get("rel_err", ""),
                "vs_pycr_max_abs":   cmp.get("max_abs", ""),
                "vs_pycr_max_rel":   cmp.get("max_rel", ""),
                "vs_pycr_bit_equal": cmp.get("bit_equal", ""),
                "vs_pycr_agree":     cmp.get("agree", ""),
            })

    out = run_dir / "combined.csv"
    with out.open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        for r in rows_out:
            w.writerow(r)

    print(f"wrote: {out}  ({len(rows_out)} rows, {len(fields)} columns)")
    if not reference:
        print("note: reference.csv not found — ref_*/first_*_err/last_*_err columns are blank."
              " Run harness/reference.py <run_dir> first.")
    if not compare:
        print("note: compare.csv not found — vs_pycr_* columns are blank."
              " Run harness/compare.py <run_dir> first.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

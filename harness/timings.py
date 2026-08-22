#!/usr/bin/env python3
"""Pivot summary.csv into per-metric per-engine tables.

Emits pivot_<metric>.csv files into the run dir, plus a Markdown report
on stdout with fastest-engine highlights.

Usage:
    timings.py <run_dir> [--metric eval_min_ns] [--md]

Metrics available: t_parse_ns, t_compile_ns, t_bind_ns, eval_min_ns, eval_median_ns
"""
from __future__ import annotations
import argparse
import csv
import json
import statistics
from pathlib import Path

METRICS = ["t_parse_ns", "t_compile_ns", "t_bind_ns", "eval_min_ns", "eval_median_ns"]


def fmt_ns(ns: float) -> str:
    if ns == "" or ns is None:
        return "-"
    n = float(ns)
    if n < 1e3:   return f"{n:.0f}ns"
    if n < 1e6:   return f"{n/1e3:.1f}µs"
    if n < 1e9:   return f"{n/1e6:.2f}ms"
    return f"{n/1e9:.2f}s"


def load_summary(run_dir: Path) -> tuple[list[dict], list[str], list[str]]:
    """Return (rows, engines, expr_ids) preserving manifest order."""
    manifest = json.loads((run_dir / "manifest.json").read_text())
    engines = manifest["engines"]
    expr_ids = manifest["expr_ids"]
    with (run_dir / "summary.csv").open() as f:
        rows = list(csv.DictReader(f))
    return rows, engines, expr_ids


def pivot(rows: list[dict], engines: list[str], expr_ids: list[str], metric: str) -> dict[str, dict[str, float | None]]:
    """{expr_id: {engine: value or None}}"""
    idx: dict[tuple[str, str], dict] = {(r["engine"], r["expr_id"]): r for r in rows}
    out: dict[str, dict[str, float | None]] = {}
    for expr_id in expr_ids:
        out[expr_id] = {}
        for eng in engines:
            r = idx.get((eng, expr_id))
            if r is None or r.get("ok") != "True":
                out[expr_id][eng] = None
                continue
            v = r.get(metric, "")
            out[expr_id][eng] = float(v) if v not in ("", None) else None
    return out


def write_pivot_csv(out_path: Path, engines: list[str], expr_ids: list[str],
                    piv: dict[str, dict[str, float | None]]) -> None:
    with out_path.open("w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["expr_id", *engines])
        for expr_id in expr_ids:
            row = [expr_id]
            for eng in engines:
                v = piv[expr_id].get(eng)
                row.append(f"{v:.0f}" if isinstance(v, float) else "")
            w.writerow(row)


def render_md(engines: list[str], expr_ids: list[str],
              piv: dict[str, dict[str, float | None]], metric: str) -> str:
    lines: list[str] = []
    lines.append(f"### {metric}\n")
    header = "| expr_id | " + " | ".join(engines) + " | fastest |"
    sep    = "|" + "|".join(["---"] * (len(engines) + 2)) + "|"
    lines.append(header); lines.append(sep)
    ranks: dict[str, list[float]] = {e: [] for e in engines}
    for expr_id in expr_ids:
        row = piv[expr_id]
        vals = {e: v for e, v in row.items() if isinstance(v, float) and v > 0}
        fastest_eng = min(vals, key=vals.get) if vals else "-"
        cells: list[str] = []
        for e in engines:
            v = row.get(e)
            marker = " ★" if e == fastest_eng else ""
            cells.append(f"{fmt_ns(v)}{marker}" if isinstance(v, float) else "-")
        lines.append(f"| {expr_id} | " + " | ".join(cells) + f" | {fastest_eng} |")
        # collect for geomean
        if fastest_eng != "-":
            baseline = vals[fastest_eng]
            for e, v in vals.items():
                ranks[e].append(v / baseline)
    # Speedup summary (geomean ratio to fastest, per engine)
    lines.append("")
    lines.append(f"**{metric} — geomean ratio to per-row fastest** (lower = closer to best):")
    lines.append("")
    lines.append("| engine | geomean_ratio | wins | n |")
    lines.append("|---|---|---|---|")
    for e in engines:
        rs = ranks[e]
        if not rs:
            lines.append(f"| {e} | - | 0 | 0 |")
            continue
        # geomean via log-mean
        import math
        gm = math.exp(sum(math.log(r) for r in rs) / len(rs))
        wins = sum(1 for r in rs if r == 1.0)
        lines.append(f"| {e} | {gm:.2f}× | {wins} | {len(rs)} |")
    return "\n".join(lines) + "\n"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("run_dir")
    ap.add_argument("--metric", choices=METRICS + ["all"], default="all")
    ap.add_argument("--md", action="store_true", help="Also write report.md")
    args = ap.parse_args()

    run_dir = Path(args.run_dir).resolve()
    rows, engines, expr_ids = load_summary(run_dir)
    metrics = METRICS if args.metric == "all" else [args.metric]

    md_out: list[str] = [f"# Timings report — {run_dir.name}\n"]
    for metric in metrics:
        piv = pivot(rows, engines, expr_ids, metric)
        csv_path = run_dir / f"pivot_{metric}.csv"
        write_pivot_csv(csv_path, engines, expr_ids, piv)
        section = render_md(engines, expr_ids, piv, metric)
        print(section)
        md_out.append(section)

    if args.md:
        (run_dir / "report.md").write_text("\n".join(md_out))
        print(f"wrote: {run_dir / 'report.md'}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

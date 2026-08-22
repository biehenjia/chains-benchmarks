#!/usr/bin/env python3
"""Run engines × expressions × domain, write results under results/runs/<ts>_<label>/.

Each engine runs in its own container. Dispatch is via
`docker compose run --rm -T <service> <job.json> <outdir>` where <service> is
the docker-compose service for that engine slot (see harness/registry.py) and
the job/outdir paths are translated from the host's `results/` output root to
the shared `/work` mount inside every engine container.

Usage:
    run.py [--engines a,b,c] [--exprs id1,id2] [--sections s1,s2]
           [--domain x=start,step,length ...] [--repeats 7] [--label smoke]
"""
from __future__ import annotations
import argparse
import csv
import datetime as dt
import json
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import backend as backend_mod
from parse_corpus import parse as parse_corpus, Expr
from registry import REGISTRY, ALL_SLOTS
from rewrite import free_vars, rewrite

ROOT = HERE.parent
CORPUS = ROOT / "expressions" / "corpus.txt"
# Output root. NOT the sibling ../results/ project this harness was ported
# from — this is a fresh, initially-empty directory for run artifacts, kept
# under this repo and mounted into every engine container at /work.
OUTPUT_ROOT = ROOT / "results"
RUNS = OUTPUT_ROOT / "runs"
CONTAINER_ROOT = "/work"

DEFAULT_DOMAIN = {
    "x": (0.0, 0.01, 100),
    "y": (0.0, 0.01, 100),
    "z": (0.0, 0.01, 100),
    "t": (0.0, 0.01, 100),
}


def to_container_path(host_path: Path) -> str:
    """Translate a host path under OUTPUT_ROOT to its /work-mounted equivalent."""
    rel = host_path.resolve().relative_to(OUTPUT_ROOT.resolve())
    return f"{CONTAINER_ROOT}/{rel.as_posix()}"


def parse_domain_args(items: list[str]) -> dict[str, tuple[float, float, int]]:
    out: dict[str, tuple[float, float, int]] = {}
    for it in items:
        name, vals = it.split("=", 1)
        parts = vals.split(",")
        if len(parts) != 3:
            raise SystemExit(f"--domain {it!r}: expected NAME=start,step,length")
        out[name.strip()] = (float(parts[0]), float(parts[1]), int(parts[2]))
    return out


def csv_list(s: str | None) -> list[str] | None:
    if not s:
        return None
    return [x.strip() for x in s.split(",") if x.strip()]


def select_exprs(all_exprs: list[Expr], ids: list[str] | None, sections: list[str] | None) -> list[Expr]:
    if not ids and not sections:
        return all_exprs
    keep: list[Expr] = []
    for e in all_exprs:
        if ids and e.id in ids:
            keep.append(e); continue
        if sections and any(e.section == s or e.section.startswith(s + ".") for s in sections):
            keep.append(e); continue
    return keep


def build_domain_for(expr: Expr, base: dict[str, tuple[float, float, int]]) -> dict[str, tuple[float, float, int]]:
    vars_used = free_vars(expr.src)
    if not vars_used:
        vars_used = ["x"]  # constant expression: give it a dummy axis
    return {v: base[v] for v in vars_used}


def run_one(engine, expr: Expr, domain, repeats: int, dtype: str, run_dir: Path) -> dict:
    """Invoke one adapter via `docker compose run`. Returns the parsed result.json
    (or synthesized failure dict)."""
    engine_dir = run_dir / engine.slot / expr.id
    engine_dir.mkdir(parents=True, exist_ok=True)

    expr_src = rewrite(expr.src, engine.dialect)
    job = {
        "engine": engine.slot,
        "expr_id": expr.id,
        "expr_src": expr_src,
        "dtype": dtype,
        "domain": {k: [v[0], v[1], v[2]] for k, v in domain.items()},
        "repeats": repeats,
    }
    (engine_dir / "job.json").write_text(json.dumps(job, indent=2))

    container_job = to_container_path(engine_dir / "job.json")
    container_outdir = to_container_path(engine_dir)

    stderr_path = engine_dir / "stderr.log"
    try:
        with stderr_path.open("wb") as errf:
            proc = backend_mod.dispatch(engine, container_job, container_outdir,
                                         cwd=ROOT, timeout=120, stderr_file=errf)
        rc = proc.returncode
    except subprocess.TimeoutExpired:
        return {"engine": engine.slot, "expr_id": expr.id, "ok": False, "error": "timeout(120s)"}

    result_path = engine_dir / "result.json"
    if result_path.exists():
        try:
            return json.loads(result_path.read_text())
        except Exception as e:
            return {"engine": engine.slot, "expr_id": expr.id, "ok": False, "error": f"result.json invalid: {e}"}
    return {"engine": engine.slot, "expr_id": expr.id, "ok": False, "error": f"no result.json; exit={rc}"}


def write_summary(run_dir: Path, records: list[dict]) -> None:
    fields = [
        "engine", "expr_id", "ok",
        "t_parse_ns", "t_compile_ns", "t_bind_ns",
        "eval_min_ns", "eval_median_ns",
        "shape", "error",
    ]
    with (run_dir / "summary.csv").open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        for r in records:
            t = r.get("timings_ns") or {}
            w.writerow({
                "engine": r.get("engine", ""),
                "expr_id": r.get("expr_id", ""),
                "ok": r.get("ok", False),
                "t_parse_ns":   t.get("parse", ""),
                "t_compile_ns": t.get("compile", ""),
                "t_bind_ns":    t.get("bind", ""),
                "eval_min_ns":  t.get("eval_min", ""),
                "eval_median_ns": t.get("eval_median", ""),
                "shape": "x".join(str(s) for s in (r.get("shape") or [])),
                "error": r.get("error", ""),
            })


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--engines")
    ap.add_argument("--exprs")
    ap.add_argument("--sections")
    ap.add_argument("--domain", action="append", default=[])
    ap.add_argument("--repeats", type=int, default=7)
    ap.add_argument("--dtype", default="float64")
    ap.add_argument("--label", default="run")
    args = ap.parse_args()

    engine_slots = csv_list(args.engines) or ALL_SLOTS
    unknown = [s for s in engine_slots if s not in REGISTRY]
    if unknown:
        raise SystemExit(f"unknown engine(s): {unknown}. known: {ALL_SLOTS}")
    engines = [REGISTRY[s] for s in engine_slots]

    all_exprs = parse_corpus(CORPUS)
    exprs = select_exprs(all_exprs, csv_list(args.exprs), csv_list(args.sections))
    if not exprs:
        raise SystemExit("no expressions selected")

    base_domain = dict(DEFAULT_DOMAIN)
    for k, v in parse_domain_args(args.domain).items():
        base_domain[k] = v

    ts = dt.datetime.now().strftime("%Y%m%d_%H%M%S")
    run_dir = RUNS / f"{ts}_{args.label}"
    run_dir.mkdir(parents=True, exist_ok=True)

    manifest = {
        "timestamp": ts,
        "label": args.label,
        "engines": [e.slot for e in engines],
        "expr_ids": [e.id for e in exprs],
        "base_domain": {k: list(v) for k, v in base_domain.items()},
        "repeats": args.repeats,
        "dtype": args.dtype,
    }
    (run_dir / "manifest.json").write_text(json.dumps(manifest, indent=2))

    records: list[dict] = []
    total = len(engines) * len(exprs)
    i = 0
    for expr in exprs:
        domain = build_domain_for(expr, base_domain)
        for eng in engines:
            i += 1
            tag = f"[{i}/{total}] {eng.slot} :: {expr.id}"
            print(tag, flush=True)
            rec = run_one(eng, expr, domain, args.repeats, args.dtype, run_dir)
            rec.setdefault("engine", eng.slot)
            rec.setdefault("expr_id", expr.id)
            records.append(rec)
            status = "ok" if rec.get("ok") else f"FAIL: {rec.get('error', '?')}"
            print(f"    {status}", flush=True)

    write_summary(run_dir, records)
    print(f"\nrun dir: {run_dir}")
    print(f"summary: {run_dir / 'summary.csv'}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

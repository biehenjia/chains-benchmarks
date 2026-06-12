# pycr — Claude Code Operating Rules

## Hard constraints

Before making any claim about register pressure, instruction scheduling, vectorization
quality, or throughput, you must have read actual assembly output. LLVM IR is not
assembly. MCA output from an unbracketed function is not a loop model. These are not
shortcuts — they are different things.

If you have not yet run the toolchain, say so and run it.

---

## Project

`/Users/bhj/projects/active/chains/pycr/`

Chain recurrence (CR) decomposition pipeline. Emits LLVM IR via llvmlite, compiled
via MCJIT. Target: Apple Silicon (M1/M2/M3, ARM64, NEON). Performance goal: match or
beat Numba on compute-bound grid evaluation kernels, specifically on reduction-output
shapes (integrals, norms, likelihoods) where the full output grid is never materialized.

Dense-output kernels at scale (~1e8 f32 points) are store-bound. Both pycr and Numba
hit the store port ceiling equally. Do not frame dense-output benchmarks as evidence
of CR's compute advantage.

---

## Toolchain

### Emit assembly
```bash
llc -O3 -mcpu=apple-m1 -mattr=+neon -o output.s input.ll
```

### Run llvm-mca — loop body only
Cut the loop body from the `.s` file. The region must start at the backedge label and
end at the branch back to it. Bracket it:

```asm
# LLVM-MCA-BEGIN loop_body
LBB0_2:
  ; ... loop instructions ...
  b.lt LBB0_2
# LLVM-MCA-END
```

Then:
```bash
llvm-mca --mcpu=apple-m1 --iterations=100 \
         --bottleneck-analysis --timeline \
         -o mca_out.txt loop_body.s
```

If the MCA header says `no backedge found`, the bracketing is wrong or the region
includes the preheader. Fix it before reading any cycle numbers.

If the CPU target in the MCA header is not `apple-m1`, the numbers are wrong regardless
of what they say.

### SLEEF vectorized transcendentals
Naming convention: `Sleef_logf4_u10`, `Sleef_cosf4_u10`, etc.
Required for truly vectorized transcendentals — LLVM intrinsics scalarize.

---

## Reasoning protocol

For any performance question, in order:

1. Read the assembly. Identify the register groups in the loop body. Count independent
   chains. If only v0..v3 appear with three fadds and one store, that is one group and
   the ILP bug is present.

2. Check MCA preconditions: correct CPU target, backedge visible, preheader excluded.
   If any precondition fails, fix it before reading the output.

3. State the bottleneck explicitly before proposing a fix:
   - Loop-carried dep chain (latency-bound): which register, which instruction, what latency
   - Throughput-bound: which port, how many uOps/iter vs port width
   - Store-bound: how many stores/iter vs LS port count

4. If the bottleneck is unknown, say so. Do not propose microarchitectural explanations
   without assembly evidence.

---

## Known facts about this codebase

**The ILP bug:** Three butterfly passes collapse to one register group (v0..v3) instead
of four independent groups. Four groups (v0..v3, v4..v7, v8..v11, v12..v15) interleaved
in the loop body hide each group's 4-cycle fadd dep chain behind the others' work.
The OOO engine cannot discover this independence automatically — it must be explicit in
the IR.

**Expected steady-state with four groups:**
- 12 fadds / 3 V-ports = 4 cyc/iter compute
- 4 stores / 2 LS-ports = 2 cyc/iter store
- Compute-bound at ~4 cyc/iter vs latency-stalled at ~4 cyc/iter for one group's worth
  of output — same cycle count, 4× the throughput

**`fastmath` is incompatible with CR form.** Reassociation breaks recurrence
definitions. Never emit fastmath flags on CR kernels.

**`mov.16b` from phi resolution** is zero-latency on M1 (register renaming) but
consumes dispatch slots. Loop unroll by 2 eliminates them.

**Performance attribution for dense polynomial kernels:**
~2× from the CR algorithm, ~3.5× from vectorization. The custom IR pipeline contributes
minimally because Numba's LLVM backend applies the same mem2reg + auto-vectorization.
The IR pipeline matters for kernels where Numba cannot see the structure.

---

## M1 Firestorm reference numbers (from Dougall Johnson's notes)

- Dispatch width: 8
- FP/NEON pipes: 4 × 128-bit (V ports)
- fadd latency: 3 cycles (f32), throughput: 0.25 cyc
- ldp latency: 4 cycles, throughput: 0.5 cyc (2 LS ports)
- str throughput: 0.5 cyc (2 LS ports)
- ROB size: ~630 entries

If an MCA model disagrees with these numbers, check that `--mcpu=apple-m1` was passed.
The Firestorm scheduling model in LLVM may not be perfectly accurate; for contested
results, `cntvct_el0` wrapping the actual kernel call is the authoritative number.

---

## What MCA cannot tell you

- Whether the throughput model for Firestorm is accurate (it may not be)
- Whether the OOO window is wide enough to hide a specific dep chain in practice
- Anything about cache behavior, TLB pressure, or memory bandwidth

For these questions: run the kernel, measure wall time, check store port saturation
with hardware counters if available.
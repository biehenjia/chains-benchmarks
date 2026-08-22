// bench_dump - benchmarking driver for chains++
//
// Usage:
//   bench_dump <outdir> <repeats> "<expr_src>" <nvars> [<name> <start> <step> <length>]...
//
// Writes:
//   <outdir>/values.f64  - raw LE float64, row-major over vars (outer var first)
//   <outdir>/timings.json - stage timings in ns
//
// Model expression evaluator layered on chains++'s crmake+shift API,
// mirroring cmcr_numeric.cpp.

#include <algorithm>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <string>
#include <vector>

#include <symengine/parser.h>

#include <core/core.hpp>
#include <hashing/hashing.hpp>
#include <algebra/algebra.hpp>
#include <shift/shift.hpp>
#include <materialize/materialize.hpp>
#include <crmake/crmake.hpp>

using namespace chains;

namespace {

struct AxisSpec {
    std::string name;
    double start;
    double step;
    uint32_t count;
};

using clk = std::chrono::steady_clock;
static inline uint64_t ns_between(clk::time_point a, clk::time_point b) {
    return uint64_t(std::chrono::duration_cast<std::chrono::nanoseconds>(b - a).count());
}

// Recursive grid loop: for each combination, write eval to *out++.
// axis 0 is outermost; innermost varies fastest -> row-major over insertion order.
void grid_dump(ShiftPlan& p, const Arena<double>& a, uint32_t root,
               const std::vector<AxisSpec>& axes, uint8_t axis, double*& out) {
    reset(p, axis);
    const uint32_t n = axes[axis].count;
    const uint8_t last = uint8_t(axes.size() - 1);
    const bool innermost = (axis == last);
    for (uint32_t i = 0; i < n; ++i) {
        if (innermost) {
            *out++ = eval_head(a, p, root);
        } else {
            grid_dump(p, a, root, axes, uint8_t(axis + 1), out);
        }
        if (i + 1 < n) { refresh(p, axis); shift(p, axis); }
    }
}

// eval-only variant used for timed repeats (no store).
void grid_eval_only(ShiftPlan& p, const Arena<double>& a, uint32_t root,
                    const std::vector<AxisSpec>& axes, uint8_t axis, double& sink) {
    reset(p, axis);
    const uint32_t n = axes[axis].count;
    const uint8_t last = uint8_t(axes.size() - 1);
    const bool innermost = (axis == last);
    for (uint32_t i = 0; i < n; ++i) {
        if (innermost) {
            sink += eval_head(a, p, root);
        } else {
            grid_eval_only(p, a, root, axes, uint8_t(axis + 1), sink);
        }
        if (i + 1 < n) { refresh(p, axis); shift(p, axis); }
    }
}

} // namespace

int main(int argc, char** argv) {
    if (argc < 5) {
        std::fprintf(stderr,
            "usage: %s <outdir> <repeats> \"<expr>\" <nvars> [<name> <start> <step> <length>]...\n",
            argv[0]);
        return 2;
    }

    std::string outdir = argv[1];
    int repeats = std::atoi(argv[2]);
    std::string expr_src = argv[3];
    int nvars = std::atoi(argv[4]);
    if (repeats < 1) { std::fprintf(stderr, "repeats must be >= 1\n"); return 2; }
    if (nvars < 1) { std::fprintf(stderr, "nvars must be >= 1\n"); return 2; }
    if (argc != 5 + nvars * 4) {
        std::fprintf(stderr, "expected %d var-quads after nvars, got %d args\n",
                     nvars, argc - 5);
        return 2;
    }

    std::vector<AxisSpec> axes;
    axes.reserve(nvars);
    uint64_t total = 1;
    for (int v = 0; v < nvars; ++v) {
        AxisSpec a;
        a.name  = argv[5 + v*4 + 0];
        a.start = std::strtod(argv[5 + v*4 + 1], nullptr);
        a.step  = std::strtod(argv[5 + v*4 + 2], nullptr);
        a.count = uint32_t(std::strtoul(argv[5 + v*4 + 3], nullptr, 10));
        if (a.count == 0) { std::fprintf(stderr, "axis %s has length 0\n", a.name.c_str()); return 2; }
        total *= a.count;
        axes.push_back(std::move(a));
    }

    // ---- parse ----
    auto t0 = clk::now();
    Symbolic expr = SymEngine::parse(expr_src);
    auto t1 = clk::now();

    // ---- crmake ----
    std::vector<NumericVar> vars;
    vars.reserve(axes.size());
    for (const AxisSpec& a : axes) vars.push_back({a.name, a.start, a.step});

    Interner<double> ii;
    uint32_t root = crmake(ii, expr, vars);
    auto t2 = clk::now();

    // ---- build shift plan ----
    ShiftPlan plan = build_shift_plan(ii.arena(), root);
    auto t3 = clk::now();

    // ---- materialize ----
    materialize(ii.arena(), plan, root);
    auto t4 = clk::now();

    // ---- warmup + dump values (untimed / used as warmup for eval) ----
    std::vector<double> values(size_t(total), 0.0);
    {
        double* out = values.data();
        grid_dump(plan, ii.arena(), root, axes, 0, out);
    }

    // ---- timed repeats (eval-only, no store) ----
    std::vector<uint64_t> eval_ns;
    eval_ns.reserve(size_t(repeats));
    volatile double sink_v = 0.0;
    for (int r = 0; r < repeats; ++r) {
        double sink = 0.0;
        auto e0 = clk::now();
        grid_eval_only(plan, ii.arena(), root, axes, 0, sink);
        auto e1 = clk::now();
        eval_ns.push_back(ns_between(e0, e1));
        sink_v = sink; // keep result alive
    }
    (void)sink_v;

    // ---- write values.f64 ----
    {
        std::string p = outdir + "/values.f64";
        std::ofstream f(p, std::ios::binary);
        if (!f) { std::fprintf(stderr, "failed to open %s\n", p.c_str()); return 1; }
        f.write(reinterpret_cast<const char*>(values.data()),
                std::streamsize(values.size() * sizeof(double)));
        if (!f) { std::fprintf(stderr, "write failed on %s\n", p.c_str()); return 1; }
    }

    // ---- write timings.json ----
    uint64_t t_parse = ns_between(t0, t1);
    uint64_t t_crmake = ns_between(t1, t2);
    uint64_t t_plan = ns_between(t2, t3);
    uint64_t t_materialize = ns_between(t3, t4);

    std::vector<uint64_t> sorted = eval_ns;
    std::sort(sorted.begin(), sorted.end());
    uint64_t eval_min = sorted.front();
    uint64_t eval_median = sorted[sorted.size() / 2];

    {
        std::string p = outdir + "/timings.json";
        std::ofstream f(p);
        if (!f) { std::fprintf(stderr, "failed to open %s\n", p.c_str()); return 1; }
        f << "{\n";
        f << "  \"parse\": " << t_parse << ",\n";
        f << "  \"crmake\": " << t_crmake << ",\n";
        f << "  \"plan\": " << t_plan << ",\n";
        f << "  \"materialize\": " << t_materialize << ",\n";
        f << "  \"eval_min\": " << eval_min << ",\n";
        f << "  \"eval_median\": " << eval_median << ",\n";
        f << "  \"eval_all\": [";
        for (size_t i = 0; i < eval_ns.size(); ++i) {
            if (i) f << ", ";
            f << eval_ns[i];
        }
        f << "],\n";
        f << "  \"points\": " << total << ",\n";
        f << "  \"tape_slots\": " << plan.tape.size() << "\n";
        f << "}\n";
    }

    std::fprintf(stderr, "bench_dump: points=%llu tape=%zu parse=%llu crmake=%llu plan=%llu mat=%llu eval_min=%llu\n",
                 (unsigned long long)total, plan.tape.size(),
                 (unsigned long long)t_parse, (unsigned long long)t_crmake,
                 (unsigned long long)t_plan, (unsigned long long)t_materialize,
                 (unsigned long long)eval_min);
    return 0;
}

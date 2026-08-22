/* cmcr_dump.c -- benchmarking driver for MCR_1999.

   CLI:
     cmcr_dump <outdir> <repeats> "<expr_src>" <nvars>
               [<var_name> <start> <step> <length>]...

   <length> is the number of grid points along that axis (contract convention).
   The driver converts to StepNum = length - 1 internally.

   Writes:
     <outdir>/values.f64    -- raw little-endian doubles, one per grid point
     <outdir>/timings.json  -- {parse, prep, eval_min, eval_median, eval_all} in ns
*/

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "core.h"

static long long ns_diff(struct timespec a, struct timespec b)
{
    return (long long)(b.tv_sec - a.tv_sec) * 1000000000LL
         + (long long)(b.tv_nsec - a.tv_nsec);
}

static int ll_cmp(const void* a, const void* b)
{
    long long x = *(const long long*)a, y = *(const long long*)b;
    return (x > y) - (x < y);
}

int main(int argc, char* argv[])
{
    if (argc < 5) {
        fprintf(stderr, "usage: %s <outdir> <repeats> <expr> <nvars> [name start step length]...\n", argv[0]);
        return 2;
    }

    const char* outdir  = argv[1];
    int         repeats = atoi(argv[2]);
    char*       expr    = argv[3];
    int         nvars   = atoi(argv[4]);

    if (repeats < 1) { fprintf(stderr, "repeats must be >= 1\n"); return 2; }
    if (argc != 5 + 4 * nvars) {
        fprintf(stderr, "expected %d var-args, got %d\n", 4 * nvars, argc - 5);
        return 2;
    }

    /* Reset globals & registry before any registration. */
    Error = 0;
    Count = 0;
    Res_Index = 0;
    Index = 0;

    long total_points = 1;
    for (int i = 0; i < nvars; i++) {
        Variable v;
        const char* nm = argv[5 + 4*i + 0];
        v.Name    = nm[0];
        v.Start   = atof(argv[5 + 4*i + 1]);
        v.Step    = atof(argv[5 + 4*i + 2]);
        int length = atoi(argv[5 + 4*i + 3]);
        if (length < 1) { fprintf(stderr, "length must be >= 1\n"); return 2; }
        v.StepNum = length - 1;   /* MCR convention: StepNum+1 points inclusive */
        RegisterVariable(v);
        total_points *= (long)length;
    }

    struct timespec t1, t2;

    /* Parse. */
    Error = 0; Count = 0; Res_Index = 0;
    clock_gettime(CLOCK_MONOTONIC, &t1);
    CR* cr = Analyse(expr);
    clock_gettime(CLOCK_MONOTONIC, &t2);
    long long t_parse = ns_diff(t1, t2);
    if (Error || !cr) {
        fprintf(stderr, "Analyse failed (Error=%d)\n", Error);
        return 3;
    }

    /* Prepare. */
    clock_gettime(CLOCK_MONOTONIC, &t1);
    int ok = Prepare(cr);
    clock_gettime(CLOCK_MONOTONIC, &t2);
    long long t_prep = ns_diff(t1, t2);
    if (!ok) {
        fprintf(stderr, "Prepare failed\n");
        return 4;
    }

    double* result = (double*)malloc((size_t)total_points * sizeof(double));
    if (!result) { fprintf(stderr, "OOM: %ld doubles\n", total_points); return 5; }

    /* Warmup: one discard eval on a fresh copy so subsequent Prepare/state
       is stable. EvalCR needs a Prepare'd CR per call; work on a copy each
       time to keep semantics consistent. */
    {
        CR* copy = CopyCR(cr);
        Prepare(copy);
        Res_Index = 0;
        EvalCR(copy, 0, result);
        DestroyCR(copy);
    }

    long long* samples = (long long*)malloc(sizeof(long long) * repeats);
    if (!samples) { fprintf(stderr, "OOM samples\n"); return 5; }

    for (int r = 0; r < repeats; r++) {
        CR* copy = CopyCR(cr);
        Prepare(copy);
        Res_Index = 0;
        clock_gettime(CLOCK_MONOTONIC, &t1);
        EvalCR(copy, 0, result);
        clock_gettime(CLOCK_MONOTONIC, &t2);
        samples[r] = ns_diff(t1, t2);
        DestroyCR(copy);
    }

    /* Write values.f64 (row-major, outer = first-registered var, matches contract). */
    {
        char path[4096];
        snprintf(path, sizeof(path), "%s/values.f64", outdir);
        FILE* f = fopen(path, "wb");
        if (!f) { fprintf(stderr, "cannot open %s\n", path); return 6; }
        size_t wrote = fwrite(result, sizeof(double), (size_t)total_points, f);
        if (wrote != (size_t)total_points) {
            fprintf(stderr, "short write: %zu/%ld\n", wrote, total_points);
            fclose(f);
            return 6;
        }
        fclose(f);
    }

    /* Compute eval_min / eval_median. */
    long long* sorted = (long long*)malloc(sizeof(long long) * repeats);
    memcpy(sorted, samples, sizeof(long long) * repeats);
    qsort(sorted, repeats, sizeof(long long), ll_cmp);
    long long eval_min = sorted[0];
    long long eval_median;
    if (repeats & 1) eval_median = sorted[repeats/2];
    else             eval_median = (sorted[repeats/2 - 1] + sorted[repeats/2]) / 2;

    /* Write timings.json. */
    {
        char path[4096];
        snprintf(path, sizeof(path), "%s/timings.json", outdir);
        FILE* f = fopen(path, "w");
        if (!f) { fprintf(stderr, "cannot open %s\n", path); return 6; }
        fprintf(f, "{\n");
        fprintf(f, "  \"parse\": %lld,\n", t_parse);
        fprintf(f, "  \"prep\": %lld,\n", t_prep);
        fprintf(f, "  \"eval_min\": %lld,\n", eval_min);
        fprintf(f, "  \"eval_median\": %lld,\n", eval_median);
        fprintf(f, "  \"eval_all\": [");
        for (int r = 0; r < repeats; r++) {
            fprintf(f, "%s%lld", (r ? ", " : ""), samples[r]);
        }
        fprintf(f, "]\n");
        fprintf(f, "}\n");
        fclose(f);
    }

    free(sorted);
    free(samples);
    free(result);
    DestroyCR(cr);
    return 0;
}

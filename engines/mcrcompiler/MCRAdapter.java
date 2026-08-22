import mcrcompiler.MCR;
import mcrcompiler.CRNum;
import mcrcompiler.CRNumInterval;
import net.sourceforge.interval.ia_math.RealInterval;

import java.io.DataOutputStream;
import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.reflect.Array;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * MCRAdapter <outdir> <backend byte|java> <type double|interval> <repeats>
 *            "<expr_src>" <nvars> [<name> <start> <step> <length>]...
 *
 * Output files:
 *   double   type -> values.f64
 *   interval type -> values.f64 (midpoints), values_lo.f64, values_hi.f64
 *   always        -> timings.json
 *
 * MCR.java uses `==` (identity) to compare `lang` / `type` to string literals,
 * so we pass exact literals (`"byte"|"java"`, `"double"|"interval"`).
 */
public class MCRAdapter {

    public static void main(String[] args) throws Exception {
        if (args.length < 6) {
            System.err.println("usage: MCRAdapter <outdir> <byte|java> <double|interval> " +
                               "<repeats> \"<expr>\" <nvars> [<name> <start> <step> <length>]...");
            System.exit(2);
        }
        String outdir  = args[0];
        String backend = args[1];
        String typeArg = args[2];
        int    repeats = Integer.parseInt(args[3]);
        String expr    = args[4];
        int    nvars   = Integer.parseInt(args[5]);
        if (args.length != 6 + 4 * nvars) {
            System.err.println("expected " + (6 + 4 * nvars) + " args, got " + args.length);
            System.exit(2);
        }

        StringBuilder varSpec = new StringBuilder();
        int[] shape = new int[nvars];
        for (int i = 0; i < nvars; i++) {
            String name   = args[6 + 4*i];
            String start  = args[6 + 4*i + 1];
            String step   = args[6 + 4*i + 2];
            String length = args[6 + 4*i + 3];
            shape[i] = Integer.parseInt(length);
            if (i > 0) varSpec.append(' ');
            varSpec.append(name).append(',')
                   .append(start).append(',')
                   .append(step).append(',')
                   .append(length);
        }

        String lang = backend.equals("java") ? "java" : "byte";
        // Normalize type. MCR.java: "double" and "bigint" are the only recognized
        // literals; anything else lands in the CRNumInterval branch. We pass
        // the literal "interval" so the type string in meta is meaningful.
        boolean intervalMode = typeArg.equalsIgnoreCase("interval");
        String type = intervalMode ? "interval" : "double";

        // -------- BUILD --------
        long tb0 = System.nanoTime();
        MCR obj = new MCR(expr, varSpec.toString(), lang, type);
        long tb1 = System.nanoTime();
        long build_ns = tb1 - tb0;

        // -------- WARMUP --------
        obj.eval();

        // -------- TIMED LOOP --------
        long[] evals = new long[repeats];
        for (int r = 0; r < repeats; r++) {
            long t0 = System.nanoTime();
            obj.eval();
            long t1 = System.nanoTime();
            evals[r] = t1 - t0;
        }

        // -------- EXTRACT RESULTS --------
        int dim = obj.getDimension();
        if (dim == 0) dim = nvars;
        int total = 1; for (int s : shape) total *= s;

        if (intervalMode) {
            double[] lo = new double[total];
            double[] hi = new double[total];
            extractInterval(obj, dim, lo, hi);
            double[] mid = new double[total];
            for (int i = 0; i < total; i++) mid[i] = 0.5 * (lo[i] + hi[i]);
            writeF64(outdir + "/values.f64",    mid);
            writeF64(outdir + "/values_lo.f64", lo);
            writeF64(outdir + "/values_hi.f64", hi);
        } else {
            double[] flat = extractDouble(obj, dim, shape);
            writeF64(outdir + "/values.f64", flat);
        }

        // -------- WRITE timings.json --------
        StringBuilder tj = new StringBuilder();
        tj.append("{\n");
        tj.append("  \"build\": ").append(build_ns).append(",\n");
        long minE = evals[0];
        long[] sorted = evals.clone();
        Arrays.sort(sorted);
        long median = sorted[sorted.length / 2];
        for (long v : evals) if (v < minE) minE = v;
        tj.append("  \"eval_min\": ").append(minE).append(",\n");
        tj.append("  \"eval_median\": ").append(median).append(",\n");
        tj.append("  \"eval_all\": [");
        for (int i = 0; i < evals.length; i++) {
            if (i > 0) tj.append(", ");
            tj.append(evals[i]);
        }
        tj.append("],\n");
        tj.append("  \"meta_stage_timings_ns\": {\n");
        tj.append("    \"build_wall_ns\": ").append(build_ns).append(",\n");
        tj.append("    \"mcr_buildTime\": ").append(jsonStr(obj.buildTime())).append(",\n");
        tj.append("    \"mcr_evalTime\": ").append(jsonStr(obj.evalTime())).append("\n");
        tj.append("  },\n");
        tj.append("  \"type\": ").append(jsonStr(type)).append(",\n");
        tj.append("  \"interval\": ").append(intervalMode).append(",\n");
        tj.append("  \"dimension\": ").append(dim).append(",\n");
        tj.append("  \"n_values\": ").append(total).append("\n");
        tj.append("}\n");
        try (PrintWriter pw = new PrintWriter(new FileWriter(outdir + "/timings.json"))) {
            pw.print(tj);
        }
    }

    private static String jsonStr(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static void writeF64(String path, double[] arr) throws Exception {
        try (DataOutputStream dos = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(path)))) {
            ByteBuffer bb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
            for (double d : arr) {
                bb.clear();
                bb.putDouble(d);
                dos.write(bb.array());
            }
        }
    }

    // ---- double-valued extraction (resd*) ----

    private static double[] extractDouble(MCR obj, int dim, int[] shape) {
        int total = 1;
        for (int s : shape) total *= s;
        double[] out = new double[total];
        Object root;
        switch (dim) {
            case 1: root = obj.resd1; break;
            case 2: root = obj.resd2; break;
            case 3: root = obj.resd3; break;
            case 4: root = obj.resd4; break;
            case 5: root = obj.resd5; break;
            case 6: root = obj.resd6; break;
            default: throw new RuntimeException("unsupported dim: " + dim);
        }
        int[] idx = new int[]{0};
        flattenDoubleRec(root, 0, dim, out, idx);
        if (idx[0] != total) {
            throw new RuntimeException("flatten count mismatch: wrote " + idx[0] +
                                       " expected " + total);
        }
        return out;
    }

    private static void flattenDoubleRec(Object arr, int axis, int dim, double[] out, int[] idx) {
        if (axis == dim - 1) {
            double[] leaf = (double[]) arr;
            for (int i = 0; i < leaf.length; i++) out[idx[0]++] = leaf[i];
        } else {
            int n = Array.getLength(arr);
            for (int i = 0; i < n; i++) {
                flattenDoubleRec(Array.get(arr, i), axis + 1, dim, out, idx);
            }
        }
    }

    // ---- interval-valued extraction (rescr*) ----

    private static void extractInterval(MCR obj, int dim, double[] lo, double[] hi) {
        Object root;
        switch (dim) {
            case 1: root = obj.rescr1; break;
            case 2: root = obj.rescr2; break;
            case 3: root = obj.rescr3; break;
            case 4: root = obj.rescr4; break;
            case 5: root = obj.rescr5; break;
            case 6: root = obj.rescr6; break;
            default: throw new RuntimeException("unsupported dim: " + dim);
        }
        if (root == null) {
            throw new RuntimeException("interval extraction: rescr" + dim + " is null "
                + "(engine did not populate CRNum results — is type='interval' actually active?)");
        }
        int[] idx = new int[]{0};
        flattenIntervalRec(root, 0, dim, lo, hi, idx);
    }

    private static void flattenIntervalRec(Object arr, int axis, int dim,
                                           double[] lo, double[] hi, int[] idx) {
        if (axis == dim - 1) {
            CRNum[] leaf = (CRNum[]) arr;
            for (int i = 0; i < leaf.length; i++) {
                RealInterval iv = ((CRNumInterval) leaf[i]).intervalValue();
                lo[idx[0]] = iv.lo();
                hi[idx[0]] = iv.hi();
                idx[0]++;
            }
        } else {
            int n = Array.getLength(arr);
            for (int i = 0; i < n; i++) {
                flattenIntervalRec(Array.get(arr, i), axis + 1, dim, lo, hi, idx);
            }
        }
    }
}

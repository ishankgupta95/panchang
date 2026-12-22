package io.github.ishankgupta95.panchang.testing;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import java.util.function.DoubleUnaryOperator;

/** {@code INPUTS} of {@code parity/javascript.src.ts}. */
public final class JavascriptInputs {
    private JavascriptInputs() {
    }

    public static double[] of(String name, int samples) {
        return switch (name) {
            case "bits" -> bits(samples);
            case "degrees" -> uniform(0x7e02, 360, samples, x -> x);
            case "thousandths" -> uniform(0x7e03, 1e7, samples, x -> JsNum.round(x) / 1000);
            case "sixteenths" -> uniform(0x7e04, 1e5, samples, x -> JsNum.round(x) / 16);
            case "large" -> uniform(0x7e05, 1, samples, x -> Math.floor(x * x * x * x * x * 1e23));
            case "powersOfTwo" -> powersOfTwo();
            default -> throw new IllegalArgumentException("no input " + name);
        };
    }

    private static double[] uniform(int seed, double range, int samples, DoubleUnaryOperator f) {
        Uniform uniform = new Uniform(seed, range);
        double[] out = new double[samples];
        for (int i = 0; i < samples; i++) {
            out[i] = f.applyAsDouble(uniform.next());
        }
        return out;
    }

    private static double[] bits(int samples) {
        Uniform draws = new Uniform(0x7e01, 1);
        double[] out = new double[samples];
        for (int i = 0; i < samples;) {
            long high = draws.draw();
            double x = Double.longBitsToDouble(high << 32 | draws.draw());
            if (Double.isFinite(x)) {
                out[i++] = x;
            }
        }
        return out;
    }

    private static double[] powersOfTwo() {
        double[] out = new double[3 * 2098];
        int i = 0;
        for (int e = -1074; e <= 1023; e++) {
            long bits = e < -1022 ? 1L << e + 1074 : (long) (e + 1023) << 52;
            for (long neighbour = bits - 1; neighbour <= bits + 1; neighbour++) {
                out[i++] = Double.longBitsToDouble(neighbour);
            }
        }
        return out;
    }
}

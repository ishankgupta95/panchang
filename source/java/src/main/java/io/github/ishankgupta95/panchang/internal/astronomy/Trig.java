package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;

/**
 * Deliberately not {@code Math.sin} and {@code Math.cos}, which are not specified to be correctly rounded and so differ
 * between platforms: a tithi boundary root-found on them would come out differently on each. Less exact than
 * {@code OwnMath} (6e-12) but faster, for the series' hundreds of terms.
 */
public final class Trig {
    /** π as three ≤29-bit doubles; the 53-bit truncation of {@code Math.PI} is the error this avoids. */
    private static final double PI_1 = 3.141592651605606;
    private static final double PI_2 = 1.9841871617964912e-9;
    private static final double PI_3 = -2.4354103367885187e-18;

    private static final double INVERSE_PI = 1 / Math.PI;

    private Trig() {
    }

    /** Valid for |x| below ~10⁵, the range these series produce. */
    public static double sin(double x) {
        double q = JsNum.round(x * INVERSE_PI);
        double r = ((x - q * PI_1) - q * PI_2) - q * PI_3;
        double r2 = r * r;
        // With a fraction, because -1 / 6 on whole numbers is 0.
        double p = r * (1 + r2 * (-1.0 / 6 + r2 * (1.0 / 120 + r2 * (-1.0 / 5040
            + r2 * (1.0 / 362880 + r2 * (-1.0 / 39916800 + r2 * (1.0 / 6227020800.0
                - r2 / 1307674368000.0)))))));
        return ((long) q & 1) == 1 ? -p : p;
    }

    public static double cos(double x) {
        double q = JsNum.round(x * INVERSE_PI);
        double r = ((x - q * PI_1) - q * PI_2) - q * PI_3;
        double r2 = r * r;
        double p = 1 + r2 * (-1.0 / 2 + r2 * (1.0 / 24 + r2 * (-1.0 / 720 + r2 * (1.0 / 40320
            + r2 * (-1.0 / 3628800 + r2 * (1.0 / 479001600
                + r2 * (-1.0 / 87178291200.0 + r2 / 20922789888000.0)))))));
        return ((long) q & 1) == 1 ? -p : p;
    }
}

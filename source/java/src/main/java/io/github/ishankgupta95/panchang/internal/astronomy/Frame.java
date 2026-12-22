package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.series.NutationIau2000;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;

/**
 * VSOP87D is published of-date, so the solar path applies no precession; ELP's longitude is referred to the moving
 * ecliptic from a fixed J2000 origin.
 */
public final class Frame {
    public static final double ARCSEC_TO_RAD = Math.PI / 648000;
    private static final double TURN_ARCSEC = 1_296_000;

    /** Km per day; retardation is applied in days of TT. */
    public static final double KM_PER_LIGHT_DAY = 299_792.458 * 86_400;
    /** Km, IAU 2012 definition. */
    public static final double AU_KM = 149_597_870.7;

    /**
     * Arcseconds. Must equal the constant term of {@link #meanObliquityArcsec}, or the chain out of the J2000 ecliptic
     * and back leaves a spurious tilt.
     */
    private static final double EPS0_ARCSEC = 84381.406;

    private Frame() {
    }

    /** Arcseconds. IAU 2006 (Hilton et al. 2006); {@code t} in Julian centuries of TT. */
    public static double meanObliquityArcsec(double t) {
        return EPS0_ARCSEC
            + (-46.836769 + (-0.0001831 + (0.00200340 + (-0.000000576 + -0.0000000434 * t) * t) * t) * t) * t;
    }

    /**
     * Radians, IERS Conventions 2003, in the table 5.3a/5.3b column order {@code NUTATION_*_ARGS} indexes into. Reduced
     * modulo a turn <i>before</i> conversion: whole turns eat a double's digits.
     */
    private static double[] fundamentalArguments(double t) {
        return new double[] {
            ((485868.249036
                + (1717915923.2178 + (31.8792 + (0.051635 + -0.00024470 * t) * t) * t) * t)
                % TURN_ARCSEC) * ARCSEC_TO_RAD,
            ((1287104.79305
                + (129596581.0481 + (-0.5532 + (0.000136 + -0.00001149 * t) * t) * t) * t)
                % TURN_ARCSEC) * ARCSEC_TO_RAD,
            ((335779.526232
                + (1739527262.8478 + (-12.7512 + (-0.001037 + 0.00000417 * t) * t) * t) * t)
                % TURN_ARCSEC) * ARCSEC_TO_RAD,
            ((1072260.70369
                + (1602961601.2090 + (-6.3706 + (0.006593 + -0.00003169 * t) * t) * t) * t)
                % TURN_ARCSEC) * ARCSEC_TO_RAD,
            ((450160.398036
                + (-6962890.5431 + (7.4722 + (0.007702 + -0.00005939 * t) * t) * t) * t)
                % TURN_ARCSEC) * ARCSEC_TO_RAD,
            4.402608842 + 2608.7903141574 * t,
            3.176146697 + 1021.3285546211 * t,
            1.753470314 + 628.3075849991 * t,
            6.203480913 + 334.0612426700 * t,
            0.599546497 + 52.9690962641 * t,
            0.874016757 + 21.3299104960 * t,
            5.481293872 + 7.4781598567 * t,
            5.311886287 + 3.8133035638 * t,
            (0.02438175 + 0.00000538691 * t) * t
        };
    }

    /**
     * Arcseconds.
     *
     * @param dpsi in longitude
     * @param deps in obliquity
     */
    public record Nutation(double dpsi, double deps) {
    }

    private static final int MULTIPLE_COUNT = NutationIau2000.NUTATION_MAX_MULTIPLIER + 1;

    /**
     * {@code sin(k·aᵢ)} and {@code cos(k·aᵢ)} at {@code [argument * MULTIPLE_COUNT + |k|]}; only non-negative
     * {@code k} is stored.
     */
    private record Multiples(double[] sin, double[] cos) {
    }

    private static Multiples multipleTables(double[] arguments) {
        Multiples tables = new Multiples(new double[14 * MULTIPLE_COUNT], new double[14 * MULTIPLE_COUNT]);
        for (int a = 0; a < 14; a++) {
            int base = a * MULTIPLE_COUNT;
            double sin1 = Trig.sin(arguments[a]);
            double cos1 = Trig.cos(arguments[a]);
            tables.sin[base] = 0;
            tables.cos[base] = 1;
            double sinK = sin1;
            double cosK = cos1;
            for (int k = 1; k < MULTIPLE_COUNT; k++) {
                tables.sin[base + k] = sinK;
                tables.cos[base + k] = cosK;
                double nextSin = sinK * cos1 + cosK * sin1;
                cosK = cosK * cos1 - sinK * sin1;
                sinK = nextSin;
            }
        }
        return tables;
    }

    /** Arcseconds; every argument is an integer combination of the 14 fundamentals. */
    private static double sumNutation(double[] coefficients, byte[] multipliers, Multiples multiples, double t) {
        double total = 0;
        for (int i = 0, m = 0; i < coefficients.length; i += 3, m += 14) {
            double argSin = 0;
            double argCos = 1;
            for (int k = 0; k < 14; k++) {
                int multiplier = multipliers[m + k];
                if (multiplier == 0) {
                    continue;
                }
                int index = k * MULTIPLE_COUNT + Math.abs(multiplier);
                double termCos = multiples.cos[index];
                double termSin = multiplier < 0 ? -multiples.sin[index] : multiples.sin[index];
                double nextSin = argSin * termCos + argCos * termSin;
                argCos = argCos * termCos - argSin * termSin;
                argSin = nextSin;
            }
            double value = coefficients[i] * argSin + coefficients[i + 1] * argCos;
            total += coefficients[i + 2] == 0 ? value : value * t;
        }
        return total;
    }

    /**
     * Arcseconds, truncated IAU 2000A. Memoized on <i>exact</i> equality of {@code t} (never bucketed), so a result can
     * never depend on call order.
     */
    public static Nutation nutation(Ephemeris ephemeris, double t) {
        return ephemeris.nutation.get(t, Frame::nutationAt);
    }

    private static Nutation nutationAt(double t) {
        Multiples multiples = multipleTables(fundamentalArguments(t));
        return new Nutation(
            sumNutation(NutationIau2000.NUTATION_PSI, NutationIau2000.NUTATION_PSI_ARGS, multiples, t),
            sumNutation(NutationIau2000.NUTATION_EPS, NutationIau2000.NUTATION_EPS_ARGS, multiples, t));
    }

    // elp82b.f's closing precession matrix, verbatim from the subroutine.
    private static final double ELP_P0 = 0.10180391e-4;
    private static final double ELP_P1 = 0.47020439e-6;
    private static final double ELP_P2 = -0.5417367e-9;
    private static final double ELP_P3 = -0.2507948e-11;
    private static final double ELP_P4 = 0.463486e-14;
    private static final double ELP_Q0 = -0.113469002e-3;
    private static final double ELP_Q1 = 0.12372674e-6;
    private static final double ELP_Q2 = 0.1265417e-8;
    private static final double ELP_Q3 = -0.1371808e-11;
    private static final double ELP_Q4 = -0.320334e-14;

    /**
     * A pure rotation: the length of the result equals {@code dist}, so a longitude-only caller may pass any radius.
     *
     * @param lon radians from the inertial J2000 origin
     * @param t Julian centuries of TT
     */
    public static double[] elpToEclipticOfDate(double lon, double lat, double dist, double t) {
        double cl = dist * OwnMath.cos(lat);
        double x0 = cl * OwnMath.cos(lon);
        double y0 = cl * OwnMath.sin(lon);
        double z0 = dist * OwnMath.sin(lat);

        double pw = (ELP_P0 + (ELP_P1 + (ELP_P2 + (ELP_P3 + ELP_P4 * t) * t) * t) * t) * t;
        double qw = (ELP_Q0 + (ELP_Q1 + (ELP_Q2 + (ELP_Q3 + ELP_Q4 * t) * t) * t) * t) * t;
        double ra = 2 * Math.sqrt(1 - pw * pw - qw * qw);
        double pwqw = 2 * pw * qw;
        double pw2 = 1 - 2 * pw * pw;
        double qw2 = 1 - 2 * qw * qw;
        pw *= ra;
        qw *= ra;
        double x = pw2 * x0 + pwqw * y0 + pw * z0;
        double y = pwqw * x0 + qw2 * y0 - qw * z0;
        double z = -pw * x0 + qw * y0 + (pw2 + qw2 - 1) * z0;

        double c = OwnMath.cos(EPS0_ARCSEC * ARCSEC_TO_RAD);
        double s = OwnMath.sin(EPS0_ARCSEC * ARCSEC_TO_RAD);
        double ty = c * y - s * z;
        z = s * y + c * z;
        y = ty;

        double zeta = (2306.083227
            + (0.2988499 + (0.01801828 + (-0.000005971 + -0.0000003173 * t) * t) * t) * t) * t;
        double zA = (2306.077181
            + (1.0927348 + (0.01826837 + (-0.000028596 + -0.0000002904 * t) * t) * t) * t) * t;
        double theta = (2004.191903
            + (-0.4294934 + (-0.04182264 + (-0.000007089 + -0.0000001274 * t) * t) * t) * t) * t;

        c = OwnMath.cos(zeta * ARCSEC_TO_RAD);
        s = OwnMath.sin(zeta * ARCSEC_TO_RAD);
        double tx = c * x - s * y;
        y = s * x + c * y;
        x = tx;

        c = OwnMath.cos(theta * ARCSEC_TO_RAD);
        s = OwnMath.sin(theta * ARCSEC_TO_RAD);
        tx = c * x - s * z;
        z = s * x + c * z;
        x = tx;

        c = OwnMath.cos(zA * ARCSEC_TO_RAD);
        s = OwnMath.sin(zA * ARCSEC_TO_RAD);
        tx = c * x - s * y;
        y = s * x + c * y;
        x = tx;

        double eps = meanObliquityArcsec(t) * ARCSEC_TO_RAD;
        c = OwnMath.cos(eps);
        s = OwnMath.sin(eps);
        ty = c * y + s * z;
        z = -s * y + c * z;

        return new double[] {x, ty, z};
    }

    /** Arcseconds. VSOP dynamical frame → FK5, Bretagnon &amp; Francou (1988). */
    public static final double VSOP_TO_FK5_ARCSEC = -0.09033;
    public static final double VSOP_TO_FK5_LAT_ARCSEC = 0.03916;
}

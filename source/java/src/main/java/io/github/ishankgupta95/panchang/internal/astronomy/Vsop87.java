package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.series.Vsop87d;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;

/**
 * VSOP87D, mean ecliptic and equinox of date; angles radians, radii AU. A series is a stride-4
 * {@code A, B, C, power}, term {@code A · τ^power · cos(B + C·τ)}; τ is Julian millennia of TT, unrescaled so
 * {@code B} and {@code C} match the catalogue.
 */
public final class Vsop87 {
    private Vsop87() {
    }

    public enum VsopBody {
        EARTH(Vsop87d.EAR_L, Vsop87d.EAR_B, Vsop87d.EAR_R),
        MERCURY(Vsop87d.MER_L, Vsop87d.MER_B, Vsop87d.MER_R),
        VENUS(Vsop87d.VEN_L, Vsop87d.VEN_B, Vsop87d.VEN_R),
        MARS(Vsop87d.MAR_L, Vsop87d.MAR_B, Vsop87d.MAR_R),
        JUPITER(Vsop87d.JUP_L, Vsop87d.JUP_B, Vsop87d.JUP_R),
        SATURN(Vsop87d.SAT_L, Vsop87d.SAT_B, Vsop87d.SAT_R);

        private final double[] longitude;
        private final double[] latitude;
        private final double[] radius;

        VsopBody(double[] longitude, double[] latitude, double[] radius) {
            this.longitude = longitude;
            this.latitude = latitude;
            this.radius = radius;
        }
    }

    public static double evaluateVsop(double[] series, double tau) {
        double tau2 = tau * tau;
        double tau3 = tau2 * tau;
        double tau4 = tau3 * tau;
        double tau5 = tau4 * tau;
        double sum = 0;
        for (int i = 0; i < series.length; i += 4) {
            double value = series[i] * Trig.cos(series[i + 1] + series[i + 2] * tau);
            // No series goes past the fifth power.
            sum += switch ((int) series[i + 3]) {
                case 0 -> value;
                case 1 -> value * tau;
                case 2 -> value * tau2;
                case 3 -> value * tau3;
                case 4 -> value * tau4;
                default -> value * tau5;
            };
        }
        return sum;
    }

    public static double millennia(double ttDays) {
        return ttDays / 365250;
    }

    public static double heliocentricLongitude(VsopBody body, double ttDays) {
        return evaluateVsop(body.longitude, millennia(ttDays));
    }

    public static double heliocentricLatitude(VsopBody body, double ttDays) {
        return evaluateVsop(body.latitude, millennia(ttDays));
    }

    public static double heliocentricRadius(VsopBody body, double ttDays) {
        return evaluateVsop(body.radius, millennia(ttDays));
    }

    /** Four terms, for the Sun's light-time only. */
    public static double earthRadiusCoarse(double ttDays) {
        return evaluateVsop(Vsop87d.EAR_R_COARSE, millennia(ttDays));
    }

    public static double[] heliocentricRect(VsopBody body, double ttDays) {
        return rect(body.longitude, body.latitude, body.radius, millennia(ttDays));
    }

    private static double[] rect(double[] longitude, double[] latitude, double[] radius, double tau) {
        double lon = evaluateVsop(longitude, tau);
        double lat = evaluateVsop(latitude, tau);
        double r = evaluateVsop(radius, tau);
        double cosLat = r * OwnMath.cos(lat);
        return new double[] {cosLat * OwnMath.cos(lon), cosLat * OwnMath.sin(lon), r * OwnMath.sin(lat)};
    }

    /**
     * Reads {@code EAR_L_PRECISE} and {@code EAR_B_PRECISE}, not the coarser angles {@code Sun} takes; the two must not
     * be unified, since a planet's direction is {@code planet − Earth} and an Earth angle error is amplified by
     * {@code r_E / Δ}. The array is shared: do not write to it.
     */
    public static double[] earthRect(Ephemeris ephemeris, double ttDays) {
        return ephemeris.earth.get(ttDays,
            days -> rect(Vsop87d.EAR_L_PRECISE, Vsop87d.EAR_B_PRECISE, Vsop87d.EAR_R, millennia(days)));
    }
}

package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.series.Elp2000;

/**
 * ELP2000-82B in ELP's own frame (mean dynamical ecliptic of date, longitude from the inertial J2000 origin), which
 * {@code Frame} carries to the equinox of date; angles radians, distances km. Both loops call {@code Trig}, not
 * {@code Math.sin}, so results do not depend on the platform.
 */
public final class Elp {
    private static final double ARCSEC_TO_RAD = Math.PI / 648000;

    private Elp() {
    }

    private static double sumQuartic(double[] series, double t) {
        double sum = 0;
        for (int i = 0; i < series.length; i += 6) {
            double phase = series[i + 1]
                + t * (series[i + 2] + t * (series[i + 3] + t * (series[i + 4] + t * series[i + 5])));
            sum += series[i] * Trig.sin(phase);
        }
        return sum;
    }

    private static double sumLinear(double[] series, double t) {
        double t2 = t * t;
        double sum = 0;
        for (int i = 0; i < series.length; i += 4) {
            double value = series[i] * Trig.sin(series[i + 1] + t * series[i + 2]);
            double power = series[i + 3];
            sum += power == 0 ? value : power == 1 ? value * t : value * t2;
        }
        return sum;
    }

    /** The arcsecond periodic sum is added to W1, as {@code elp82b.f} does. */
    public static double moonElpLongitude(double t) {
        double periodic = sumQuartic(Elp2000.MOON_LONGITUDE_QUARTIC, t) + sumLinear(Elp2000.MOON_LONGITUDE_LINEAR, t);
        double[] w = Elp2000.MOON_MEAN_LONGITUDE;
        return periodic * ARCSEC_TO_RAD + w[0] + t * (w[1] + t * (w[2] + t * (w[3] + t * w[4])));
    }

    public static double moonElpLatitude(double t) {
        return (sumQuartic(Elp2000.MOON_LATITUDE_QUARTIC, t) + sumLinear(Elp2000.MOON_LATITUDE_LINEAR, t))
            * ARCSEC_TO_RAD;
    }

    /** Enough for the frame rotation only. */
    public static double moonElpLatitudeCoarse(double t) {
        return (sumQuartic(Elp2000.MOON_LATITUDE_COARSE_QUARTIC, t)
            + sumLinear(Elp2000.MOON_LATITUDE_COARSE_LINEAR, t)) * ARCSEC_TO_RAD;
    }

    public static double moonElpDistance(double t) {
        return sumQuartic(Elp2000.MOON_DISTANCE_QUARTIC, t) + sumLinear(Elp2000.MOON_DISTANCE_LINEAR, t);
    }

    public static double moonElpDistanceTrack(double t) {
        return sumQuartic(Elp2000.MOON_DISTANCE_TRACK_QUARTIC, t) + sumLinear(Elp2000.MOON_DISTANCE_TRACK_LINEAR, t);
    }

    /** Enough for the light-time retardation only. */
    public static double moonElpDistanceCoarse(double t) {
        return sumQuartic(Elp2000.MOON_DISTANCE_COARSE_QUARTIC, t)
            + sumLinear(Elp2000.MOON_DISTANCE_COARSE_LINEAR, t);
    }
}

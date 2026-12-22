package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Frame.Nutation;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;

public final class Topocentric {
    private static final double DEG_TO_RAD = Math.PI / 180;
    private static final double RAD_TO_DEG = 180 / Math.PI;

    public static final double EARTH_EQUATORIAL_RADIUS_KM = 6378.1366;
    /** Polar / equatorial radius ratio, WGS84. */
    private static final double EARTH_FLATTENING = 0.996647180302104;
    public static final double EARTH_FLATTENING_SQUARED = EARTH_FLATTENING * EARTH_FLATTENING;

    public static final double SUN_RADIUS_AU = 695700.0 / Frame.AU_KM;
    public static final double MOON_RADIUS_KM = 1738.1;

    /** 34′ is the almanac convention that <i>defines</i> rise and set, not a measurement. */
    public static final double REFRACTION_NEAR_HORIZON_DEG = 34.0 / 60;

    private Topocentric() {
    }

    /** {@code utDays} drives rotation (UT1), {@code ttDays} precession (TT). */
    public static double gastDegrees(Ephemeris ephemeris, double ttDays, double utDays) {
        double theta = 360 * (((0.7790572732640 + 0.00273781191135448 * utDays) % 1 + (utDays % 1)) % 1);

        double t = ttDays / 36525;
        Nutation nutation = Frame.nutation(ephemeris, t);
        double trueObliquity = (Frame.meanObliquityArcsec(t) + nutation.deps()) * Frame.ARCSEC_TO_RAD;
        double eqeq = nutation.dpsi() * OwnMath.cos(trueObliquity);
        double precession = 0.014506
            + (4612.156534 + (1.3915817 + (-0.00000044 + (-0.000029956 + -0.0000000368 * t) * t) * t) * t) * t;

        double gast = (theta + (eqeq + precession) / 3600) % 360;
        return gast < 0 ? gast + 360 : gast;
    }

    /** AU, equatorial of date; {@code latitudeDeg} is geodetic. */
    public static double[] observerVector(double latitudeDeg, double longitudeDeg, double elevationM, double gastDeg) {
        double phi = latitudeDeg * DEG_TO_RAD;
        double sinPhi = OwnMath.sin(phi);
        double cosPhi = OwnMath.cos(phi);
        double c = 1 / OwnMath.hypot(cosPhi, EARTH_FLATTENING * sinPhi, 0);
        double s = EARTH_FLATTENING_SQUARED * c;
        double heightKm = elevationM / 1000;
        double ach = EARTH_EQUATORIAL_RADIUS_KM * c + heightKm;
        double ash = EARTH_EQUATORIAL_RADIUS_KM * s + heightKm;
        double local = (gastDeg + longitudeDeg) * DEG_TO_RAD;
        return new double[] {
            (ach * cosPhi * OwnMath.cos(local)) / Frame.AU_KM,
            (ach * cosPhi * OwnMath.sin(local)) / Frame.AU_KM,
            (ash * sinPhi) / Frame.AU_KM
        };
    }

    public static double[] eclipticToEquatorial(
        Ephemeris ephemeris, double lonDeg, double latDeg, double distance, double t) {
        double eps = (Frame.meanObliquityArcsec(t) + Frame.nutation(ephemeris, t).deps()) * Frame.ARCSEC_TO_RAD;
        double lon = lonDeg * DEG_TO_RAD;
        double lat = latDeg * DEG_TO_RAD;
        double cosLat = OwnMath.cos(lat);
        double x = distance * cosLat * OwnMath.cos(lon);
        double y = distance * cosLat * OwnMath.sin(lon);
        double z = distance * OwnMath.sin(lat);
        double cosEps = OwnMath.cos(eps);
        double sinEps = OwnMath.sin(eps);
        return new double[] {x, cosEps * y - sinEps * z, sinEps * y + cosEps * z};
    }

    /** Unrefracted, degrees; {@code vec} must already be topocentric. */
    public static double altitudeDegrees(double[] vec, double latitudeDeg, double longitudeDeg, double gastDeg) {
        double phi = latitudeDeg * DEG_TO_RAD;
        double local = (gastDeg + longitudeDeg) * DEG_TO_RAD;
        double cosPhi = OwnMath.cos(phi);
        double zx = cosPhi * OwnMath.cos(local);
        double zy = cosPhi * OwnMath.sin(local);
        double zz = OwnMath.sin(phi);
        double length = OwnMath.hypot(vec[0], vec[1], vec[2]);
        if (length == 0) {
            return 0;
        }
        double dot = (vec[0] * zx + vec[1] * zy + vec[2] * zz) / length;
        return OwnMath.asin(Math.max(-1, Math.min(1, dot))) * RAD_TO_DEG;
    }

    public static double greenwichApparentSiderealDegrees(Ephemeris ephemeris, long ms) {
        return gastDegrees(ephemeris, DeltaT.ttDaysSinceJ2000(ms), utDays(ms));
    }

    /** Days of UTC since 2000-01-01 12:00. */
    static double utDays(long ms) {
        return (ms - DeltaT.J2000_MS) / 86_400_000;
    }

    /**
     * Mean obliquity plus nutation: the ecliptic's tilt to the equator {@link #greenwichApparentSiderealDegrees} refers
     * to.
     */
    public static double trueObliquityRadians(Ephemeris ephemeris, long ms) {
        double t = DeltaT.ttDaysSinceJ2000(ms) / 36525;
        return (Frame.meanObliquityArcsec(t) + Frame.nutation(ephemeris, t).deps()) * Frame.ARCSEC_TO_RAD;
    }

    /**
     * Saemundsson refraction, degrees (Meeus ch. 16). The −1° clamp guards a pole near −5.11°; the fade below it keeps
     * refraction monotonic, as the rise/set search needs.
     */
    public static double refractionDegrees(double geometricAltitudeDeg) {
        if (geometricAltitudeDeg < -90 || geometricAltitudeDeg > 90) {
            return 0;
        }
        double clamped = Math.max(geometricAltitudeDeg, -1);
        double refraction = 1.02 / OwnMath.tan((clamped + 10.3 / (clamped + 5.11)) * DEG_TO_RAD) / 60;
        if (geometricAltitudeDeg < -1) {
            refraction *= (geometricAltitudeDeg + 90) / 89;
        }
        return refraction;
    }
}

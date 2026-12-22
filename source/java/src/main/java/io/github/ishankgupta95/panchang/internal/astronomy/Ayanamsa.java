package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;

public final class Ayanamsa {
    private Ayanamsa() {
    }

    /**
     * Precession offset in degrees, subtracted from a tropical longitude to get the sidereal one. {@code INVALID_DATE}
     * past the range of JavaScript's {@code Date}.
     */
    public static double computeAyanamsa(long ms, AyanamsaType type) {
        Validation.validateDate(ms, Years.ANY);
        double t = julianCenturiesFromJ2000(ms);
        return switch (type) {
            case LAHIRI -> lahiriAyanamsa(t);
            case RAMAN -> ramanAyanamsa(t);
            case KRISHNAMURTI -> kpAyanamsa(t);
            case TRUE_CHITRA -> trueChitraAyanamsa(t);
            case THIRUKANITHAM -> thirukanithamAyanamsa(t);
        };
    }

    /**
     * Solved from the reference almanac's published ayanamsa across 1950-2050; the literature figure is 38″ smaller.
     */
    private static final double LAHIRI_J2000_DEG = 23.863801;

    /** IAU general precession in longitude, arcsec, {@code t} in Julian centuries from J2000. */
    private static double precessionArcsec(double t) {
        return 5029.0966 * t + 1.112 * t * t - 0.000006 * t * t * t;
    }

    /**
     * Offset from Lahiri. From Swiss Ephemeris {@code SE_SIDM_KRISHNAMURTI}: the same epoch and precession as Raman's,
     * 1.349449° larger.
     */
    private static final double KP_OFFSET = -0.103561;

    /** Offset from Lahiri. Unverified: no outside source for this offset is known. */
    private static final double THIRUKANITHAM_OFFSET = 0.018456;

    /**
     * Offset from Lahiri. Solved from Swiss Ephemeris {@code SE_SIDM_RAMAN} with nutation removed; the literature value
     * is 3.6′ smaller and wrong.
     */
    private static final double RAMAN_OFFSET = -1.453010;

    /**
     * Mean longitude of date of Spica (Chitra) minus 180°, so the star stays at 0° Tula. Fitted to its Hipparcos place
     * and proper motion, within 0.002″ from 1900 to 2100; no nutation or aberration, like the other systems.
     */
    private static double trueChitraAyanamsa(double t) {
        return 23.841357 + (5024.5239 * t + 1.107 * t * t) / 3600;
    }

    private static double thirukanithamAyanamsa(double t) {
        return LAHIRI_J2000_DEG + THIRUKANITHAM_OFFSET + precessionArcsec(t) / 3600;
    }

    private static double lahiriAyanamsa(double t) {
        return LAHIRI_J2000_DEG + precessionArcsec(t) / 3600;
    }

    private static double ramanAyanamsa(double t) {
        return LAHIRI_J2000_DEG + RAMAN_OFFSET + precessionArcsec(t) / 3600;
    }

    private static double kpAyanamsa(double t) {
        return LAHIRI_J2000_DEG + KP_OFFSET + precessionArcsec(t) / 3600;
    }

    private static double julianCenturiesFromJ2000(long ms) {
        double jd = dateToJulianDay(ms);
        return (jd - 2451545.0) / 36525.0;
    }

    public static double dateToJulianDay(long ms) {
        return ms / 86_400_000.0 + 2440587.5;
    }
}

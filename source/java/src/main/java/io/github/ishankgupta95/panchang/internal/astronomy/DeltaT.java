package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;

/**
 * ΔT = TT − UT, from Espenak &amp; Meeus, <i>Five Millennium Canon of Solar Eclipses</i> (NASA/TP-2006-214141),
 * Section 4, whose post-2005 branches Earth has since outrun; measured leap seconds take over wherever they exist.
 */
public final class DeltaT {
    private static final double DAYS_PER_TROPICAL_YEAR = 365.24217;

    private static final double J2000_JD = 2451545.0;

    /** 2000-01-01 12:00 UTC. A double, so that no instant overflows when it is taken away. */
    static final double J2000_MS = 946_728_000_000.0;

    private DeltaT() {
    }

    /**
     * ΔT in seconds for a decimal year (2025.5 = mid-2025); each branch keeps the source's own centering constant.
     */
    public static double deltaTSecondsForYear(double y) {
        if (y < -500) {
            double u = (y - 1820) / 100;
            return -20 + 32 * u * u;
        }
        if (y < 500) {
            double u = y / 100;
            return 10583.6 - 1014.41 * u + 33.78311 * (u * u) - 5.952053 * (u * u * u)
                - 0.1798452 * (u * u * u * u) + 0.022174192 * (u * u * u * u * u)
                + 0.0090316521 * (u * u * u * u * u * u);
        }
        if (y < 1600) {
            double u = (y - 1000) / 100;
            return 1574.2 - 556.01 * u + 71.23472 * (u * u) + 0.319781 * (u * u * u)
                - 0.8503463 * (u * u * u * u) - 0.005050998 * (u * u * u * u * u)
                + 0.0083572073 * (u * u * u * u * u * u);
        }
        if (y < 1700) {
            double t = y - 1600;
            return 120 - 0.9808 * t - 0.01532 * (t * t) + (t * t * t) / 7129;
        }
        if (y < 1800) {
            double t = y - 1700;
            return 8.83 + 0.1603 * t - 0.0059285 * (t * t) + 0.00013336 * (t * t * t)
                - (t * t * t * t) / 1174000;
        }
        if (y < 1860) {
            double t = y - 1800;
            return 13.72 - 0.332447 * t + 0.0068612 * (t * t) + 0.0041116 * (t * t * t)
                - 0.00037436 * (t * t * t * t) + 0.0000121272 * (t * t * t * t * t)
                - 0.0000001699 * (t * t * t * t * t * t) + 0.000000000875 * (t * t * t * t * t * t * t);
        }
        if (y < 1900) {
            double t = y - 1860;
            return 7.62 + 0.5737 * t - 0.251754 * (t * t) + 0.01680668 * (t * t * t)
                - 0.0004473624 * (t * t * t * t) + (t * t * t * t * t) / 233174;
        }
        if (y < 1920) {
            double t = y - 1900;
            return -2.79 + 1.494119 * t - 0.0598939 * (t * t) + 0.0061966 * (t * t * t)
                - 0.000197 * (t * t * t * t);
        }
        if (y < 1941) {
            double t = y - 1920;
            return 21.20 + 0.84493 * t - 0.076100 * (t * t) + 0.0020936 * (t * t * t);
        }
        if (y < 1961) {
            double t = y - 1950;
            return 29.07 + 0.407 * t - (t * t) / 233 + (t * t * t) / 2547;
        }
        if (y < 1986) {
            double t = y - 1975;
            return 45.45 + 1.067 * t - (t * t) / 260 - (t * t * t) / 718;
        }
        if (y < 2005) {
            double t = y - 2000;
            return 63.86 + 0.3345 * t - 0.060374 * (t * t) + 0.0017275 * (t * t * t)
                + 0.000651814 * (t * t * t * t) + 0.00002373599 * (t * t * t * t * t);
        }
        if (y < 2050) {
            double t = y - 2000;
            return 62.92 + 0.32217 * t + 0.005589 * (t * t);
        }
        if (y < 2150) {
            double u = (y - 1820) / 100;
            return -20 + 32 * u * u - 0.5628 * (2150 - y);
        }
        double u = (y - 1820) / 100;
        return -20 + 32 * u * u;
    }

    /**
     * The decimal year uses mean-tropical-year days, not Espenak's {@code (month − 0.5)/12}; they differ far below the
     * model's own error.
     */
    public static double deltaTSeconds(long ms) {
        if (ms >= LEAP_SECOND_EPOCH_MS && ms <= OBSERVED_THROUGH_MS) {
            return TT_MINUS_TAI + taiMinusUtc(ms);
        }
        double model = deltaTSecondsForYear(decimalYear(ms));
        return ms < LEAP_SECOND_EPOCH_MS ? model : model + OBSERVED_MINUS_MODEL_AT_HANDOFF;
    }

    private static double decimalYear(long ms) {
        double utDays = (ms - J2000_MS) / 86_400_000;
        return 2000 + (utDays - 14) / DAYS_PER_TROPICAL_YEAR;
    }

    /** TAI − UTC as {@code {UTC epoch ms, seconds}}: the complete IERS leap-second list from 1972-01-01. */
    private static final long[][] TAI_MINUS_UTC = {
        {JsDate.utcMs(1972, 0, 1), 10},
        {JsDate.utcMs(1972, 6, 1), 11},
        {JsDate.utcMs(1973, 0, 1), 12},
        {JsDate.utcMs(1974, 0, 1), 13},
        {JsDate.utcMs(1975, 0, 1), 14},
        {JsDate.utcMs(1976, 0, 1), 15},
        {JsDate.utcMs(1977, 0, 1), 16},
        {JsDate.utcMs(1978, 0, 1), 17},
        {JsDate.utcMs(1979, 0, 1), 18},
        {JsDate.utcMs(1980, 0, 1), 19},
        {JsDate.utcMs(1981, 6, 1), 20},
        {JsDate.utcMs(1982, 6, 1), 21},
        {JsDate.utcMs(1983, 6, 1), 22},
        {JsDate.utcMs(1985, 6, 1), 23},
        {JsDate.utcMs(1988, 0, 1), 24},
        {JsDate.utcMs(1990, 0, 1), 25},
        {JsDate.utcMs(1991, 0, 1), 26},
        {JsDate.utcMs(1992, 6, 1), 27},
        {JsDate.utcMs(1993, 6, 1), 28},
        {JsDate.utcMs(1994, 6, 1), 29},
        {JsDate.utcMs(1996, 0, 1), 30},
        {JsDate.utcMs(1997, 6, 1), 31},
        {JsDate.utcMs(1999, 0, 1), 32},
        {JsDate.utcMs(2006, 0, 1), 33},
        {JsDate.utcMs(2009, 0, 1), 34},
        {JsDate.utcMs(2012, 6, 1), 35},
        {JsDate.utcMs(2015, 6, 1), 36},
        {JsDate.utcMs(2017, 0, 1), 37},
    };

    /** TT − TAI, fixed by definition. */
    private static final double TT_MINUS_TAI = 32.184;

    /** Start of the modern UTC scale. */
    private static final long LEAP_SECOND_EPOCH_MS = TAI_MINUS_UTC[0][0];

    /**
     * How far the measured era runs; bump this and the table above when a leap second is announced or confirmed absent.
     */
    private static final long OBSERVED_THROUGH_MS = JsDate.utcMs(2027, 0, 1);

    private static double taiMinusUtc(long ms) {
        long offset = TAI_MINUS_UTC[0][1];
        for (long[] row : TAI_MINUS_UTC) {
            if (ms < row[0]) {
                break;
            }
            offset = row[1];
        }
        return offset;
    }

    /**
     * Carried forward so the continuation keeps the model's shape without its measured bias; holding the last
     * observation flat abandons the secular slowing.
     */
    private static final double OBSERVED_MINUS_MODEL_AT_HANDOFF = TT_MINUS_TAI + taiMinusUtc(OBSERVED_THROUGH_MS)
        - deltaTSecondsForYear(decimalYear(OBSERVED_THROUGH_MS));

    /**
     * Preferred over an absolute Julian Date, which near the present spends 7 of a double's ~16 significant digits on
     * its integer part, leaving ~10 µs.
     */
    public static double ttDaysSinceJ2000(long ms) {
        double utDays = (ms - J2000_MS) / 86_400_000;
        return utDays + deltaTSeconds(ms) / 86400;
    }

    /** Carries ~10 µs of representation loss; use only at a boundary demanding a JD. */
    public static double terrestrialTimeJd(long ms) {
        return J2000_JD + ttDaysSinceJ2000(ms);
    }

    public static double julianCenturiesTt(long ms) {
        return ttDaysSinceJ2000(ms) / 36525;
    }
}

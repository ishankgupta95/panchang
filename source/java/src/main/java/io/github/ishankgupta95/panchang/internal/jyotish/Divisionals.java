package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.Divisional;
import io.github.ishankgupta95.panchang.types.Jyotish.DivisionalChart;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;

public final class Divisionals {
    private Divisionals() {
    }

    /** A divisional (varga) chart per the BPHS Ch. 6 rules, whole-sign anchored to its own divisional lagna. */
    public static DivisionalChart computeDivisionalChart(Ephemeris ephemeris, long birthDate, GeoLocation location,
        Divisional divisional, BirthChartOptions options) {
        return divisionalChartFromBasis(
            NatalBasis.computeNatalBasis(ephemeris, birthDate, location, options), divisional);
    }

    public static DivisionalChart divisionalChartFromBasis(NatalBasis basis, Divisional divisional) {
        return Charts.vargaChart(basis, divisional, lon -> vargaLongitude(divisional, lon));
    }

    /** Where a varga puts a sidereal longitude. */
    private static double vargaLongitude(Divisional divisional, double siderealLon) {
        return switch (divisional) {
            case D2 -> horaLongitude(siderealLon);
            case D3 -> drekkanaLongitude(siderealLon);
            case D7 -> saptamsaLongitude(siderealLon);
            case D9 -> Charts.navamsaLongitude(siderealLon);
            case D10 -> dasamsaLongitude(siderealLon);
            case D12 -> dwadasamsaLongitude(siderealLon);
            case D30 -> trimsamsaLongitude(siderealLon);
        };
    }

    /** The rashi a graha has in the varga's chart, without the chart. */
    static int vargaRashi(Divisional divisional, double siderealLon) {
        return (int) Math.floor(vargaLongitude(divisional, siderealLon) / 30);
    }

    static double horaLongitude(double siderealLon) {
        int rashi = (int) Math.floor(siderealLon / 30);
        double degInRashi = siderealLon - rashi * 30;
        boolean isOddSign = rashi % 2 == 0; // Aries (0) is the 1st sign → odd
        boolean isFirstHalf = degInRashi < 15;
        boolean goesToSun = isOddSign == isFirstHalf;
        int targetRashi = goesToSun ? 4 /* Leo */ : 3 /* Cancer */;
        double degInHalf = isFirstHalf ? degInRashi : degInRashi - 15;
        double degInTargetRashi = (degInHalf / 15) * 30;
        return Angle.normalize360(targetRashi * 30 + degInTargetRashi);
    }

    private static final double DREKKANA_SPAN = 10;
    private static final int[] DREKKANA_OFFSETS = {0, 4, 8};

    static double drekkanaLongitude(double siderealLon) {
        int rashi = (int) Math.floor(siderealLon / 30);
        double degInRashi = siderealLon - rashi * 30;
        int idx = Math.min(2, (int) Math.floor(degInRashi / DREKKANA_SPAN));
        int targetRashi = (rashi + DREKKANA_OFFSETS[idx]) % 12;
        double degInSeg = degInRashi - idx * DREKKANA_SPAN;
        double degInTargetRashi = (degInSeg / DREKKANA_SPAN) * 30;
        return Angle.normalize360(targetRashi * 30 + degInTargetRashi);
    }

    private static final double SAPTAMSA_SPAN = 30.0 / 7;

    static double saptamsaLongitude(double siderealLon) {
        int rashi = (int) Math.floor(siderealLon / 30);
        double degInRashi = siderealLon - rashi * 30;
        int idx = Math.min(6, (int) Math.floor(degInRashi / SAPTAMSA_SPAN));
        int startOffset = rashi % 2 == 0 ? 0 : 6;
        int targetRashi = (rashi + startOffset + idx) % 12;
        double degInSeg = degInRashi - idx * SAPTAMSA_SPAN;
        double degInTargetRashi = (degInSeg / SAPTAMSA_SPAN) * 30;
        return Angle.normalize360(targetRashi * 30 + degInTargetRashi);
    }

    private static final double DASAMSA_SPAN = 3;

    static double dasamsaLongitude(double siderealLon) {
        int rashi = (int) Math.floor(siderealLon / 30);
        double degInRashi = siderealLon - rashi * 30;
        int idx = Math.min(9, (int) Math.floor(degInRashi / DASAMSA_SPAN));
        int startOffset = rashi % 2 == 0 ? 0 : 8;
        int targetRashi = (rashi + startOffset + idx) % 12;
        double degInSeg = degInRashi - idx * DASAMSA_SPAN;
        double degInTargetRashi = (degInSeg / DASAMSA_SPAN) * 30;
        return Angle.normalize360(targetRashi * 30 + degInTargetRashi);
    }

    private static final double DWADASAMSA_SPAN = 30.0 / 12;

    static double dwadasamsaLongitude(double siderealLon) {
        int rashi = (int) Math.floor(siderealLon / 30);
        double degInRashi = siderealLon - rashi * 30;
        int idx = Math.min(11, (int) Math.floor(degInRashi / DWADASAMSA_SPAN));
        int targetRashi = (rashi + idx) % 12;
        double degInSeg = degInRashi - idx * DWADASAMSA_SPAN;
        double degInTargetRashi = (degInSeg / DWADASAMSA_SPAN) * 30;
        return Angle.normalize360(targetRashi * 30 + degInTargetRashi);
    }

    private static final double[] TRIMSA_ODD_BOUNDARIES = {0, 5, 10, 18, 25, 30};
    private static final int[] TRIMSA_ODD_RASHIS = {
        0,  // 0-5°   → Mars     (Aries)
        10, // 5-10°  → Saturn   (Aquarius)
        8,  // 10-18° → Jupiter  (Sagittarius)
        2,  // 18-25° → Mercury  (Gemini)
        6,  // 25-30° → Venus    (Libra)
    };
    private static final double[] TRIMSA_EVEN_BOUNDARIES = {0, 5, 12, 20, 25, 30};
    private static final int[] TRIMSA_EVEN_RASHIS = {
        1,  // 0-5°   → Venus    (Taurus)
        5,  // 5-12°  → Mercury  (Virgo)
        11, // 12-20° → Jupiter  (Pisces)
        9,  // 20-25° → Saturn   (Capricorn)
        7,  // 25-30° → Mars     (Scorpio)
    };

    static double trimsamsaLongitude(double siderealLon) {
        int rashi = (int) Math.floor(siderealLon / 30);
        double degInRashi = siderealLon - rashi * 30;
        boolean isOdd = rashi % 2 == 0;
        double[] boundaries = isOdd ? TRIMSA_ODD_BOUNDARIES : TRIMSA_EVEN_BOUNDARIES;
        int[] rashis = isOdd ? TRIMSA_ODD_RASHIS : TRIMSA_EVEN_RASHIS;
        int segIdx = 4;
        for (int i = 0; i < 5; i++) {
            if (degInRashi < boundaries[i + 1]) {
                segIdx = i;
                break;
            }
        }
        int targetRashi = rashis[segIdx];
        double segStart = boundaries[segIdx];
        double segWidth = boundaries[segIdx + 1] - segStart;
        double degInSeg = degInRashi - segStart;
        double degInTargetRashi = (degInSeg / segWidth) * 30;
        return Angle.normalize360(targetRashi * 30 + degInTargetRashi);
    }
}

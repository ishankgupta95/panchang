package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ayanamsa;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetBody;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Jyotish.SadeSatiInfo;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.List;

public final class SadeSati {
    private static final long DAY_MS = 86_400_000;
    /**
     * Days outside the arc that count as a true exit. Saturn's retrograde excursions back across a rashi boundary last
     * 7 to about 240 days, so only the shorter ones are bridged into one arc; a longer one ends the arc, and the return
     * starts a new one.
     */
    private static final int STABILITY_DAYS = 90;
    private static final int COARSE_STEP = 7;
    /**
     * One full ~29.5 y Saturn period: 30 * 365 days. The TypeScript counts up to that over 7, which is no whole number,
     * so the last step is one more than integer division gives.
     */
    private static final int MAX_FORWARD_STEPS = (30 * 365 + COARSE_STEP - 1) / COARSE_STEP;
    /** Active arcs are ≤ 7.5 y. 12 * 365 days, counted in the same way. */
    private static final int MAX_BACKWARD_STEPS = (12 * 365 + COARSE_STEP - 1) / COARSE_STEP;
    /**
     * Bounds how fast Saturn's sidereal longitude moves, deg/day: the measured maximum over every instant a scan can
     * reach (1887 to 2132, all five ayanamsas, whose rates agree within 5″ a century) is 0.1303. So a sample d degrees
     * from the nearest rashi boundary where the arc test changes keeps its answer for ceil(d / (0.2 * 7)) - 1 more
     * coarse steps, which the scans take without evaluating. It only decides how many samples go unevaluated, never
     * what any of them yields.
     */
    private static final double SATURN_MAX_DEG_PER_DAY = 0.2;
    private static final double SATURN_MAX_DEG_PER_COARSE_STEP = SATURN_MAX_DEG_PER_DAY * COARSE_STEP;

    private final Ephemeris ephemeris;
    private final AyanamsaType ayanamsa;
    /** The rashi before the Moon's, the Moon's, the one after. */
    private final List<Integer> arcRashis;

    private SadeSati(Ephemeris ephemeris, AyanamsaType ayanamsa, int moonRashi) {
        this.ephemeris = ephemeris;
        this.ayanamsa = ayanamsa;
        this.arcRashis = List.of((moonRashi + 11) % 12, moonRashi, (moonRashi + 1) % 12);
    }

    private double saturnSiderealLongitude(long ms) {
        double tropical = Planet.getTropicalPlanetLongitude(ephemeris, PlanetBody.SATURN, ms);
        return Angle.normalize360(tropical - Ayanamsa.computeAyanamsa(ms, ayanamsa));
    }

    private int saturnRashi(long ms) {
        return rashiOf(saturnSiderealLongitude(ms));
    }

    private static int rashiOf(double longitude) {
        return (int) Math.floor(longitude / 30);
    }

    private boolean isInArc(int rashi) {
        return arcRashis.contains(rashi);
    }

    /**
     * How many coarse samples after one at sidereal {@code longitude} are certain to give the same {@code isInArc}
     * answer: Saturn cannot move far enough in that time to reach either end of the arc.
     */
    private int steadySteps(double longitude) {
        double d = 360;
        for (int edge : new int[] {arcRashis.get(0), (arcRashis.get(2) + 1) % 12}) {
            double x = Math.abs(longitude - edge * 30);
            if (x > 180) {
                x = 360 - x;
            }
            d = Math.min(d, x);
        }
        int n = (int) Math.ceil(d / SATURN_MAX_DEG_PER_COARSE_STEP) - 1;
        return Math.max(n, 0);
    }

    /**
     * Sade Sati status at {@code asOf}: active while Saturn transits {M−1, M, M+1} for the natal Moon rashi M
     * ({@code natalMoonRashi}, 0..11), to ±7-day precision.
     */
    public static SadeSatiInfo computeSadeSati(
        Ephemeris ephemeris, int natalMoonRashi, long asOf, AyanamsaType ayanamsa) {
        if (natalMoonRashi < 0 || natalMoonRashi >= 12) {
            throw new PanchangException(
                "natalMoonRashi must be integer in [0, 11], got " + natalMoonRashi, PanchangErrorCode.INVALID_INPUT);
        }
        Validation.validateDate(asOf, Years.SUPPORTED);

        SadeSati transit = new SadeSati(ephemeris, ayanamsa, natalMoonRashi);
        int place = transit.arcRashis.indexOf(transit.saturnRashi(asOf));

        if (place < 0) {
            return new SadeSatiInfo(false, null, null, null, transit.findNextEntry(asOf));
        }
        return new SadeSatiInfo(true, place + 1,
            transit.findArcBoundary(asOf, false), transit.findArcBoundary(asOf, true), null);
    }

    /** Null when the scan finds no end. */
    private Instant findArcBoundary(long start, boolean forward) {
        long stepMs = (forward ? 1 : -1) * COARSE_STEP * DAY_MS;
        int maxSteps = forward ? MAX_FORWARD_STEPS : MAX_BACKWARD_STEPS;

        long current = start;
        long lastInside = start;
        int outsideRunDays = 0;
        // The first sample is evaluated.
        int steady = 0;
        boolean inside = true;

        for (int i = 0; i < maxSteps; i++) {
            current += stepMs;
            // An evaluated sample and the steady ones after it share one answer.
            if (steady > 0) {
                steady--;
            } else {
                double longitude = saturnSiderealLongitude(current);
                inside = isInArc(rashiOf(longitude));
                steady = steadySteps(longitude);
            }
            if (inside) {
                outsideRunDays = 0;
                lastInside = current;
            } else {
                outsideRunDays += COARSE_STEP;
                if (outsideRunDays >= STABILITY_DAYS) {
                    return Instant.ofEpochMilli(refineBoundary(lastInside, forward));
                }
            }
        }
        return null;
    }

    private long refineBoundary(long lastInside, boolean forward) {
        long date = lastInside;
        for (int i = 0; i < COARSE_STEP * 2; i++) {
            long next = date + (forward ? DAY_MS : -DAY_MS);
            if (!isInArc(saturnRashi(next))) {
                return forward ? next : date;
            }
            date = next;
        }
        return date;
    }

    /**
     * Next entry into any arc rashi, so a retrograde return into the 2nd from the Moon counts. Null when the scan finds
     * none.
     */
    private Instant findNextEntry(long start) {
        long date = start;
        double startLongitude = saturnSiderealLongitude(date);
        boolean wasInside = isInArc(rashiOf(startLongitude));
        // A steady sample answers `isInArc` as the last one evaluated does, so it can be no entry: it is stepped over.
        int steady = steadySteps(startLongitude);

        for (int i = 0; i < MAX_FORWARD_STEPS; i++) {
            long next = date + COARSE_STEP * DAY_MS;
            if (steady > 0) {
                steady--;
                date = next;
                continue;
            }
            double longitude = saturnSiderealLongitude(next);
            boolean inside = isInArc(rashiOf(longitude));
            steady = steadySteps(longitude);
            if (inside && !wasInside) {
                // Whole milliseconds, as in the TypeScript: 7 days halve three times without a remainder.
                long lo = date;
                long hi = next;
                while (hi - lo > DAY_MS) {
                    long mid = lo + (hi - lo) / 2;
                    if (isInArc(saturnRashi(mid))) {
                        hi = mid;
                    } else {
                        lo = mid;
                    }
                }
                return Instant.ofEpochMilli(hi);
            }
            date = next;
            wasInside = inside;
        }
        return null;
    }
}

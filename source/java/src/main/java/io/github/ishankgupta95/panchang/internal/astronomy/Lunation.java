package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.OptionalLong;

/** Tropical longitudes, not sidereal: the ayanamsa cancels in the difference. */
public final class Lunation {
    private static final double DAY_MS = 86_400_000;

    public static final double SYNODIC_MONTH_DAYS = 29.530588853;
    private static final double ELONGATION_RATE_DEG_PER_DAY = 360 / SYNODIC_MONTH_DAYS;

    private static final int PHASE_TOLERANCE_MS = 1;

    /**
     * The same syzygy reached from two seeds can round a millisecond or two apart, so an exact "is this instant at an
     * event" test puts a new moon in the previous lunation.
     */
    public static final long PHASE_AGREEMENT_MS = 2 * PHASE_TOLERANCE_MS;

    private Lunation() {
    }

    public static double moonSunElongation(Ephemeris ephemeris, long ms) {
        double d = Moon.getTropicalMoonLongitude(ephemeris, ms) - Sun.getTropicalSunLongitude(ephemeris, ms);
        return ((d % 360) + 360) % 360;
    }

    /** At {@code new Date(t)}: NaN for an invalid date. */
    private static double elongationAt(Ephemeris ephemeris, double t) {
        long ms = JsNum.timeClip(t);
        return ms == JsNum.INVALID_DATE ? Double.NaN : moonSunElongation(ephemeris, ms);
    }

    private static double signedDelta(double a, double b) {
        double d = (a - b) % 360;
        if (d > 180) {
            d -= 360;
        }
        if (d <= -180) {
            d += 360;
        }
        return d;
    }

    record PhaseKey(double targetDegrees, long startMs, double limitDays) {
    }

    /**
     * The first instant from {@code startMs} on, within {@code limitDays}, at which the Moon is {@code targetDegrees}
     * ahead of the Sun. A start is never rounded or matched to a nearby one: two seeds of one syzygy can end a
     * millisecond apart (see {@link #PHASE_AGREEMENT_MS}), and each is kept on its own.
     *
     * <p>Also nothing at the ends of the range of JavaScript's {@code Date}, where the TypeScript gives an invalid
     * date.
     */
    public static OptionalLong searchMoonPhase(
        Ephemeris ephemeris, double targetDegrees, long startMs, double limitDays) {
        return ephemeris.phases.get(new PhaseKey(targetDegrees, startMs, limitDays),
            () -> convergePhase(ephemeris, targetDegrees, startMs, limitDays));
    }

    /** The step cap keeps a bad derivative estimate from throwing the secant iterate into the next lunation. */
    private static OptionalLong convergePhase(
        Ephemeris ephemeris, double targetDegrees, double startMs, double limitDays) {
        double limitMs = startMs + limitDays * DAY_MS;

        double deficit = signedDelta(targetDegrees, elongationAt(ephemeris, startMs));
        if (deficit < 0) {
            deficit += 360;
        }
        double t = startMs + (deficit / ELONGATION_RATE_DEG_PER_DAY) * DAY_MS;

        double previousT = t - 0.25 * DAY_MS;
        double previousF = signedDelta(elongationAt(ephemeris, previousT), targetDegrees);

        for (int i = 0; i < 40; i++) {
            double f = signedDelta(elongationAt(ephemeris, t), targetDegrees);
            if (Math.abs(f) < 1e-9) {
                break;
            }
            double slope = (f - previousF) / (t - previousT);
            double step = slope == 0 || !Double.isFinite(slope)
                ? -f / (ELONGATION_RATE_DEG_PER_DAY / DAY_MS)
                : -f / slope;
            double capped = Math.max(-2 * DAY_MS, Math.min(2 * DAY_MS, step));
            previousT = t;
            previousF = f;
            t += capped;
            if (Math.abs(capped) < PHASE_TOLERANCE_MS) {
                break;
            }
        }

        // False for NaN.
        if (t >= startMs - PHASE_TOLERANCE_MS && t <= limitMs) {
            long ms = JsNum.timeClip(Math.max(startMs, JsNum.round(t)));
            return ms == JsNum.INVALID_DATE ? OptionalLong.empty() : OptionalLong.of(ms);
        }
        return OptionalLong.empty();
    }

    /** @param quarter 0 = new, 1 = first quarter, 2 = full, 3 = last quarter */
    public record MoonQuarter(int quarter, long time) {
    }

    public static MoonQuarter searchMoonQuarter(Ephemeris ephemeris, long startMs) {
        double elongation = moonSunElongation(ephemeris, startMs);
        int quarter = Math.floorMod((int) Math.floor(elongation / 90) + 1, 4);
        long time = searchMoonPhase(ephemeris, quarter * 90, startMs, 12).orElseThrow(() -> new PanchangException(
            "no lunar quarter found within 12 days of " + JsNum.isoString(startMs),
            PanchangErrorCode.SEARCH_DIVERGED));
        return new MoonQuarter(quarter, time);
    }

    /** Quarters are never closer than ~6.5 days, so the six-day seed skips none. */
    public static MoonQuarter nextMoonQuarter(Ephemeris ephemeris, MoonQuarter previous) {
        return searchMoonQuarter(ephemeris, previous.time + 6 * 86_400_000L);
    }
}

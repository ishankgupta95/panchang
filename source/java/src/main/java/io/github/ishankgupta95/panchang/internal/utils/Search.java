package io.github.ishankgupta95.panchang.internal.utils;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.LongFunction;
import java.util.function.LongPredicate;
import java.util.function.LongToDoubleFunction;
import java.util.function.LongToIntFunction;
import java.util.function.ToIntFunction;

public final class Search {
    private static final double HOUR_MS = 3_600_000;

    private Search() {
    }

    public record SearchPrecision(double toleranceMs, int maxIterations) {
    }

    /** ±30 s: one probe past the printed-minute resolution almanacs publish at. */
    public static final SearchPrecision STANDARD_PRECISION = new SearchPrecision(30_000, 15);

    /**
     * The monotone angle behind an index: Moon − Sun for tithi and karana, Moon for nakshatra, Moon + Sun for yoga.
     *
     * @param angleAt degrees, not necessarily normalized
     */
    public record ElementAngle(LongToDoubleFunction angleAt, double spanDeg) {
    }

    private static double wrapSignedDeg(double x) {
        double m = (x % 360 + 360) % 360;
        return m > 180 ? m - 360 : m;
    }

    /**
     * Secant solve for the instant the angle reaches {@code targetDeg}; empty declines to the caller's bisection.
     *
     * <p>Times are doubles, as in JavaScript: a bracket can carry a fraction, and an instant is made by cutting it off.
     * A fractional {@code loMs} is evaluated at its whole millisecond, so a step rounding down onto that instant is
     * kept.
     */
    private static OptionalLong secantBoundary(
        double loMs, double hiMs, double targetDeg, LongToDoubleFunction angleAt, LongPredicate stillBefore) {
        double t0 = loMs;
        double t1 = hiMs;
        double f0 = wrapSignedDeg(angleAt.applyAsDouble((long) t0) - targetDeg);
        double f1 = wrapSignedDeg(angleAt.applyAsDouble((long) t1) - targetDeg);
        if (!(f0 < 0 && f1 >= 0)) {
            return OptionalLong.empty();
        }

        for (int i = 0; i < 8; i++) {
            if (f1 == f0) {
                break;
            }
            double next = JsNum.round(t1 - (f1 * (t1 - t0)) / (f1 - f0));
            if (!Double.isFinite(next) || next < Math.floor(loMs) || next > hiMs) {
                return OptionalLong.empty();
            }
            boolean converged = Math.abs(next - t1) <= 1;
            t0 = t1;
            f0 = f1;
            t1 = next;
            f1 = wrapSignedDeg(angleAt.applyAsDouble((long) t1) - targetDeg);
            if (converged) {
                break;
            }
        }

        final double stepMs = 25;
        double t = t1;
        for (int i = 0; i < 8; i++) {
            if (!stillBefore.test((long) t)) {
                return OptionalLong.of((long) t);
            }
            t += stepMs;
        }
        return OptionalLong.empty();
    }

    public static OptionalLong solveElementBoundary(
        double loMs, double hiMs, ElementAngle angle, LongPredicate stillBefore) {
        double index = Math.floor((angle.angleAt.applyAsDouble((long) loMs) % 360 + 360) % 360 / angle.spanDeg);
        double target = ((index + 1) * angle.spanDeg % 360 + 360) % 360;
        return secantBoundary(loMs, hiMs, target, angle.angleAt, stillBefore);
    }

    /** For a boundary that is not at an element index: Panchaka Rahita's 300° is 22.5 nakshatras. */
    public static OptionalLong solveAngleCrossing(
        double loMs, double hiMs, double targetDeg, LongToDoubleFunction angleAt, LongPredicate stillBefore) {
        return secantBoundary(loMs, hiMs, targetDeg, angleAt, stillBefore);
    }

    /** Halves the bracket until it is narrower than the tolerance, and gives its upper end. */
    private static long bisect(double lo, double hi, SearchPrecision precision, LongPredicate stillBefore) {
        int iterations = 0;
        while (hi - lo > precision.toleranceMs && iterations < precision.maxIterations) {
            double mid = lo + (hi - lo) / 2;
            if (stillBefore.test((long) mid)) {
                lo = mid;
            } else {
                hi = mid;
            }
            iterations++;
        }
        return (long) hi;
    }

    /**
     * Never returns early: {@link #findDailyElements} advances its cursor past the result.
     *
     * @param angle null to search by halves only
     */
    public static long findTransitionTime(long startMs, long maxEndMs, int currentIndex,
        LongToIntFunction getIndexAtTime, SearchPrecision precision, ElementAngle angle) {
        LongPredicate stillBefore = ms -> getIndexAtTime.applyAsInt(ms) == currentIndex;
        long hi = maxEndMs;

        if (stillBefore.test(hi)) {
            boolean found = false;
            for (int extraHours = 6; extraHours <= 24 && !found; extraHours += 6) {
                hi = maxEndMs + extraHours * 3_600_000L;
                found = !stillBefore.test(hi);
            }
            if (!found) {
                throw new PanchangException("Binary search could not find transition for element index " + currentIndex
                    + " within 48h+ of " + JsNum.isoString(startMs), PanchangErrorCode.SEARCH_DIVERGED);
            }
        }

        if (angle != null) {
            double target = ((currentIndex + 1) * angle.spanDeg % 360 + 360) % 360;
            OptionalLong solved = secantBoundary(startMs, hi, target, angle.angleAt, stillBefore);
            if (solved.isPresent()) {
                return solved.getAsLong();
            }
        }
        return bisect(startMs, hi, precision, stillBefore);
    }

    /**
     * The bracket test is "not the current index", not "is the previous element": the −36 h probe often lands two or
     * more elements back.
     *
     * @param angle null to search by halves only
     */
    public static long findStartTime(long fromMs, int currentIndex, LongToIntFunction getIndexAtTime,
        double maxSearchBackHours, SearchPrecision precision, ElementAngle angle) {
        long searchStart = (long) (fromMs - maxSearchBackHours * HOUR_MS);
        LongPredicate stillBefore = ms -> getIndexAtTime.applyAsInt(ms) != currentIndex;

        if (!stillBefore.test(searchStart)) {
            return searchStart;
        }

        if (angle != null) {
            double target = (currentIndex * angle.spanDeg % 360 + 360) % 360;
            OptionalLong solved = secantBoundary(searchStart, fromMs, target, angle.angleAt, stillBefore);
            if (solved.isPresent()) {
                return solved.getAsLong();
            }
        }
        return bisect(searchStart, fromMs, precision, stillBefore);
    }

    /** One element of a day, before it becomes the result's own type. */
    public record DailyElement<T>(T element, long startMs, long endMs, boolean isActiveAtSunrise) {
    }

    /** The day an element is looked for in, and how far to look. */
    public record DailySearch(
        long sunriseMs, long nextSunriseMs, double searchWindowHours, SearchPrecision precision, int maxPerDay) {
    }

    /**
     * The first element's start is searched backwards and may precede sunrise.
     *
     * @param angle null to search by halves only
     */
    public static <T> List<DailyElement<T>> findDailyElements(DailySearch day, T elementAtSunrise,
        ToIntFunction<T> indexOf, LongToIntFunction getIndexAtTime, LongFunction<T> computeElementAtTime,
        ElementAngle angle) {
        List<DailyElement<T>> results = new ArrayList<>();
        long cursor = day.sunriseMs;
        boolean isFirst = true;

        int indexAtNextSunrise = getIndexAtTime.applyAsInt(day.nextSunriseMs);

        while (cursor < day.nextSunriseMs) {
            T element = isFirst ? elementAtSunrise : computeElementAtTime.apply(cursor);
            int index = indexOf.applyAsInt(element);

            long startMs = isFirst ? findStartTime(cursor, index, getIndexAtTime, 36, day.precision, angle) : cursor;

            // The latest instant there is where the element outlasts the day.
            long rawEnd = Long.MAX_VALUE;
            if (indexAtNextSunrise != index) {
                long searchEnd = (long) (cursor + day.searchWindowHours * HOUR_MS);
                rawEnd = findTransitionTime(cursor, searchEnd, index, getIndexAtTime, day.precision, angle);
            }
            results.add(new DailyElement<>(element, startMs, Math.min(rawEnd, day.nextSunriseMs), isFirst));

            if (rawEnd >= day.nextSunriseMs) {
                break;
            }
            cursor = rawEnd + 1;
            isFirst = false;
            if (results.size() >= day.maxPerDay) {
                break;
            }
        }

        return results;
    }
}

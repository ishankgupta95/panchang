package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UtcWindow;
import io.github.ishankgupta95.panchang.internal.utils.Search;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import java.time.Instant;
import java.util.List;
import java.util.function.LongPredicate;
import java.util.function.LongToDoubleFunction;

public final class PanchakaRahita {
    private PanchakaRahita() {
    }

    private static List<UtcWindow> window(long startMs, long endMs) {
        return List.of(new UtcWindow(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs)));
    }

    /**
     * Half-open {@code [start, end)} windows of the Hindu day with the Moon OUTSIDE Panchaka, i.e. sidereal longitude
     * in [0°, 300°).
     */
    public static List<UtcWindow> computePanchakaRahita(
        long sunriseMs, long nextSunriseMs, LongToDoubleFunction getMoon) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        LongPredicate inPanchakaAt = ms -> getMoon.applyAsDouble(ms) >= 300;

        boolean startInP = inPanchakaAt.test(sunriseMs);
        boolean endInP = inPanchakaAt.test(nextSunriseMs);

        if (startInP == endInP) {
            return startInP ? List.of() : window(sunriseMs, nextSunriseMs);
        }

        double targetDeg = startInP ? 0 : 300;
        long crossing = bisectBoundary(sunriseMs, nextSunriseMs, inPanchakaAt, targetDeg, getMoon);
        return startInP ? window(crossing, nextSunriseMs) : window(sunriseMs, crossing);
    }

    /**
     * Bisection only narrows the bracket; {@link Search#solveAngleCrossing} finishes, so the answer is not quantized to
     * {@code bracketMs}.
     */
    private static long bisectBoundary(
        long loMs, long hiMs, LongPredicate predicate, double targetDeg, LongToDoubleFunction getMoon) {
        final long bracketMs = 120_000;
        final int maxIters = 30;
        boolean startState = predicate.test(loMs);
        long lo = loMs;
        long hi = hiMs;

        for (int i = 0; i < maxIters && hi - lo > bracketMs; i++) {
            long mid = Math.floorDiv(lo + hi, 2);
            if (predicate.test(mid) == startState) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return Search.solveAngleCrossing(lo, hi, targetDeg, getMoon, ms -> predicate.test(ms) == startState)
            .orElse(hi);
    }
}

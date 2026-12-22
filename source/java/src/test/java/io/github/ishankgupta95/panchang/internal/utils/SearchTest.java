package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.utils.Search.DailyElement;
import io.github.ishankgupta95.panchang.internal.utils.Search.DailySearch;
import io.github.ishankgupta95.panchang.internal.utils.Search.ElementAngle;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.LongToDoubleFunction;
import java.util.function.LongToIntFunction;
import org.junit.jupiter.api.Test;

class SearchTest {
    private static final Golden GOLDEN = Golden.read("utils/utils-golden.json");
    private static final long EPOCH = GOLDEN.get("solverEpoch").whole();

    /** The polynomial the golden was made with: no transcendental, so a difference is the solver's. */
    private static final LongToDoubleFunction ANGLE_AT = ms -> {
        double t = (ms - EPOCH) / 3_600_000.0;
        return 12.7 + 0.55 * t + 0.0004 * t * t - 0.0000009 * t * t * t;
    };
    private static final LongToIntFunction INDEX_AT = ms -> (int) Math.floor(turn(ANGLE_AT.applyAsDouble(ms)) / 12);
    private static final ElementAngle ANGLE = new ElementAngle(ANGLE_AT, 12);

    private static double turn(double x) {
        return (x % 360 + 360) % 360;
    }

    private static ElementAngle given(Golden c) {
        return Boolean.TRUE.equals(c.get("withAngle").value()) ? ANGLE : null;
    }

    private static OptionalLong maybe(Golden value) {
        return value.value() == null ? OptionalLong.empty() : OptionalLong.of(value.whole());
    }

    @Test
    void transitionsAndStartsLandOnTheSameMillisecond() {
        List<Golden> transitions = GOLDEN.get("transitions").items();
        assertEquals(64, transitions.size());
        for (Golden c : transitions) {
            long start = c.get("startMs").whole();
            long end = start + c.get("windowHours").whole() * 3_600_000;
            Object got;
            try {
                got = (double) Search.findTransitionTime(
                    start, end, (int) c.get("idx").whole(), INDEX_AT, Search.STANDARD_PRECISION, given(c));
            } catch (PanchangException e) {
                got = e.code().value();
            }
            assertEquals(c.get("value").value(), got);
        }
        List<Golden> starts = GOLDEN.get("starts").items();
        assertEquals(64, starts.size());
        for (Golden c : starts) {
            assertEquals(c.get("value").whole(), Search.findStartTime(c.get("fromMs").whole(),
                (int) c.get("idx").whole(), INDEX_AT, c.get("backHours").num(), Search.STANDARD_PRECISION, given(c)));
        }
    }

    @Test
    void boundariesLandOnTheSameMillisecond() {
        for (Golden c : GOLDEN.get("boundaries").items()) {
            double lo = c.get("loMs").num();
            int index = INDEX_AT.applyAsInt((long) lo);
            assertEquals(maybe(c.get("element")), Search.solveElementBoundary(
                lo, c.get("hiMs").num(), ANGLE, ms -> INDEX_AT.applyAsInt(ms) == index));
        }
        List<Golden> crossings = GOLDEN.get("crossings").items();
        assertTrue(crossings.stream().anyMatch(c -> c.get("value").value() == null));
        for (Golden c : crossings) {
            double target = c.get("target").num();
            assertEquals(maybe(c.get("value")), Search.solveAngleCrossing(c.get("loMs").num(), c.get("hiMs").num(),
                target, ANGLE_AT, ms -> turn(ANGLE_AT.applyAsDouble(ms)) < target));
        }
    }

    @Test
    void aTransitionPastTheWindowIsFoundForADayMore() {
        for (Golden c : Golden.read("utils/edges-golden.json").get("lateTransitions").items()) {
            long end = 36 * 3_600_000L;
            long changes = end + c.get("hoursAfter").whole() * 3_600_000;
            Object got;
            try {
                got = (double) Search.findTransitionTime(
                    0, end, 0, ms -> ms >= changes ? 1 : 0, Search.STANDARD_PRECISION, null);
            } catch (PanchangException e) {
                got = e.code().value();
            }
            assertEquals(c.get("value").value(), got);
        }
    }

    @Test
    void aStepOntoAFractionalLowerBracketIsKept() {
        double crossing = 1000.3;
        assertEquals(maybe(Golden.read("utils/edges-golden.json").get("fractionalBracket")),
            Search.solveAngleCrossing(1000.5, 64_000.5, 10, ms -> 10 + (ms - crossing) * 1e-6, ms -> ms < crossing));
    }

    @Test
    void daysHaveTheSameElements() {
        List<Golden> days = GOLDEN.get("daily").items();
        assertEquals(6, days.size());
        for (Golden c : days) {
            DailySearch day = new DailySearch(
                c.get("sunriseMs").whole(), c.get("nextSunriseMs").whole(), 36, Search.STANDARD_PRECISION, 5);
            List<DailyElement<Integer>> want = c.get("elements").items().stream()
                .map(e -> new DailyElement<>((int) e.get("index").whole(), e.get("startTime").whole(),
                    e.get("endTime").whole(), (Boolean) e.get("isActiveAtSunrise").value()))
                .toList();
            assertEquals(want, Search.findDailyElements(day, INDEX_AT.applyAsInt(day.sunriseMs()), i -> i, INDEX_AT,
                INDEX_AT::applyAsInt, ANGLE));
        }
    }
}

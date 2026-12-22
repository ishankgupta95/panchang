package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UtcWindow;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Search;
import io.github.ishankgupta95.panchang.internal.utils.Search.ElementAngle;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.LongPredicate;
import java.util.function.LongToDoubleFunction;
import java.util.function.LongToIntFunction;

public final class Varjyam {
    private static final int MAX_VARJYAM_NAKSHATRAS = 3;

    /** A nakshatra spans ~21-27 h, so 30 h either side is reliably outside it. */
    private static final long NAKSHATRA_LOOKBACK_HOURS = 30;
    private static final long NAKSHATRA_LOOKFORWARD_HOURS = 30;

    private static final long BRACKET_MS = 120_000;
    private static final int MAX_BRACKET_ITERS = 30;

    private Varjyam() {
    }

    /**
     * Varjyam (Nakshatra Thyajyam): the earliest forbidden window overlapping the Hindu day, 4 ghatikas of the
     * nakshatra active at sunrise. {@code currentNakshatraIndex} (0..26) must be that nakshatra, as {@code getMoon}
     * gives it at {@code sunriseMs}; any other index gives null. For every spell of the day, including later
     * nakshatras', use {@link #computeVarjyamWindows}.
     */
    public static UtcWindow computeVarjyam(
        int currentNakshatraIndex, long sunriseMs, long nextSunriseMs, LongToDoubleFunction getMoon) {
        Validation.assertNakshatraIndex(currentNakshatraIndex, "currentNakshatraIndex");
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        return varjyamSpellsForNakshatra(currentNakshatraIndex, sunriseMs, getMoon).stream()
            .filter(w -> w.end().toEpochMilli() > sunriseMs && w.start().toEpochMilli() < nextSunriseMs)
            .findFirst()
            .orElse(null);
    }

    /**
     * All Varjyam windows whose START falls in the Hindu day, in start order; ends are unclamped. {@code getMoon}
     * returns degrees in [0, 360); a nakshatra read outside 0..26 from an unwrapped value contributes no window.
     */
    public static List<UtcWindow> computeVarjyamWindows(
        long sunriseMs, long nextSunriseMs, LongToDoubleFunction getMoon) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        return collectNakshatraOffsetWindows(sunriseMs, nextSunriseMs, getMoon, Varjyam::spellsFromBoundaries);
    }

    /** The windows that one nakshatra brings. */
    @FunctionalInterface
    public interface SpellsOf {
        List<UtcWindow> of(int nakshatraIndex, long nakshatraStartMs, long nakshatraEndMs);
    }

    public static List<UtcWindow> collectNakshatraOffsetWindows(
        long sunriseMs, long nextSunriseMs, LongToDoubleFunction getMoon, SpellsOf spellsOf) {
        LongToIntFunction getIndex = ms -> Nakshatra.getNakshatraIndexAtTime(ms, getMoon);
        ElementAngle angle = new ElementAngle(getMoon, 360.0 / 27);

        List<UtcWindow> out = new ArrayList<>();
        long referenceMs = sunriseMs;
        OptionalLong knownStart = OptionalLong.empty();
        for (int i = 0; i < MAX_VARJYAM_NAKSHATRAS; i++) {
            int index = getIndex.applyAsInt(referenceMs);
            OptionalLong start =
                knownStart.isPresent() ? knownStart : findNakshatraStart(referenceMs, index, getIndex, angle);
            OptionalLong end = findNakshatraEnd(referenceMs, index, getIndex, angle);
            if (start.isEmpty() || end.isEmpty()) {
                break;
            }

            for (UtcWindow w : spellsOf.of(index, start.getAsLong(), end.getAsLong())) {
                long startMs = w.start().toEpochMilli();
                if (startMs >= sunriseMs && startMs < nextSunriseMs) {
                    out.add(w);
                }
            }

            long nextReferenceMs = end.getAsLong() + 60_000;
            if (nextReferenceMs >= nextSunriseMs) {
                break;
            }
            referenceMs = nextReferenceMs;
            knownStart = end;
        }
        out.sort(Comparator.comparing(UtcWindow::start));
        return Collections.unmodifiableList(out);
    }

    private static List<UtcWindow> varjyamSpellsForNakshatra(
        int nakshatraIndex, long referenceMs, LongToDoubleFunction getMoon) {
        LongToIntFunction getIndex = ms -> Nakshatra.getNakshatraIndexAtTime(ms, getMoon);
        ElementAngle angle = new ElementAngle(getMoon, 360.0 / 27);
        if (getIndex.applyAsInt(referenceMs) != nakshatraIndex) {
            return List.of();
        }

        OptionalLong start = findNakshatraStart(referenceMs, nakshatraIndex, getIndex, angle);
        if (start.isEmpty()) {
            return List.of();
        }

        OptionalLong end = findNakshatraEnd(referenceMs, nakshatraIndex, getIndex, angle);
        if (end.isEmpty()) {
            return List.of();
        }

        return spellsFromBoundaries(nakshatraIndex, start.getAsLong(), end.getAsLong());
    }

    /** One spell, or two for Mula. */
    private static List<UtcWindow> spellsFromBoundaries(
        int nakshatraIndex, long nakshatraStartMs, long nakshatraEndMs) {
        double nakshatraDurationMs = nakshatraEndMs - nakshatraStartMs;
        double ghatikaMs = nakshatraDurationMs / 60;

        List<Integer> offsets = new ArrayList<>();
        if (nakshatraIndex >= 0 && nakshatraIndex < Constants.VARJYAM_OFFSET_GHATIKAS.size()) {
            offsets.add(Constants.VARJYAM_OFFSET_GHATIKAS.get(nakshatraIndex));
        }
        Integer second = Constants.VARJYAM_SECOND_OFFSET_GHATIKAS.get(nakshatraIndex);
        if (second != null) {
            offsets.add(second);
        }
        Collections.sort(offsets);

        return offsets.stream().map(offsetGhatikas -> {
            long start = (long) (nakshatraStartMs + offsetGhatikas * ghatikaMs);
            return new UtcWindow(
                Instant.ofEpochMilli(start), Instant.ofEpochMilli((long) (start + 4 * ghatikaMs)));
        }).toList();
    }

    /** Solved exactly after bracketing: the bisection tolerance alone would dominate this module's error. */
    private static OptionalLong findNakshatraStart(
        long sunriseMs, int currentIndex, LongToIntFunction getIndexAt, ElementAngle angle) {
        long lo = sunriseMs - NAKSHATRA_LOOKBACK_HOURS * 3_600_000;
        long hi = sunriseMs;

        if (getIndexAt.applyAsInt(lo) == currentIndex) {
            return OptionalLong.empty();
        }

        for (int i = 0; i < MAX_BRACKET_ITERS && hi - lo > BRACKET_MS; i++) {
            long mid = Math.floorDiv(lo + hi, 2);
            if (getIndexAt.applyAsInt(mid) == currentIndex) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        LongPredicate stillBefore = ms -> getIndexAt.applyAsInt(ms) != currentIndex;
        return OptionalLong.of(Search.solveElementBoundary(lo, hi, angle, stillBefore).orElse(hi));
    }

    private static OptionalLong findNakshatraEnd(
        long sunriseMs, int currentIndex, LongToIntFunction getIndexAt, ElementAngle angle) {
        long lo = sunriseMs;
        long hi = sunriseMs + NAKSHATRA_LOOKFORWARD_HOURS * 3_600_000;

        if (getIndexAt.applyAsInt(hi) == currentIndex) {
            return OptionalLong.empty();
        }

        for (int i = 0; i < MAX_BRACKET_ITERS && hi - lo > BRACKET_MS; i++) {
            long mid = Math.floorDiv(lo + hi, 2);
            if (getIndexAt.applyAsInt(mid) == currentIndex) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        LongPredicate stillBefore = ms -> getIndexAt.applyAsInt(ms) == currentIndex;
        return OptionalLong.of(Search.solveElementBoundary(lo, hi, angle, stillBefore).orElse(hi));
    }
}

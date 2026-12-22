package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.types.Elements.BhadraLocation.EARTH;
import static io.github.ishankgupta95.panchang.types.Elements.BhadraLocation.HEAVEN;
import static io.github.ishankgupta95.panchang.types.Elements.BhadraLocation.PAATAL;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedBhadraInfo;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedBhadraVasaSegment;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Search;
import io.github.ishankgupta95.panchang.internal.utils.Search.ElementAngle;
import io.github.ishankgupta95.panchang.types.Elements.BhadraLocation;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.LongPredicate;
import java.util.function.LongToDoubleFunction;
import java.util.function.LongToIntFunction;

public final class Bhadra {
    private static final int KARANA_CYCLE_LENGTH = (int) (360 / Constants.KARANA_SPAN);

    private Bhadra() {
    }

    /**
     * Karana indices: 0 = Kimstughna, 1-56 = the 7-karana movable cycle repeating, 57-59 = the fixed end karanas;
     * Vishti is the 7th movable.
     */
    public static boolean isVishtiKarana(int karanaIndex) {
        if (karanaIndex <= 0 || karanaIndex >= 57) {
            return false;
        }
        return (karanaIndex - 1) % 7 == 6;
    }

    /** Bhadra-vāsa (abode) by the Moon's rashi during the window, per Muhurta Chintamani. */
    private static final List<BhadraLocation> VASA_BY_RASHI = List.of(
        HEAVEN, // 0 Mesha
        HEAVEN, // 1 Vrishabha
        HEAVEN, // 2 Mithuna
        EARTH, // 3 Karka
        EARTH, // 4 Simha
        PAATAL, // 5 Kanya
        PAATAL, // 6 Tula
        HEAVEN, // 7 Vrischika
        PAATAL, // 8 Dhanu
        PAATAL, // 9 Makara
        EARTH, // 10 Kumbha
        EARTH); // 11 Meena

    public static BhadraLocation bhadraVasaForRashi(int rashiIndex) {
        return VASA_BY_RASHI.get(Math.floorMod(rashiIndex, 12));
    }

    private static final double RASHI_SPAN = 30;

    private static final double BRACKET_MS = 120_000;
    private static final int MAX_BRACKET_ITERS = 30;

    private record Bracket(double lo, double hi) {
        /**
         * Halved until it is narrower than {@code BRACKET_MS}. The ends are doubles, as in JavaScript: a midpoint keeps
         * its half millisecond, which is cut off only where the sky is asked.
         */
        static Bracket narrowed(double lo, double hi, LongPredicate stillBefore) {
            for (int i = 0; i < MAX_BRACKET_ITERS && hi - lo > BRACKET_MS; i++) {
                double mid = (lo + hi) / 2;
                if (stillBefore.test((long) mid)) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            return new Bracket(lo, hi);
        }

        /** Where the element ends. */
        double solve(ElementAngle angle, LongPredicate stillBefore) {
            var solved = Search.solveElementBoundary(lo, hi, angle, stillBefore);
            return solved.isPresent() ? solved.getAsLong() : hi;
        }
    }

    /** {@code start}/{@code end} are the true karana boundaries, so they may fall outside the day. */
    public static UnlocalizedBhadraInfo computeBhadraKaal(long sunriseMs, long nextSunriseMs,
        LongToDoubleFunction getMoon, LongToDoubleFunction getSun, Function<BhadraLocation, String> locationNameFn) {
        LongToIntFunction karanaAt = ms -> Karana.getKaranaIndexAtTime(ms, getMoon, getSun);
        double dayLengthMs = nextSunriseMs - sunriseMs;

        int sunriseKarana = karanaAt.applyAsInt(sunriseMs);

        if (!isVishtiKarana(sunriseKarana)) {
            int nextSunriseKarana = karanaAt.applyAsInt(nextSunriseMs);
            boolean traversesVishti = false;
            int k = sunriseKarana;
            for (int step = 0; step < KARANA_CYCLE_LENGTH + 2; step++) {
                if (k == nextSunriseKarana) {
                    break;
                }
                k = (k + 1) % KARANA_CYCLE_LENGTH;
                if (isVishtiKarana(k)) {
                    traversesVishti = true;
                    break;
                }
            }
            if (!traversesVishti) {
                return null;
            }
        }

        long sampleMs = sunriseMs;
        int sampleKarana = sunriseKarana;
        final int sampleCount = 24;
        for (int i = 1; !isVishtiKarana(sampleKarana); i++) {
            if (i > sampleCount) {
                return null;
            }
            sampleMs = (long) (sunriseMs + (dayLengthMs * i) / sampleCount);
            sampleKarana = karanaAt.applyAsInt(sampleMs);
        }
        int vishtiKaranaIndex = sampleKarana;

        ElementAngle angle = new ElementAngle(
            ms -> getMoon.applyAsDouble(ms) - getSun.applyAsDouble(ms), 360.0 / KARANA_CYCLE_LENGTH);

        long startMs = sampleMs - 18 * 3_600_000L;
        if (karanaAt.applyAsInt(startMs) != vishtiKaranaIndex) {
            LongPredicate stillBefore = ms -> karanaAt.applyAsInt(ms) != vishtiKaranaIndex;
            startMs = (long) Bracket.narrowed(startMs, sampleMs, stillBefore).solve(angle, stillBefore);
        }

        long endMs = sampleMs + 18 * 3_600_000L;
        if (karanaAt.applyAsInt(endMs) != vishtiKaranaIndex) {
            LongPredicate stillBefore = ms -> karanaAt.applyAsInt(ms) == vishtiKaranaIndex;
            endMs = (long) Bracket.narrowed(sampleMs, endMs, stillBefore).solve(angle, stillBefore);
        }

        LongToIntFunction rashiAt =
            ms -> (int) Math.floor(Angle.normalize360(getMoon.applyAsDouble(ms)) / RASHI_SPAN) % 12;
        ElementAngle rashiAngle = new ElementAngle(getMoon, RASHI_SPAN);

        List<UnlocalizedBhadraVasaSegment> vasa = new ArrayList<>();
        double segStartMs = startMs;
        int segRashi = rashiAt.applyAsInt(startMs);
        while (rashiAt.applyAsInt(endMs) != segRashi) {
            int rashi = segRashi;
            LongPredicate stillBefore = ms -> rashiAt.applyAsInt(ms) == rashi;
            double crossMs = Bracket.narrowed(segStartMs, endMs, stillBefore).solve(rashiAngle, stillBefore);
            vasa.add(segment(segStartMs, crossMs, segRashi, locationNameFn));
            segStartMs = crossMs;
            segRashi = (segRashi + 1) % 12;
        }
        vasa.add(segment(segStartMs, endMs, segRashi, locationNameFn));

        BhadraLocation location = vasa.get(0).location();
        return new UnlocalizedBhadraInfo(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs), location,
            locationNameFn.apply(location), Collections.unmodifiableList(vasa), isVishtiKarana(sunriseKarana));
    }

    private static UnlocalizedBhadraVasaSegment segment(
        double startMs, double endMs, int rashi, Function<BhadraLocation, String> locationNameFn) {
        BhadraLocation location = bhadraVasaForRashi(rashi);
        return new UnlocalizedBhadraVasaSegment(Instant.ofEpochMilli((long) startMs),
            Instant.ofEpochMilli((long) endMs), location, locationNameFn.apply(location));
    }
}

package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.OptionalLong;

public final class NewMoon {
    private static final long DAY_MS = 86_400_000;

    /** No two new moons fit inside 5 days, so a hit in the window is unambiguous. */
    private static final double SEED_HALF_WINDOW_DAYS = 2.5;

    private NewMoon() {
    }

    /**
     * {@code prev ≤ reference < next}. Never mean motion: it overshoots the Sankranti boundary near aphelion, exactly
     * when Adhika Jyeshtha / Ashadha fall.
     */
    public static NewMoonBounds boundingNewMoons(Ephemeris ephemeris, long referenceMs) {
        double elapsedFraction = Lunation.moonSunElongation(ephemeris, referenceMs) / 360;
        double seedMs = referenceMs - elapsedFraction * Lunation.SYNODIC_MONTH_DAYS * DAY_MS;

        OptionalLong found = newMoonNear(ephemeris, seedMs);
        if (found.isPresent()) {
            long prev = found.getAsLong();
            if (prev > referenceMs && prev - referenceMs <= Lunation.PHASE_AGREEMENT_MS) {
                prev = referenceMs;
            }
            if (prev <= referenceMs) {
                OptionalLong next = newMoonNear(ephemeris, prev + Lunation.SYNODIC_MONTH_DAYS * DAY_MS);
                if (next.isPresent() && next.getAsLong() > referenceMs) {
                    return new NewMoonBounds(prev, next.getAsLong());
                }
            }
        }

        return boundingNewMoonsByScan(ephemeris, referenceMs);
    }

    private static OptionalLong newMoonNear(Ephemeris ephemeris, double estimateMs) {
        long start = JsNum.timeClip(estimateMs - SEED_HALF_WINDOW_DAYS * DAY_MS);
        return start == JsNum.INVALID_DATE
            ? OptionalLong.empty()
            : Lunation.searchMoonPhase(ephemeris, 0, start, SEED_HALF_WINDOW_DAYS * 2);
    }

    private static NewMoonBounds boundingNewMoonsByScan(Ephemeris ephemeris, long referenceMs) {
        long prev = Lunation.searchMoonPhase(ephemeris, 0, referenceMs - 40 * DAY_MS, 45)
            .orElseThrow(() -> new PanchangException(
                "boundingNewMoons: no new moon found preceding reference instant",
                PanchangErrorCode.SEARCH_DIVERGED));
        long next = advanceToNextNewMoon(ephemeris, prev);

        while (next <= referenceMs) {
            prev = next;
            next = advanceToNextNewMoon(ephemeris, prev);
        }
        return new NewMoonBounds(prev, next);
    }

    private static long advanceToNextNewMoon(Ephemeris ephemeris, long afterMs) {
        return Lunation.searchMoonPhase(ephemeris, 0, afterMs + DAY_MS, 45)
            .orElseThrow(() -> new PanchangException(
                "boundingNewMoons: no subsequent new moon found", PanchangErrorCode.SEARCH_DIVERGED));
    }

    public record NewMoonBounds(long prev, long next) {
    }

    private static final int NEW_MOON_CACHE_MAX_ENTRIES = 4;

    /**
     * The lunations of one calculation, by containment. Unlike the caches of {@link Ephemeris} it can change a result
     * by up to 2 ms, since the search that finds an entry starts from the first instant asked about. So it must live as
     * long as the TypeScript's does, one daily panchang, and never in a session. Not for several threads.
     *
     * <p>The containment scan must stay guarded by {@link Lunation#PHASE_AGREEMENT_MS}: unguarded, an instant on a
     * syzygy gets the lunation <i>starting</i> there from the cache and the one <i>ending</i> there from a fresh call,
     * order-dependent by a whole month.
     */
    public static final class NewMoonCache {
        private final Deque<NewMoonBounds> entries = new ArrayDeque<>();
        private int hits;
        private int misses;

        public int hits() {
            return hits;
        }

        public int misses() {
            return misses;
        }

        public NewMoonBounds bounding(Ephemeris ephemeris, long referenceMs) {
            for (NewMoonBounds e : entries) {
                if (e.prev > referenceMs || referenceMs >= e.next) {
                    continue;
                }
                if (referenceMs - e.prev <= Lunation.PHASE_AGREEMENT_MS
                    || e.next - referenceMs <= Lunation.PHASE_AGREEMENT_MS) {
                    break;
                }
                hits++;
                return e;
            }
            misses++;
            NewMoonBounds bounds = boundingNewMoons(ephemeris, referenceMs);
            entries.addLast(bounds);
            if (entries.size() > NEW_MOON_CACHE_MAX_ENTRIES) {
                entries.removeFirst();
            }
            return bounds;
        }
    }
}

package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.types.Elements.DayNightSegment.DAY;
import static io.github.ishankgupta95.panchang.types.Elements.DayNightSegment.NIGHT;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedDurMuhurtaPeriod;
import io.github.ishankgupta95.panchang.types.Elements.DayNightSegment;
import java.time.Instant;
import java.util.List;

public final class DurMuhurta {
    private record Ordinal(int ordinal, DayNightSegment segment) {
    }

    /** Dur Muhurta ordinals per Vara, from the Muhurta-Chintamani table. */
    private static final List<List<Ordinal>> DUR_MUHURTA_ORDINALS = List.of(
        List.of(new Ordinal(13, DAY)),
        List.of(new Ordinal(8, DAY), new Ordinal(11, DAY)),
        List.of(new Ordinal(3, DAY), new Ordinal(6, NIGHT)),
        List.of(new Ordinal(7, DAY)),
        List.of(new Ordinal(5, DAY), new Ordinal(11, DAY)),
        List.of(new Ordinal(3, DAY), new Ordinal(8, DAY)),
        List.of(new Ordinal(0, DAY), new Ordinal(1, DAY)));

    private DurMuhurta() {
    }

    /** {@code varaIndex} 0 = Sunday … 6 = Saturday. */
    public static List<UnlocalizedDurMuhurtaPeriod> computeDurMuhurta(
        long sunriseMs, long sunsetMs, long nextSunriseMs, int varaIndex) {
        double dayMuhurtaMs = (sunsetMs - sunriseMs) / 15.0;
        double nightMuhurtaMs = (nextSunriseMs - sunsetMs) / 15.0;

        return DUR_MUHURTA_ORDINALS.get(varaIndex).stream().map(entry -> {
            int ordinal = entry.ordinal;
            double baseMs = entry.segment == DAY ? sunriseMs : sunsetMs;
            double muhurtaMs = entry.segment == DAY ? dayMuhurtaMs : nightMuhurtaMs;
            return new UnlocalizedDurMuhurtaPeriod(
                Instant.ofEpochMilli((long) (baseMs + ordinal * muhurtaMs)),
                Instant.ofEpochMilli((long) (baseMs + (ordinal + 1) * muhurtaMs)),
                entry.segment);
        }).toList();
    }
}

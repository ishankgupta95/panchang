package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedHoraSlot;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedInfo;
import io.github.ishankgupta95.panchang.internal.utils.Slots;
import java.time.Instant;
import java.util.List;
import java.util.function.IntFunction;

public final class Hora {
    /**
     * Planet indices are Chaldean order: Sun(0), Venus(1), Mercury(2), Moon(3), Saturn(4), Jupiter(5), Mars(6).
     */
    private static final List<Integer> DAY_FIRST_HORA = Slots.VARA_CHALDEAN_START;

    private Hora() {
    }

    private static List<UnlocalizedHoraSlot> buildHoras(
        long referenceMs, long durationMs, int firstPlanetIndex, IntFunction<String> nameFn, int count) {
        return Slots.buildEqualSlots(referenceMs, durationMs, count, (i, startMs, endMs) -> {
            int planetIndex = (firstPlanetIndex + i) % 7;
            return new UnlocalizedHoraSlot(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs), planetIndex,
                nameFn.apply(planetIndex));
        });
    }

    /** {@code varaIndex} 0 = Sunday … 6 = Saturday. */
    public static UnlocalizedInfo<UnlocalizedHoraSlot> computeHora(
        long sunriseMs, long sunsetMs, long nextSunriseMs, int varaIndex, IntFunction<String> nameFn) {
        long dayMs = sunsetMs - sunriseMs;
        long nightMs = nextSunriseMs - sunsetMs;
        int firstDay = DAY_FIRST_HORA.get(varaIndex);
        int firstNight = (firstDay + 12) % 7;

        return new UnlocalizedInfo<>(
            buildHoras(sunriseMs, dayMs, firstDay, nameFn, 12),
            buildHoras(sunsetMs, nightMs, firstNight, nameFn, 12));
    }
}

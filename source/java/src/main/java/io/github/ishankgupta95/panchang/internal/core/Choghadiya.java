package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.AUSPICIOUS;
import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.INAUSPICIOUS;
import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.NEUTRAL;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedChoghadiyaSlot;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedInfo;
import io.github.ishankgupta95.panchang.internal.utils.Slots;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;

public final class Choghadiya {
    private static final List<ChoghadiyaQuality> CHOGHADIYA_QUALITY = List.of(
        INAUSPICIOUS, // 0 Udveg (Sun)
        NEUTRAL, // 1 Char (Venus)
        AUSPICIOUS, // 2 Labh (Mercury)
        AUSPICIOUS, // 3 Amrit (Moon), most auspicious
        INAUSPICIOUS, // 4 Kaal (Saturn)
        AUSPICIOUS, // 5 Shubh (Jupiter)
        INAUSPICIOUS); // 6 Rog (Mars)

    private static final List<Integer> DAY_START_INDEX = Slots.VARA_CHALDEAN_START;

    /** Night runs its own succession, not the day cycle restarted at another name. */
    private static final List<Integer> NIGHT_SEQUENCE = List.of(0, 5, 3, 1, 6, 4, 2);

    /** Position in {@link #NIGHT_SEQUENCE} of each weekday's first night slot. */
    private static final List<Integer> NIGHT_START_POS = List.of(1, 3, 5, 0, 2, 4, 6);

    private Choghadiya() {
    }

    private static List<UnlocalizedChoghadiyaSlot> buildSlots(long referenceMs, long durationMs,
        IntUnaryOperator indexFor, IntFunction<String> nameFn, Function<ChoghadiyaQuality, String> qualityNameFn,
        int count) {
        return Slots.buildEqualSlots(referenceMs, durationMs, count, (i, startMs, endMs) -> {
            int index = indexFor.applyAsInt(i);
            ChoghadiyaQuality quality = CHOGHADIYA_QUALITY.get(index);
            return new UnlocalizedChoghadiyaSlot(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs), index,
                nameFn.apply(index), quality, qualityNameFn.apply(quality));
        });
    }

    /** {@code varaIndex} 0 = Sunday … 6 = Saturday. */
    public static UnlocalizedInfo<UnlocalizedChoghadiyaSlot> computeChoghadiya(long sunriseMs, long sunsetMs,
        long nextSunriseMs, int varaIndex, IntFunction<String> nameFn,
        Function<ChoghadiyaQuality, String> qualityNameFn) {
        long dayMs = sunsetMs - sunriseMs;
        long nightMs = nextSunriseMs - sunsetMs;

        int dayStart = DAY_START_INDEX.get(varaIndex);
        int nightPos = NIGHT_START_POS.get(varaIndex);

        return new UnlocalizedInfo<>(
            buildSlots(sunriseMs, dayMs, i -> (dayStart + i) % 7, nameFn, qualityNameFn, 8),
            buildSlots(sunsetMs, nightMs, i -> NIGHT_SEQUENCE.get((nightPos + i) % 7), nameFn, qualityNameFn, 8));
    }
}

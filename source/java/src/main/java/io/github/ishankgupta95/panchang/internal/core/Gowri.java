package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.AUSPICIOUS;
import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.INAUSPICIOUS;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedGowriSlot;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedInfo;
import io.github.ishankgupta95.panchang.internal.utils.Slots;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

public final class Gowri {
    /** Per the Pambu-Panchangam labels; this Tamil table has no neutral slots, unlike North-Indian variants. */
    private static final List<ChoghadiyaQuality> GOWRI_QUALITY = List.of(
        AUSPICIOUS, // 0 Udyog (Uthi: Good)
        AUSPICIOUS, // 1 Amrit (Amirdha: Best)
        INAUSPICIOUS, // 2 Roga (Rogam: Evil)
        AUSPICIOUS, // 3 Laabh (Laabam: Gain)
        AUSPICIOUS, // 4 Shubh (Sugam: Good)
        INAUSPICIOUS, // 5 Kaal (Visham: Bad)
        AUSPICIOUS, // 6 Dhan (Dhanam: Wealth)
        INAUSPICIOUS); // 7 Chal (Soram: Bad)

    /**
     * Verbatim from the Pambu Panchangam table (rows Sun=0 … Sat=6), NOT a rotating cycle: the columns are not even
     * permutations.
     */
    private static final List<List<Integer>> DAY_GRID = List.of(
        List.of(0, 1, 2, 3, 6, 4, 7, 5), // Sun: Udyog Amrit Roga Laabh Dhan Shubh Chal Kaal
        List.of(1, 5, 2, 3, 6, 4, 7, 0), // Mon: Amrit Kaal Roga Laabh Dhan Shubh Chal Udyog
        List.of(2, 3, 6, 4, 7, 0, 5, 1), // Tue: Roga Laabh Dhan Shubh Chal Udyog Kaal Amrit
        List.of(3, 6, 4, 7, 5, 0, 1, 2), // Wed: Laabh Dhan Shubh Chal Kaal Udyog Amrit Roga
        List.of(6, 4, 7, 0, 1, 5, 2, 3), // Thu: Dhan Shubh Chal Udyog Amrit Kaal Roga Laabh
        List.of(4, 7, 0, 5, 1, 2, 3, 6), // Fri: Shubh Chal Udyog Kaal Amrit Roga Laabh Dhan
        List.of(7, 0, 5, 1, 2, 3, 6, 4)); // Sat: Chal Udyog Kaal Amrit Roga Laabh Dhan Shubh

    private static final List<List<Integer>> NIGHT_GRID = List.of(
        List.of(6, 4, 7, 5, 0, 1, 2, 3), // Sun: Dhan Shubh Chal Kaal Udyog Amrit Roga Laabh
        List.of(4, 7, 0, 1, 5, 2, 3, 6), // Mon: Shubh Chal Udyog Amrit Kaal Roga Laabh Dhan
        List.of(7, 0, 5, 1, 2, 3, 6, 4), // Tue: Chal Udyog Kaal Amrit Roga Laabh Dhan Shubh
        List.of(0, 1, 2, 3, 6, 4, 7, 5), // Wed: Udyog Amrit Roga Laabh Dhan Shubh Chal Kaal
        List.of(1, 5, 2, 3, 6, 4, 7, 0), // Thu: Amrit Kaal Roga Laabh Dhan Shubh Chal Udyog
        List.of(2, 3, 6, 4, 7, 0, 5, 1), // Fri: Roga Laabh Dhan Shubh Chal Udyog Kaal Amrit
        // Sat: Laabh Dhan Shubh Chal Udyog Kaal Amrit Chal (Chal twice, no Roga); verbatim from the source
        List.of(3, 6, 4, 7, 0, 5, 1, 7));

    private Gowri() {
    }

    private static List<UnlocalizedGowriSlot> buildSlots(long referenceMs, long durationMs, List<Integer> grid,
        IntFunction<String> nameFn, Function<ChoghadiyaQuality, String> qualityNameFn) {
        return Slots.buildEqualSlots(referenceMs, durationMs, 8, (i, startMs, endMs) -> {
            int index = grid.get(i);
            ChoghadiyaQuality quality = GOWRI_QUALITY.get(index);
            return new UnlocalizedGowriSlot(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs), index,
                nameFn.apply(index), quality, qualityNameFn.apply(quality));
        });
    }

    /**
     * The 16 Gowri Panchangam (Gowri Nalla Neram) slots for a day, 8 per half; {@code varaIndex} 0 = Sunday … 6 =
     * Saturday (any other value is {@code INVALID_INPUT}, an instant that is no date {@code INVALID_DATE}),
     * {@code nameFn} names slot index 0-7.
     */
    public static UnlocalizedInfo<UnlocalizedGowriSlot> computeGowriPanchangam(long sunriseMs, long sunsetMs,
        long nextSunriseMs, int varaIndex, IntFunction<String> nameFn,
        Function<ChoghadiyaQuality, String> qualityNameFn) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        Validation.assertVaraIndex(varaIndex, "varaIndex");
        long dayMs = sunsetMs - sunriseMs;
        long nightMs = nextSunriseMs - sunsetMs;

        return new UnlocalizedInfo<>(
            buildSlots(sunriseMs, dayMs, DAY_GRID.get(varaIndex), nameFn, qualityNameFn),
            buildSlots(sunsetMs, nightMs, NIGHT_GRID.get(varaIndex), nameFn, qualityNameFn));
    }
}

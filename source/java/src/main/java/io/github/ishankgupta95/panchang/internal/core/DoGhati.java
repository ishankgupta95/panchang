package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.AUSPICIOUS;
import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.INAUSPICIOUS;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedDoGhatiSlot;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedInfo;
import io.github.ishankgupta95.panchang.internal.utils.Slots;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

public final class DoGhati {
    /** Each muhurta has a fixed presiding deity, so the sequence does NOT rotate by weekday. */
    private static final List<ChoghadiyaQuality> DO_GHATI_QUALITY = List.of(
        INAUSPICIOUS, // 0 Rudra
        INAUSPICIOUS, // 1 Uraga
        AUSPICIOUS, // 2 Mitra
        INAUSPICIOUS, // 3 Pitara
        AUSPICIOUS, // 4 Vasu
        AUSPICIOUS, // 5 Ambu
        AUSPICIOUS, // 6 Vishwedeva
        AUSPICIOUS, // 7 Vidhi
        AUSPICIOUS, // 8 Brahma
        AUSPICIOUS, // 9 Indra
        INAUSPICIOUS, // 10 Indragni
        INAUSPICIOUS, // 11 Daitya
        AUSPICIOUS, // 12 Varuna
        AUSPICIOUS, // 13 Aryama
        INAUSPICIOUS, // 14 Bhaga
        INAUSPICIOUS, // 15 Ishwara
        INAUSPICIOUS, // 16 Ajaikapada
        AUSPICIOUS, // 17 Ahirbudhnya
        AUSPICIOUS, // 18 Pusha
        AUSPICIOUS, // 19 Ashwini
        INAUSPICIOUS, // 20 Yama
        INAUSPICIOUS, // 21 Agni
        AUSPICIOUS, // 22 Brahma
        AUSPICIOUS, // 23 Chandra
        AUSPICIOUS, // 24 Aditi
        AUSPICIOUS, // 25 Brihaspati
        AUSPICIOUS, // 26 Vishnu
        AUSPICIOUS, // 27 Surya
        AUSPICIOUS, // 28 Tvashta
        AUSPICIOUS); // 29 Samirana

    private DoGhati() {
    }

    private static List<UnlocalizedDoGhatiSlot> buildSlots(long referenceMs, long durationMs, int indexBase,
        IntFunction<String> nameFn, Function<ChoghadiyaQuality, String> qualityNameFn) {
        return Slots.buildEqualSlots(referenceMs, durationMs, 15, (i, startMs, endMs) -> {
            int index = indexBase + i;
            ChoghadiyaQuality quality = DO_GHATI_QUALITY.get(index);
            return new UnlocalizedDoGhatiSlot(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs), index,
                nameFn.apply(index), quality, qualityNameFn.apply(quality));
        });
    }

    /**
     * The 30 Do Ghati Muhurta slots for a Hindu day, day and night each split into 15 equal slots.
     *
     * @param nameFn Translated muhurta name for index 0-29
     */
    public static UnlocalizedInfo<UnlocalizedDoGhatiSlot> computeDoGhati(long sunriseMs, long sunsetMs,
        long nextSunriseMs, IntFunction<String> nameFn, Function<ChoghadiyaQuality, String> qualityNameFn) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        long dayMs = sunsetMs - sunriseMs;
        long nightMs = nextSunriseMs - sunsetMs;

        return new UnlocalizedInfo<>(
            buildSlots(sunriseMs, dayMs, 0, nameFn, qualityNameFn),
            buildSlots(sunsetMs, nightMs, 15, nameFn, qualityNameFn));
    }
}

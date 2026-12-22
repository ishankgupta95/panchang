package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UtcWindow;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import java.time.Instant;
import java.util.List;

public final class Inauspicious {
    private Inauspicious() {
    }

    public static UtcWindow computeInauspiciousPeriod(
        long sunriseMs, long sunsetMs, int varaIndex, List<Integer> slotTable) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        Validation.assertVaraIndex(varaIndex, "varaIndex");
        double dayDurationMs = sunsetMs - sunriseMs;
        double slotDurationMs = dayDurationMs / 8;
        int slotIndex = slotTable.get(varaIndex);

        long start = (long) (sunriseMs + slotIndex * slotDurationMs);
        long end = (long) (start + slotDurationMs);

        return new UtcWindow(Instant.ofEpochMilli(start), Instant.ofEpochMilli(end));
    }

    /**
     * Rahu Kalam: one of the 8 equal daytime slots, chosen by weekday ({@code varaIndex} 0 = Sunday … 6 = Saturday; any
     * other value is {@code INVALID_INPUT}, an instant that is no date {@code INVALID_DATE}).
     */
    public static UtcWindow computeRahuKalam(long sunriseMs, long sunsetMs, int varaIndex) {
        return computeInauspiciousPeriod(sunriseMs, sunsetMs, varaIndex, Constants.RAHU_KALAM_SLOTS);
    }

    /**
     * Gulika Kalam: the inauspicious period ruled by Saturn's son Gulika ({@code varaIndex} 0 = Sunday … 6 = Saturday;
     * any other value is {@code INVALID_INPUT}).
     */
    public static UtcWindow computeGulikaKalam(long sunriseMs, long sunsetMs, int varaIndex) {
        return computeInauspiciousPeriod(sunriseMs, sunsetMs, varaIndex, Constants.GULIKA_SLOTS);
    }

    /**
     * Yamaganda: the inauspicious period associated with Yama ({@code varaIndex} 0 = Sunday … 6 = Saturday; any other
     * value is {@code INVALID_INPUT}).
     */
    public static UtcWindow computeYamaganda(long sunriseMs, long sunsetMs, int varaIndex) {
        return computeInauspiciousPeriod(sunriseMs, sunsetMs, varaIndex, Constants.YAMAGANDA_SLOTS);
    }
}

package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UtcWindow;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import java.time.Instant;
import java.util.List;
import java.util.function.LongToDoubleFunction;

public final class Muhurta {
    private Muhurta() {
    }

    /** {@code new Date} of both ends, which cuts a fraction off. */
    private static UtcWindow window(double startMs, double endMs) {
        return new UtcWindow(Instant.ofEpochMilli((long) startMs), Instant.ofEpochMilli((long) endMs));
    }

    /**
     * {@code lengthMs} from the whole millisecond {@code startMs} falls in, so its fraction is lost before the end is
     * calculated.
     */
    private static UtcWindow windowFrom(double startMs, double lengthMs) {
        long start = (long) startMs;
        return window(start, start + lengthMs);
    }

    /**
     * Abhijit Muhurta: the 8th of 15 equal day-muhurtas, centred on local noon; null on Wednesday ({@code varaIndex} 3,
     * counting 0 = Sunday), held inauspicious. {@code varaIndex} may be null.
     */
    public static UtcWindow computeAbhijitMuhurta(long sunriseMs, long sunsetMs, Integer varaIndex) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        if (varaIndex != null && varaIndex == 3) {
            return null;
        }

        double dayDurationMs = sunsetMs - sunriseMs;
        double muhurtaDurationMs = dayDurationMs / 15;
        return windowFrom(sunriseMs + 7 * muhurtaDurationMs, muhurtaDurationMs);
    }

    /**
     * Brahma Muhurta: the 14th of the 15 night-muhurtas, from two night-muhurtas to one before sunrise (about 96 to 48
     * min at an equinox). With only these two instants the night is taken as 24 h minus the daylight
     * ({@code sunset - sunrise}); {@code getDailyPanchang} measures it from sunset to the next sunrise instead, the
     * night Pratah Sandhya uses, which moves the window by seconds and puts its midpoint exactly on Pratah Sandhya's
     * start.
     */
    public static UtcWindow computeBrahmaMuhurta(long sunriseMs, long sunsetMs) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        return brahmaMuhurtaForNight(sunriseMs, 86_400_000 - (sunsetMs - sunriseMs));
    }

    /** Brahma Muhurta for a night of {@code nightDurationMs}: {@code [sunrise - 2N/15, sunrise - N/15]}. */
    public static UtcWindow brahmaMuhurtaForNight(long sunriseMs, long nightDurationMs) {
        double muhurtaDurationMs = nightDurationMs / 15.0;
        long end = (long) (sunriseMs - muhurtaDurationMs);
        return window(end - muhurtaDurationMs, end);
    }

    /** Vijaya Muhurta: the 11th of 15 equal day-muhurtas. */
    public static UtcWindow computeVijayaMuhurta(long sunriseMs, long sunsetMs) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        double dayDurationMs = sunsetMs - sunriseMs;
        double muhurtaDurationMs = dayDurationMs / 15;
        return windowFrom(sunriseMs + 10 * muhurtaDurationMs, muhurtaDurationMs);
    }

    /** Godhuli Muhurta: a fixed 48 min symmetric about sunset, the modern panchang convention. */
    public static UtcWindow computeGodhuliMuhurta(long sunsetMs) {
        Validation.validateDate(sunsetMs, Years.ANY);
        final long halfMs = 24 * 60_000;
        return new UtcWindow(Instant.ofEpochMilli(sunsetMs - halfMs), Instant.ofEpochMilli(sunsetMs + halfMs));
    }

    /** Nishita Muhurta: the 8th of 15 night-muhurtas; Janmashtami anchors here. */
    public static UtcWindow computeNishitaMuhurta(long sunsetMs, long nextSunriseMs) {
        Validation.validateDate(sunsetMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        double nightDurationMs = nextSunriseMs - sunsetMs;
        double muhurtaDurationMs = nightDurationMs / 15;
        return windowFrom(sunsetMs + 7 * muhurtaDurationMs, muhurtaDurationMs);
    }

    /**
     * Amrit Kala windows of a Hindu day, anchored at each nakshatra's OWN start and belonging to the day their START
     * falls in. {@code getMoon} returns degrees in [0, 360); a nakshatra read outside 0..26 from an unwrapped value
     * contributes none.
     */
    public static List<UtcWindow> computeAmritKalaWindows(
        long sunriseMs, long nextSunriseMs, LongToDoubleFunction getMoon) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        return Varjyam.collectNakshatraOffsetWindows(sunriseMs, nextSunriseMs, getMoon,
            (nakshatraIndex, nakshatraStartMs, nakshatraEndMs) -> {
                if (nakshatraIndex < 0 || nakshatraIndex >= AMRIT_KALA_OFFSET_GHATIKAS.size()) {
                    return List.of();
                }
                double ghatikaMs = (nakshatraEndMs - nakshatraStartMs) / 60.0;
                double startMs = nakshatraStartMs + AMRIT_KALA_OFFSET_GHATIKAS.get(nakshatraIndex) * ghatikaMs;
                // Unlike the muhurtas, the end is calculated from the start with its fraction.
                return List.of(window(startMs, startMs + 4 * ghatikaMs));
            });
    }

    /** Madhyahna: solar noon ±24 min (one muhurta); Ganesh Chaturthi anchors here. */
    public static UtcWindow computeMadhyahna(long sunriseMs, long sunsetMs) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        final double halfMs = 24 * 60_000;
        double noonMs = (sunriseMs + sunsetMs) / 2.0;
        return window(noonMs - halfMs, noonMs + halfMs);
    }

    /** Pratah Sandhya: {@code nightDuration / 10} ending exactly at sunrise; asymmetric by convention. */
    public static UtcWindow computePratahSandhya(long sunriseMs, long sunsetMs, long nextSunriseMs) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(sunsetMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        double widthMs = (nextSunriseMs - sunsetMs) / 10.0;
        return window(sunriseMs - widthMs, sunriseMs);
    }

    /** Sayahna Sandhya: {@code nightDuration / 10} starting exactly at sunset; asymmetric by convention. */
    public static UtcWindow computeSayahnaSandhya(long sunsetMs, long nextSunriseMs) {
        Validation.validateDate(sunsetMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        double widthMs = (nextSunriseMs - sunsetMs) / 10.0;
        return window(sunsetMs, sunsetMs + widthMs);
    }

    /**
     * Recovered from the reference almanac's corpus: no published Amrita-Ghati table uses this start-of-nakshatra
     * anchoring.
     */
    public static final List<Integer> AMRIT_KALA_OFFSET_GHATIKAS = List.of(
        42, // 0 Ashwini
        48, // 1 Bharani
        54, // 2 Krittika
        52, // 3 Rohini
        38, // 4 Mrigashira
        35, // 5 Ardra
        54, // 6 Punarvasu
        44, // 7 Pushya
        56, // 8 Ashlesha
        54, // 9 Magha
        44, // 10 Purva Phalguni
        42, // 11 Uttara Phalguni
        45, // 12 Hasta
        44, // 13 Chitra
        38, // 14 Swati
        38, // 15 Vishakha
        34, // 16 Anuradha
        38, // 17 Jyeshtha
        44, // 18 Mula
        48, // 19 Purva Ashadha
        44, // 20 Uttara Ashadha
        34, // 21 Shravana
        34, // 22 Dhanishtha
        42, // 23 Shatabhisha
        40, // 24 Purva Bhadrapada
        48, // 25 Uttara Bhadrapada
        54); // 26 Revati
}

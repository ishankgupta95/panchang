package io.github.ishankgupta95.panchang.internal.utils;

import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.AUSPICIOUS;
import static io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality.INAUSPICIOUS;

import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class Constants {
    private Constants() {
    }

    public static final double TITHI_SPAN = 12;
    public static final double NAKSHATRA_SPAN = 360.0 / 27;
    public static final double NAKSHATRA_PADA_SPAN = NAKSHATRA_SPAN / 4;
    public static final double YOGA_SPAN = 360.0 / 27;
    public static final double KARANA_SPAN = 6;
    public static final double RASHI_SPAN = 30;

    /** Nakshatra index (0 = Ashwini … 26 = Revati). Expects a longitude in [0, 360). */
    public static int nakshatraOf(double siderealLongitude) {
        return (int) Math.floor(siderealLongitude / NAKSHATRA_SPAN);
    }

    /** Rashi index (0 = Mesha … 11 = Meena) for a sidereal longitude in [0, 360). */
    public static int rashiOf(double siderealLongitude) {
        return (int) Math.floor(siderealLongitude / RASHI_SPAN);
    }

    public static final List<Integer> RAHU_KALAM_SLOTS = List.of(7, 1, 6, 4, 5, 3, 2);
    public static final List<Integer> YAMAGANDA_SLOTS = List.of(4, 3, 2, 1, 0, 6, 5);
    public static final List<Integer> GULIKA_SLOTS = List.of(6, 5, 4, 3, 2, 1, 0);

    public static final List<String> ENGLISH_DAY_NAMES =
        List.of("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday");

    public static final int TOTAL_TITHIS = 30;
    public static final int TOTAL_NAKSHATRAS = 27;
    public static final int TOTAL_YOGAS = 27;
    public static final int TOTAL_KARANAS = 60;

    public static final int MAX_DAILY_TITHIS = 3;
    public static final int MAX_DAILY_NAKSHATRAS = 3;
    public static final int MAX_DAILY_YOGAS = 3;
    public static final int MAX_DAILY_KARANAS = 5;

    public static final double TITHI_SEARCH_HOURS = 36;
    public static final double NAKSHATRA_SEARCH_HOURS = 36;
    public static final double YOGA_SEARCH_HOURS = 36;
    public static final double KARANA_SEARCH_HOURS = 18;

    public static final List<Integer> VARJYAM_OFFSET_GHATIKAS = List.of(
        50, // 0 Ashwini
        24, // 1 Bharani
        30, // 2 Krittika
        40, // 3 Rohini
        14, // 4 Mrigashira
        21, // 5 Ardra
        30, // 6 Punarvasu
        20, // 7 Pushya
        32, // 8 Ashlesha
        30, // 9 Magha
        20, // 10 Purva Phalguni
        18, // 11 Uttara Phalguni
        21, // 12 Hasta
        20, // 13 Chitra
        14, // 14 Swati
        14, // 15 Vishakha
        10, // 16 Anuradha
        14, // 17 Jyeshtha
        56, // 18 Mula
        24, // 19 Purva Ashadha
        20, // 20 Uttara Ashadha
        10, // 21 Shravana
        10, // 22 Dhanishta
        18, // 23 Shatabhisha
        16, // 24 Purva Bhadrapada
        24, // 25 Uttara Bhadrapada
        30); // 26 Revati

    /** By nakshatra: only Mula has a second spell. */
    public static final Map<Integer, Integer> VARJYAM_SECOND_OFFSET_GHATIKAS = Map.of(18, 20);

    private static List<List<Integer>> buildAnandadiTable() {
        List<List<Integer>> rows = new ArrayList<>();
        for (int v = 0; v < 7; v++) {
            List<Integer> row = new ArrayList<>();
            for (int n27 = 0; n27 < 27; n27++) {
                int n28 = n27 < 21 ? n27 : n27 + 1;
                row.add((n28 - 4 * v + 28) % 28);
            }
            rows.add(List.copyOf(row));
        }
        return List.copyOf(rows);
    }

    public static final List<List<Integer>> ANANDADI_TABLE = buildAnandadiTable();

    /** Quality per Anandadi yoga, 0..27 in canonical name order, following the reference almanac. */
    public static final List<ChoghadiyaQuality> ANANDADI_QUALITY = List.of(
        AUSPICIOUS, // 0 Ananda
        INAUSPICIOUS, // 1 Kaladanda
        INAUSPICIOUS, // 2 Dhumra
        AUSPICIOUS, // 3 Prajapati
        AUSPICIOUS, // 4 Saumya
        INAUSPICIOUS, // 5 Dhwanksha
        AUSPICIOUS, // 6 Dhwaja
        AUSPICIOUS, // 7 Shrivatsa
        INAUSPICIOUS, // 8 Vajra
        INAUSPICIOUS, // 9 Mudgara
        AUSPICIOUS, // 10 Chhatra
        AUSPICIOUS, // 11 Maitra
        AUSPICIOUS, // 12 Manasa
        AUSPICIOUS, // 13 Padma
        INAUSPICIOUS, // 14 Lumba
        INAUSPICIOUS, // 15 Utpaata
        INAUSPICIOUS, // 16 Mrityu
        INAUSPICIOUS, // 17 Kana
        AUSPICIOUS, // 18 Siddhi
        AUSPICIOUS, // 19 Shubha
        AUSPICIOUS, // 20 Amrita
        INAUSPICIOUS, // 21 Musala
        INAUSPICIOUS, // 22 Gada
        AUSPICIOUS, // 23 Matanga
        INAUSPICIOUS, // 24 Raksha
        AUSPICIOUS, // 25 Charma
        AUSPICIOUS, // 26 Sthira
        AUSPICIOUS); // 27 Vardhamana

    public static final int TOTAL_ANANDADI_YOGAS = 28;
}

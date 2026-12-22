package io.github.ishankgupta95.panchang.internal.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/core/specialYogasData.ts` by
 * `bash generate/tables/tables.sh`.
 */
public final class SpecialYogasData {
    private SpecialYogasData() {}

    /** Amrit Siddhi Yoga: one qualifying Moon-nakshatra per vara (Kalamrita / Muhurta Parijata). */
    public static final Map<Integer, Integer> AMRIT_SIDDHI_TABLE = amritSiddhiTable();

    /**
     * Recovered from the reference almanac's published windows; where secondary almanacs give Ashlesha for Sunday, the reference almanac's Ashwini stands.
     */
    public static final Map<Integer, List<Integer>> SARVARTHA_SIDDHI_TABLE = sarvarthaSiddhiTable();

    /** Bhadra tithis (Dvitiya, Saptami, Dwadashi), numbered within the paksha. */
    public static final List<Integer> PUSHKAR_BHADRA_TITHIS = List.of(2, 7, 12);

    public static final List<Integer> PUSHKAR_VARAS = List.of(0, 2, 6);

    /** The "dwi-paada" nakshatras, quarters split across two rashis (Muhurta-chintamani Ch. 6). */
    public static final List<Integer> DWIPUSHKAR_NAKSHATRAS = List.of(4, 13, 22);

    /** The "tri-paada" nakshatras, quarters split across three rashis (Muhurta-chintamani Ch. 6). */
    public static final List<Integer> TRIPUSHKAR_NAKSHATRAS = List.of(2, 6, 11, 15, 20, 24);

    /**
     * Muhurta-chintamani 6.32, keyed on the within-paksha tithi number (1-15), not the global index; either paksha. Regional sixth rows not adopted.
     */
    public static final Map<Integer, List<Integer>> JWALAMUKHI_TABLE = jwalamukhiTable();

    /**
     * 1-based Moon-from-Sun distance in the 28-scheme, Abhijit counted as the 22nd: NOT the weekday × nakshatra subset commentaries describe.
     */
    public static final List<Integer> AADAL_DISTANCES = List.of(2, 7, 9, 14, 16, 21, 23, 28);

    public static final List<Integer> VIDAAL_DISTANCES = List.of(3, 6, 10, 13, 17, 20, 24, 27);

    /**
     * 1-based distance in the 27-scheme (Abhijit NOT counted, unlike Aadal/Vidaal); no weekday filter, per the reference almanac, unlike Ravi Pushya.
     */
    public static final List<Integer> RAVI_DISTANCES = List.of(4, 6, 9, 10, 13, 20);

    /** 27-scheme index → 1-based 28-scheme position, Abhijit inserted as 22. */
    public static int to28(int nak27) {
        return nak27 < 21 ? nak27 + 1 : nak27 + 2;
    }

    private static Map<Integer, Integer> amritSiddhiTable() {
        Map<Integer, Integer> map = new LinkedHashMap<>();
        map.put(0, 12);
        map.put(1, 4);
        map.put(2, 0);
        map.put(3, 16);
        map.put(4, 7);
        map.put(5, 26);
        map.put(6, 3);
        return Collections.unmodifiableMap(map);
    }

    private static Map<Integer, List<Integer>> sarvarthaSiddhiTable() {
        Map<Integer, List<Integer>> map = new LinkedHashMap<>();
        map.put(0, List.of(0, 7, 11, 12, 18, 20, 25));
        map.put(1, List.of(3, 4, 7, 16, 21));
        map.put(2, List.of(0, 2, 8, 25));
        map.put(3, List.of(2, 3, 4, 12, 16));
        map.put(4, List.of(0, 6, 7, 16, 26));
        map.put(5, List.of(0, 6, 16, 21, 26));
        map.put(6, List.of(3, 14, 21));
        return Collections.unmodifiableMap(map);
    }

    private static Map<Integer, List<Integer>> jwalamukhiTable() {
        Map<Integer, List<Integer>> map = new LinkedHashMap<>();
        map.put(1, List.of(18));
        map.put(5, List.of(1));
        map.put(8, List.of(2));
        map.put(9, List.of(3));
        map.put(10, List.of(8));
        return Collections.unmodifiableMap(map);
    }
}

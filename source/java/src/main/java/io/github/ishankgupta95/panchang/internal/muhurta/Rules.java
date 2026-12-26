package io.github.ishankgupta95.panchang.internal.muhurta;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/muhurta/rules/index.ts` by
 * `bash generate/tables/tables.sh`.
 *
 * Lists drawn from Muhurta-chintamani Chs. 4, 9, 16; Muhurta-darpana; BPHS Ch. 28;
 * K.S. Charak's *Predictive Astrology* Ch. 23; the tithi x vara combinations live in
 * `varaTithiYogas.ts`. Tithi 0..14 Shukla, 15..29 Krishna; vara 0 = Sunday … 6 = Saturday.
 */
public final class Rules {
    private Rules() {}

    public record StockWindowRule(
            List<Integer> nakshatras,
            List<Integer> tithis,
            List<Integer> varas,
            List<Integer> excludeYogas,
            Boolean excludeVishti,
            Boolean excludeFixedKaranas,
            Boolean excludeGandanta,
            Double daylightShare,
            Double latestStartHours
    ) {}

    public record StockMuhurtaRule(
            String occasion,
            String name,
            List<Integer> auspiciousTithis,
            List<Integer> inauspiciousTithis,
            List<Integer> auspiciousNakshatras,
            List<Integer> auspiciousVaras,
            List<Integer> inauspiciousVaras,
            Boolean excludeAdhikaMasa,
            Boolean excludeEclipse,
            Boolean excludeKharmas,
            Boolean excludeChaturmas,
            Boolean excludeAmavasya,
            List<Integer> excludeSolarMonths,
            List<Integer> excludeLunarMonths,
            Boolean excludePitruPaksha,
            Boolean excludeCombustion,
            StockWindowRule window
    ) {}

    /**
     * The windows are those the reference almanac prints: any weekday and any tithi, while one of the eleven nakshatras
     * runs, outside the nine bad yogas, Bhadra, the fixed karanas and gandanta. The tithi and weekday lists, which it gives
     * as advice, only rank the days.
     *
     * The months are the North Indian custom: no wedding in Kharmas, in Chaturmas, or with the Sun in Karka even before
     * Chaturmas opens. Tamil custom allows Panguni (Meena) and Aavani (Simha), and avoids Aadi, Purattasi and Margazhi:
     * spread this rule with both flags off and `excludeSolarMonths: [3, 5, 8]`.
     */
    public static final StockMuhurtaRule VIVAH_RULE = new StockMuhurtaRule(
        "vivah", "Vivah (wedding)", List.of(1, 2, 4, 6, 10, 12, 16, 17, 19, 21, 25, 27),
        List.of(3, 8, 13, 18, 23, 28, 7, 22, 14, 29),
        List.of(3, 4, 9, 11, 12, 14, 16, 18, 20, 25, 26), List.of(1, 3, 4, 5), List.of(0, 2, 6),
        true, null, true, true, null, List.of(3), null, null, true,
        new StockWindowRule(
            List.of(3, 4, 9, 11, 12, 14, 16, 18, 20, 25, 26), null, null,
            List.of(0, 5, 8, 9, 12, 14, 16, 18, 26), true, true, true, null, null
        )
    );

    /**
     * The windows are those the reference almanac prints, which do not avoid Bhadra. It chooses housewarming days by the
     * lunar month, not by Kharmas or Chaturmas: only Vaishakha, Jyeshtha, Kartika, Margashirsha, Magha and Phalguna
     * (amanta). Set `excludeKharmas` and `excludeChaturmas` too for the stricter custom.
     */
    public static final StockMuhurtaRule GRIHA_PRAVESH_RULE = new StockMuhurtaRule(
        "grihaPravesh", "Griha Pravesh (housewarming)",
        List.of(1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25), null,
        List.of(3, 4, 11, 13, 16, 20, 25, 26), List.of(1, 3, 4, 5, 6), List.of(0, 2), true,
        null, null, null, true, null, List.of(0, 3, 4, 5, 6, 9), null, true,
        new StockWindowRule(
            List.of(3, 4, 11, 13, 16, 20, 25, 26),
            List.of(1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25), List.of(1, 3, 4, 5, 6),
            null, null, null, null, null, null
        )
    );

    /**
     * On the eleventh or twelfth day after the birth no muhurta is needed. No month bars it, nor does combustion.
     */
    public static final StockMuhurtaRule NAMAKARANA_RULE = new StockMuhurtaRule(
        "namakarana", "Namakarana (naming ceremony)",
        List.of(0, 1, 2, 4, 6, 9, 10, 11, 12, 15, 16, 17, 19, 21, 24, 25, 26, 27), null,
        List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26), List.of(1, 3, 4, 5),
        null, null, true, null, null, null, null, null, null, null,
        new StockWindowRule(
            List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26),
            List.of(0, 1, 2, 4, 6, 9, 10, 11, 12, 15, 16, 17, 19, 21, 24, 25, 26, 27),
            List.of(1, 3, 4, 5), List.of(16, 26), true, null, null, 1.0, null
        )
    );

    /** Vijayadashami, inside Chaturmas, is the best-known day for it, so no month is barred. */
    public static final StockMuhurtaRule VIDYARAMBH_RULE = new StockMuhurtaRule(
        "vidyarambh", "Vidyarambh (commencement of education)",
        List.of(1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26), null,
        List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26), List.of(0, 3, 4, 5),
        List.of(1, 2, 6), true, null, null, null, null, null, null, null, null,
        new StockWindowRule(
            List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26),
            List.of(1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26), List.of(0, 3, 4, 5),
            List.of(16, 26), true, null, null, 1.0, null
        )
    );

    /**
     * The classical "shopping" muhurta, also used for gold and property. The windows are those the reference almanac
     * prints: Kharmas, Chaturmas, Bhadra and combustion do not bar them, and none may open later than 15 hours after sunrise.
     */
    public static final StockMuhurtaRule VAHAN_KHARIDI_RULE = new StockMuhurtaRule(
        "vahanKharidi", "Vahan Kharidi (vehicle purchase)",
        List.of(2, 4, 5, 7, 9, 10, 12, 14, 15, 17, 19, 20, 22, 24, 25, 27), null,
        List.of(3, 4, 6, 7, 16, 12, 13, 14, 21, 22, 23, 26), List.of(0, 1, 3, 4, 5),
        List.of(2, 6), true, null, null, null, null, null, null, true, null,
        new StockWindowRule(
            List.of(3, 4, 6, 7, 16, 12, 13, 14, 21, 22, 23, 26),
            List.of(2, 4, 5, 7, 9, 10, 12, 14, 15, 17, 19, 20, 22, 24, 25, 27),
            List.of(0, 1, 3, 4, 5), null, null, null, null, null, 15.0
        )
    );

    /** Tied to the child's age, so no month bars it, nor does combustion. */
    public static final StockMuhurtaRule ANNAPRASHAN_RULE = new StockMuhurtaRule(
        "annaprashan", "Annaprashan (first solid food)",
        List.of(1, 2, 4, 6, 9, 12, 14, 16, 17, 19, 21), null,
        List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26), List.of(1, 3, 4, 5),
        null, null, null, null, null, null, null, null, null, null,
        new StockWindowRule(
            List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26),
            List.of(1, 2, 4, 6, 9, 12, 14, 16, 17, 19, 21), List.of(1, 3, 4, 5), List.of(16, 26),
            true, null, null, 1.0, null
        )
    );

    /**
     * Uttarayana without Meena, and by day. Some almanacs do print days in Meena: `excludeSolarMonths: [3, 4, 5, 6, 7, 8]`.
     */
    public static final StockMuhurtaRule MUNDAN_RULE = new StockMuhurtaRule(
        "mundan", "Mundan (first hair-cutting)",
        List.of(1, 2, 4, 6, 9, 10, 12, 16, 17, 19, 21, 24, 25, 27), null,
        List.of(0, 4, 6, 7, 12, 13, 14, 17, 21, 22, 23, 26), List.of(1, 3, 4, 5), List.of(2, 6),
        true, true, null, true, null, List.of(3, 4, 5, 6, 7, 8, 11), null, null, true,
        new StockWindowRule(
            List.of(0, 4, 6, 7, 12, 13, 14, 17, 21, 22, 23, 26),
            List.of(1, 2, 4, 6, 9, 10, 12, 16, 17, 19, 21, 24, 25, 27), List.of(1, 3, 4, 5),
            List.of(16, 26), true, null, null, 1.0, null
        )
    );

    /**
     * Uttarayana, in the first two thirds of the day. The texts count Meena among its best months; for the custom that
     * leaves it out as Kharmas, spread this rule with `excludeKharmas`.
     */
    public static final StockMuhurtaRule UPANAYANAM_RULE = new StockMuhurtaRule(
        "upanayanam", "Upanayanam (sacred thread ceremony)",
        List.of(1, 2, 4, 9, 10, 11, 16, 17, 19), null,
        List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26), List.of(3, 4, 5),
        List.of(2, 6), true, true, null, true, null, List.of(3, 4, 5, 6, 7, 8), null, null,
        true,
        new StockWindowRule(
            List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26),
            List.of(1, 2, 4, 9, 10, 11, 16, 17, 19), List.of(0, 1, 3, 4, 5), List.of(16, 26), true,
            null, null, 0.6666666666666666, null
        )
    );

    public static final StockMuhurtaRule KARNAVEDHA_RULE = new StockMuhurtaRule(
        "karnavedha", "Karnavedha (ear piercing)",
        List.of(
            0, 1, 2, 4, 5, 6, 7, 9, 10, 11, 12, 15, 16, 17, 19, 20, 21, 22, 24, 25, 26, 27, 14
        ),
        null, List.of(0, 4, 6, 7, 12, 13, 16, 21, 22, 26), List.of(1, 3, 4, 5), null, true,
        null, true, true, null, null, null, null, null,
        new StockWindowRule(
            List.of(0, 4, 6, 7, 12, 13, 16, 21, 22, 26),
            List.of(
                0, 1, 2, 4, 5, 6, 7, 9, 10, 11, 12, 15, 16, 17, 19, 20, 21, 22, 24, 25, 26, 27, 14
            ),
            List.of(1, 3, 4, 5), List.of(16, 26), true, null, null, 1.0, null
        )
    );

    /**
     * Uttarayana of the fifth year. Vijayadashami, which many families use, is outside it: `vidyarambhRule` keeps it.
     */
    public static final StockMuhurtaRule AKSHARABHYASAM_RULE = new StockMuhurtaRule(
        "aksharabhyasam", "Aksharabhyasam (introduction to letters)",
        List.of(1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26), null,
        List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26), List.of(1, 3, 4, 5),
        null, true, null, null, null, null, List.of(3, 4, 5, 6, 7, 8), null, null, null,
        new StockWindowRule(
            List.of(0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26),
            List.of(1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26), List.of(1, 3, 4, 5),
            List.of(16, 26), true, null, null, 1.0, null
        )
    );

    /** Tied to the month of pregnancy, so no month bars it, nor does combustion. */
    public static final StockMuhurtaRule SEEMANTHAM_RULE = new StockMuhurtaRule(
        "seemantham", "Seemantham (Vedic baby shower)",
        List.of(0, 1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25, 27), null,
        List.of(3, 4, 6, 7, 11, 12, 14, 16, 18, 20, 21, 25), List.of(0, 2, 4), null, null, null,
        null, null, null, null, null, null, null,
        new StockWindowRule(
            List.of(3, 4, 6, 7, 11, 12, 14, 16, 18, 20, 21, 25),
            List.of(0, 1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25, 27), List.of(0, 2, 4),
            List.of(16, 26), true, null, null, 1.0, null
        )
    );

    /**
     * Almanacs agree on leaving out the Rikta tithis, Amavasya, Tuesday and Adhika months, and not on the rest.
     */
    public static final StockMuhurtaRule SHOP_OPENING_RULE = new StockMuhurtaRule(
        "shopOpening", "Shop / business opening",
        List.of(0, 1, 4, 5, 9, 10, 12, 15, 16, 19, 20, 24, 25, 27), null,
        List.of(3, 6, 7, 11, 12, 13, 16, 20, 21, 25, 26), List.of(1, 3, 4, 5), List.of(0, 2, 6),
        true, null, null, null, null, null, null, null, null,
        new StockWindowRule(
            List.of(3, 6, 7, 11, 12, 13, 16, 20, 21, 25, 26),
            List.of(
                0, 1, 2, 4, 5, 6, 7, 9, 10, 11, 12, 15, 16, 17, 19, 20, 21, 22, 24, 25, 26, 27, 14
            ),
            List.of(0, 1, 3, 4, 5, 6), List.of(16, 26), true, null, null, 1.0, null
        )
    );

    /** Ordinary travel, at any hour: no month bars it. */
    public static final StockMuhurtaRule TRAVEL_START_RULE = new StockMuhurtaRule(
        "travelStart", "Travel start (Yatra)",
        List.of(1, 2, 4, 5, 6, 9, 10, 11, 12, 16, 17, 19, 20, 21, 24, 25, 26, 27), null,
        List.of(0, 3, 4, 6, 7, 11, 12, 16, 20, 21, 22, 25, 26), null, List.of(2, 6), null, null,
        null, null, null, null, null, null, null,
        new StockWindowRule(
            List.of(0, 3, 4, 6, 7, 11, 12, 16, 20, 21, 22, 25, 26),
            List.of(1, 2, 4, 5, 6, 9, 10, 11, 12, 16, 17, 19, 20, 21, 24, 25, 26, 27),
            List.of(0, 1, 3, 4, 5), List.of(16, 26), true, null, null, null, null
        )
    );

    public static final Map<String, StockMuhurtaRule> STOCK_MUHURTA_RULES = stockMuhurtaRules();

    private static Map<String, StockMuhurtaRule> stockMuhurtaRules() {
        Map<String, StockMuhurtaRule> map = new LinkedHashMap<>();
        map.put("vivah", VIVAH_RULE);
        map.put("grihaPravesh", GRIHA_PRAVESH_RULE);
        map.put("namakarana", NAMAKARANA_RULE);
        map.put("vidyarambh", VIDYARAMBH_RULE);
        map.put("vahanKharidi", VAHAN_KHARIDI_RULE);
        map.put("annaprashan", ANNAPRASHAN_RULE);
        map.put("mundan", MUNDAN_RULE);
        map.put("upanayanam", UPANAYANAM_RULE);
        map.put("karnavedha", KARNAVEDHA_RULE);
        map.put("aksharabhyasam", AKSHARABHYASAM_RULE);
        map.put("seemantham", SEEMANTHAM_RULE);
        map.put("shopOpening", SHOP_OPENING_RULE);
        map.put("travelStart", TRAVEL_START_RULE);
        return Collections.unmodifiableMap(map);
    }
}

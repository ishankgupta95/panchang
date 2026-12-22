package io.github.ishankgupta95.panchang.internal.jyotish;

import java.util.List;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/pathuPoruthamTables.ts` by
 * `bash generate/tables/tables.sh`.
 *
 * Pathu Porutham lookup tables. Sources: *Jathaka Tatva* (Tamil), AstroVed, the reference almanac's Tamil porutham panel.
 */
public final class PathuPoruthamTables {
    private PathuPoruthamTables() {}

    /**
     * The ladder starts at the FEET (Ashwini is Pada) and peaks at Sira; inverting it
     * is not a relabeling: the peak-vs-valley doubling differs, so verdicts flip.
     */
    public enum Rajju {
        PADA("Pada"),
        KATI("Kati"),
        NABHI("Nabhi"),
        KANTHA("Kantha"),
        SIRA("Sira");

        private final String value;

        Rajju(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public static final List<Rajju> NAKSHATRA_RAJJU = List.of(
        Rajju.PADA, Rajju.KATI, Rajju.NABHI, Rajju.KANTHA, Rajju.SIRA, Rajju.KANTHA,
        Rajju.NABHI, Rajju.KATI, Rajju.PADA, Rajju.PADA, Rajju.KATI, Rajju.NABHI, Rajju.KANTHA,
        Rajju.SIRA, Rajju.KANTHA, Rajju.NABHI, Rajju.KATI, Rajju.PADA, Rajju.PADA, Rajju.KATI,
        Rajju.NABHI, Rajju.KANTHA, Rajju.SIRA, Rajju.KANTHA, Rajju.NABHI, Rajju.KATI,
        Rajju.PADA
    );

    /** Per Jataka Parijata, which is not mirror-symmetric: do not "fix" it to sum to 17. */
    public static final int[][] VEDHA_PAIRS = {
        {0, 17}, {1, 16}, {2, 15}, {3, 14}, {4, 22}, {5, 21}, {6, 20}, {7, 19}, {8, 18},
        {9, 26}, {10, 25}, {11, 24}, {12, 23},
    };

    /** Auspicious Mahendra distances (girl → boy, 1-indexed) per AstroVed. */
    public static final int[] MAHENDRA_AUSPICIOUS_DISTANCES = {4, 7, 10, 13, 16, 19, 22, 25};

    /**
     * Auspicious Dina remainders (distance mod 9): 2 Sampat, 4 Kshema, 6 Sadhana, 8 Mitra, 0 Param Mitra.
     */
    public static final int[] DINA_AUSPICIOUS_REMAINDERS = {0, 2, 4, 6, 8};

    /**
     * Rashi Porutham doshic distances, ordered (d_boy_to_girl, d_girl_to_boy), 1-indexed: 6/8 Shashtashtaka and 2/12.
     */
    public static final int[][] RASHI_DOSHIC_DISTANCES = {{2, 12}, {12, 2}, {6, 8}, {8, 6}};

    /** {@code null} when the nakshatra has no vedha. */
    public static Integer vedhaOf(int nakIdx) {
        for (int[] pair : VEDHA_PAIRS) {
            if (pair[0] == nakIdx) return pair[1];
            if (pair[1] == nakIdx) return pair[0];
        }
        return null;
    }
}

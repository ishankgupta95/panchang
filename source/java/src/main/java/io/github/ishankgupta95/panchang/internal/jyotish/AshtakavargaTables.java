package io.github.ishankgupta95.panchang.internal.jyotish;

import java.util.List;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/ashtakavargaTables.ts` by
 * `bash generate/tables/tables.sh`.
 */
public final class AshtakavargaTables {
    private AshtakavargaTables() {}

    public enum AshtakavargaReceiver {
        SUN("Sun"),
        MOON("Moon"),
        MARS("Mars"),
        MERCURY("Mercury"),
        JUPITER("Jupiter"),
        VENUS("Venus"),
        SATURN("Saturn");

        private final String value;

        AshtakavargaReceiver(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public enum AshtakavargaContributor {
        SUN("Sun"),
        MOON("Moon"),
        MARS("Mars"),
        MERCURY("Mercury"),
        JUPITER("Jupiter"),
        VENUS("Venus"),
        SATURN("Saturn"),
        LAGNA("Lagna");

        private final String value;

        AshtakavargaContributor(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public static final List<AshtakavargaContributor> ASHTAKAVARGA_CONTRIBUTORS = List.of(
        AshtakavargaContributor.SUN, AshtakavargaContributor.MOON, AshtakavargaContributor.MARS,
        AshtakavargaContributor.MERCURY, AshtakavargaContributor.JUPITER,
        AshtakavargaContributor.VENUS, AshtakavargaContributor.SATURN,
        AshtakavargaContributor.LAGNA
    );

    public static final List<AshtakavargaReceiver> ASHTAKAVARGA_RECEIVERS = List.of(
        AshtakavargaReceiver.SUN, AshtakavargaReceiver.MOON, AshtakavargaReceiver.MARS,
        AshtakavargaReceiver.MERCURY, AshtakavargaReceiver.JUPITER, AshtakavargaReceiver.VENUS,
        AshtakavargaReceiver.SATURN
    );

    /**
     * `[receiver][contributor]` → 1-based offsets from the contributor's rashi at which
     * it donates a bindu (BPHS Ch. 66 Santhanam, Phaladeepika Ch. 31). Mars under Sun
     * includes the 9th, giving Sun 48 and the canonical 337 checksum; omit it and the
     * totals become 47/336.
     */
    public static final List<List<List<Integer>>> BENEFIC_OFFSETS = List.of(
        List.of(
            List.of(1, 2, 4, 7, 8, 9, 10, 11), List.of(3, 6, 10, 11),
            List.of(1, 2, 4, 7, 8, 9, 10, 11), List.of(3, 5, 6, 9, 10, 11, 12),
            List.of(5, 6, 9, 11), List.of(6, 7, 12), List.of(1, 2, 4, 7, 8, 9, 10, 11),
            List.of(3, 4, 6, 10, 11, 12)
        ),
        List.of(
            List.of(3, 6, 7, 8, 10, 11), List.of(1, 3, 6, 7, 10, 11),
            List.of(2, 3, 5, 6, 9, 10, 11), List.of(1, 3, 4, 5, 7, 8, 10, 11),
            List.of(1, 4, 7, 8, 10, 11, 12), List.of(3, 4, 5, 7, 9, 10, 11), List.of(3, 5, 6, 11),
            List.of(3, 6, 10, 11)
        ),
        List.of(
            List.of(3, 5, 6, 10, 11), List.of(3, 6, 11), List.of(1, 2, 4, 7, 8, 10, 11),
            List.of(3, 5, 6, 11), List.of(6, 10, 11, 12), List.of(6, 8, 11, 12),
            List.of(1, 4, 7, 8, 9, 10, 11), List.of(1, 3, 6, 10, 11)
        ),
        List.of(
            List.of(5, 6, 9, 11, 12), List.of(2, 4, 6, 8, 10, 11),
            List.of(1, 2, 4, 7, 8, 9, 10, 11), List.of(1, 3, 5, 6, 9, 10, 11, 12),
            List.of(6, 8, 11, 12), List.of(1, 2, 3, 4, 5, 8, 9, 11),
            List.of(1, 2, 4, 7, 8, 9, 10, 11), List.of(1, 2, 4, 6, 8, 10, 11)
        ),
        List.of(
            List.of(1, 2, 3, 4, 7, 8, 9, 10, 11), List.of(2, 5, 7, 9, 11),
            List.of(1, 2, 4, 7, 8, 10, 11), List.of(1, 2, 4, 5, 6, 9, 10, 11),
            List.of(1, 2, 3, 4, 7, 8, 10, 11), List.of(2, 5, 6, 9, 10, 11), List.of(3, 5, 6, 12),
            List.of(1, 2, 4, 5, 6, 7, 9, 10, 11)
        ),
        List.of(
            List.of(8, 11, 12), List.of(1, 2, 3, 4, 5, 8, 9, 11, 12), List.of(3, 5, 6, 9, 11, 12),
            List.of(3, 5, 6, 9, 11), List.of(5, 8, 9, 10, 11), List.of(1, 2, 3, 4, 5, 8, 9, 10, 11),
            List.of(3, 4, 5, 8, 9, 10, 11), List.of(1, 2, 3, 4, 5, 8, 9, 11)
        ),
        List.of(
            List.of(1, 2, 4, 7, 8, 10, 11), List.of(3, 6, 11), List.of(3, 5, 6, 10, 11, 12),
            List.of(6, 8, 9, 10, 11, 12), List.of(5, 6, 11, 12), List.of(6, 11, 12),
            List.of(3, 5, 6, 11), List.of(1, 3, 4, 6, 10, 11)
        )
    );

    /** Grid totals: invariants of the table, whatever the placements. */
    public static final int[] BHINNASHTAKA_TOTAL = {48, 49, 39, 54, 56, 52, 39};

    public static final int SARVASHTAKA_TOTAL = 337;

    /** Rashi pairs sharing one ruler; Cancer and Leo are absent, their rulers own no second sign. */
    public static final int[][] EKADHIPATYA_PAIRS = {{0, 7}, {1, 6}, {2, 5}, {8, 11}, {9, 10}};

    public static final int[][] TRIKONA_TRIADS = {{0, 4, 8}, {1, 5, 9}, {2, 6, 10}, {3, 7, 11}};
}

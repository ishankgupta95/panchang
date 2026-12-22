package io.github.ishankgupta95.panchang.internal.jyotish;

import java.util.List;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/matchingTables.ts` by
 * `bash generate/tables/tables.sh`.
 *
 * Sources: BPHS ch. 7, Muhurta-chintamani, Brihat Samhita. Graha indices:
 * 0 Sun, 1 Moon, 2 Mars, 3 Mercury, 4 Jupiter, 5 Venus, 6 Saturn.
 */
public final class MatchingTables {
    private MatchingTables() {}

    /**
     * Sources: BPHS ch. 7, Muhurta-chintamani, Brihat Samhita. Graha indices:
     * 0 Sun, 1 Moon, 2 Mars, 3 Mercury, 4 Jupiter, 5 Venus, 6 Saturn.
     */
    public enum Varna {
        BRAHMIN("brahmin"),
        KSHATRIYA("kshatriya"),
        VAISHYA("vaishya"),
        SHUDRA("shudra");

        private final String value;

        Varna(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public enum Vashya {
        QUADRUPED("quadruped"),
        HUMAN("human"),
        WATER("water"),
        WILD("wild"),
        INSECT("insect");

        private final String value;

        Vashya(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public enum YoniAnimal {
        HORSE("horse"),
        ELEPHANT("elephant"),
        SHEEP("sheep"),
        SNAKE("snake"),
        DOG("dog"),
        CAT("cat"),
        RAT("rat"),
        COW("cow"),
        BUFFALO("buffalo"),
        TIGER("tiger"),
        DEER("deer"),
        MONKEY("monkey"),
        MONGOOSE("mongoose"),
        LION("lion");

        private final String value;

        YoniAnimal(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public enum Gana {
        DEVA("deva"),
        MANUSHYA("manushya"),
        RAKSHASA("rakshasa");

        private final String value;

        Gana(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public enum Nadi {
        ADI("adi"),
        MADHYA("madhya"),
        ANTYA("antya");

        private final String value;

        Nadi(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public static final int[] VARNA_RANK = {4, 3, 2, 1};

    public static final List<Varna> RASHI_VARNA = List.of(
        Varna.KSHATRIYA, Varna.VAISHYA, Varna.SHUDRA, Varna.BRAHMIN, Varna.KSHATRIYA,
        Varna.VAISHYA, Varna.SHUDRA, Varna.BRAHMIN, Varna.KSHATRIYA, Varna.VAISHYA,
        Varna.SHUDRA, Varna.BRAHMIN
    );

    /** Dominant vashya per rashi; the classical half-sign nuance is not modelled. */
    public static final List<Vashya> RASHI_VASHYA = List.of(
        Vashya.QUADRUPED, Vashya.QUADRUPED, Vashya.HUMAN, Vashya.WATER, Vashya.WILD,
        Vashya.HUMAN, Vashya.HUMAN, Vashya.INSECT, Vashya.HUMAN, Vashya.QUADRUPED, Vashya.HUMAN,
        Vashya.WATER
    );

    public static final double[][] VASHYA_SCORE = {
        {2.0, 0.0, 1.0, 0.0, 1.0}, {0.0, 2.0, 0.5, 0.0, 0.5}, {1.0, 0.5, 2.0, 0.0, 0.5},
        {0.0, 0.0, 0.0, 2.0, 0.0}, {0.5, 0.5, 0.5, 0.0, 2.0},
    };

    public static final List<YoniAnimal> NAKSHATRA_YONI = List.of(
        YoniAnimal.HORSE, YoniAnimal.ELEPHANT, YoniAnimal.SHEEP, YoniAnimal.SNAKE,
        YoniAnimal.SNAKE, YoniAnimal.DOG, YoniAnimal.CAT, YoniAnimal.SHEEP, YoniAnimal.CAT,
        YoniAnimal.RAT, YoniAnimal.RAT, YoniAnimal.COW, YoniAnimal.BUFFALO, YoniAnimal.TIGER,
        YoniAnimal.BUFFALO, YoniAnimal.TIGER, YoniAnimal.DEER, YoniAnimal.DEER, YoniAnimal.DOG,
        YoniAnimal.MONKEY, YoniAnimal.MONGOOSE, YoniAnimal.MONKEY, YoniAnimal.LION,
        YoniAnimal.HORSE, YoniAnimal.LION, YoniAnimal.COW, YoniAnimal.ELEPHANT
    );

    /**
     * Ashtakoot Yoni koota, boy row by girl column in `yoniIndex` order; symmetric. 4 same
     * animal, 3 friendly, 2 neutral, 1 unfriendly, 0 the seven mahavaira pairs, the only
     * cells Muhurta Chintamani (vivaha 25-26) fixes itself. The rest is the Yoni chakra of
     * Mahidhar Sharma's Hindi tika on that text as carried by Frawley and the Jagannatha
     * Hora port PyJHora, whose table this equals except horse-deer 3 and tiger-lion 2,
     * which follow the printed chakra.
     */
    public static final int[][] YONI_SCORE = {
        {4, 2, 2, 3, 2, 2, 2, 1, 0, 1, 3, 3, 2, 1}, {2, 4, 3, 3, 2, 2, 2, 2, 3, 1, 2, 3, 2, 0},
        {2, 3, 4, 2, 1, 2, 1, 3, 3, 1, 2, 0, 3, 1}, {3, 3, 2, 4, 2, 1, 1, 1, 1, 2, 2, 2, 0, 2},
        {2, 2, 1, 2, 4, 2, 1, 2, 2, 1, 0, 2, 1, 1}, {2, 2, 2, 1, 2, 4, 0, 2, 2, 1, 3, 3, 2, 1},
        {2, 2, 1, 1, 1, 0, 4, 2, 2, 2, 2, 2, 1, 2}, {1, 2, 3, 1, 2, 2, 2, 4, 3, 0, 3, 2, 2, 1},
        {0, 3, 3, 1, 2, 2, 2, 3, 4, 1, 2, 2, 2, 1}, {1, 1, 1, 2, 1, 1, 2, 0, 1, 4, 1, 1, 2, 2},
        {3, 2, 2, 2, 0, 3, 2, 3, 2, 1, 4, 2, 2, 1}, {3, 3, 0, 2, 2, 3, 2, 2, 2, 1, 2, 4, 3, 2},
        {2, 2, 3, 0, 1, 2, 1, 2, 2, 2, 2, 3, 4, 2}, {1, 0, 1, 2, 1, 1, 2, 1, 1, 2, 1, 2, 2, 4},
    };

    public static final int[] RASHI_LORD = {2, 5, 3, 1, 0, 3, 5, 2, 4, 6, 6, 4};

    /**
     * Naisargika Maitri per BPHS ch. 4: 1 = Mitra, 0 = Sama, -1 = Shatru. The
     * diagonal is unused: a shared rashi-lord scores full marks by convention.
     */
    public static final int[][] NAISARGIKA_MAITRI = {
        {0, 1, 1, 0, 1, -1, -1}, {1, 0, 0, 1, 0, 0, 0}, {1, 1, 0, -1, 1, 0, 0},
        {1, -1, 0, 0, 0, 1, 0}, {1, 1, 1, -1, 0, -1, 0}, {-1, -1, 0, 1, 0, 0, 1},
        {-1, -1, -1, 1, 0, 1, 0},
    };

    public static final double[][] GRAHA_MAITRI_SCORE = {
        {0.0, 1.0, 0.5}, {1.0, 3.0, 4.0}, {0.5, 4.0, 5.0},
    };

    public static final List<Gana> NAKSHATRA_GANA = List.of(
        Gana.DEVA, Gana.MANUSHYA, Gana.RAKSHASA, Gana.MANUSHYA, Gana.DEVA, Gana.MANUSHYA,
        Gana.DEVA, Gana.DEVA, Gana.RAKSHASA, Gana.RAKSHASA, Gana.MANUSHYA, Gana.MANUSHYA,
        Gana.DEVA, Gana.RAKSHASA, Gana.DEVA, Gana.RAKSHASA, Gana.DEVA, Gana.RAKSHASA,
        Gana.RAKSHASA, Gana.MANUSHYA, Gana.MANUSHYA, Gana.DEVA, Gana.RAKSHASA, Gana.RAKSHASA,
        Gana.MANUSHYA, Gana.MANUSHYA, Gana.DEVA
    );

    public static final int[][] GANA_SCORE = {{6, 5, 1}, {5, 6, 0}, {1, 0, 6}};

    public static final List<Nadi> NAKSHATRA_NADI = List.of(
        Nadi.ADI, Nadi.MADHYA, Nadi.ANTYA, Nadi.ANTYA, Nadi.MADHYA, Nadi.ADI, Nadi.ADI,
        Nadi.MADHYA, Nadi.ANTYA, Nadi.ANTYA, Nadi.MADHYA, Nadi.ADI, Nadi.ADI, Nadi.MADHYA,
        Nadi.ANTYA, Nadi.ANTYA, Nadi.MADHYA, Nadi.ADI, Nadi.ADI, Nadi.MADHYA, Nadi.ANTYA,
        Nadi.ANTYA, Nadi.MADHYA, Nadi.ADI, Nadi.ADI, Nadi.MADHYA, Nadi.ANTYA
    );

    /** Inauspicious-tara remainders (1-indexed): 3=Vipat, 5=Pratyari, 7=Vadha. */
    public static final int[] INAUSPICIOUS_TARA_REMAINDERS = {3, 5, 7};

    /** Bhakoot pairs that score 0, ordered (d_boy_to_girl, d_girl_to_boy). */
    public static final int[][] BHAKOOT_DOSHIC_DISTANCES = {
        {2, 12}, {12, 2}, {5, 9}, {9, 5}, {6, 8}, {8, 6},
    };

    public static int vashyaIndex(Vashya v) {
        return v.ordinal();
    }

    public static int yoniIndex(YoniAnimal v) {
        return v.ordinal();
    }

    public static int maitriIdx(int v) {
        return v + 1;
    }

    public static int ganaIdx(Gana v) {
        return v.ordinal();
    }
}

package io.github.ishankgupta95.panchang.internal.jyotish;

import java.util.List;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/sahamsTables.ts` by
 * `bash generate/tables/tables.sh`.
 *
 * Tajik Sahams. Day/night swaps pin Neelakantha's *Tajika Neelakanthi* (1587);
 * rows absent from the shorter published tables follow Sanjay Rath, *Crux of
 * Vedic Astrology* (Tajik appendix).
 */
public final class SahamsTables {
    private SahamsTables() {}

    /**
     * Tajik Sahams. Day/night swaps pin Neelakantha's *Tajika Neelakanthi* (1587);
     * rows absent from the shorter published tables follow Sanjay Rath, *Crux of
     * Vedic Astrology* (Tajik appendix).
     */
    public enum SahamName {
        PUNYA("Punya"),
        VIDYA("Vidya"),
        YASAS("Yasas"),
        MITRA("Mitra"),
        KARMA("Karma"),
        VIVAHA("Vivaha"),
        PUTRA("Putra"),
        ROGA("Roga"),
        MARANA("Marana"),
        RAJYA("Rajya"),
        RAJA("Raja"),
        BANDHU("Bandhu"),
        DHARMA("Dharma"),
        GNATI("Gnati"),
        APAMRITYU("Apamrityu"),
        BHRATRI("Bhratri"),
        MATRI("Matri"),
        PITRI("Pitri"),
        SAMA("Sama"),
        BANDHANA("Bandhana"),
        KARYASIDDHI("Karyasiddhi"),
        VYAPARA("Vyapara"),
        SASTRA("Sastra"),
        ASHA("Asha"),
        LABHA("Labha"),
        SUSHA("Susha"),
        TAPAS("Tapas");

        private final String value;

        SahamName(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    public enum SahamOperand {
        SUN("Sun"),
        MOON("Moon"),
        MARS("Mars"),
        MERCURY("Mercury"),
        JUPITER("Jupiter"),
        VENUS("Venus"),
        SATURN("Saturn"),
        ASC("Asc"),
        ASC_LORD("AscLord"),
        HOUSE11_CUSP("House11Cusp"),
        PUNYA("Punya");

        private final String value;

        SahamOperand(String value) {
            this.value = value;
        }

        /** The name used in results. */
        public String value() {
            return value;
        }
    }

    /**
     * @param x Operands of `(x − y + z) mod 360°`.
     * @param swap Swap x and y for night birth.
     */
    public record SahamFormula(
            SahamName name,
            SahamOperand x,
            SahamOperand y,
            SahamOperand z,
            boolean swap
    ) {}

    /** Order matters: rows referencing `Punya` must follow Punya's row. */
    public static final List<SahamFormula> SAHAM_FORMULAS = List.of(
        new SahamFormula(
            SahamName.PUNYA, SahamOperand.MOON, SahamOperand.SUN, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.VIDYA, SahamOperand.SUN, SahamOperand.MOON, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.YASAS, SahamOperand.JUPITER, SahamOperand.PUNYA, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.MITRA, SahamOperand.JUPITER, SahamOperand.PUNYA, SahamOperand.VENUS, true
        ),
        new SahamFormula(
            SahamName.KARMA, SahamOperand.MARS, SahamOperand.MERCURY, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.VIVAHA, SahamOperand.VENUS, SahamOperand.SATURN, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.PUTRA, SahamOperand.JUPITER, SahamOperand.MOON, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.ROGA, SahamOperand.SATURN, SahamOperand.MOON, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.MARANA, SahamOperand.SATURN, SahamOperand.MOON, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.RAJYA, SahamOperand.SATURN, SahamOperand.SUN, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.RAJA, SahamOperand.SUN, SahamOperand.MARS, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.BANDHU, SahamOperand.MERCURY, SahamOperand.MOON, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.DHARMA, SahamOperand.SUN, SahamOperand.JUPITER, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.GNATI, SahamOperand.MARS, SahamOperand.MOON, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.APAMRITYU, SahamOperand.MARS, SahamOperand.SATURN, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.BHRATRI, SahamOperand.JUPITER, SahamOperand.SATURN, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.MATRI, SahamOperand.MOON, SahamOperand.VENUS, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.PITRI, SahamOperand.SATURN, SahamOperand.SUN, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.SAMA, SahamOperand.SUN, SahamOperand.SATURN, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.BANDHANA, SahamOperand.SATURN, SahamOperand.MARS, SahamOperand.MERCURY, false
        ),
        new SahamFormula(
            SahamName.KARYASIDDHI, SahamOperand.SATURN, SahamOperand.SUN, SahamOperand.ASC_LORD,
            false
        ),
        new SahamFormula(
            SahamName.VYAPARA, SahamOperand.MARS, SahamOperand.SATURN, SahamOperand.ASC_LORD, false
        ),
        new SahamFormula(
            SahamName.SASTRA, SahamOperand.JUPITER, SahamOperand.SATURN, SahamOperand.MERCURY,
            false
        ),
        new SahamFormula(
            SahamName.ASHA, SahamOperand.MERCURY, SahamOperand.SATURN, SahamOperand.ASC, false
        ),
        new SahamFormula(
            SahamName.LABHA, SahamOperand.HOUSE11_CUSP, SahamOperand.ASC_LORD, SahamOperand.ASC,
            false
        ),
        new SahamFormula(
            SahamName.SUSHA, SahamOperand.SATURN, SahamOperand.PUNYA, SahamOperand.ASC, true
        ),
        new SahamFormula(
            SahamName.TAPAS, SahamOperand.SUN, SahamOperand.SATURN, SahamOperand.MERCURY, false
        )
    );

    public static final List<SahamName> ALL_SAHAM_NAMES = List.of(
        SahamName.PUNYA, SahamName.VIDYA, SahamName.YASAS, SahamName.MITRA, SahamName.KARMA,
        SahamName.VIVAHA, SahamName.PUTRA, SahamName.ROGA, SahamName.MARANA, SahamName.RAJYA,
        SahamName.RAJA, SahamName.BANDHU, SahamName.DHARMA, SahamName.GNATI,
        SahamName.APAMRITYU, SahamName.BHRATRI, SahamName.MATRI, SahamName.PITRI,
        SahamName.SAMA, SahamName.BANDHANA, SahamName.KARYASIDDHI, SahamName.VYAPARA,
        SahamName.SASTRA, SahamName.ASHA, SahamName.LABHA, SahamName.SUSHA, SahamName.TAPAS
    );
}

package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Elements.NakshatraIndexInfo;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Birth charts and what is read off them. Lists and maps are unmodifiable; a map is in the order of its key's enum. */
public final class Jyotish {
    private Jyotish() {
    }

    public enum GrahaName implements StringEnum {
        SUN("Sun"),
        MOON("Moon"),
        MARS("Mars"),
        MERCURY("Mercury"),
        JUPITER("Jupiter"),
        VENUS("Venus"),
        SATURN("Saturn"),
        RAHU("Rahu"),
        KETU("Ketu");

        private final String value;

        GrahaName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public record GrahaPosition(
        GrahaName planet,
        double siderealLongitude,
        RashiInfo rashi,
        double degreeInRashi,
        NakshatraInfo nakshatra,
        boolean isRetrograde) {
    }

    public record PlanetaryPositions(
        GrahaPosition sun,
        GrahaPosition moon,
        GrahaPosition mars,
        GrahaPosition mercury,
        GrahaPosition jupiter,
        GrahaPosition venus,
        GrahaPosition saturn,
        GrahaPosition rahu,
        GrahaPosition ketu) {
    }

    public enum DashaLord implements StringEnum {
        KETU("Ketu"),
        VENUS("Venus"),
        SUN("Sun"),
        MOON("Moon"),
        MARS("Mars"),
        RAHU("Rahu"),
        JUPITER("Jupiter"),
        SATURN("Saturn"),
        MERCURY("Mercury");

        private final String value;

        DashaLord(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public record AntarDasha(
        DashaLord lord,
        Instant startDate,
        Instant endDate) {
    }

    public record PratyantarDasha(
        DashaLord lord,
        Instant startDate,
        Instant endDate) {
    }

    public record MahaDasha(
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years,
        List<AntarDasha> antarDashas) {
    }

    /**
     * @param mahaDashas 120 years from birth; the first entry may start mid-cycle
     */
    public record VimshottariDashaResult(
        DashaLord currentMahaDashaLord,
        int currentIndex,
        List<MahaDasha> mahaDashas) {
    }

    public enum ChandraBalamQuality implements StringEnum {
        STRONG("strong"),
        WEAK("weak");

        private final String value;

        ChandraBalamQuality(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** BPHS Ch. 3: Shubha in houses 1, 3, 6, 7, 10, 11 from the janma rashi. */
    public record ChandraBalamInfo(
        int house,
        ChandraBalamQuality quality,
        String englishName,
        String name) {
    }

    public record LagnaInfo(
        double siderealLongitude,
        RashiInfo rashi,
        double degreeInRashi,
        NakshatraIndexInfo nakshatra,
        int pada) {
    }

    /**
     * {@link LagnaInfo} and the twelve cusps.
     *
     * @param cusps {@code cusps[i]} is the bhava madhya of bhava {@code i+1}
     */
    public record SripatiLagnaInfo(
        double siderealLongitude,
        RashiInfo rashi,
        double degreeInRashi,
        NakshatraIndexInfo nakshatra,
        int pada,
        List<Double> cusps) {
    }

    public record HouseInfo(
        int house,
        double cuspLongitude,
        RashiInfo rashi,
        double degreeInRashi) {
    }

    /**
     * @param ascendantLongitude Equals {@code houses[0].cuspLongitude} under {@code EQUAL} only
     * @param mcLongitude The true MC, the same under all three systems; the 10th cusp only under {@code PLACIDUS_KP}
     */
    public record BhavaChart(
        HouseSystem system,
        List<HouseInfo> houses,
        double ascendantLongitude,
        double mcLongitude) {
    }

    /** In a divisional chart the longitude/degree fields are the transformed ones. */
    public record PlanetPlacement(
        GrahaName planet,
        double longitude,
        RashiInfo rashi,
        double degreeInRashi,
        int house,
        boolean isRetrograde) {
    }

    /**
     * @param divisional Always {@code D1}
     * @param byPlanet The same placements as {@code planets}
     */
    public record BirthChart(
        String divisional,
        LagnaInfo lagna,
        BhavaChart bhava,
        List<PlanetPlacement> planets,
        Map<GrahaName, PlanetPlacement> byPlanet) {
    }

    public enum Divisional implements StringEnum {
        D2("D2"),
        D3("D3"),
        D7("D7"),
        D9("D9"),
        D10("D10"),
        D12("D12"),
        D30("D30");

        private final String value;

        Divisional(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Always whole-sign anchored to the divisional lagna: vargas are not cuspal. */
    public record DivisionalChart(
        Divisional divisional,
        RashiInfo lagnaRashi,
        List<PlanetPlacement> planets) {
    }

    /** How many of Lagna, Moon and Venus flag Mars: {@code ANSHIK} = 1 or 2, {@code PURNA} = 3. */
    public enum MangalDoshaSeverity implements StringEnum {
        NONE("none"),
        ANSHIK("anshik"),
        PURNA("purna");

        private final String value;

        MangalDoshaSeverity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Mars counted from one of the three references. */
    public record MangalReference(
        boolean afflicted,
        int house) {
    }

    /**
     * Mars in houses 1, 2, 4, 7, 8 or 12 from lagna, Moon or Venus, unless a cancellation applies.
     *
     * @param severity Independent of cancellations, so {@code ANSHIK} can pair with {@code afflicted: false}
     */
    public record MangalDoshaInfo(
        boolean afflicted,
        MangalDoshaSeverity severity,
        MangalReference fromLagna,
        MangalReference fromMoon,
        MangalReference fromVenus,
        List<String> cancellations) {
    }

    /**
     * @param afflicted True only when exactly one native is Manglik
     */
    public record MangalCompatibility(
        MangalDoshaInfo boy,
        MangalDoshaInfo girl,
        boolean afflicted,
        List<String> cancellations,
        String description) {
    }

    /**
     * Transit Saturn through the 12th (phase 1), 1st (2) and 2nd (3) rashis from the natal Moon.
     *
     * @param nextArcStart Only set when not currently active: Saturn's next entry into any of the three arc rashis, a
     *     retrograde return into the 2nd from the Moon included
     */
    public record SadeSatiInfo(
        boolean active,
        Integer phase,
        Instant currentArcStart,
        Instant currentArcEnd,
        Instant nextArcStart) {
    }

    public enum TarabalaQuality implements StringEnum {
        AUSPICIOUS("auspicious"),
        INAUSPICIOUS("inauspicious");

        private final String value;

        TarabalaQuality(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param taraIndex 0..8 from the janma nakshatra, the 9-tara cycle repeating over the 27
     * @param quality 'inauspicious' for Vipat (2) / Pratyari (4) / Vadha (6); 'auspicious' otherwise
     */
    public record TarabalaInfo(
        int taraIndex,
        String englishName,
        String name,
        TarabalaQuality quality) {
    }

    /** Planetary dignity, strongest to weakest. */
    public enum Dignity implements StringEnum {
        EXALTED("exalted"),
        MOOLATRIKONA("moolatrikona"),
        OWN("own"),
        FRIEND("friend"),
        NEUTRAL("neutral"),
        ENEMY("enemy"),
        DEBILITATED("debilitated");

        private final String value;

        Dignity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Which houses Rahu and Ketu aspect: {@code SEVEN_ONLY} as in BPHS, {@code FIVE_AND_NINE} as BV Raman and KP. */
    public enum NodeAspects implements StringEnum {
        SEVEN_ONLY("7-only"),
        FIVE_AND_NINE("5-and-9");

        private final String value;

        NodeAspects(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Start from {@link #defaults()}: {@code SEVEN_ONLY}. */
    public record AspectsOptions(NodeAspects nodeAspects) {
        public static AspectsOptions defaults() {
            return new AspectsOptions(NodeAspects.SEVEN_ONLY);
        }

        public AspectsOptions withNodeAspects(NodeAspects value) {
            return new AspectsOptions(value);
        }
    }

    /** BPHS Ch. 27, in Virupas (1 Rupa = 60 Virupas). */
    public record PlanetShadbala(
        double sthana,
        double dig,
        double kala,
        double chesta,
        double naisargika,
        double drik,
        double total) {
    }

    public enum KaalSarpSubtype implements StringEnum {
        ANANT("anant"),
        KULIK("kulik"),
        VASUKI("vasuki"),
        SHANKHPAL("shankhpal"),
        PADMA("padma"),
        MAHAPADMA("mahapadma"),
        TAKSHAK("takshak"),
        KARKOTAK("karkotak"),
        SHANKHACHUD("shankhachud"),
        GHATAK("ghatak"),
        VISHDHAR("vishdhar"),
        SHESHNAG("sheshnag");

        private final String value;

        KaalSarpSubtype(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param afflicted True only when all 7 visible planets are between Rahu and Ketu
     * @param partial Paritha: exactly one planet outside the axis
     */
    public record KaalSarpDoshaInfo(
        boolean afflicted,
        KaalSarpSubtype subtype,
        boolean partial,
        int rahuHouse,
        int ketuHouse) {
    }

    /** Triggers: Sun conjunct Rahu or Saturn, Rahu in the 9th, or the 9th lord conjunct Rahu. */
    public record PitruDoshaInfo(
        boolean afflicted,
        List<String> reasons) {
    }

    /** The grids after Trikona and Ekadhipatya Sodhana. */
    public record AshtakavargaReduced(
        List<Integer> sarvashtaka,
        Map<GrahaName, List<Integer>> bhinnashtaka) {
    }

    /**
     * @param sarvashtaka Cell-wise sum of the 7 Bhinnashtakas, 0..56
     * @param bhinnashtaka 12 cells (0 = Mesha … 11 = Meena) for each of Sun to Saturn, 0..8 bindus each from the 8
     *     contributors
     * @param reduced Trikona + Ekadhipatya Sodhana (BPHS Ch. 67); only with {@code { reductions: true }}, and else no
     *     key in JSON
     */
    public record AshtakavargaResult(
        List<Integer> sarvashtaka,
        Map<GrahaName, List<Integer>> bhinnashtaka,
        @OmittedWhenNull AshtakavargaReduced reduced) {
    }

    public enum YogaType implements StringEnum {
        MAHAPURUSHA("mahapurusha"),
        LUNAR("lunar"),
        SOLAR("solar"),
        RAJA("raja"),
        DHANA("dhana"),
        SPECIAL("special"),
        CANCELLATION("cancellation"),
        NEGATIVE("negative");

        private final String value;

        YogaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Transliterated proper nouns, intentionally not locale-resolved. */
    public enum YogaName implements StringEnum {
        RUCHAKA("Ruchaka"),
        BHADRA("Bhadra"),
        HAMSA("Hamsa"),
        MALAVYA("Malavya"),
        SASHA("Sasha"),
        GAJAKESARI("Gajakesari"),
        SUNAPHA("Sunapha"),
        ANAPHA("Anapha"),
        DURUDHURA("Durudhura"),
        KEMADRUMA("Kemadruma"),
        BUDHA_ADITYA("Budha-Aditya"),
        VESHI("Veshi"),
        VASI("Vasi"),
        UBHAYACHARI("Ubhayachari"),
        RAJA_YOGA("Raja Yoga"),
        DHARMA_KARMADHIPATI("Dharma-Karmadhipati"),
        VIPAREETA_RAJA_YOGA("Vipareeta Raja Yoga"),
        LAKSHMI_YOGA("Lakshmi Yoga"),
        DHANA_YOGA_2_TO_11("Dhana Yoga (2-11)"),
        DHANA_YOGA_5_TO_9("Dhana Yoga (5-9)"),
        VASUMATI_YOGA("Vasumati Yoga"),
        VARGOTTAMA("Vargottama"),
        YOGAKARAKA("Yogakaraka"),
        NEECHA_BHANGA("Neecha Bhanga"),
        DARIDRA_YOGA("Daridra Yoga");

        private final String value;

        YogaName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** What cancels a yoga. */
    public record YogaBhanga(
        boolean applies,
        List<String> reasons) {
    }

    /**
     * @param bhanga Only on the Mahapurusha yogas and Gajakesari; a matched yoga can still have {@code applies: true}.
     *     No key in JSON on the others
     */
    public record Yoga(
        YogaName name,
        YogaType type,
        List<String> reasons,
        @OmittedWhenNull YogaBhanga bhanga) {
    }

    /** The 7 Chara Karakas, Parashara variant, ranked from the highest degree-in-rashi down. */
    public enum KarakaName implements StringEnum {
        ATMAKARAKA("Atmakaraka"),
        AMATYAKARAKA("Amatyakaraka"),
        BHRATRUKARAKA("Bhratrukaraka"),
        MATRUKARAKA("Matrukaraka"),
        PUTRAKARAKA("Putrakaraka"),
        GNATIKARAKA("Gnatikaraka"),
        DARAKARAKA("Darakaraka");

        private final String value;

        KarakaName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Jaimini variant: Pitrukaraka inserted at rank 5, between Matrukaraka and Putrakaraka. */
    public enum Karaka8Name implements StringEnum {
        ATMAKARAKA("Atmakaraka"),
        AMATYAKARAKA("Amatyakaraka"),
        BHRATRUKARAKA("Bhratrukaraka"),
        MATRUKARAKA("Matrukaraka"),
        PITRUKARAKA("Pitrukaraka"),
        PUTRAKARAKA("Putrakaraka"),
        GNATIKARAKA("Gnatikaraka"),
        DARAKARAKA("Darakaraka");

        private final String value;

        Karaka8Name(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** BPHS Ch. 27 house strength in Virupas; {@code drik} is clamped to ≥ 0. */
    public record BhavaBalaPerHouse(
        double bhavadhipati,
        double dik,
        double drik,
        double sthana,
        double total) {
    }

    public record BhavaBalaResult(
        List<BhavaBalaPerHouse> houses) {
    }

    /**
     * Upadesa Sutras Ch. 1: count from the bhava as many houses as the bhava is from its lord.
     *
     * @param arudhaLord Never Rahu or Ketu
     */
    public record Arudha(
        int bhava,
        int arudhaRashi,
        String arudhaRashiName,
        GrahaName arudhaLord) {
    }

    /** Rates from sunrise: {@code HORA} 30°/h, {@code GHATI} 75°/h, {@code BHAVA} 15°/h. */
    public enum SpecialLagnaKind implements StringEnum {
        HORA("hora"),
        GHATI("ghati"),
        BHAVA("bhava"),
        SRIPATI("sripati");

        private final String value;

        SpecialLagnaKind(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param house Whole-sign house 1..12 from the natal lagna
     */
    public record UpagrahaPosition(
        double longitude,
        int rashi,
        String rashiName,
        int house) {
    }

    /**
     * @param gulika Start of Saturn's eighth of the day or of the night (BPHS Ch. 5)
     * @param mandi Midpoint of that same eighth
     */
    public record Upagrahas(
        UpagrahaPosition gulika,
        UpagrahaPosition mandi,
        UpagrahaPosition dhuma,
        UpagrahaPosition vyatipata,
        UpagrahaPosition parivesha,
        UpagrahaPosition indrachapa,
        UpagrahaPosition upaketu) {
    }

    /** Argala from the trines. */
    public record ArgalaTrikona(
        List<PlanetPlacement> sources,
        List<PlanetPlacement> virodhakas) {
    }

    /**
     * @param trikona The 5/9 trine variant, only under {@code { includeTrikonargala: true }}, and else no key in JSON;
     *     Ketu's role is reversed
     */
    public record ArgalaPerBhava(
        int bhava,
        List<PlanetPlacement> argala,
        List<PlanetPlacement> virodhargala,
        @OmittedWhenNull ArgalaTrikona trikona) {
    }

    /** The 8 Yoginis, in classical order. */
    public enum YoginiName implements StringEnum {
        MANGALA("Mangala"),
        PINGALA("Pingala"),
        DHANYA("Dhanya"),
        BHRAMARI("Bhramari"),
        BHADRIKA("Bhadrika"),
        ULKA("Ulka"),
        SIDDHA("Siddha"),
        SANKATA("Sankata");

        private final String value;

        YoginiName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public record YoginiAntarDasha(
        YoginiName yogini,
        DashaLord lord,
        Instant startDate,
        Instant endDate) {
    }

    public record YoginiMahaDasha(
        YoginiName yogini,
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years,
        List<YoginiAntarDasha> antarDashas) {
    }

    public record YoginiDashaResult(
        YoginiName currentYogini,
        int currentIndex,
        List<YoginiMahaDasha> mahaDashas) {
    }

    /**
     * @param rashi 0 = Mesha … 11 = Meena
     */
    public record CharaMahaDasha(
        int rashi,
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years) {
    }

    public record CharaDashaResult(
        int currentIndex,
        int currentRashi,
        List<CharaMahaDasha> mahaDashas) {
    }

    /** Which way round the zodiac the dashas run. */
    public enum NarayanDirection implements StringEnum {
        FORWARD("forward"),
        BACKWARD("backward");

        private final String value;

        NarayanDirection(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param rashi 0 = Mesha … 11 = Meena
     */
    public record NarayanMahaDasha(
        int rashi,
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years) {
    }

    /**
     * @param startingRashi Lagna's rashi: the first dasha begins here.
     */
    public record NarayanDashaResult(
        NarayanDirection direction,
        int startingRashi,
        int currentIndex,
        int currentRashi,
        List<NarayanMahaDasha> mahaDashas) {
    }

    /**
     * A native's Moon at birth, for matching. The last three are null when not known.
     *
     * @param rashi Moon's rashi at birth (0 = Mesha … 11 = Meena)
     * @param nakshatra Moon's nakshatra at birth (0 = Ashwini … 26 = Revati)
     * @param lagnaRashi Lagna rashi, 0..11. Enables the same-lagna-lord and same-7th-lord Bhakoot cancellations when
     *     BOTH natives carry it.
     * @param navamsaRashi Moon's Navamsa (D9) rashi, 0..11. Enables the same-Navamsa-lord Bhakoot cancellation when
     *     BOTH natives carry it.
     * @param nakshatraPada nakshatra pada, 1..4. Checked but not used in scoring.
     */
    public record NatalMoon(
        int rashi,
        int nakshatra,
        Integer lagnaRashi,
        Integer navamsaRashi,
        Integer nakshatraPada) {
        public NatalMoon(int rashi, int nakshatra) {
            this(rashi, nakshatra, null, null, null);
        }
    }

    /**
     * Start from {@link #defaults()}: every flag off.
     *
     * @param ganaCancellation restore a doshic Gana score (≤ 1) to 6 when the rashi-lords are the same graha or mutual
     *     friends; the reference almanac applies no Gana cancellation
     */
    public record AshtakootOptions(boolean ganaCancellation) {
        public static AshtakootOptions defaults() {
            return new AshtakootOptions(false);
        }

        public AshtakootOptions withGanaCancellation(boolean value) {
            return new AshtakootOptions(value);
        }
    }

    public enum KootName implements StringEnum {
        VARNA("Varna"),
        VASHYA("Vashya"),
        TARA("Tara"),
        YONI("Yoni"),
        GRAHA_MAITRI("Graha Maitri"),
        GANA("Gana"),
        BHAKOOT("Bhakoot"),
        NADI("Nadi");

        private final String value;

        KootName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public record KootScore(
        KootName name,
        double score,
        int maxScore,
        String description) {
    }

    /**
     * @param totalScore Sum of the 8 koot scores, 0..36.
     * @param koots In canonical Brihat-Samhita order.
     * @param cancellations Cancellations that were <i>applied</i> (raised a 0 to full marks).
     */
    public record AshtakootResult(
        double totalScore,
        List<KootScore> koots,
        List<String> cancellations) {
    }

    public enum PoruthamName implements StringEnum {
        DINA("Dina"),
        GANA("Gana"),
        MAHENDRA("Mahendra"),
        STHREE_DEERGHA("SthreeDeergha"),
        YONI("Yoni"),
        RASHI("Rashi"),
        RASHYATHIPATHI("Rashyathipathi"),
        VASYA("Vasya"),
        RAJJU("Rajju"),
        VEDHA("Vedha");

        private final String value;

        PoruthamName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param veto Present only when this koot is a strong veto (Yoni / Rajju / Vedha) and failed.
     */
    public record PoruthamScore(
        PoruthamName name,
        boolean passes,
        String description,
        @OmittedWhenNull Boolean veto) {
    }

    /**
     * @param recommended True iff no veto-level koot failed and at least 5 pass.
     */
    public record PathuPoruthamResult(
        int totalPasses,
        boolean recommended,
        List<PoruthamScore> poruthams) {
    }

    /**
     * Start from {@link #defaults()}.
     *
     * @param reductions Add the Trikona- and Ekadhipatya-Sodhana grids. Default false.
     */
    public record AshtakavargaOptions(boolean reductions) {
        public static AshtakavargaOptions defaults() {
            return new AshtakavargaOptions(false);
        }

        public AshtakavargaOptions withReductions(boolean value) {
            return new AshtakavargaOptions(value);
        }
    }

    /**
     * Start from {@link #defaults()}.
     *
     * @param includeTrikonargala Add the 5/9 trine variant. Default false.
     */
    public record ArgalaOptions(boolean includeTrikonargala) {
        public static ArgalaOptions defaults() {
            return new ArgalaOptions(false);
        }

        public ArgalaOptions withIncludeTrikonargala(boolean value) {
            return new ArgalaOptions(value);
        }
    }

    /**
     * Start from {@link #defaults()}, which evaluates the whole catalog, without Vargottama.
     *
     * @param types Leave empty to evaluate the whole catalog
     * @param navamsa D9 chart for the Vargottama rule; without it, null, Vargottama is silently skipped
     * @param nodeAspects Defaults to BPHS-literal {@code SEVEN_ONLY}
     */
    public record ComputeYogasOptions(Set<YogaType> types, DivisionalChart navamsa, NodeAspects nodeAspects) {
        public ComputeYogasOptions {
            types = Set.copyOf(types);
        }

        public static ComputeYogasOptions defaults() {
            return new ComputeYogasOptions(Set.of(), null, NodeAspects.SEVEN_ONLY);
        }

        public ComputeYogasOptions withTypes(Set<YogaType> value) {
            return new ComputeYogasOptions(value, navamsa, nodeAspects);
        }

        public ComputeYogasOptions withNavamsa(DivisionalChart value) {
            return new ComputeYogasOptions(types, value, nodeAspects);
        }

        public ComputeYogasOptions withNodeAspects(NodeAspects value) {
            return new ComputeYogasOptions(types, navamsa, value);
        }
    }

    /** Tajik Sahams, as in Neelakantha's Tajika Neelakanthi (1587). */
    public enum SahamName implements StringEnum {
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

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param rashi 0..11.
     * @param house 1..12, whole-sign from the varsha lagna.
     */
    public record SahamPosition(
        double longitude,
        int rashi,
        String rashiName,
        int house) {
    }

    /**
     * Muntha: anchored at the natal lagna's rashi, advanced one rashi per year of age.
     *
     * @param rashi 0..11.
     * @param house 1..12, whole-sign from the varsha lagna.
     */
    public record MunthaInfo(
        int rashi,
        GrahaName lord,
        int house) {
    }

    /**
     * Varshaphala (Tajik annual) chart, cast at the solar-return instant.
     *
     * @param yearLord Varsha Pati: strongest of the four classical candidates by Shadbala.
     */
    public record VarshaphalaChart(
        Instant solarReturnInstant,
        LagnaInfo varshaLagna,
        MunthaInfo muntha,
        GrahaName yearLord,
        Map<SahamName, SahamPosition> sahams,
        boolean isDayBirth,
        List<PlanetPlacement> planets,
        BhavaChart bhava) {
    }

    /**
     * Tithi-Pravesha (annual soli-lunar return) chart, cast at the PVR Narasimha Rao redefinition moment: the Sun-Moon
     * separation back at its natal value, at the match near the solar return that has the sidereal Sun in its natal
     * sign. When two matches qualify the one nearer the solar return is taken; when neither does (the Sun can stay in
     * a sign for less than the ~29.5 days between matches, e.g. Vrischika, Dhanu, Makara), the nearer one is taken and
     * the Sun is in an adjacent sign.
     *
     * @param natalTithi 0..29: Shukla 1..15 → 0..14, Krishna 1..15 → 15..29.
     * @param praveshTithi Equals {@code natalTithi} except when the natal separation lies within about 1e-4° (under a
     *     second of time) of a tithi boundary, the tolerance the match is found to.
     */
    public record TithiPraveshaChart(
        Instant praveshInstant,
        int natalTithi,
        int praveshTithi,
        LagnaInfo varshaLagna,
        List<PlanetPlacement> planets,
        BhavaChart bhava) {
    }

    /**
     * Sign lord, star (nakshatra) lord and KP sub-lord of one longitude.
     *
     * @param longitude Sidereal longitude in degrees, [0, 360).
     * @param rashi Rashi index 0..11.
     * @param nakshatra Nakshatra index 0..26.
     */
    public record KpSubLordInfo(
        double longitude,
        int rashi,
        int nakshatra,
        GrahaName signLord,
        DashaLord starLord,
        DashaLord subLord) {
    }

    /**
     * @param cusps 12 cusps in order: index 0 = cusp 1 = ascendant.
     */
    public record KpCuspalSubLords(
        List<KpSubLordInfo> cusps) {
    }

    /**
     * Houses each planet signifies: the union of the houses occupied and owned by the planet and by its star-lord.
     *
     * @param byHouse By house, 1..12.
     */
    public record KpSignificators(
        Map<GrahaName, List<Integer>> byPlanet,
        Map<Integer, List<GrahaName>> byHouse) {
    }
}

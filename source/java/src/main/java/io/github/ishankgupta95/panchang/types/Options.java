package io.github.ishankgupta95.panchang.types;

import java.util.List;

/** What the calls take besides a date and a place. */
public final class Options {
    private Options() {
    }

    public enum AyanamsaType implements StringEnum {
        LAHIRI("lahiri"),
        RAMAN("raman"),
        KRISHNAMURTI("krishnamurti"),
        TRUE_CHITRA("true-chitra"),
        THIRUKANITHAM("thirukanitham");

        private final String value;

        AyanamsaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public enum Language implements StringEnum {
        EN("en"),
        HI("hi");

        private final String value;

        Language(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public enum MasaSystem implements StringEnum {
        PURNIMANTA("purnimanta"),
        AMANTA("amanta");

        private final String value;

        MasaSystem(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Default {@code WHOLE_SIGN}; beyond the polar circles (|φ| > about 66.56°) {@code PLACIDUS_KP} can fail with
     * {@code CIRCUMPOLAR} or {@code PLACIDUS_DIVERGED}.
     */
    public enum HouseSystem implements StringEnum {
        WHOLE_SIGN("whole-sign"),
        EQUAL("equal"),
        PLACIDUS_KP("placidus-kp");

        private final String value;

        HouseSystem(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Rahu and Ketu: the mean node (Meeus polynomial) or the true one. */
    public enum NodeType implements StringEnum {
        MEAN("mean"),
        TRUE("true");

        private final String value;

        NodeType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Start from {@link #defaults()}: English and the mean node, with the rest left to the chart asked for.
     *
     * @param ayanamsa null is {@code LAHIRI}; {@code KRISHNAMURTI} for a prashna chart and for the KP cusps
     * @param houseSystem null is {@code WHOLE_SIGN}; {@code PLACIDUS_KP} for a prashna chart
     */
    public record BirthChartOptions(
        AyanamsaType ayanamsa, Language language, HouseSystem houseSystem, NodeType nodeType) {
        public static BirthChartOptions defaults() {
            return new BirthChartOptions(null, Language.EN, null, NodeType.MEAN);
        }

        public BirthChartOptions withAyanamsa(AyanamsaType value) {
            return new BirthChartOptions(value, language, houseSystem, nodeType);
        }

        public BirthChartOptions withLanguage(Language value) {
            return new BirthChartOptions(ayanamsa, value, houseSystem, nodeType);
        }

        public BirthChartOptions withHouseSystem(HouseSystem value) {
            return new BirthChartOptions(ayanamsa, language, value, nodeType);
        }

        public BirthChartOptions withNodeType(NodeType value) {
            return new BirthChartOptions(ayanamsa, language, houseSystem, value);
        }
    }

    /**
     * Default {@code ALL}; a narrower value keeps that region's festivals plus pan-Indian ones, and {@code sankranti}
     * always. The TypeScript's deprecated names are not here.
     */
    public enum FestivalRegion implements StringEnum {
        ALL("all"),
        TAMIL_NADU("tamil-nadu"),
        KERALA("kerala"),
        KARNATAKA("karnataka"),
        ANDHRA_PRADESH("andhra-pradesh"),
        TELANGANA("telangana"),
        WEST_BENGAL("west-bengal"),
        ODISHA("odisha"),
        ASSAM("assam"),
        BIHAR("bihar"),
        JHARKHAND("jharkhand"),
        GUJARAT("gujarat"),
        MAHARASHTRA("maharashtra"),
        GOA("goa"),
        RAJASTHAN("rajasthan"),
        PUNJAB("punjab"),
        HARYANA("haryana"),
        HIMACHAL_PRADESH("himachal-pradesh"),
        UTTARAKHAND("uttarakhand"),
        UTTAR_PRADESH("uttar-pradesh"),
        MADHYA_PRADESH("madhya-pradesh"),
        NEPAL("nepal");

        private final String value;

        FestivalRegion(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Start from {@link #defaults()}: lahiri, English, end times, purnimanta, every region.
     *
     * @param computeEndTimes {@code false} leaves every anga {@code endTime} null and each daily anga list at its
     *     sunrise entry; the daily {@code specialYogas} still cover every tithi and nakshatra of the day
     * @param masaSystem {@code PURNIMANTA} is North Indian
     * @param janmaRashi janma Moon rashi, 0 = Mesha … 11 = Meena; null skips {@code chandraBalam}
     * @param janmaNakshatra janma nakshatra, 0 = Ashwini … 26 = Revati; null skips {@code tarabala}
     */
    public record InstantPanchangOptions(
        AyanamsaType ayanamsa,
        Language language,
        boolean computeEndTimes,
        MasaSystem masaSystem,
        Integer janmaRashi,
        Integer janmaNakshatra,
        FestivalRegion region) {
        public static InstantPanchangOptions defaults() {
            return new InstantPanchangOptions(AyanamsaType.LAHIRI, Language.EN, true, MasaSystem.PURNIMANTA, null, null,
                FestivalRegion.ALL);
        }

        public InstantPanchangOptions withAyanamsa(AyanamsaType value) {
            return new InstantPanchangOptions(
                value, language, computeEndTimes, masaSystem,
                janmaRashi, janmaNakshatra, region);
        }

        public InstantPanchangOptions withLanguage(Language value) {
            return new InstantPanchangOptions(
                ayanamsa, value, computeEndTimes, masaSystem,
                janmaRashi, janmaNakshatra, region);
        }

        public InstantPanchangOptions withComputeEndTimes(boolean value) {
            return new InstantPanchangOptions(
                ayanamsa, language, value, masaSystem,
                janmaRashi, janmaNakshatra, region);
        }

        public InstantPanchangOptions withMasaSystem(MasaSystem value) {
            return new InstantPanchangOptions(
                ayanamsa, language, computeEndTimes, value,
                janmaRashi, janmaNakshatra, region);
        }

        public InstantPanchangOptions withJanmaRashi(Integer value) {
            return new InstantPanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem,
                value, janmaNakshatra, region);
        }

        public InstantPanchangOptions withJanmaNakshatra(Integer value) {
            return new InstantPanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem,
                janmaRashi, value, region);
        }

        public InstantPanchangOptions withRegion(FestivalRegion value) {
            return new InstantPanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem,
                janmaRashi, janmaNakshatra, value);
        }
    }

    /**
     * An optional block of the daily result. A skipped section leaves its own fields at their empty value (null or an
     * empty list), with these couplings: {@code FESTIVALS} also fills {@code moon.rise} and
     * {@code inauspicious.bhadra}, which it needs, and {@code ECLIPSE} adds its grahan entry to
     * {@code festivals} even when {@code FESTIVALS} is off (so {@code FESTIVALS} alone lists no grahan).
     */
    public enum PanchangSection implements StringEnum {
        FESTIVALS("festivals"),
        ECLIPSE("eclipse"),
        MOON_TIMES("moonTimes"),
        LUNAR_WINDOWS("lunarWindows");

        private final String value;

        PanchangSection(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * {@link InstantPanchangOptions} and what a whole day needs besides. Start from {@link #of}: a day has no default
     * time zone.
     *
     * @param sections null is all of them. A narrowed call's values equal the full call's to the millisecond, except
     *     that {@code festivals} lacks the grahan entry unless {@code ECLIPSE} is requested too
     */
    public record PanchangOptions(
        AyanamsaType ayanamsa,
        Language language,
        boolean computeEndTimes,
        MasaSystem masaSystem,
        Integer janmaRashi,
        Integer janmaNakshatra,
        FestivalRegion region,
        Timezone timezone,
        List<PanchangSection> sections) {
        public PanchangOptions {
            if (timezone == null) {
                throw new PanchangException("a time zone is required: minutes east of UTC or an IANA name",
                    PanchangException.PanchangErrorCode.INVALID_TIMEZONE);
            }
            sections = sections == null ? null : List.copyOf(sections);
        }

        public static PanchangOptions of(Timezone timezone) {
            return new PanchangOptions(AyanamsaType.LAHIRI, Language.EN, true, MasaSystem.PURNIMANTA, null, null,
                FestivalRegion.ALL, timezone, null);
        }

        public PanchangOptions withAyanamsa(AyanamsaType value) {
            return new PanchangOptions(
                value, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        public PanchangOptions withLanguage(Language value) {
            return new PanchangOptions(
                ayanamsa, value, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        public PanchangOptions withComputeEndTimes(boolean value) {
            return new PanchangOptions(
                ayanamsa, language, value, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        public PanchangOptions withMasaSystem(MasaSystem value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, value, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        public PanchangOptions withJanmaRashi(Integer value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, value,
                janmaNakshatra, region, timezone, sections);
        }

        public PanchangOptions withJanmaNakshatra(Integer value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                value, region, timezone, sections);
        }

        public PanchangOptions withRegion(FestivalRegion value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, value, timezone, sections);
        }

        public PanchangOptions withTimezone(Timezone value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, value, sections);
        }

        public PanchangOptions withSections(List<PanchangSection> value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, value);
        }
    }
}

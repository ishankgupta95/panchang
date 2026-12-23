package io.github.ishankgupta95.panchang.types;

import java.util.List;

/** What the calls take besides a date and a place. */
public final class Options {
    private Options() {
    }

    /**
     * Selects the sidereal zero point. The ayanamsa is a precession offset in degrees subtracted from a tropical
     * longitude to give the sidereal one.
     */
    public enum AyanamsaType implements StringEnum {
        /** 23.863801 degrees at J2000 plus IAU general precession; the default. */
        LAHIRI("lahiri"),
        /** {@code AyanamsaType.LAHIRI} minus 1.453010 degrees. */
        RAMAN("raman"),
        /** The KP ayanamsa, {@code AyanamsaType.LAHIRI} minus 0.103561 degrees. */
        KRISHNAMURTI("krishnamurti"),
        /**
         * True Chitrapaksha, which keeps the star Spica at 180 degrees: {@code AyanamsaType.LAHIRI} minus 0.022444
         * degrees in 2000.
         */
        TRUE_CHITRA("true-chitra"),
        /** {@code AyanamsaType.LAHIRI} plus 0.018456 degrees, an offset for which no outside source is known. */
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

    /** The language of the texts in a result. */
    public enum Language implements StringEnum {
        /** English, the default. */
        EN("en"),
        /** Hindi. */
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

    /**
     * Selects the lunar month convention that fills the index and name of a {@code ChandraMasaInfo}; both the amanta
     * and the purnimanta index are always computed and carried alongside.
     */
    public enum MasaSystem implements StringEnum {
        /**
         * Ends the masa at the full moon: in Krishna paksha the month is one ahead of the amanta one, except in an
         * adhika masa.
         */
        PURNIMANTA("purnimanta"),
        /**
         * Ends the masa at the new moon: the month index is the sidereal rashi of the Sun at the preceding new moon
         * plus one, so a new moon with the Sun in Meena opens Chaitra.
         */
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
        /**
         * Starts every house at a rashi boundary: cusp 1 is the start of the ascendant's rashi and each next cusp is
         * 30 degrees on. It is the default.
         */
        WHOLE_SIGN("whole-sign"),
        /** Starts house 1 at the ascendant itself and each next cusp 30 degrees on. */
        EQUAL("equal"),
        /** Computes Placidus cusps, the system KP uses. */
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
        /** The mean lunar node. The default. */
        MEAN("mean"),
        /** The mean node with its largest periodic term, -1.4979 sin(2D - 2F) degrees. */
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
     * @param language selects the rashi and nakshatra names in the result; empty means {@code Language.EN}
     * @param houseSystem null is {@code WHOLE_SIGN}; {@code PLACIDUS_KP} for a prashna chart
     * @param nodeType selects the Rahu and Ketu model; empty means {@code NodeType.MEAN}
     */
    public record BirthChartOptions(
        AyanamsaType ayanamsa, Language language, HouseSystem houseSystem, NodeType nodeType) {
        /** {@return the defaults} */
        public static BirthChartOptions defaults() {
            return new BirthChartOptions(null, Language.EN, null, NodeType.MEAN);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public BirthChartOptions withAyanamsa(AyanamsaType value) {
            return new BirthChartOptions(value, language, houseSystem, nodeType);
        }

        /**
         * {@return a copy with another value of {@link #language}}
         *
         * @param value the new value
         */
        public BirthChartOptions withLanguage(Language value) {
            return new BirthChartOptions(ayanamsa, value, houseSystem, nodeType);
        }

        /**
         * {@return a copy with another value of {@link #houseSystem}}
         *
         * @param value the new value
         */
        public BirthChartOptions withHouseSystem(HouseSystem value) {
            return new BirthChartOptions(ayanamsa, language, value, nodeType);
        }

        /**
         * {@return a copy with another value of {@link #nodeType}}
         *
         * @param value the new value
         */
        public BirthChartOptions withNodeType(NodeType value) {
            return new BirthChartOptions(ayanamsa, language, houseSystem, value);
        }
    }

    /**
     * Default {@code ALL}; a narrower value keeps that region's festivals plus pan-Indian ones, and {@code sankranti}
     * always. The TypeScript's deprecated names are not here.
     */
    public enum FestivalRegion implements StringEnum {
        /** No filter: every festival is reported. */
        ALL("all"),
        /** The festivals of Tamil Nadu. */
        TAMIL_NADU("tamil-nadu"),
        /** The festivals of Kerala. */
        KERALA("kerala"),
        /** The festivals of Karnataka. */
        KARNATAKA("karnataka"),
        /** The festivals of Andhra Pradesh. */
        ANDHRA_PRADESH("andhra-pradesh"),
        /** The festivals of Telangana. */
        TELANGANA("telangana"),
        /** The festivals of West Bengal. */
        WEST_BENGAL("west-bengal"),
        /** The festivals of Odisha. */
        ODISHA("odisha"),
        /** The festivals of Assam. */
        ASSAM("assam"),
        /** The festivals of Bihar. */
        BIHAR("bihar"),
        /** The festivals of Jharkhand. */
        JHARKHAND("jharkhand"),
        /** The festivals of Gujarat. */
        GUJARAT("gujarat"),
        /** The festivals of Maharashtra. */
        MAHARASHTRA("maharashtra"),
        /** The festivals of Goa. */
        GOA("goa"),
        /** The festivals of Rajasthan. */
        RAJASTHAN("rajasthan"),
        /** The festivals of Punjab. */
        PUNJAB("punjab"),
        /** The festivals of Haryana. */
        HARYANA("haryana"),
        /** The festivals of Himachal Pradesh. */
        HIMACHAL_PRADESH("himachal-pradesh"),
        /** The festivals of Uttarakhand. */
        UTTARAKHAND("uttarakhand"),
        /** The festivals of Uttar Pradesh. */
        UTTAR_PRADESH("uttar-pradesh"),
        /** The festivals of Madhya Pradesh. */
        MADHYA_PRADESH("madhya-pradesh"),
        /** The festivals of Nepal. */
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
     * @param ayanamsa selects the sidereal zero point; empty means {@code AyanamsaType.LAHIRI}
     * @param language localizes the names in the result; empty means {@code Language.EN}
     * @param computeEndTimes {@code false} leaves every anga {@code endTime} null and each daily anga list at its
     *     sunrise entry; the daily {@code specialYogas} still cover every tithi and nakshatra of the day
     * @param masaSystem {@code PURNIMANTA} is North Indian
     * @param janmaRashi janma Moon rashi, 0 = Mesha … 11 = Meena; null skips {@code chandraBalam}
     * @param janmaNakshatra janma nakshatra, 0 = Ashwini … 26 = Revati; null skips {@code tarabala}
     * @param region scopes regional festival variants; empty means {@code FestivalRegion.ALL}. The legacy values
     *     LegacyRegionTamil, LegacyRegionBengal and LegacyRegionNorthIndia map to tamil-nadu, west-bengal and all.
     */
    public record InstantPanchangOptions(
        AyanamsaType ayanamsa,
        Language language,
        boolean computeEndTimes,
        MasaSystem masaSystem,
        Integer janmaRashi,
        Integer janmaNakshatra,
        FestivalRegion region) {
        /** {@return the defaults} */
        public static InstantPanchangOptions defaults() {
            return new InstantPanchangOptions(AyanamsaType.LAHIRI, Language.EN, true, MasaSystem.PURNIMANTA, null, null,
                FestivalRegion.ALL);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public InstantPanchangOptions withAyanamsa(AyanamsaType value) {
            return new InstantPanchangOptions(
                value, language, computeEndTimes, masaSystem,
                janmaRashi, janmaNakshatra, region);
        }

        /**
         * {@return a copy with another value of {@link #language}}
         *
         * @param value the new value
         */
        public InstantPanchangOptions withLanguage(Language value) {
            return new InstantPanchangOptions(
                ayanamsa, value, computeEndTimes, masaSystem,
                janmaRashi, janmaNakshatra, region);
        }

        /**
         * {@return a copy with another value of {@link #computeEndTimes}}
         *
         * @param value the new value
         */
        public InstantPanchangOptions withComputeEndTimes(boolean value) {
            return new InstantPanchangOptions(
                ayanamsa, language, value, masaSystem,
                janmaRashi, janmaNakshatra, region);
        }

        /**
         * {@return a copy with another value of {@link #masaSystem}}
         *
         * @param value the new value
         */
        public InstantPanchangOptions withMasaSystem(MasaSystem value) {
            return new InstantPanchangOptions(
                ayanamsa, language, computeEndTimes, value,
                janmaRashi, janmaNakshatra, region);
        }

        /**
         * {@return a copy with another value of {@link #janmaRashi}}
         *
         * @param value the new value
         */
        public InstantPanchangOptions withJanmaRashi(Integer value) {
            return new InstantPanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem,
                value, janmaNakshatra, region);
        }

        /**
         * {@return a copy with another value of {@link #janmaNakshatra}}
         *
         * @param value the new value
         */
        public InstantPanchangOptions withJanmaNakshatra(Integer value) {
            return new InstantPanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem,
                janmaRashi, value, region);
        }

        /**
         * {@return a copy with another value of {@link #region}}
         *
         * @param value the new value
         */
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
        /** Fills festivals; off, the list holds only the eclipse entry the eclipse section may add. */
        FESTIVALS("festivals"),
        /** Fills eclipse and its festival entry; off, eclipse is null. */
        ECLIPSE("eclipse"),
        /**
         * Fills {@code moon.set}, null when off. {@code moon.rise} is also found for festivals, so it is null only
         * when both sections are off.
         */
        MOON_TIMES("moonTimes"),
        /**
         * Fills varjyam and {@code panchakaRahita}, empty when off, and Bhadra, which festivals also need; Bhadra is
         * null when both sections are off.
         */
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
     * @param ayanamsa defaults to {@code AyanamsaType.LAHIRI}
     * @param language the language of the names. Defaults to English.
     * @param computeEndTimes find when each anga starts and ends. Default true.
     * @param masaSystem which lunar month the main index and name go by. Defaults to {@code MasaSystem.PURNIMANTA}.
     * @param janmaRashi the rashi of the birth Moon, 0 to 11. With it the result has {@code chandraBalam}.
     * @param janmaNakshatra the nakshatra of the birth Moon, 0 to 26. With it the result has tarabala.
     * @param region the region whose festivals are listed. Defaults to all.
     * @param timezone fixes the local calendar day the date falls in, and the offset of every local time in the
     *     result. It has no default.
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
        /** Checks what is given. */
        public PanchangOptions {
            if (timezone == null) {
                throw new PanchangException("a time zone is required: minutes east of UTC or an IANA name",
                    PanchangException.PanchangErrorCode.INVALID_TIMEZONE);
            }
            sections = sections == null ? null : List.copyOf(sections);
        }

        /**
         * With the defaults for everything else.
         *
         * @param timezone fixes the local calendar day the date falls in, and the offset of every local time in the
         *     result. It has no default.
         * @return the options
         */
        public static PanchangOptions of(Timezone timezone) {
            return new PanchangOptions(AyanamsaType.LAHIRI, Language.EN, true, MasaSystem.PURNIMANTA, null, null,
                FestivalRegion.ALL, timezone, null);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public PanchangOptions withAyanamsa(AyanamsaType value) {
            return new PanchangOptions(
                value, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        /**
         * {@return a copy with another value of {@link #language}}
         *
         * @param value the new value
         */
        public PanchangOptions withLanguage(Language value) {
            return new PanchangOptions(
                ayanamsa, value, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        /**
         * {@return a copy with another value of {@link #computeEndTimes}}
         *
         * @param value the new value
         */
        public PanchangOptions withComputeEndTimes(boolean value) {
            return new PanchangOptions(
                ayanamsa, language, value, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        /**
         * {@return a copy with another value of {@link #masaSystem}}
         *
         * @param value the new value
         */
        public PanchangOptions withMasaSystem(MasaSystem value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, value, janmaRashi,
                janmaNakshatra, region, timezone, sections);
        }

        /**
         * {@return a copy with another value of {@link #janmaRashi}}
         *
         * @param value the new value
         */
        public PanchangOptions withJanmaRashi(Integer value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, value,
                janmaNakshatra, region, timezone, sections);
        }

        /**
         * {@return a copy with another value of {@link #janmaNakshatra}}
         *
         * @param value the new value
         */
        public PanchangOptions withJanmaNakshatra(Integer value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                value, region, timezone, sections);
        }

        /**
         * {@return a copy with another value of {@link #region}}
         *
         * @param value the new value
         */
        public PanchangOptions withRegion(FestivalRegion value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, value, timezone, sections);
        }

        /**
         * {@return a copy with another value of {@link #timezone}}
         *
         * @param value the new value
         */
        public PanchangOptions withTimezone(Timezone value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, value, sections);
        }

        /**
         * {@return a copy with another value of {@link #sections}}
         *
         * @param value the new value
         */
        public PanchangOptions withSections(List<PanchangSection> value) {
            return new PanchangOptions(
                ayanamsa, language, computeEndTimes, masaSystem, janmaRashi,
                janmaNakshatra, region, timezone, value);
        }
    }
}

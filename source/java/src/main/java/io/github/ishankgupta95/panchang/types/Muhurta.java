package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Calendar.Paksha;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFactor;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import java.time.Instant;
import java.util.List;

/** What the muhurta engine and its table builder take and return. */
public final class Muhurta {
    private Muhurta() {
    }

    /** What the karana Vishti does to a day. */
    public enum BhadraMode implements StringEnum {
        IGNORE("ignore"),
        /** 15 points off. */
        PENALIZE("penalize"),
        /** Vetoes seven whole tithis. */
        EXCLUDE("exclude");

        private final String value;

        BhadraMode(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * What makes a day fit for an occasion. Start from {@link #of}, which asks for nothing.
     *
     * <p>Rule indices: tithi 0..29 (0 = Shukla Pratipada, 29 = Amavasya), nakshatra 0..26 (Ashwini = 0), vara 0..6
     * (Sunday = 0), yoga 0..26 (Vishkambha = 0). An index outside these never matches. An empty list is the same as
     * none.
     *
     * @param bhadra Null is {@code IGNORE}, unless {@code excludeBhadra} is set
     * @param excludeBhadra The older way to say {@code BhadraMode.EXCLUDE}; when both are set, {@code bhadra} wins
     * @param excludeEkadashi Tithi 10 / 25 at sunrise
     * @param requirePaksha Null for either
     * @param excludePanchaka Only a Panchaka carrying a dosha vetoes; a Wednesday or Thursday spell ("Samanya") has
     *     none
     * @param varaTithiYogas Score the classical Vara x Tithi yogas at +10 / −15. Defaults to {@code true}
     */
    public record MuhurtaRule(
        String occasion,
        String name,
        List<Integer> auspiciousTithis,
        List<Integer> inauspiciousTithis,
        List<Integer> auspiciousNakshatras,
        List<Integer> inauspiciousNakshatras,
        List<Integer> auspiciousVaras,
        List<Integer> inauspiciousVaras,
        List<Integer> auspiciousYogas,
        List<Integer> inauspiciousYogas,
        BhadraMode bhadra,
        boolean excludeBhadra,
        boolean excludeEkadashi,
        Paksha requirePaksha,
        boolean excludeAdhikaMasa,
        boolean excludeEclipse,
        boolean excludeGandaMula,
        boolean excludePanchaka,
        boolean varaTithiYogas) {
        public MuhurtaRule {
            if (occasion == null) {
                throw new PanchangException(
                    "a rule must have an occasion", PanchangException.PanchangErrorCode.INVALID_INPUT);
            }
            auspiciousTithis = auspiciousTithis == null ? List.of() : List.copyOf(auspiciousTithis);
            inauspiciousTithis = inauspiciousTithis == null ? List.of() : List.copyOf(inauspiciousTithis);
            auspiciousNakshatras = auspiciousNakshatras == null ? List.of() : List.copyOf(auspiciousNakshatras);
            inauspiciousNakshatras = inauspiciousNakshatras == null ? List.of() : List.copyOf(inauspiciousNakshatras);
            auspiciousVaras = auspiciousVaras == null ? List.of() : List.copyOf(auspiciousVaras);
            inauspiciousVaras = inauspiciousVaras == null ? List.of() : List.copyOf(inauspiciousVaras);
            auspiciousYogas = auspiciousYogas == null ? List.of() : List.copyOf(auspiciousYogas);
            inauspiciousYogas = inauspiciousYogas == null ? List.of() : List.copyOf(inauspiciousYogas);
        }

        public static MuhurtaRule of(String occasion) {
            return new MuhurtaRule(
                occasion, null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                null, false, false, null, false, false, false, false, true);
        }

        public MuhurtaRule withOccasion(String value) {
            return new MuhurtaRule(
                value, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withName(String value) {
            return new MuhurtaRule(
                occasion, value, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withAuspiciousTithis(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, value, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withInauspiciousTithis(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, value, auspiciousNakshatras, inauspiciousNakshatras, auspiciousVaras,
                inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withAuspiciousNakshatras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, value, inauspiciousNakshatras, auspiciousVaras,
                inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withInauspiciousNakshatras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, value, auspiciousVaras,
                inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withAuspiciousVaras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                value, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withInauspiciousVaras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, value, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withAuspiciousYogas(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, value, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withInauspiciousYogas(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, value, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withBhadra(BhadraMode value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, value, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withExcludeBhadra(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, value, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withExcludeEkadashi(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, value,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, varaTithiYogas);
        }

        public MuhurtaRule withRequirePaksha(Paksha value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, value, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withExcludeAdhikaMasa(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, value, excludeEclipse, excludeGandaMula, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withExcludeEclipse(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, value, excludeGandaMula, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withExcludeGandaMula(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, value, excludePanchaka,
                varaTithiYogas);
        }

        public MuhurtaRule withExcludePanchaka(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, value,
                varaTithiYogas);
        }

        public MuhurtaRule withVaraTithiYogas(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                value);
        }
    }

    /**
     * @param score 0..100
     * @param passes Clears every hard exclusion and scores ≥ 50
     * @param reasons English diagnostics: unlocalized, not a stable format, branch on {@code factors}
     */
    public record MuhurtaScore(
        Instant date, int score, boolean passes, List<String> reasons, List<MuhurtaFactor> factors) {
    }

    /** A {@link MuhurtaScore} and the day it was found from. */
    public record MuhurtaDay(
        Instant date,
        int score,
        boolean passes,
        List<String> reasons,
        List<MuhurtaFactor> factors,
        DailyPanchangResult panchang) {
    }

    /**
     * Start from {@link #of}: lahiri, English and purnimanta. A day has no default time zone.
     *
     * @param includeFailures Also list the days that do not pass. The score of one day does not look at it
     */
    public record MuhurtaScoreOptions(
        Timezone timezone,
        AyanamsaType ayanamsa,
        Language language,
        MasaSystem masaSystem,
        boolean includeFailures) {
        public MuhurtaScoreOptions {
            if (timezone == null) {
                throw new PanchangException("a time zone is required: minutes east of UTC or an IANA name",
                    PanchangException.PanchangErrorCode.INVALID_TIMEZONE);
            }
        }

        public static MuhurtaScoreOptions of(Timezone timezone) {
            return new MuhurtaScoreOptions(timezone, AyanamsaType.LAHIRI, Language.EN, MasaSystem.PURNIMANTA, false);
        }

        public MuhurtaScoreOptions withTimezone(Timezone value) {
            return new MuhurtaScoreOptions(value, ayanamsa, language, masaSystem, includeFailures);
        }

        public MuhurtaScoreOptions withAyanamsa(AyanamsaType value) {
            return new MuhurtaScoreOptions(timezone, value, language, masaSystem, includeFailures);
        }

        public MuhurtaScoreOptions withLanguage(Language value) {
            return new MuhurtaScoreOptions(timezone, ayanamsa, value, masaSystem, includeFailures);
        }

        public MuhurtaScoreOptions withMasaSystem(MasaSystem value) {
            return new MuhurtaScoreOptions(timezone, ayanamsa, language, value, includeFailures);
        }

        public MuhurtaScoreOptions withIncludeFailures(boolean value) {
            return new MuhurtaScoreOptions(timezone, ayanamsa, language, masaSystem, value);
        }
    }

    public enum VaraTithiYogaType implements StringEnum {
        SIDDHA("siddha"),
        AMRITA("amrita"),
        DAGDHA("dagdha"),
        VISHA("visha"),
        HUTASANA("hutasana"),
        KRAKACHA("krakacha"),
        SAMVARTAKA("samvartaka");

        private final String value;

        VaraTithiYogaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public enum VaraTithiYogaPolarity implements StringEnum {
        AUSPICIOUS("auspicious"),
        INAUSPICIOUS("inauspicious");

        private final String value;

        VaraTithiYogaPolarity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public record VaraTithiYoga(VaraTithiYogaType type, VaraTithiYogaPolarity polarity) {
    }

    /**
     * Start from {@link #of}: only the days that pass, lahiri, purnimanta and English.
     *
     * @param timezoneOffsetMinutes Minutes east of UTC, e.g. 330 for IST; also groups days into local dates
     * @param startYear Inclusive
     * @param endYear Inclusive
     * @param includeFailures Also store the days that do not pass
     * @param referenceLocation A name for the place, copied into the file
     * @param generatedAt Copied into the file. The library does not read the clock, so it stays empty unless it is set
     * @param note Null is the text that explains the table
     */
    public record BuildMuhurtaTableOptions(
        MuhurtaRule rule,
        GeoLocation location,
        int timezoneOffsetMinutes,
        int startYear,
        int endYear,
        boolean includeFailures,
        AyanamsaType ayanamsa,
        MasaSystem masaSystem,
        Language language,
        String referenceLocation,
        String generatedAt,
        String note) {
        public BuildMuhurtaTableOptions {
            if (rule == null) {
                throw new PanchangException(
                    "a table must have a rule", PanchangException.PanchangErrorCode.INVALID_INPUT);
            }
        }

        public static BuildMuhurtaTableOptions of(
            MuhurtaRule rule, GeoLocation location, int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, false, AyanamsaType.LAHIRI,
                MasaSystem.PURNIMANTA, Language.EN, "", "", null);
        }

        public BuildMuhurtaTableOptions withRule(MuhurtaRule value) {
            return new BuildMuhurtaTableOptions(
                value, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withLocation(GeoLocation value) {
            return new BuildMuhurtaTableOptions(
                rule, value, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildMuhurtaTableOptions(
                rule, location, value, startYear, endYear, includeFailures, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withStartYear(int value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, value, endYear, includeFailures, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withEndYear(int value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, value, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withIncludeFailures(boolean value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, value, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withAyanamsa(AyanamsaType value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, value, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withMasaSystem(MasaSystem value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, value, language,
                referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withLanguage(Language value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem, value,
                referenceLocation, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withReferenceLocation(String value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, value, generatedAt, note);
        }

        public BuildMuhurtaTableOptions withGeneratedAt(String value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, value, note);
        }

        public BuildMuhurtaTableOptions withNote(String value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, generatedAt, value);
        }
    }
}

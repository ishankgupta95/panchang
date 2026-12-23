package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import java.time.Instant;
import java.util.List;

/** What the listings of a year, the calendar converters and the table builders take and return. */
public final class Calendar {
    private Calendar() {
    }

    private static void requireTimezone(Timezone timezone) {
        if (timezone == null) {
            throw new PanchangException("a time zone is required: minutes east of UTC or an IANA name",
                PanchangException.PanchangErrorCode.INVALID_TIMEZONE);
        }
    }

    /**
     * What the listings of a year take. Start from {@link #of}: lahiri, purnimanta, English and every region. A day has
     * no default time zone.
     */
    public record YearlyListingOptions(
        Timezone timezone,
        AyanamsaType ayanamsa,
        MasaSystem masaSystem,
        Language language,
        FestivalRegion region) {
        public YearlyListingOptions {
            requireTimezone(timezone);
        }

        public static YearlyListingOptions of(Timezone timezone) {
            return new YearlyListingOptions(
                timezone, AyanamsaType.LAHIRI, MasaSystem.PURNIMANTA, Language.EN, FestivalRegion.ALL);
        }

        public YearlyListingOptions withTimezone(Timezone value) {
            return new YearlyListingOptions(value, ayanamsa, masaSystem, language, region);
        }

        public YearlyListingOptions withAyanamsa(AyanamsaType value) {
            return new YearlyListingOptions(timezone, value, masaSystem, language, region);
        }

        public YearlyListingOptions withMasaSystem(MasaSystem value) {
            return new YearlyListingOptions(timezone, ayanamsa, value, language, region);
        }

        public YearlyListingOptions withLanguage(Language value) {
            return new YearlyListingOptions(timezone, ayanamsa, masaSystem, value, region);
        }

        public YearlyListingOptions withRegion(FestivalRegion value) {
            return new YearlyListingOptions(timezone, ayanamsa, masaSystem, language, value);
        }
    }

    /**
     * @param date The instant the day was queried at: its local midnight in the listing of a year (never before
     *     1900-01-01T00:00Z), the range start's local time of day in that of a range. Read its date in the listing's
     *     time zone, not in UTC
     */
    public record FestivalDay(Instant date, FestivalInfo festival) {
    }

    /**
     * @param date Civil day the transit is observed on, per the almanac's sunset rule, as the UTC midnight that falls
     *     within that local day: the date's own UTC midnight at or east of UTC, the next one west of it, so read it in
     *     the listing's time zone
     * @param rashi Rashi the Sun transitioned INTO (0..11)
     */
    public record SankrantiEvent(Instant date, Instant moment, int rashi, String rashiName) {
    }

    public enum Paksha implements StringEnum {
        SHUKLA("shukla"),
        KRISHNA("krishna");

        private final String value;

        Paksha(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Hindu calendar coordinates of one civil day, read at its sunrise.
     *
     * @param tithi 1 = Shukla Pratipada … 30 = Amavasya, not the 0..29 used elsewhere
     * @param masaName Carries the 'Adhika' prefix when the month is intercalary
     * @param masaIndex 0..11, in the configured {@code masaSystem}
     * @param varaIndex 0 = Sunday … 6 = Saturday
     */
    public record HinduCalendarCoords(
        String tithiName,
        int tithi,
        int pakshaTithi,
        Paksha paksha,
        String masaName,
        int masaIndex,
        boolean isAdhika,
        int vikramSamvat,
        int shakaSamvat,
        String varaName,
        int varaIndex) {
    }

    /**
     * A Hindu date to look for.
     *
     * @param masaIndex 0 = Chaitra … 11 = Phalguna, in the configured {@code masaSystem}
     * @param pakshaTithi 1 to 15
     * @param adhikaOnly Only days of an intercalary month. Without it both kinds of month match
     */
    public record HinduDateCoords(
        int vikramSamvat, int masaIndex, Paksha paksha, int pakshaTithi, boolean adhikaOnly) {
        public HinduDateCoords {
            if (paksha == null) {
                throw new PanchangException("paksha must be 'shukla' or 'krishna'",
                    PanchangException.PanchangErrorCode.INVALID_INPUT);
            }
        }

        public HinduDateCoords(int vikramSamvat, int masaIndex, Paksha paksha, int pakshaTithi) {
            this(vikramSamvat, masaIndex, paksha, pakshaTithi, false);
        }

        /** What finds the day of {@code coords} again. */
        public static HinduDateCoords from(HinduCalendarCoords coords) {
            return new HinduDateCoords(
                coords.vikramSamvat(), coords.masaIndex(), coords.paksha(), coords.pakshaTithi());
        }
    }

    /** Start from {@link #of}: lahiri, purnimanta and English. A day has no default time zone. */
    public record ConvertOptions(
        Timezone timezone, AyanamsaType ayanamsa, MasaSystem masaSystem, Language language) {
        public ConvertOptions {
            requireTimezone(timezone);
        }

        public static ConvertOptions of(Timezone timezone) {
            return new ConvertOptions(timezone, AyanamsaType.LAHIRI, MasaSystem.PURNIMANTA, Language.EN);
        }

        public ConvertOptions withTimezone(Timezone value) {
            return new ConvertOptions(value, ayanamsa, masaSystem, language);
        }

        public ConvertOptions withAyanamsa(AyanamsaType value) {
            return new ConvertOptions(timezone, value, masaSystem, language);
        }

        public ConvertOptions withMasaSystem(MasaSystem value) {
            return new ConvertOptions(timezone, ayanamsa, value, language);
        }

        public ConvertOptions withLanguage(Language value) {
            return new ConvertOptions(timezone, ayanamsa, masaSystem, value);
        }
    }

    /** The first and the last year of a table. */
    public record TableYearRange(int start, int end) {
    }

    /**
     * Start from {@link #of}: English and Hindi, lahiri, purnimanta and every region.
     *
     * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST)
     * @param languages The order is that of the texts in the file
     * @param referenceLocation A name for the place, copied into the file
     * @param generatedAt Copied into the file. The library does not read the clock, so it stays empty unless it is set
     * @param note Null is the text that explains the table
     */
    public record BuildFestivalsTableOptions(
        GeoLocation location,
        int timezoneOffsetMinutes,
        int startYear,
        int endYear,
        List<Language> languages,
        AyanamsaType ayanamsa,
        MasaSystem masaSystem,
        FestivalRegion region,
        String referenceLocation,
        String generatedAt,
        String note) {
        public BuildFestivalsTableOptions {
            languages = List.copyOf(languages);
        }

        public static BuildFestivalsTableOptions of(
            GeoLocation location, int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, List.of(Language.values()), AyanamsaType.LAHIRI,
                MasaSystem.PURNIMANTA, FestivalRegion.ALL, "", "", null);
        }

        public BuildFestivalsTableOptions withLocation(GeoLocation value) {
            return new BuildFestivalsTableOptions(
                value, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildFestivalsTableOptions(
                location, value, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withStartYear(int value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, value, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withEndYear(int value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, value, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withLanguages(List<Language> value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, value, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withAyanamsa(AyanamsaType value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, value,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withMasaSystem(MasaSystem value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                value, region, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withRegion(FestivalRegion value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, value, referenceLocation, generatedAt, note);
        }

        public BuildFestivalsTableOptions withReferenceLocation(String value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, value, generatedAt, note);
        }

        public BuildFestivalsTableOptions withGeneratedAt(String value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, value, note);
        }

        public BuildFestivalsTableOptions withNote(String value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, value);
        }
    }

    /**
     * Start from {@link #of}: English and Hindi, and only what is seen from the place.
     *
     * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST), from -720 to 840, else {@code INVALID_TIMEZONE};
     *     buckets eclipses by local peak date
     * @param languages The order is that of the texts in the file
     * @param visibleOnly {@code false} also lists below-horizon eclipses, which carry no sutak
     * @param referenceLocation A name for the place, copied into the file
     * @param generatedAt Copied into the file. The library does not read the clock, so it stays empty unless it is set
     * @param note Null is the text that explains the table
     */
    public record BuildEclipsesTableOptions(
        GeoLocation location,
        int timezoneOffsetMinutes,
        int startYear,
        int endYear,
        List<Language> languages,
        boolean visibleOnly,
        String referenceLocation,
        String generatedAt,
        String note) {
        public BuildEclipsesTableOptions {
            languages = List.copyOf(languages);
        }

        public static BuildEclipsesTableOptions of(
            GeoLocation location, int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, List.of(Language.values()), true, "", "", null);
        }

        public BuildEclipsesTableOptions withLocation(GeoLocation value) {
            return new BuildEclipsesTableOptions(
                value, timezoneOffsetMinutes, startYear, endYear, languages,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        public BuildEclipsesTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildEclipsesTableOptions(
                location, value, startYear, endYear, languages, visibleOnly, referenceLocation, generatedAt, note);
        }

        public BuildEclipsesTableOptions withStartYear(int value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, value, endYear, languages,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        public BuildEclipsesTableOptions withEndYear(int value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, value, languages,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        public BuildEclipsesTableOptions withLanguages(List<Language> value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, value,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        public BuildEclipsesTableOptions withVisibleOnly(boolean value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages,
                value, referenceLocation, generatedAt, note);
        }

        public BuildEclipsesTableOptions withReferenceLocation(String value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, visibleOnly, value, generatedAt, note);
        }

        public BuildEclipsesTableOptions withGeneratedAt(String value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages,
                visibleOnly, referenceLocation, value, note);
        }

        public BuildEclipsesTableOptions withNote(String value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages,
                visibleOnly, referenceLocation, generatedAt, value);
        }
    }

    /**
     * Start from {@link #of}: English and Hindi.
     *
     * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST), from -720 to 840, else {@code INVALID_TIMEZONE}
     * @param languages The order is that of the texts in the file
     * @param referenceLocation A name for the place, copied into the file
     * @param generatedAt Copied into the file. The library does not read the clock, so it stays empty unless it is set
     * @param note Null is the text that explains the table
     */
    public record BuildMoonPhasesTableOptions(
        int timezoneOffsetMinutes,
        int startYear,
        int endYear,
        List<Language> languages,
        String referenceLocation,
        String generatedAt,
        String note) {
        public BuildMoonPhasesTableOptions {
            languages = List.copyOf(languages);
        }

        public static BuildMoonPhasesTableOptions of(int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, List.of(Language.values()), "", "", null);
        }

        public BuildMoonPhasesTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildMoonPhasesTableOptions(
                value, startYear, endYear, languages, referenceLocation, generatedAt, note);
        }

        public BuildMoonPhasesTableOptions withStartYear(int value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, value, endYear, languages, referenceLocation, generatedAt, note);
        }

        public BuildMoonPhasesTableOptions withEndYear(int value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, value, languages, referenceLocation, generatedAt, note);
        }

        public BuildMoonPhasesTableOptions withLanguages(List<Language> value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, value, referenceLocation, generatedAt, note);
        }

        public BuildMoonPhasesTableOptions withReferenceLocation(String value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, languages, value, generatedAt, note);
        }

        public BuildMoonPhasesTableOptions withGeneratedAt(String value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, languages, referenceLocation, value, note);
        }

        public BuildMoonPhasesTableOptions withNote(String value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, languages, referenceLocation, generatedAt, value);
        }
    }
}

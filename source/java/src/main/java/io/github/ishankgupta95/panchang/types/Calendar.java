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
     *
     * @param timezone the time zone whose local days are listed. It has no default.
     * @param ayanamsa selects the sidereal zero point; empty means {@code AyanamsaType.LAHIRI}
     * @param masaSystem selects the lunar month reckoning; empty means {@code MasaSystem.PURNIMANTA}
     * @param language selects the language of names and descriptions; empty means English
     * @param region selects the regional festival set; empty means {@code FestivalRegion.ALL}, and a legacy alias is
     *     mapped to its canonical region
     */
    public record YearlyListingOptions(
        Timezone timezone,
        AyanamsaType ayanamsa,
        MasaSystem masaSystem,
        Language language,
        FestivalRegion region) {
        /** Checks what is given. */
        public YearlyListingOptions {
            requireTimezone(timezone);
        }

        /**
         * With the defaults for everything else.
         *
         * @param timezone the time zone whose local days are listed. It has no default.
         * @return the options
         */
        public static YearlyListingOptions of(Timezone timezone) {
            return new YearlyListingOptions(
                timezone, AyanamsaType.LAHIRI, MasaSystem.PURNIMANTA, Language.EN, FestivalRegion.ALL);
        }

        /**
         * {@return a copy with another value of {@link #timezone}}
         *
         * @param value the new value
         */
        public YearlyListingOptions withTimezone(Timezone value) {
            return new YearlyListingOptions(value, ayanamsa, masaSystem, language, region);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public YearlyListingOptions withAyanamsa(AyanamsaType value) {
            return new YearlyListingOptions(timezone, value, masaSystem, language, region);
        }

        /**
         * {@return a copy with another value of {@link #masaSystem}}
         *
         * @param value the new value
         */
        public YearlyListingOptions withMasaSystem(MasaSystem value) {
            return new YearlyListingOptions(timezone, ayanamsa, value, language, region);
        }

        /**
         * {@return a copy with another value of {@link #language}}
         *
         * @param value the new value
         */
        public YearlyListingOptions withLanguage(Language value) {
            return new YearlyListingOptions(timezone, ayanamsa, masaSystem, value, region);
        }

        /**
         * {@return a copy with another value of {@link #region}}
         *
         * @param value the new value
         */
        public YearlyListingOptions withRegion(FestivalRegion value) {
            return new YearlyListingOptions(timezone, ayanamsa, masaSystem, language, value);
        }
    }

    /**
     * One festival emission from {@code Session.festivalsInRange} and {@code Session.festivalsForYear}. A day with
     * several festivals yields one {@code FestivalDay} per festival, all sharing the same {@code date}.
     *
     * @param date The instant the day was queried at: its local midnight in the listing of a year (never before
     *     1900-01-01T00:00Z), the range start's local time of day in that of a range. Read its date in the listing's
     *     time zone, not in UTC
     * @param festival the daily panchang's {@code FestivalInfo} for this emission
     */
    public record FestivalDay(Instant date, FestivalInfo festival) {
    }

    /**
     * One solar ingress from {@code Session.sankrantisForYear}: the Sun's sidereal longitude crossing a 30 degree
     * sign boundary.
     *
     * @param date Civil day the transit is observed on, as the UTC midnight that falls within that local day: the
     *     date's own UTC midnight at or east of UTC, the next one west of it, so read it in the listing's time zone. A
     *     transit in the first half of the night keeps the day before it; Makara after sunset does not. In region
     *     Odisha every transit keeps the day before it until 22:00 local mean time
     * @param moment the transit instant in UTC, found by bisection to within one second
     * @param rashi Rashi the Sun transitioned INTO (0..11)
     * @param rashiName rashi's name in language: Mesha, Vrishabha, ... Meena in English.
     */
    public record SankrantiEvent(Instant date, Instant moment, int rashi, String rashiName) {
    }

    /** The lunar fortnight. */
    public enum Paksha implements StringEnum {
        /** The waxing fortnight: tithi 1 to 15, ending at Purnima. */
        SHUKLA("shukla"),
        /** The waning fortnight: tithi 16 to 30, ending at Amavasya. */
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
     * @param tithiName the localized name of the tithi current at sunrise
     * @param tithi 1 = Shukla Pratipada … 30 = Amavasya, not the 0..29 used elsewhere
     * @param pakshaTithi the tithi's 1 to 15 number within its paksha; 15 is Purnima in Shukla and Amavasya in
     *     Krishna
     * @param paksha the lunar fortnight
     * @param masaName Carries the 'Adhika' prefix when the month is intercalary
     * @param masaIndex 0..11, in the configured {@code masaSystem}
     * @param isAdhika true in an intercalary (adhika) month: the Sun is in the same sidereal sign at both new moons
     *     bounding the lunation
     * @param vikramSamvat the Vikram year, which advances at the new moon that begins Chaitra: Gregorian year plus 57
     *     from then on, plus 56 before
     * @param shakaSamvat the Shaka year, advancing at the same new moon: Gregorian year minus 78 from then on, minus
     *     79 before
     * @param varaName the localized weekday name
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
     * @param vikramSamvat the Vikram year the date falls in; the scan is centred on Gregorian year
     *     {@code vikramSamvat} minus 57 and matches only days in that samvat
     * @param masaIndex 0 = Chaitra … 11 = Phalguna, in the configured {@code masaSystem}
     * @param paksha must be {@code Paksha.SHUKLA} or {@code Paksha.KRISHNA}
     * @param pakshaTithi 1 to 15
     * @param adhikaOnly Only days of an intercalary month. Without it both kinds of month match
     */
    public record HinduDateCoords(
        int vikramSamvat, int masaIndex, Paksha paksha, int pakshaTithi, boolean adhikaOnly) {
        /** Checks what is given. */
        public HinduDateCoords {
            if (paksha == null) {
                throw new PanchangException("paksha must be 'shukla' or 'krishna'",
                    PanchangException.PanchangErrorCode.INVALID_INPUT);
            }
        }

        /**
         * The tithi in the usual month: an intercalary one is taken only when there is no other.
         *
         * @param vikramSamvat the year in the Vikram count
         * @param masaIndex the month, 0 = Chaitra
         * @param paksha the fortnight
         * @param pakshaTithi the tithi in the fortnight, 1 to 15
         */
        public HinduDateCoords(int vikramSamvat, int masaIndex, Paksha paksha, int pakshaTithi) {
            this(vikramSamvat, masaIndex, paksha, pakshaTithi, false);
        }

        /**
         * What finds the day of {@code coords} again.
         *
         * @param coords the Hindu date of a day
         * @return the same date, to search for
         */
        public static HinduDateCoords from(HinduCalendarCoords coords) {
            return new HinduDateCoords(
                coords.vikramSamvat(), coords.masaIndex(), coords.paksha(), coords.pakshaTithi());
        }
    }

    /**
     * Start from {@link #of}: lahiri, purnimanta and English. A day has no default time zone.
     *
     * @param timezone required: it fixes the local calendar day whose sunrise is read. Unset is an
     *     {@code INVALID_TIMEZONE} error and a zone name that cannot be loaded is
     *     {@code PanchangErrorCode.TIMEZONE_RESOLUTION_FAILED}.
     * @param ayanamsa selects the sidereal zero point; empty means {@code AyanamsaType.LAHIRI}
     * @param masaSystem picks how lunar months are counted and named; empty means {@code MasaSystem.PURNIMANTA}
     * @param language picks the language of the returned names; empty means {@code Language.EN}
     */
    public record ConvertOptions(
        Timezone timezone, AyanamsaType ayanamsa, MasaSystem masaSystem, Language language) {
        /** Checks what is given. */
        public ConvertOptions {
            requireTimezone(timezone);
        }

        /**
         * With the defaults for everything else.
         *
         * @param timezone required: it fixes the local calendar day whose sunrise is read. Unset is an
         *     {@code INVALID_TIMEZONE} error and a zone name that cannot be loaded is
         *     {@code PanchangErrorCode.TIMEZONE_RESOLUTION_FAILED}.
         * @return the options
         */
        public static ConvertOptions of(Timezone timezone) {
            return new ConvertOptions(timezone, AyanamsaType.LAHIRI, MasaSystem.PURNIMANTA, Language.EN);
        }

        /**
         * {@return a copy with another value of {@link #timezone}}
         *
         * @param value the new value
         */
        public ConvertOptions withTimezone(Timezone value) {
            return new ConvertOptions(value, ayanamsa, masaSystem, language);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public ConvertOptions withAyanamsa(AyanamsaType value) {
            return new ConvertOptions(timezone, value, masaSystem, language);
        }

        /**
         * {@return a copy with another value of {@link #masaSystem}}
         *
         * @param value the new value
         */
        public ConvertOptions withMasaSystem(MasaSystem value) {
            return new ConvertOptions(timezone, ayanamsa, value, language);
        }

        /**
         * {@return a copy with another value of {@link #language}}
         *
         * @param value the new value
         */
        public ConvertOptions withLanguage(Language value) {
            return new ConvertOptions(timezone, ayanamsa, masaSystem, value);
        }
    }

    /**
     * The first and the last year of a table.
     *
     * @param start the first year the table covers, inclusive
     * @param end the last year the table covers, inclusive
     */
    public record TableYearRange(int start, int end) {
    }

    /**
     * Start from {@link #of}: English and Hindi, lahiri, purnimanta and every region.
     *
     * @param location the place whose sunrise the days go by
     * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST)
     * @param startYear the first Gregorian year included; years outside the engine's 1900 to 2100 span are rejected
     * @param endYear the last Gregorian year included, at or after {@code startYear}
     * @param languages The order is that of the texts in the file
     * @param ayanamsa selects the sidereal zero point; empty means {@code AyanamsaType.LAHIRI}. The resolved value is
     *     recorded in the meta.
     * @param masaSystem picks how lunar months are counted and named; empty means {@code MasaSystem.PURNIMANTA}. The
     *     resolved value is recorded in the meta.
     * @param region filters the regional festivals; empty means {@code FestivalRegion.ALL}. A legacy alias is
     *     resolved during the computation but recorded in the meta as given.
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
        /** Checks what is given. */
        public BuildFestivalsTableOptions {
            languages = List.copyOf(languages);
        }

        /**
         * With the defaults for everything else.
         *
         * @param location the place whose sunrise the days go by
         * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST)
         * @param startYear the first Gregorian year included; years outside the engine's 1900 to 2100 span are
         *     rejected
         * @param endYear the last Gregorian year included, at or after {@code startYear}
         * @return the options
         */
        public static BuildFestivalsTableOptions of(
            GeoLocation location, int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, List.of(Language.values()), AyanamsaType.LAHIRI,
                MasaSystem.PURNIMANTA, FestivalRegion.ALL, "", "", null);
        }

        /**
         * {@return a copy with another value of {@link #location}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withLocation(GeoLocation value) {
            return new BuildFestivalsTableOptions(
                value, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #timezoneOffsetMinutes}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildFestivalsTableOptions(
                location, value, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #startYear}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withStartYear(int value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, value, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #endYear}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withEndYear(int value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, value, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #languages}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withLanguages(List<Language> value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, value, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withAyanamsa(AyanamsaType value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, value,
                masaSystem, region, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #masaSystem}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withMasaSystem(MasaSystem value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                value, region, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #region}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withRegion(FestivalRegion value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, value, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #referenceLocation}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withReferenceLocation(String value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, value, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #generatedAt}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withGeneratedAt(String value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, value, note);
        }

        /**
         * {@return a copy with another value of {@link #note}}
         *
         * @param value the new value
         */
        public BuildFestivalsTableOptions withNote(String value) {
            return new BuildFestivalsTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, ayanamsa,
                masaSystem, region, referenceLocation, generatedAt, value);
        }
    }

    /**
     * Start from {@link #of}: English and Hindi, and only what is seen from the place.
     *
     * @param location the reference observer, degrees north and east, used for the local solar circumstances and for
     *     visibility. Latitude and Longitude are copied into the meta; elevation is not.
     * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST), from -720 to 840, else {@code INVALID_TIMEZONE};
     *     buckets eclipses by local peak date
     * @param startYear the first Gregorian year included; years outside the engine's 1900 to 2100 span are rejected
     * @param endYear the last Gregorian year included, at or after {@code startYear}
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
        /** Checks what is given. */
        public BuildEclipsesTableOptions {
            languages = List.copyOf(languages);
        }

        /**
         * With the defaults for everything else.
         *
         * @param location the reference observer, degrees north and east, used for the local solar circumstances and
         *     for visibility. Latitude and Longitude are copied into the meta; elevation is not.
         * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST), from -720 to 840, else
         *     {@code INVALID_TIMEZONE}; buckets eclipses by local peak date
         * @param startYear the first Gregorian year included; years outside the engine's 1900 to 2100 span are
         *     rejected
         * @param endYear the last Gregorian year included, at or after {@code startYear}
         * @return the options
         */
        public static BuildEclipsesTableOptions of(
            GeoLocation location, int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, List.of(Language.values()), true, "", "", null);
        }

        /**
         * {@return a copy with another value of {@link #location}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withLocation(GeoLocation value) {
            return new BuildEclipsesTableOptions(
                value, timezoneOffsetMinutes, startYear, endYear, languages,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #timezoneOffsetMinutes}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildEclipsesTableOptions(
                location, value, startYear, endYear, languages, visibleOnly, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #startYear}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withStartYear(int value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, value, endYear, languages,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #endYear}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withEndYear(int value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, value, languages,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #languages}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withLanguages(List<Language> value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, value,
                visibleOnly, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #visibleOnly}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withVisibleOnly(boolean value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages,
                value, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #referenceLocation}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withReferenceLocation(String value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages, visibleOnly, value, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #generatedAt}}
         *
         * @param value the new value
         */
        public BuildEclipsesTableOptions withGeneratedAt(String value) {
            return new BuildEclipsesTableOptions(
                location, timezoneOffsetMinutes, startYear, endYear, languages,
                visibleOnly, referenceLocation, value, note);
        }

        /**
         * {@return a copy with another value of {@link #note}}
         *
         * @param value the new value
         */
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
     * @param startYear the first Gregorian year included; years outside the engine's 1900 to 2100 span are rejected
     * @param endYear the last Gregorian year included, at or after {@code startYear}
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
        /** Checks what is given. */
        public BuildMoonPhasesTableOptions {
            languages = List.copyOf(languages);
        }

        /**
         * With the defaults for everything else.
         *
         * @param timezoneOffsetMinutes Minutes east of UTC (330 for IST), from -720 to 840, else
         *     {@code INVALID_TIMEZONE}
         * @param startYear the first Gregorian year included; years outside the engine's 1900 to 2100 span are
         *     rejected
         * @param endYear the last Gregorian year included, at or after {@code startYear}
         * @return the options
         */
        public static BuildMoonPhasesTableOptions of(int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, List.of(Language.values()), "", "", null);
        }

        /**
         * {@return a copy with another value of {@link #timezoneOffsetMinutes}}
         *
         * @param value the new value
         */
        public BuildMoonPhasesTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildMoonPhasesTableOptions(
                value, startYear, endYear, languages, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #startYear}}
         *
         * @param value the new value
         */
        public BuildMoonPhasesTableOptions withStartYear(int value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, value, endYear, languages, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #endYear}}
         *
         * @param value the new value
         */
        public BuildMoonPhasesTableOptions withEndYear(int value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, value, languages, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #languages}}
         *
         * @param value the new value
         */
        public BuildMoonPhasesTableOptions withLanguages(List<Language> value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, value, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #referenceLocation}}
         *
         * @param value the new value
         */
        public BuildMoonPhasesTableOptions withReferenceLocation(String value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, languages, value, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #generatedAt}}
         *
         * @param value the new value
         */
        public BuildMoonPhasesTableOptions withGeneratedAt(String value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, languages, referenceLocation, value, note);
        }

        /**
         * {@return a copy with another value of {@link #note}}
         *
         * @param value the new value
         */
        public BuildMoonPhasesTableOptions withNote(String value) {
            return new BuildMoonPhasesTableOptions(
                timezoneOffsetMinutes, startYear, endYear, languages, referenceLocation, generatedAt, value);
        }
    }
}

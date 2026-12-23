package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import java.time.Instant;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** The parts of a day: angas, periods, yogas, festivals, eclipses. Lists are unmodifiable. */
public final class Elements {
    private Elements() {
    }

    /**
     * {@code startLocal} / {@code endLocal} are offset-carrying ISO 8601 in the result's timezone.
     *
     * @param start the UTC start instant
     * @param end the UTC end instant
     * @param startLocal start in the result's timezone as ISO 8601 with an explicit offset, for example
     *     "2026-09-11T06:12:34.000+05:30"
     * @param endLocal end in the result's timezone as ISO 8601 with an explicit offset, in the same form as
     *     {@code startLocal}
     */
    public record TimePeriod(
        Instant start,
        Instant end,
        String startLocal,
        String endLocal) {
    }

    /**
     * A {@link TimePeriod} without local times, as the functions that take no time zone give it.
     *
     * @param start when it begins
     * @param end when it ends
     */
    public record UtcWindow(Instant start, Instant end) {
    }

    /**
     * The slots of a day and of the night after it, without local times.
     *
     * @param <T> the kind of slot
     * @param day from sunrise to sunset
     * @param night from sunset to the next sunrise
     */
    public record UnlocalizedInfo<T>(List<T> day, List<T> night) {
    }

    /**
     * A {@link DoGhatiSlot} without local times.
     *
     * @param start when it begins
     * @param end when it ends
     * @param index 0..29, from sunrise
     * @param name what the caller's function gives for {@code index}
     * @param quality auspicious or not
     * @param qualityName what the caller's function gives for {@code quality}
     */
    public record UnlocalizedDoGhatiSlot(
        Instant start, Instant end, int index, String name, ChoghadiyaQuality quality, String qualityName) {
    }

    /**
     * A {@link GowriSlot} without local times.
     *
     * @param start when it begins
     * @param end when it ends
     * @param index 0..7, the slot's name
     * @param name what the caller's function gives for {@code index}
     * @param quality auspicious or not
     * @param qualityName what the caller's function gives for {@code quality}
     */
    public record UnlocalizedGowriSlot(
        Instant start, Instant end, int index, String name, ChoghadiyaQuality quality, String qualityName) {
    }

    /** A half of the Hindu day, the span a {@code DurMuhurtaPeriod} is measured within. */
    public enum DayNightSegment implements StringEnum {
        /** The half from sunrise to sunset. */
        DAY("day"),
        /** The half from sunset to the next sunrise. */
        NIGHT("night");

        private final String value;

        DayNightSegment(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * {@code segment} names the half the ordinal counts in (15 each). Only Tuesday's second window is a night one.
     *
     * @param start the window start instant
     * @param end the window end instant, one fifteenth of the {@code segment} half after {@code start}
     * @param startLocal start as ISO 8601 with an explicit offset in the result's timezone
     * @param endLocal end as ISO 8601 with an explicit offset in the result's timezone
     * @param segment the half of the day the window's muhurta is counted in
     */
    public record DurMuhurtaPeriod(
        Instant start,
        Instant end,
        String startLocal,
        String endLocal,
        DayNightSegment segment) {
    }

    /**
     * The tithi at one instant, computed from the sidereal Moon minus Sun elongation in 12 degree steps.
     *
     * @param index 0 to 29 over the lunar month: 0 = Shukla Pratipada, 14 = Purnima, 15 = Krishna Pratipada, 29 =
     *     Amavasya
     * @param name the localized tithi name with its paksha, for example "Shukla Dwitiya"; Purnima and Amavasya carry
     *     no paksha prefix
     * @param paksha the localized half-month name: Shukla for {@code index} 0 to 14, Krishna for {@code index} 15 to
     *     29
     * @param number the 1-based tithi within its paksha, 1 to 15: {@code index} + 1 in Shukla, {@code index} minus 14
     *     in Krishna
     * @param completionPercentage the elapsed fraction of the tithi's 12 degrees, 0 to 100, rounded to two decimals
     * @param endTime when the tithi ends; null when end times were not asked for
     */
    public record TithiInfo(
        int index,
        String name,
        String paksha,
        int number,
        double completionPercentage,
        Instant endTime) {
    }

    /**
     * The nakshatra of a sidereal longitude, the ecliptic split into 27 equal arcs of 13 degrees 20 minutes.
     *
     * @param index 0 = Ashwini to 26 = Revati
     * @param name the localized nakshatra name
     * @param pada the 1-based quarter of the nakshatra, 1 to 4, each 3 degrees 20 minutes wide
     * @param degreesInNakshatra the longitude past the nakshatra's start, 0 to 13.3333 degrees, rounded to four
     *     decimals
     * @param completionPercentage the elapsed fraction of the nakshatra, 0 to 100, rounded to two decimals
     * @param endTime when the Moon leaves the nakshatra; null when end times were not asked for
     */
    public record NakshatraInfo(
        int index,
        String name,
        int pada,
        double degreesInNakshatra,
        double completionPercentage,
        Instant endTime) {
    }

    /**
     * The nitya yoga at one instant, computed from the sum of the sidereal Sun and Moon longitudes in 27 equal steps.
     * {@code Session.instantPanchang} returns it in its angas; the daily result uses {@code DailyYogaInfo}.
     *
     * @param index 0 = Vishkambha to 26 = Vaidhriti
     * @param name the localized yoga name
     * @param completionPercentage the elapsed fraction of the yoga, 0 to 100, rounded to two decimals
     * @param endTime when the yoga ends; null when end times were not asked for
     */
    public record YogaInfo(
        int index,
        String name,
        double completionPercentage,
        Instant endTime) {
    }

    /** Whether a karana is one of the four fixed ones or of the seven that repeat. */
    public enum KaranaType implements StringEnum {
        /** Karana index 0 (Kimstughna) and 57 to 59 (Shakuni, Chatushpada, Naga). */
        FIXED("fixed"),
        /** Karana index 1 to 56, the seven names Bava to Vishti repeated eight times. */
        MOVABLE("movable");

        private final String value;

        KaranaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * The karana (half tithi) at one instant, computed from the sidereal Moon minus Sun elongation in 6 degree steps.
     * {@code Session.instantPanchang} returns it in its angas; the daily result uses {@code DailyKaranaInfo}.
     *
     * @param index 0 to 59 over the lunar month. 0 and 57 to 59 are the fixed karanas; 1 to 56 cycle Bava, Balava,
     *     Kaulava, Taitila, Gara, Vanija, Vishti.
     * @param name the localized karana name
     * @param type {@code KaranaType.FIXED} or {@code KaranaType.MOVABLE}, decided by {@code index} alone
     * @param completionPercentage the elapsed fraction of the karana's 6 degrees, 0 to 100, rounded to two decimals
     * @param endTime when the karana ends; null when end times were not asked for
     */
    public record KaranaInfo(
        int index,
        String name,
        KaranaType type,
        double completionPercentage,
        Instant endTime) {
    }

    /**
     * The weekday of a panchang day. The day begins at sunrise, so {@code index} is the local weekday of that
     * sunrise, not of the civil date. Both {@code Session.dailyPanchang} and {@code Session.instantPanchang} return
     * it in their angas.
     *
     * @param index 0 = Sunday to 6 = Saturday
     * @param name the localized weekday name, for example "Raviwara"
     * @param shortName the localized short form, for example "Ravi"
     * @param englishName the English weekday name, "Sunday" to "Saturday", whatever the language option
     */
    public record VaraInfo(
        int index,
        String name,
        String shortName,
        String englishName) {
    }

    /**
     * The first {@code startTime} is the true boundary instant however far before sunrise; a trailing {@code endTime}
     * is clamped to next sunrise so the segments tile [sunrise, nextSunrise].
     *
     * @param index the tithi within the lunar month, 0 = Shukla Pratipada through 14 = Purnima and 15 = Krishna
     *     Pratipada through 29 = Amavasya, from the Moon minus Sun elongation in 12 degree steps
     * @param name the tithi name for {@code index} in the requested language
     * @param paksha the localized paksha name: Shukla when {@code index} is below 15, Krishna otherwise
     * @param number the tithi within its paksha, 1 to 15: {@code index}+1 in Shukla and {@code index}-14 in Krishna,
     *     so both Purnima and Amavasya are 15
     * @param completionPercentage how much of the tithi had elapsed when the segment was sampled, 0 to 100 rounded to
     *     two decimals: at sunrise for the first entry, at the segment's start for later ones
     * @param endTime when the tithi ends, clamped to next sunrise for the last segment so the segments tile the Hindu
     *     day. null when {@code Panchang.endTimes} is false
     * @param startTime when the tithi began: the true boundary instant for the first entry, however far before
     *     sunrise, and the previous segment's end for later ones. null when {@code Panchang.endTimes} is false
     * @param isActiveAtSunrise true only for the first entry, the tithi current at sunrise
     * @param startTimeLocal {@code startTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code startTime} is null
     * @param endTimeLocal {@code endTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code endTime} is null
     */
    public record DailyTithiInfo(
        int index,
        String name,
        String paksha,
        int number,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /**
     * Its times are bounded as in {@link DailyTithiInfo}.
     *
     * @param index the nakshatra the Moon is in, 0 = Ashwini through 26 = Revati, each spanning 360/27 degrees of
     *     sidereal longitude
     * @param name the nakshatra name for {@code index} in the requested language
     * @param pada the quarter of the nakshatra the Moon is in, 1 to 4
     * @param degreesInNakshatra how far the Moon has travelled into the nakshatra, 0 to 13.3333 degrees, rounded to
     *     four decimals
     * @param completionPercentage how much of the nakshatra had elapsed when the segment was sampled, 0 to 100
     *     rounded to two decimals: at sunrise for the first entry, at the segment's start for later ones
     * @param endTime when the nakshatra ends, clamped to next sunrise for the last segment. null when
     *     {@code Panchang.endTimes} is false
     * @param startTime when the nakshatra began: the true boundary instant for the first entry, however far before
     *     sunrise, and the previous segment's end for later ones. null when {@code Panchang.endTimes} is false
     * @param isActiveAtSunrise true only for the first entry, the nakshatra current at sunrise
     * @param startTimeLocal {@code startTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code startTime} is null
     * @param endTimeLocal {@code endTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code endTime} is null
     */
    public record DailyNakshatraInfo(
        int index,
        String name,
        int pada,
        double degreesInNakshatra,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /**
     * Its times are bounded as in {@link DailyTithiInfo}.
     *
     * @param index the yoga, 0 = Vishkambha through 26 = Vaidhriti, from the sum of the Sun's and Moon's sidereal
     *     longitudes in 360/27 degree steps
     * @param name the yoga name for {@code index} in the requested language
     * @param completionPercentage how much of the yoga had elapsed when the segment was sampled, 0 to 100 rounded to
     *     two decimals: at sunrise for the first entry, at the segment's start for later ones
     * @param endTime when the yoga ends, clamped to next sunrise for the last segment. null when
     *     {@code Panchang.endTimes} is false
     * @param startTime when the yoga began: the true boundary instant for the first entry, however far before
     *     sunrise, and the previous segment's end for later ones. null when {@code Panchang.endTimes} is false
     * @param isActiveAtSunrise true only for the first entry, the yoga current at sunrise
     * @param startTimeLocal {@code startTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code startTime} is null
     * @param endTimeLocal {@code endTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code endTime} is null
     */
    public record DailyYogaInfo(
        int index,
        String name,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /**
     * Its times are bounded as in {@link DailyTithiInfo}.
     *
     * @param index the karana within the lunar month, 0 to 59, from the Moon minus Sun elongation in 6 degree steps
     *     (two per tithi)
     * @param name the karana name for {@code index} in the requested language
     * @param type {@code KaranaType.FIXED} for {@code index} 0 and 57 to 59, the four fixed karanas at the month's
     *     ends, and {@code KaranaType.MOVABLE} otherwise
     * @param completionPercentage how much of the karana had elapsed when the segment was sampled, 0 to 100 rounded
     *     to two decimals: at sunrise for the first entry, at the segment's start for later ones
     * @param endTime when the karana ends, clamped to next sunrise for the last segment. null when
     *     {@code Panchang.endTimes} is false
     * @param startTime when the karana began: the true boundary instant for the first entry, however far before
     *     sunrise, and the previous segment's end for later ones. null when {@code Panchang.endTimes} is false
     * @param isActiveAtSunrise true only for the first entry, the karana current at sunrise
     * @param startTimeLocal {@code startTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code startTime} is null
     * @param endTimeLocal {@code endTime} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code endTime} is null
     */
    public record DailyKaranaInfo(
        int index,
        String name,
        KaranaType type,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /**
     * A sidereal zodiac sign with its localized name: the Moon's rashi in the panchang results, and the sign of each
     * graha, lagna, bhava and divisional position in birth charts.
     *
     * @param index 0 = Mesha … 11 = Meena
     * @param name the localized rashi name
     */
    public record RashiInfo(
        int index,
        String name) {
    }

    /**
     * A nakshatra identified by index and localized name only, without pada or progress. The panchang results use it
     * for the Sun's nakshatra.
     *
     * @param index 0 = Ashwini … 26 = Revati
     * @param name the localized nakshatra name
     */
    public record NakshatraIndexInfo(
        int index,
        String name) {
    }

    /**
     * The lunar month at one instant. Index and {@code name} follow the {@code MasaSystem} in {@code system}; the
     * {@code MasaSystem.AMANTA} and {@code MasaSystem.PURNIMANTA} readings are both always filled.
     *
     * @param index 0 = Chaitra … 11 = Phalguna, in the active system
     * @param name the localized month name, prefixed with the localized "Adhika" when {@code Panchang.isAdhika} is
     *     true
     * @param isAdhika Leap month: two new moons fall in the same solar month
     * @param system the {@code MasaSystem} that {@code index} and {@code name} follow, {@code MasaSystem.PURNIMANTA}
     *     unless the options asked for {@code MasaSystem.AMANTA}
     * @param amantaIndex the month by new-moon-to-new-moon reckoning, 0 = Chaitra: the rashi of the Sun at the
     *     previous new moon, plus one
     * @param amantaName the localized name for {@code amantaIndex}
     * @param purnimantaIndex the month by full-moon-to-full-moon reckoning, 0 = Chaitra: {@code amantaIndex} plus one
     *     during Krishna paksha of a non-adhika month, otherwise equal to {@code amantaIndex}
     * @param purnimantaName the localized name for {@code purnimantaIndex}
     */
    public record ChandraMasaInfo(
        int index,
        String name,
        boolean isAdhika,
        MasaSystem system,
        int amantaIndex,
        String amantaName,
        int purnimantaIndex,
        String purnimantaName) {
    }

    /** The auspiciousness label the engine attaches to a choghadiya, Gowri, Do Ghati or Anandadi yoga slot. */
    public enum ChoghadiyaQuality implements StringEnum {
        /** A favourable slot. */
        AUSPICIOUS("auspicious"),
        /** An unfavourable slot. */
        INAUSPICIOUS("inauspicious"),
        /** A slot that is neither favourable nor unfavourable. */
        NEUTRAL("neutral");

        private final String value;

        ChoghadiyaQuality(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One choghadiya period of a day or night, with UTC instants and local strings. The daily panchang result holds
     * them in {@code periods.choghadiya}.
     *
     * @param start the UTC start instant
     * @param end the UTC end instant
     * @param index 0-6 within the 7-name Choghadiya cycle
     * @param name the localized name for {@code index}
     * @param quality fixed by {@code index}: Labh, Amrit and Shubh are auspicious, Char is neutral, Udveg, Kaal and
     *     Rog are inauspicious
     * @param qualityName the localized label for {@code quality}
     * @param startLocal start in the result's timezone as ISO 8601 with an explicit offset
     * @param endLocal end in the result's timezone as ISO 8601 with an explicit offset
     */
    public record ChoghadiyaSlot(
        Instant start,
        Instant end,
        int index,
        String name,
        ChoghadiyaQuality quality,
        String qualityName,
        String startLocal,
        String endLocal) {
    }

    /**
     * The day's choghadiya table: eight equal slots from sunrise to sunset and eight from sunset to the next sunrise.
     * The daily panchang result carries it in periods.
     *
     * @param day 8 equal slots from sunrise to sunset
     * @param night the eight equal slots from sunset to the next sunrise
     */
    public record ChoghadiyaInfo(
        List<ChoghadiyaSlot> day,
        List<ChoghadiyaSlot> night) {
    }

    /**
     * One of the fifteen equal Do Ghati Muhurta slots of a day or night half, as carried in {@code DoGhatiInfo} under
     * {@code muhurtas.doGhati} of the daily panchang result {@code Session.dailyPanchang} returns.
     *
     * @param start the slot start instant
     * @param end the slot end instant; the fifteenth slot ends exactly at sunset (day) or the next sunrise (night)
     * @param index 0-29 global slot index: 0-14 daytime (Rudra…Bhaga), 15-29 night (Ishwara…Samirana)
     * @param name the deity name for {@code index} in the requested language
     * @param quality the fixed quality of the name: {@code ChoghadiyaQuality.AUSPICIOUS} or
     *     {@code ChoghadiyaQuality.INAUSPICIOUS}, never {@code ChoghadiyaQuality.NEUTRAL}
     * @param qualityName quality rendered in the requested language
     * @param startLocal start as ISO 8601 with an explicit offset in the result's timezone
     * @param endLocal end as ISO 8601 with an explicit offset in the result's timezone
     */
    public record DoGhatiSlot(
        Instant start,
        Instant end,
        int index,
        String name,
        ChoghadiyaQuality quality,
        String qualityName,
        String startLocal,
        String endLocal) {
    }

    /**
     * The Do Ghati Muhurta table of one day, thirty slots split into the day and night halves, under
     * {@code muhurtas.doGhati} of the daily panchang result {@code Session.dailyPanchang} returns.
     *
     * @param day the fifteen equal slots from sunrise to sunset, in time order, with index 0 to 14
     * @param night the fifteen equal slots from sunset to the next sunrise, in time order, with index 15 to 29
     */
    public record DoGhatiInfo(
        List<DoGhatiSlot> day,
        List<DoGhatiSlot> night) {
    }

    /**
     * One of the eight equal Gowri Panchangam (Nalla Neram) slots of a day or night half, as carried in
     * {@code GowriInfo} under {@code periods.gowri} of the daily panchang result {@code Session.dailyPanchang}
     * returns.
     *
     * @param start the slot start instant
     * @param end the slot end instant; the eighth slot ends exactly at sunset (day) or the next sunrise (night)
     * @param index 0-7 within the 8-name Gowri cycle
     * @param name the Gowri name for {@code index} in the requested language
     * @param quality the fixed quality of the name: {@code ChoghadiyaQuality.AUSPICIOUS} or
     *     {@code ChoghadiyaQuality.INAUSPICIOUS}, never {@code ChoghadiyaQuality.NEUTRAL}
     * @param qualityName quality rendered in the requested language
     * @param startLocal start as ISO 8601 with an explicit offset in the result's timezone
     * @param endLocal end as ISO 8601 with an explicit offset in the result's timezone
     */
    public record GowriSlot(
        Instant start,
        Instant end,
        int index,
        String name,
        ChoghadiyaQuality quality,
        String qualityName,
        String startLocal,
        String endLocal) {
    }

    /**
     * The Gowri Panchangam of one day, sixteen slots split into the day and night halves, under {@code periods.gowri}
     * of the daily panchang result {@code Session.dailyPanchang} returns.
     *
     * @param day 8 equal slots from sunrise to sunset
     * @param night the eight equal slots from sunset to the next sunrise, in time order
     */
    public record GowriInfo(
        List<GowriSlot> day,
        List<GowriSlot> night) {
    }

    /**
     * One planetary hour of a day or night, with UTC instants and local strings. The daily panchang result holds them
     * in {@code periods.hora}.
     *
     * @param start the UTC start instant
     * @param end the UTC end instant
     * @param planetIndex 0-6 in Chaldean order: Sun, Venus, Mercury, Moon, Saturn, Jupiter, Mars
     * @param planet the localized graha name for {@code planetIndex}
     * @param startLocal start in the result's timezone as ISO 8601 with an explicit offset
     * @param endLocal end in the result's timezone as ISO 8601 with an explicit offset
     */
    public record HoraSlot(
        Instant start,
        Instant end,
        int planetIndex,
        String planet,
        String startLocal,
        String endLocal) {
    }

    /**
     * The day's planetary hours: twelve equal horas from sunrise to sunset and twelve from sunset to the next
     * sunrise, each ruled by a graha in Chaldean order.
     *
     * @param day 12 equal horas from sunrise to sunset
     * @param night the twelve equal horas from sunset to the next sunrise, continuing the Chaldean sequence from the
     *     day's twelfth
     */
    public record HoraInfo(
        List<HoraSlot> day,
        List<HoraSlot> night) {
    }

    /**
     * The Vikram and Shaka year numbers and their samvatsara names at one instant. Both eras turn over at the year's
     * Chaitra new moon, the new moon at which the sidereal Sun is in Meena.
     *
     * @param vikramSamvat Increments at Chaitra Shukla Pratipada
     * @param shakaSamvat Same new-year point, 135 years behind Vikram
     * @param vikramSamvatsara 60-year Jovian cycle name
     * @param shakaSamvatsara the samvatsara name by the Shaka count, which is offset from the Vikram count, so the
     *     two names differ
     */
    public record SamvatInfo(
        int vikramSamvat,
        int shakaSamvat,
        String vikramSamvatsara,
        String shakaSamvatsara) {
    }

    /** A yoga of the weekday, the nakshatra, the tithi, or the Moon's distance from the Sun in nakshatras. */
    public enum SpecialYogaType implements StringEnum {
        /**
         * The weekday paired with its own nakshatra: Sunday with Hasta, Monday Mrigashira, Tuesday Ashwini, Wednesday
         * Anuradha, Thursday Pushya, Friday Revati, Saturday Rohini.
         */
        AMRIT_SIDDHI("amrit_siddhi"),
        /** A weekday paired with one of its Sarvartha Siddhi nakshatras (three to seven per weekday). */
        SARVARTHA_SIDDHI("sarvartha_siddhi"),
        /** A Sunday with the Moon in Pushya. */
        RAVI_PUSHYA("ravi_pushya"),
        /** A Thursday with the Moon in Pushya. */
        GURU_PUSHYA("guru_pushya"),
        /**
         * A Sunday, Tuesday or Saturday on a Bhadra tithi (Dwitiya, Saptami or Dwadashi of either paksha) with the
         * Moon in Mrigashira, Chitra or Dhanishtha.
         */
        DWIPUSHKAR("dwipushkar"),
        /**
         * A Sunday, Tuesday or Saturday on a Bhadra tithi (Dwitiya, Saptami or Dwadashi of either paksha) with the
         * Moon in Krittika, Punarvasu, Uttara Phalguni, Vishakha, Uttara Ashadha or Purva Bhadrapada.
         */
        TRIPUSHKAR("tripushkar"),
        /**
         * An inauspicious tithi and nakshatra pairing: Pratipada with Mula, Panchami with Bharani, Ashtami with
         * Krittika, Navami with Rohini, Dashami with Ashlesha.
         */
        JWALAMUKHI("jwalamukhi"),
        /** Fixed by the Moon's nakshatra counted from the Sun's in the 28-star scheme that includes Abhijit. */
        AADAL("aadal"),
        /** Fixed by the Moon's nakshatra counted from the Sun's in the 28-star scheme that includes Abhijit. */
        VIDAAL("vidaal"),
        /** Fixed by the Moon's nakshatra counted from the Sun's in the 27-star scheme. */
        RAVI("ravi");

        private final String value;

        SpecialYogaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One special yoga in force.
     *
     * @param name the name of the yoga in the requested language
     * @param type the language-independent key; match on it, not on {@code name}
     */
    public record SpecialYogaInfo(
        String name,
        SpecialYogaType type) {
    }

    /** The kind of a festival. */
    public enum FestivalType implements StringEnum {
        /** A principal festival. */
        MAJOR("major"),
        /** A lesser or monthly observance, for example masik_shivaratri, vinayaka_chaturthi and masik_karthigai. */
        MINOR("minor"),
        /** The general Ekadashi entry, key ekadashi; description names the specific Ekadashi. */
        EKADASHI("ekadashi"),
        /** The Smarta Ekadashi observance day, key smarta_ekadashi. */
        SMARTA_EKADASHI("smarta_ekadashi"),
        /** The Vaishnava Ekadashi observance day, key vaishnava_ekadashi. */
        VAISHNAVA_EKADASHI("vaishnava_ekadashi"),
        /** A Pradosha day, key pradosha; description names the weekday variant. */
        PRADOSHA("pradosha"),
        /**
         * The Sun's entry into a rashi (key sankranti, description names the rashi) and the regional new-year days
         * tied to it, such as baisakhi, vishu and pohela_boishakh.
         */
        SANKRANTI("sankranti"),
        /**
         * The eclipse entry (key surya_grahan or chandra_grahan) that the daily panchang prepends to festivals when
         * an eclipse falls in the Hindu day.
         */
        ECLIPSE("eclipse");

        private final String value;

        FestivalType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One entry of a panchang result's festivals list.
     *
     * @param key Stable language-independent id; match on this, not the localized {@code name}
     * @param name the display name for {@code key} in the requested language
     * @param type the entry's classification
     * @param description No key in JSON when there is none
     */
    public record FestivalInfo(
        String key,
        String name,
        FestivalType type,
        @OmittedWhenNull String description) {
    }

    /** The four principal lunar phases: precise instants, not the ~24 h tithi windows. */
    public enum MoonPhaseName implements StringEnum {
        /** The new moon, elongation 0 degrees. */
        NEW("new"),
        /** Elongation 90 degrees. */
        FIRST_QUARTER("first_quarter"),
        /** The full moon, elongation 180 degrees. */
        FULL("full"),
        /** Elongation 270 degrees. */
        LAST_QUARTER("last_quarter");

        private final String value;

        MoonPhaseName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One principal phase, as {@code Session.moonPhasesInRange} and {@code Session.moonPhasesForYear} return them, in
     * time order.
     *
     * @param phase which of the four principal phases this instant is
     * @param time UTC instant; only the calendar date it lands on is local
     */
    public record MoonPhaseEvent(MoonPhaseName phase, Instant time) {
    }

    /** Which body is eclipsed. */
    public enum EclipseKind implements StringEnum {
        /** A solar eclipse, the Moon covering the Sun. */
        SOLAR("solar"),
        /** A lunar eclipse, the Moon entering Earth's shadow. */
        LUNAR("lunar");

        private final String value;

        EclipseKind(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** The kind of an eclipse. Annular is only for a solar one and penumbral only for a lunar one. */
    public enum EclipseSubtype implements StringEnum {
        /**
         * Part of the disc: umbral magnitude between 0 and 1 for a lunar eclipse; for a solar one, the Moon never
         * covers or rings the Sun while the Sun is up at the location.
         */
        PARTIAL("partial"),
        /**
         * The whole disc: a lunar eclipse is total when its umbral magnitude reaches 1, a solar one when the Moon's
         * disc is at least as large as the Sun's and the local separation at the deepest phase seen with the Sun up
         * falls inside the difference of the two semidiameters.
         */
        TOTAL("total"),
        /** A solar eclipse where the Moon sits inside the Sun's disc and leaves a ring; solar only. */
        ANNULAR("annular"),
        /** A lunar eclipse that touches only Earth's penumbra: umbral magnitude at or below 0, and no sutak. */
        PENUMBRAL("penumbral");

        private final String value;

        EclipseSubtype(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * An eclipse by itself. {@link DailyEclipseInfo} is one in a day's result, with local times.
     *
     * @param kind {@code EclipseKind.SOLAR} or {@code EclipseKind.LUNAR}
     * @param subtype Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
     *     entirely below the horizon reads {@code PARTIAL}
     * @param start first contact in UTC epoch milliseconds: the local partial phase begins for a solar eclipse, the
     *     penumbral phase for a lunar one
     * @param peak greatest eclipse in UTC epoch milliseconds: least apparent separation, topocentric for solar,
     *     geocentric for lunar
     * @param end last contact in UTC epoch milliseconds: the local partial phase ends for a solar eclipse, the
     *     penumbral phase for a lunar one
     * @param visibleFromLocation Body above the horizon at peak
     * @param obscuration Fraction of the disc's <b>area</b> covered at peak, [0, 1], even when the body is below the
     *     horizon then; umbral, so penumbral lunar reads 0
     * @param magnitude Fraction of the <b>diameter</b> covered at peak, horizon or not: &gt;1 for a total peak,
     *     negative for a penumbral lunar
     * @param sutakStart Pre-eclipse impurity window start; null when no sutak applies (penumbral lunar)
     * @param sutakEnd Umbral last contact (moksha); null for penumbral lunar
     * @param description Subtype, kind, obscuration and visibility; a solar eclipse whose peak is below the horizon is
     *     described at the deepest phase seen, at sunrise or sunset
     */
    public record EclipseInfo(
        EclipseKind kind,
        EclipseSubtype subtype,
        Instant start,
        Instant peak,
        Instant end,
        boolean visibleFromLocation,
        double obscuration,
        double magnitude,
        Instant sutakStart,
        Instant sutakEnd,
        String description) {
    }

    /**
     * The longitudes an eclipse of a day is looked for with, when the caller already has them. A search starts only
     * where they pass a new or a full moon.
     *
     * @param tropicalMoon the Moon's tropical longitude at an instant, in degrees
     * @param tropicalSun the Sun's tropical longitude at an instant, in degrees
     */
    public record SyzygyLongitudes(ToDoubleFunction<Instant> tropicalMoon, ToDoubleFunction<Instant> tropicalSun) {
    }

    /**
     * {@link EclipseInfo} with the times in the result's timezone.
     *
     * @param kind solar or lunar
     * @param subtype Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
     *     entirely below the horizon reads {@code PARTIAL}
     * @param start first contact: where the partial phase begins as seen from the location for a solar eclipse,
     *     penumbral first contact for a lunar one
     * @param peak the instant of greatest eclipse, the least separation of the discs, as seen from the location for a
     *     solar eclipse
     * @param end last contact: where the partial phase ends as seen from the location for a solar eclipse, penumbral
     *     last contact for a lunar one
     * @param startLocal start as ISO 8601 with the result timezone's offset
     * @param peakLocal peak as ISO 8601 with the result timezone's offset
     * @param endLocal end as ISO 8601 with the result timezone's offset
     * @param visibleFromLocation Body above the horizon at peak
     * @param obscuration Fraction of the disc's <b>area</b> covered at peak, [0, 1], even when the body is below the
     *     horizon then; umbral, so penumbral lunar reads 0
     * @param magnitude Fraction of the <b>diameter</b> covered at peak, horizon or not: &gt;1 for a total peak,
     *     negative for a penumbral lunar
     * @param sutakStart Pre-eclipse impurity window start; null when no sutak applies (penumbral lunar)
     * @param sutakEnd Umbral last contact (moksha); null for penumbral lunar
     * @param sutakStartLocal {@code sutakStart} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code sutakStart} is null
     * @param sutakEndLocal {@code sutakEnd} as ISO 8601 with the result timezone's offset; null exactly when
     *     {@code sutakEnd} is null
     * @param description Subtype, kind, obscuration and visibility; a solar eclipse whose peak is below the horizon is
     *     described at the deepest phase seen, at sunrise or sunset
     */
    public record DailyEclipseInfo(
        EclipseKind kind,
        EclipseSubtype subtype,
        Instant start,
        Instant peak,
        Instant end,
        String startLocal,
        String peakLocal,
        String endLocal,
        boolean visibleFromLocation,
        double obscuration,
        double magnitude,
        Instant sutakStart,
        Instant sutakEnd,
        String sutakStartLocal,
        String sutakEndLocal,
        String description) {
    }

    /**
     * The loka (vasa) a Bhadra, the Vishti karana, is reckoned to occupy, fixed by the Moon's rashi: heaven in Mesha,
     * Vrishabha, Mithuna and Vrischika; earth in Karka, Simha, Kumbha and Meena; paatal in Kanya, Tula, Dhanu and
     * Makara.
     */
    public enum BhadraLocation implements StringEnum {
        /** The vasa while the Moon is in Karka, Simha, Kumbha or Meena. */
        EARTH("earth"),
        /** The vasa while the Moon is in Mesha, Vrishabha, Mithuna or Vrischika. */
        HEAVEN("heaven"),
        /** The vasa while the Moon is in Kanya, Tula, Dhanu or Makara. */
        PAATAL("paatal");

        private final String value;

        BhadraLocation(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * The vasa follows the Moon's rashi, so a rashi transition splits the Bhadra window.
     *
     * @param start the segment start instant
     * @param end the segment end instant: the Moon's entry into the next rashi, or the Bhadra end for the last
     *     segment
     * @param location the vasa for the Moon's rashi during the segment
     * @param locationName location rendered in the requested language
     * @param startLocal start as ISO 8601 with an explicit offset in the result's timezone
     * @param endLocal end as ISO 8601 with an explicit offset in the result's timezone
     */
    public record BhadraVasaSegment(
        Instant start,
        Instant end,
        BhadraLocation location,
        String locationName,
        String startLocal,
        String endLocal) {
    }

    /**
     * The Bhadra window of a day: the span of the Vishti karana that is running at sunrise or begins before the next
     * sunrise, with the vasa the Moon's rashi gives it.
     *
     * @param start the Vishti karana start instant; it is not clamped to the day and can fall before sunrise
     * @param end the Vishti karana end instant; it is not clamped to the day and can fall after the next sunrise
     * @param startLocal start as ISO 8601 with an explicit offset in the result's timezone
     * @param endLocal end as ISO 8601 with an explicit offset in the result's timezone
     * @param location Keyed on the Moon's rashi <b>at the window's start</b>; {@code vasa} has the breakdown
     * @param locationName location rendered in the requested language
     * @param vasa One segment per Moon rashi the window spans, in time order, tiling [start, end]
     * @param isActive true when the Vishti karana is already running at sunrise
     */
    public record BhadraInfo(
        Instant start,
        Instant end,
        String startLocal,
        String endLocal,
        BhadraLocation location,
        String locationName,
        List<BhadraVasaSegment> vasa,
        boolean isActive) {
    }

    /** Grades a Ganda Mula nakshatra. Ashwini, Ashlesha, Magha and Revati are mild; Jyeshtha and Mula are severe. */
    public enum GandaMulaSeverity implements StringEnum {
        /** Ashwini, Ashlesha, Magha and Revati. */
        MILD("mild"),
        /** Jyeshtha and Mula. */
        SEVERE("severe");

        private final String value;

        GandaMulaSeverity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Ashwini (0), Ashlesha (8), Magha (9), Jyeshtha (17), Mula (18), Revati (26), per Muhurta-chintamani / BPHS. Mula
     * and Jyeshtha, spanning the Vrischika/Dhanus boundary, are severe.
     */
    public sealed interface GandaMulaInfo {
        /** {@return whether it is active}: in the JSON the first key, and the only one when it is false. */
        boolean active();

        /** It is not active. */
        record Inactive() implements GandaMulaInfo {
            @Override
            public boolean active() {
                return false;
            }
        }

        /**
         * It is active.
         *
         * @param nakshatraName the name of the nakshatra in the requested language
         * @param severity mild or severe
         */
        record Active(String nakshatraName, GandaMulaSeverity severity) implements GandaMulaInfo {
            @Override
            public boolean active() {
                return true;
            }
        }
    }

    /** {@code SAMANYA} covers a spell begun on a Wednesday or Thursday, which carries no affliction. */
    public enum PanchakaType implements StringEnum {
        /** The spell that began on a Sunday (illness). */
        ROGA("roga"),
        /** The spell that began on a Monday (royalty). */
        RAJA("raja"),
        /** The spell that began on a Tuesday (fire). */
        AGNI("agni"),
        /** The spell that began on a Friday (theft). */
        CHORA("chora"),
        /** The spell that began on a Saturday (death). */
        MRITYU("mrityu"),
        /** The spell that began on a Wednesday or Thursday; it is not a dosha. */
        SAMANYA("samanya");

        private final String value;

        PanchakaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Moon from Dhanishtha 3rd pada through Revati; the type is fixed by the weekday the spell <i>began</i> on and
     * holds for the whole spell.
     */
    public sealed interface PanchakaInfo {
        /** {@return whether it is active}: in the JSON the first key, and the only one when it is false. */
        boolean active();

        /** It is not active. */
        record Inactive() implements PanchakaInfo {
            @Override
            public boolean active() {
                return false;
            }
        }

        /**
         * A spell.
         *
         * @param type the type of the spell
         * @param name the name of the type in the requested language
         * @param isDosha whether the type does harm: every one but SAMANYA
         * @param onsetVara 0 = Sunday; the vara that fixed the type
         */
        record Active(PanchakaType type, String name, boolean isDosha, int onsetVara) implements PanchakaInfo {
            @Override
            public boolean active() {
                return true;
            }
        }
    }

    /**
     * The 28-name vara × nakshatra cycle, per Muhurta-chintamani Ch. 4.
     *
     * @param index 0 = Ananda … 27 = Vardhamana
     * @param name the yoga name for {@code index} in the requested language
     * @param quality the fixed quality of the name: {@code ChoghadiyaQuality.AUSPICIOUS} or
     *     {@code ChoghadiyaQuality.INAUSPICIOUS}, never {@code ChoghadiyaQuality.NEUTRAL}
     */
    public record AnandadiYogaInfo(
        int index,
        String name,
        ChoghadiyaQuality quality) {
    }
}

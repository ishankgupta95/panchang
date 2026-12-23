package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Elements.AnandadiYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.BhadraInfo;
import io.github.ishankgupta95.panchang.types.Elements.ChandraMasaInfo;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyEclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyKaranaInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyNakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyTithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.DoGhatiInfo;
import io.github.ishankgupta95.panchang.types.Elements.DurMuhurtaPeriod;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.Elements.GandaMulaInfo;
import io.github.ishankgupta95.panchang.types.Elements.GowriInfo;
import io.github.ishankgupta95.panchang.types.Elements.HoraInfo;
import io.github.ishankgupta95.panchang.types.Elements.KaranaInfo;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraIndexInfo;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaInfo;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.Elements.SamvatInfo;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.TimePeriod;
import io.github.ishankgupta95.panchang.types.Elements.TithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.VaraInfo;
import io.github.ishankgupta95.panchang.types.Elements.YogaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.ChandraBalamInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.TarabalaInfo;
import java.time.Instant;
import java.util.List;

/** The panchang of a day and of an instant. Lists are unmodifiable. */
public final class Results {
    private Results() {
    }

    /**
     * The solar month (saura masa) of a daily panchang result: the sidereal rashi the Sun occupies at sunrise.
     *
     * @param index the rashi the Sun is in at sunrise, 0 = Mesha through 11 = Meena
     * @param name the rashi name for {@code index} in the requested language
     */
    public record MasaInfo(
        int index,
        String name) {
    }

    /**
     * Resolved once per call from a reference date, so times after a same-day DST jump are shifted.
     *
     * @param offsetMinutes Minutes east of UTC (e.g. {@code 330} for IST)
     * @param zone IANA zone name; {@code null}, and no key in JSON, when the caller supplied a raw numeric offset
     */
    public record ResolvedTimezone(
        int offsetMinutes,
        @OmittedWhenNull String zone) {
    }

    /**
     * The Sun section of an instant panchang result, taken at the requested instant.
     *
     * @param siderealLongitude the Sun's geocentric apparent ecliptic longitude minus the ayanamsa, in degrees in [0,
     *     360)
     * @param nakshatra the nakshatra containing {@code siderealLongitude}
     */
    public record SunPosition(
        double siderealLongitude,
        NakshatraIndexInfo nakshatra) {
    }

    /**
     * The Moon section of an instant panchang result, taken at the requested instant.
     *
     * @param siderealLongitude the Moon's geocentric apparent ecliptic longitude minus the ayanamsa, in degrees in
     *     [0, 360)
     * @param rashi the rashi containing {@code siderealLongitude}, 0 = Mesha through 11 = Meena
     */
    public record MoonPosition(
        double siderealLongitude,
        RashiInfo rashi) {
    }

    /**
     * The Hindu day runs {@code rise} → {@code nextRise}, with {@code set} inside it; the {@code *Local} strings are
     * offset-carrying ISO 8601.
     *
     * @param rise the first sunrise at or after local midnight of the date, in the result's time zone
     * @param set the first sunset after {@code rise}
     * @param nextRise the first sunrise after {@code set}; the Hindu day ends here
     * @param riseLocal rise as ISO 8601 with the result timezone's offset, for example 2025-01-14T07:15:02.410+05:30
     * @param setLocal set as ISO 8601 with the result timezone's offset
     * @param nextRiseLocal {@code nextRise} as ISO 8601 with the result timezone's offset
     * @param dayDurationMinutes set minus {@code rise}, rounded to whole minutes
     * @param nightDurationMinutes {@code nextRise} minus {@code set}, rounded to whole minutes
     * @param dinamanaMinutes Classical name for, and the same number as, {@code dayDurationMinutes}
     * @param ratrimanaMinutes Classical name for, and the same number as, {@code nightDurationMinutes}
     * @param siderealLongitude the Sun's sidereal longitude at {@code rise}, in degrees in [0, 360)
     * @param nakshatra the nakshatra containing {@code siderealLongitude} at {@code rise}
     */
    public record DailySun(
        Instant rise,
        Instant set,
        Instant nextRise,
        String riseLocal,
        String setLocal,
        String nextRiseLocal,
        double dayDurationMinutes,
        double nightDurationMinutes,
        double dinamanaMinutes,
        double ratrimanaMinutes,
        double siderealLongitude,
        NakshatraIndexInfo nakshatra) {
    }

    /**
     * {@code rise} is the first moonrise of the local calendar day; {@code set} is the first moonset after it, or the
     * day's own first moonset when there is no rise. Each is {@code null} on the ~one day a month the Moon does not
     * rise (or, with no rise, does not set) that day. {@code set} also needs the {@code MOON_TIMES} section; {@code
     * rise} is filled when {@code MOON_TIMES} or {@code FESTIVALS} is requested.
     *
     * @param rise the first moonrise at or after local midnight of the requested date
     * @param set the first moonset after {@code rise}, or, when {@code rise} is null, the first moonset of the civil
     *     day itself
     * @param riseLocal rise as ISO 8601 with the result timezone's offset; null exactly when {@code rise} is null
     * @param setLocal set as ISO 8601 with the result timezone's offset; null exactly when {@code set} is null
     * @param siderealLongitude the Moon's sidereal longitude at sunrise, in degrees in [0, 360)
     * @param rashi the rashi containing {@code siderealLongitude} at sunrise, 0 = Mesha through 11 = Meena
     */
    public record DailyMoon(
        Instant rise,
        Instant set,
        String riseLocal,
        String setLocal,
        double siderealLongitude,
        RashiInfo rashi) {
    }

    /**
     * Index {@code 0} is the anga active at sunrise, the one almanacs print; later entries are transitions before the
     * next sunrise.
     *
     * @param tithis the tithi sequence of the day, at most three entries
     * @param nakshatras the nakshatra sequence of the day, at most three entries
     * @param yogas the yoga sequence of the day, at most three entries
     * @param karanas the karana sequence of the day, at most five entries since a karana is half a tithi
     * @param vara the weekday of the day's sunrise in the result timezone, index 0 = Sunday through 6 = Saturday
     */
    public record DailyAngas(
        List<DailyTithiInfo> tithis,
        List<DailyNakshatraInfo> nakshatras,
        List<DailyYogaInfo> yogas,
        List<DailyKaranaInfo> karanas,
        VaraInfo vara) {
    }

    /**
     * The five angas at the instant of an instant panchang result.
     *
     * @param tithi the tithi at the instant
     * @param nakshatra the Moon's nakshatra at the instant
     * @param yoga the yoga at the instant
     * @param karana the karana at the instant
     * @param vara the weekday of the last sunrise at or before the instant, taken in the location's local mean time
     *     (longitude times four minutes), not in a civil timezone. Index 0 = Sunday.
     */
    public record InstantAngas(
        TithiInfo tithi,
        NakshatraInfo nakshatra,
        YogaInfo yoga,
        KaranaInfo karana,
        VaraInfo vara) {
    }

    /**
     * The lunar calendar position of an instant panchang result, taken at the requested instant.
     *
     * @param chandramasa Lunar month
     * @param samvat the Vikram and Shaka year and their samvatsara names
     */
    public record CalendarLabels(
        ChandraMasaInfo chandramasa,
        SamvatInfo samvat) {
    }

    /**
     * The calendar position of a daily panchang result, taken at sunrise: {@code CalendarLabels} plus the solar
     * month.
     *
     * @param masa Solar month: the rashi the Sun occupies at sunrise
     * @param chandramasa Lunar month
     * @param samvat the Vikram and Shaka year at sunrise and their samvatsara names
     */
    public record DailyCalendarLabels(
        MasaInfo masa,
        ChandraMasaInfo chandramasa,
        SamvatInfo samvat) {
    }

    /**
     * The auspicious-window section of a daily panchang result.
     *
     * @param abhijit The 8th of 15 day-muhurtas, on solar noon. {@code null} on Wednesday, held inauspicious
     * @param brahma The 14th of 15 night-muhurtas: two to one night-muhurta before sunrise, the night being sunset to
     *     next sunrise; its midpoint is {@code pratahSandhya.start}
     * @param vijaya the 11th of the 15 day-muhurtas, 10/15 to 11/15 of the daylight after sunrise
     * @param godhuli sunset plus or minus 24 minutes
     * @param nishita the 8th of the 15 night-muhurtas, 7/15 to 8/15 of the night after sunset, centred on the
     *     midpoint of sunset and next sunrise
     * @param amritKala Nakshatra-anchored, like Varjyam; attributed to the day the window STARTS in
     * @param madhyahna Solar noon as a ±24-min window (one classical muhurta wide)
     * @param pratahSandhya Dawn twilight. Asymmetric: ends *at* sunrise, width = {@code nightDuration / 10}
     * @param sayahnaSandhya Dusk twilight. Asymmetric: starts *at* sunset, width = {@code nightDuration / 10}
     * @param doGhati 15 daytime + 15 nighttime ~48-minute slots, each classically named and graded
     */
    public record MuhurtaWindows(
        TimePeriod abhijit,
        TimePeriod brahma,
        TimePeriod vijaya,
        TimePeriod godhuli,
        TimePeriod nishita,
        List<TimePeriod> amritKala,
        TimePeriod madhyahna,
        TimePeriod pratahSandhya,
        TimePeriod sayahnaSandhya,
        DoGhatiInfo doGhati) {
    }

    /**
     * The inauspicious-period section of a daily panchang result. Instants are UTC; the *Local strings inside each
     * {@code TimePeriod} carry the result timezone's offset.
     *
     * @param rahuKalam one of the eight equal daylight slots, which one depending on the weekday
     * @param gulikaKalam one of the eight equal daylight slots, which one depending on the weekday
     * @param yamaganda one of the eight equal daylight slots, which one depending on the weekday
     * @param durMuhurta One or two per weekday (Muhurta-Chintamani), tagged with its day/night segment
     * @param varjyam A nakshatra-transition day can carry two
     * @param bhadra the Vishti karana that touches the Hindu day; null when there is none, or when neither the
     *     section for it nor that for festivals was asked for
     * @param gandaMula whether the nakshatra at sunrise is one of the six Ganda Mula ones, and how severe it is
     * @param panchaka true when the Moon's sidereal longitude at sunrise is 300 degrees or more, that is from the
     *     start of Kumbha to the end of Meena
     * @param panchakaInfo the type of a Panchaka that is active, by the weekday it began on
     * @param panchakaRahita Slices with the Moon OUTSIDE Panchaka: at most ONE, since the Moon moves monotonically
     */
    public record InauspiciousWindows(
        TimePeriod rahuKalam,
        TimePeriod gulikaKalam,
        TimePeriod yamaganda,
        List<DurMuhurtaPeriod> durMuhurta,
        List<TimePeriod> varjyam,
        BhadraInfo bhadra,
        GandaMulaInfo gandaMula,
        boolean panchaka,
        PanchakaInfo panchakaInfo,
        List<TimePeriod> panchakaRahita) {
    }

    /**
     * The inauspicious section of an instant panchang result: the flags that hold at a moment rather than over a day,
     * taken at the requested instant.
     *
     * @param panchaka true when the Moon's sidereal longitude at the instant is 300 degrees or more
     * @param panchakaInfo the type of a Panchaka that is active, by the weekday it began on
     * @param gandaMula whether the nakshatra at the instant is one of the six Ganda Mula ones, and how severe it is
     */
    public record InstantInauspicious(
        boolean panchaka,
        PanchakaInfo panchakaInfo,
        GandaMulaInfo gandaMula) {
    }

    /**
     * The day-division section of a daily panchang result: three schemes that split the daylight and the night into
     * equal slots keyed by the weekday.
     *
     * @param choghadiya the eight equal daylight and eight equal night choghadiyas
     * @param hora the twelve equal daylight and twelve equal night planetary hours
     * @param gowri Gowri Panchangam (Nalla Neram): the Tamil day-division scheme
     */
    public record DayPeriods(
        ChoghadiyaInfo choghadiya,
        HoraInfo hora,
        GowriInfo gowri) {
    }

    /**
     * The full Panchang for one sunrise-to-sunrise Hindu day.
     *
     * @param date the requested instant, echoed back unchanged. The Hindu day computed is the one whose sunrise
     *     follows local midnight of this instant's civil date in {@code timezone}.
     * @param location the requested location, echoed back unchanged
     * @param timezone the offset every *Local string in the result uses
     * @param ayanamsa Ayanamsa at sunrise, in degrees
     * @param sun the day's sunrise, sunset and next sunrise, the day and night lengths, and the Sun's position at
     *     sunrise
     * @param moon the day's moonrise and moonset, when any, and the Moon's position at sunrise
     * @param angas every tithi, nakshatra, yoga and karana of the day, plus the weekday
     * @param calendar the solar month, lunar month and samvat at sunrise
     * @param muhurtas the day's auspicious windows
     * @param inauspicious the day's inauspicious periods and flags
     * @param periods the choghadiya, Hora and Gowri divisions of the day and night
     * @param specialYogas the special yogas (Amrit Siddhi, Sarvartha Siddhi and the rest) that the weekday forms with
     *     any tithi and nakshatra pair overlapping during the day, each type at most once, in the order found
     * @param anandadiYoga the Anandadi yoga formed by the weekday and the nakshatra at sunrise
     * @param festivals the day's festivals and observances for the requested region
     * @param eclipse A lunar eclipse peaking in the day, or a solar eclipse first seen in it (see {@code
     *     getEclipseDuringDay}); {@code null} when none or the {@code ECLIPSE} section was skipped
     * @param chandraBalam {@code null} unless {@code options.janmaRashi} was provided
     * @param tarabala {@code null} unless {@code options.janmaNakshatra} was provided
     */
    public record DailyPanchangResult(
        Instant date,
        GeoLocation location,
        ResolvedTimezone timezone,
        double ayanamsa,
        DailySun sun,
        DailyMoon moon,
        DailyAngas angas,
        DailyCalendarLabels calendar,
        MuhurtaWindows muhurtas,
        InauspiciousWindows inauspicious,
        DayPeriods periods,
        List<SpecialYogaInfo> specialYogas,
        AnandadiYogaInfo anandadiYoga,
        List<FestivalInfo> festivals,
        DailyEclipseInfo eclipse,
        ChandraBalamInfo chandraBalam,
        TarabalaInfo tarabala) {
    }

    /**
     * {@link DailyPanchangResult} minus what belongs to a day rather than a moment: no rise/set, {@code muhurtas} or
     * {@code periods}.
     *
     * @param timestamp the requested instant, echoed back unchanged
     * @param location the requested location, echoed back unchanged
     * @param ayanamsa Ayanamsa at {@code timestamp}, in degrees
     * @param sun the Sun's sidereal longitude and nakshatra at {@code timestamp}
     * @param moon the Moon's sidereal longitude and rashi at {@code timestamp}
     * @param angas the five angas at {@code timestamp}
     * @param calendar the lunar month and samvat at {@code timestamp}
     * @param inauspicious the Panchaka and Ganda Mula state at {@code timestamp}
     * @param specialYogas the special yogas formed by the weekday, tithi, nakshatra and Sun's nakshatra at
     *     {@code timestamp}. Empty when none.
     * @param anandadiYoga the Anandadi yoga formed by the weekday and the Moon's nakshatra at {@code timestamp}
     * @param festivals the festivals whose rules match the angas at {@code timestamp} for the requested region. Empty
     *     when none.
     * @param chandraBalam {@code null} unless {@code options.janmaRashi} was provided
     * @param tarabala {@code null} unless {@code options.janmaNakshatra} was provided
     */
    public record InstantPanchangResult(
        Instant timestamp,
        GeoLocation location,
        double ayanamsa,
        SunPosition sun,
        MoonPosition moon,
        InstantAngas angas,
        CalendarLabels calendar,
        InstantInauspicious inauspicious,
        List<SpecialYogaInfo> specialYogas,
        AnandadiYogaInfo anandadiYoga,
        List<FestivalInfo> festivals,
        ChandraBalamInfo chandraBalam,
        TarabalaInfo tarabala) {
    }
}

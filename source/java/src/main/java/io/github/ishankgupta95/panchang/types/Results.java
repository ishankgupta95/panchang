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

    public record SunPosition(
        double siderealLongitude,
        NakshatraIndexInfo nakshatra) {
    }

    public record MoonPosition(
        double siderealLongitude,
        RashiInfo rashi) {
    }

    /**
     * The Hindu day runs {@code rise} → {@code nextRise}, with {@code set} inside it; the {@code *Local} strings are
     * offset-carrying ISO 8601.
     *
     * @param dinamanaMinutes Classical name for, and the same number as, {@code dayDurationMinutes}
     * @param ratrimanaMinutes Classical name for, and the same number as, {@code nightDurationMinutes}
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
     */
    public record DailyAngas(
        List<DailyTithiInfo> tithis,
        List<DailyNakshatraInfo> nakshatras,
        List<DailyYogaInfo> yogas,
        List<DailyKaranaInfo> karanas,
        VaraInfo vara) {
    }

    public record InstantAngas(
        TithiInfo tithi,
        NakshatraInfo nakshatra,
        YogaInfo yoga,
        KaranaInfo karana,
        VaraInfo vara) {
    }

    /**
     * @param chandramasa Lunar month
     */
    public record CalendarLabels(
        ChandraMasaInfo chandramasa,
        SamvatInfo samvat) {
    }

    /**
     * @param masa Solar month: the rashi the Sun occupies at sunrise
     * @param chandramasa Lunar month
     */
    public record DailyCalendarLabels(
        MasaInfo masa,
        ChandraMasaInfo chandramasa,
        SamvatInfo samvat) {
    }

    /**
     * @param abhijit The 8th of 15 day-muhurtas, on solar noon. {@code null} on Wednesday, held inauspicious
     * @param brahma The 14th of 15 night-muhurtas: two to one night-muhurta before sunrise, the night being sunset to
     *     next sunrise; its midpoint is {@code pratahSandhya.start}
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
     * @param durMuhurta One or two per weekday (Muhurta-Chintamani), tagged with its day/night segment
     * @param varjyam A nakshatra-transition day can carry two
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

    public record InstantInauspicious(
        boolean panchaka,
        PanchakaInfo panchakaInfo,
        GandaMulaInfo gandaMula) {
    }

    /**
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
     * @param ayanamsa Ayanamsa at sunrise, in degrees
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
     * @param ayanamsa Ayanamsa at {@code timestamp}, in degrees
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

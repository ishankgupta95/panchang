package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.astronomy.Sunrise.DEFAULT_LIMIT_DAYS;

import io.github.ishankgupta95.panchang.internal.astronomy.Ayanamsa;
import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCache;
import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCacheMode;
import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse.SyzygyLongitudes;
import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moonrise;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon.NewMoonBounds;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon.NewMoonCache;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.core.DayFestivals.DayFestivalInputs;
import io.github.ishankgupta95.panchang.internal.core.Festivals.FestivalComputeContext;
import io.github.ishankgupta95.panchang.internal.core.Festivals.MonthOfDay;
import io.github.ishankgupta95.panchang.internal.i18n.PanchangTranslations;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.jyotish.ChandraBalam;
import io.github.ishankgupta95.panchang.internal.jyotish.Tarabala;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedBhadraInfo;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Search.DailyElement;
import io.github.ishankgupta95.panchang.internal.utils.Search.DailySearch;
import io.github.ishankgupta95.panchang.internal.utils.Search.ElementAngle;
import io.github.ishankgupta95.panchang.internal.utils.Search;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Elements.AnandadiYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.BhadraInfo;
import io.github.ishankgupta95.panchang.types.Elements.BhadraVasaSegment;
import io.github.ishankgupta95.panchang.types.Elements.ChandraMasaInfo;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaInfo;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaSlot;
import io.github.ishankgupta95.panchang.types.Elements.DailyEclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyKaranaInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyNakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyTithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.DoGhatiInfo;
import io.github.ishankgupta95.panchang.types.Elements.DoGhatiSlot;
import io.github.ishankgupta95.panchang.types.Elements.DurMuhurtaPeriod;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.EclipseKind;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.Elements.FestivalType;
import io.github.ishankgupta95.panchang.types.Elements.GandaMulaInfo;
import io.github.ishankgupta95.panchang.types.Elements.GowriInfo;
import io.github.ishankgupta95.panchang.types.Elements.GowriSlot;
import io.github.ishankgupta95.panchang.types.Elements.HoraInfo;
import io.github.ishankgupta95.panchang.types.Elements.HoraSlot;
import io.github.ishankgupta95.panchang.types.Elements.KaranaInfo;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraIndexInfo;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaType;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.Elements.SamvatInfo;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaType;
import io.github.ishankgupta95.panchang.types.Elements.TimePeriod;
import io.github.ishankgupta95.panchang.types.Elements.TithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.UnlocalizedInfo;
import io.github.ishankgupta95.panchang.types.Elements.UtcWindow;
import io.github.ishankgupta95.panchang.types.Elements.VaraInfo;
import io.github.ishankgupta95.panchang.types.Elements.YogaInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.ChandraBalamInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.TarabalaInfo;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.InstantPanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangSection;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.Results.CalendarLabels;
import io.github.ishankgupta95.panchang.types.Results.DailyAngas;
import io.github.ishankgupta95.panchang.types.Results.DailyCalendarLabels;
import io.github.ishankgupta95.panchang.types.Results.DailyMoon;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import io.github.ishankgupta95.panchang.types.Results.DailySun;
import io.github.ishankgupta95.panchang.types.Results.DayPeriods;
import io.github.ishankgupta95.panchang.types.Results.InauspiciousWindows;
import io.github.ishankgupta95.panchang.types.Results.InstantAngas;
import io.github.ishankgupta95.panchang.types.Results.InstantInauspicious;
import io.github.ishankgupta95.panchang.types.Results.InstantPanchangResult;
import io.github.ishankgupta95.panchang.types.Results.MasaInfo;
import io.github.ishankgupta95.panchang.types.Results.MoonPosition;
import io.github.ishankgupta95.panchang.types.Results.MuhurtaWindows;
import io.github.ishankgupta95.panchang.types.Results.ResolvedTimezone;
import io.github.ishankgupta95.panchang.types.Results.SunPosition;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.LongToDoubleFunction;
import java.util.function.LongToIntFunction;

public final class Panchang {
    private static final long HOUR_MS = 3_600_000;
    private static final long DAY_MS = 86_400_000;

    private Panchang() {
    }

    /**
     * The four angas over time, and the angles that bound them.
     *
     * <p>INTERPOLATE_ALWAYS: both entry points run {@link LongitudeCache} in {@code INTERPOLATED} mode unconditionally,
     * never picking it from {@code sections} / {@code computeEndTimes}: the modes disagree in the last bits, so the
     * published numbers would otherwise depend on which sections were asked for. The angles here must stay in lockstep
     * with the matching {@code get…IndexAtTime}, which floors {@code normalize360(angle) / span}.
     */
    private record Angas(LongToDoubleFunction getMoon, LongToDoubleFunction getSun, Language lang) {
        TithiInfo tithi(double moon, double sun) {
            int index = Tithi.getTithiIndexFromLons(moon, sun);
            return Tithi.computeTithiFromLongitudes(
                moon, sun, Resolver.resolveTithiName(index, lang), Resolver.resolvePakshaName(index, lang));
        }

        NakshatraInfo nakshatra(double moon) {
            return Nakshatra.computeNakshatraFromLongitude(
                moon, Resolver.resolveNakshatraName(Constants.nakshatraOf(moon), lang));
        }

        YogaInfo yoga(double moon, double sun) {
            return Yoga.computeYogaFromLongitudes(
                moon, sun, Resolver.resolveYogaName(Yoga.getYogaIndex(moon, sun), lang));
        }

        KaranaInfo karana(double moon, double sun) {
            return Karana.computeKaranaFromLongitudes(
                moon, sun, Resolver.resolveKaranaName(Karana.getKaranaIndex(moon, sun), lang));
        }

        int tithiIndexAt(long ms) {
            return Tithi.getTithiIndexAtTime(ms, getMoon, getSun);
        }

        int nakshatraIndexAt(long ms) {
            return Nakshatra.getNakshatraIndexAtTime(ms, getMoon);
        }

        int yogaIndexAt(long ms) {
            return Yoga.getYogaIndexAtTime(ms, getMoon, getSun);
        }

        int karanaIndexAt(long ms) {
            return Karana.getKaranaIndexAtTime(ms, getMoon, getSun);
        }

        double moonLessSun(long ms) {
            return getMoon.applyAsDouble(ms) - getSun.applyAsDouble(ms);
        }

        double sunAndMoon(long ms) {
            return getSun.applyAsDouble(ms) + getMoon.applyAsDouble(ms);
        }

        ElementAngle tithiAngle() {
            return new ElementAngle(this::moonLessSun, Constants.TITHI_SPAN);
        }

        ElementAngle nakshatraAngle() {
            return new ElementAngle(getMoon, Constants.NAKSHATRA_SPAN);
        }

        ElementAngle yogaAngle() {
            return new ElementAngle(this::sunAndMoon, Constants.YOGA_SPAN);
        }

        ElementAngle karanaAngle() {
            return new ElementAngle(this::moonLessSun, Constants.KARANA_SPAN);
        }
    }

    /**
     * The last sunrise at or before {@code ms}, looked for from 26 h earlier; the first one after it when those 26 h
     * have none.
     */
    private static long sunriseBefore(Ephemeris ephemeris, long ms, GeoLocation location) {
        long sunrise = Sunrise.computeSunrise(ephemeris, ms - 26 * HOUR_MS, location, DEFAULT_LIMIT_DAYS);
        while (true) {
            long next = Sunrise.computeSunrise(ephemeris, sunrise + HOUR_MS, location, DEFAULT_LIMIT_DAYS);
            if (next > ms) {
                return sunrise;
            }
            sunrise = next;
        }
    }

    private static int varaIndexAtInstant(
        Ephemeris ephemeris, long ms, GeoLocation location, int offsetMinutes, Language lang) {
        try {
            long sunrise = sunriseBefore(ephemeris, ms, location);
            if (sunrise <= ms) {
                long localSunrise = Timezones.utcToLocalDisplay(sunrise, offsetMinutes);
                return Vara.computeVara(localSunrise, localSunrise, Resolver.getTranslations(lang).varaNames()).index();
            }
        } catch (PanchangException e) {
            if (!DayFestivals.isPolarRiseSet(e)) {
                throw e;
            }
        }
        return JsDate.utcDay(Timezones.utcToLocalDisplay(ms, offsetMinutes));
    }

    /**
     * The TypeScript also takes segments without a start or an end. A day's special yogas are always evaluated over
     * segments that were searched for, which have both.
     */
    private static boolean segmentsOverlap(DailyElement<?> a, DailyElement<?> b) {
        return a.startMs() < b.endMs() && b.startMs() < a.endMs();
    }

    /** Pairs are evaluated only where the segments overlap; a cross product would fabricate yogas. */
    private static List<SpecialYogaInfo> computeSpecialYogasOverDay(int varaIndex, List<DailyElement<TithiInfo>> tithis,
        List<DailyElement<NakshatraInfo>> nakshatras, int suryaNakshatraIndex,
        Function<SpecialYogaType, String> nameResolver) {
        List<SpecialYogaInfo> out = new ArrayList<>();
        for (DailyElement<TithiInfo> tithi : tithis) {
            for (DailyElement<NakshatraInfo> nakshatra : nakshatras) {
                if (!segmentsOverlap(tithi, nakshatra)) {
                    continue;
                }
                for (SpecialYogaInfo yoga : SpecialYogas.computeSpecialYogas(varaIndex, tithi.element().index(),
                    nakshatra.element().index(), suryaNakshatraIndex, nameResolver)) {
                    if (out.stream().noneMatch(seen -> seen.type() == yoga.type())) {
                        out.add(yoga);
                    }
                }
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** The type is fixed by the vara the Moon ENTERED the span on, hence the onset lookup. */
    private static PanchakaInfo buildPanchakaInfo(long referenceMs, double siderealMoonNow,
        LongToDoubleFunction getMoon, LongToIntFunction varaIndexAt, Language lang) {
        if (!Panchaka.computePanchaka(siderealMoonNow)) {
            return new PanchakaInfo.Inactive();
        }
        OptionalLong onset = Panchaka.findPanchakaOnset(referenceMs, getMoon);
        if (onset.isEmpty()) {
            return new PanchakaInfo.Inactive();
        }

        int onsetVara = varaIndexAt.applyAsInt(onset.getAsLong());
        PanchakaType type = Panchaka.classifyPanchaka(onsetVara);
        return new PanchakaInfo.Active(
            type, Resolver.resolvePanchakaTypeName(type, lang), Panchaka.isPanchakaDosha(type), onsetVara);
    }

    /**
     * The Panchang elements active at a single UTC instant, not over a sunrise-to-sunrise day.
     *
     * <p>Null when the last sunrise at or before the instant, which gives the vara, cannot be settled: none falls in
     * the 26 h before it, or the last one is not followed by another within two days (polar night or polar day).
     */
    public static InstantPanchangResult getInstantPanchang(
        Ephemeris ephemeris, long ms, GeoLocation location, InstantPanchangOptions options) {
        Validation.validateDate(ms, Years.SUPPORTED);
        Validation.validateLocation(location);

        Language lang = options.language();

        LongitudeCache cache = new LongitudeCache(ephemeris, options.ayanamsa(), LongitudeCacheMode.INTERPOLATED);
        LongToDoubleFunction getMoon = cache::getMoon;
        LongToDoubleFunction getSun = cache::getSun;
        Angas angas = new Angas(getMoon, getSun, lang);

        double siderealMoon = cache.getMoon(ms);
        double siderealSun = cache.getSun(ms);
        double ayanamsa = Ayanamsa.computeAyanamsa(ms, options.ayanamsa());

        TithiInfo tithi = angas.tithi(siderealMoon, siderealSun);
        NakshatraInfo nakshatra = angas.nakshatra(siderealMoon);
        YogaInfo yoga = angas.yoga(siderealMoon, siderealSun);
        KaranaInfo karana = angas.karana(siderealMoon, siderealSun);

        int lmtOffsetMinutes = (int) JsNum.round(location.longitude() * 4);
        long sunrise;
        try {
            sunrise = sunriseBefore(ephemeris, ms, location);
        } catch (PanchangException e) {
            if (DayFestivals.isPolarRiseSet(e)) {
                return null;
            }
            throw e;
        }
        if (sunrise > ms) {
            return null;
        }
        long localSunrise = Timezones.utcToLocalDisplay(sunrise, lmtOffsetMinutes);
        VaraInfo vara = Vara.computeVara(localSunrise, localSunrise, Resolver.getTranslations(lang).varaNames());
        LongFunction<NewMoonBounds> getBounds = t -> NewMoon.boundingNewMoons(ephemeris, t);
        ChandraMasaInfo chandramasa = Chandramasa.computeChandraMasa(siderealSun, siderealMoon,
            (index, isAdhika) -> Resolver.resolveChandraMasaName(index, lang, isAdhika), options.masaSystem(), ms,
            getSun, getBounds);
        SamvatInfo samvat = Samvat.computeSamvat(ephemeris, ms);
        RashiInfo chandraRashi =
            Rashi.computeChandraRashi(siderealMoon, index -> Resolver.resolveMasaName(index, lang));
        NakshatraIndexInfo suryaNakshatra =
            Rashi.computeSuryaNakshatra(siderealSun, index -> Resolver.resolveNakshatraName(index, lang));

        if (options.computeEndTimes()) {
            tithi = new TithiInfo(tithi.index(), tithi.name(), tithi.paksha(), tithi.number(),
                tithi.completionPercentage(), endOf(ms, 36, tithi.index(), angas::tithiIndexAt, angas.tithiAngle()));
            nakshatra = new NakshatraInfo(nakshatra.index(), nakshatra.name(), nakshatra.pada(),
                nakshatra.degreesInNakshatra(), nakshatra.completionPercentage(),
                endOf(ms, 36, nakshatra.index(), angas::nakshatraIndexAt, angas.nakshatraAngle()));
            yoga = new YogaInfo(yoga.index(), yoga.name(), yoga.completionPercentage(),
                endOf(ms, 36, yoga.index(), angas::yogaIndexAt, angas.yogaAngle()));
            karana = new KaranaInfo(karana.index(), karana.name(), karana.type(), karana.completionPercentage(),
                endOf(ms, 18, karana.index(), angas::karanaIndexAt, angas.karanaAngle()));
        }

        int nakshatraIndex = Constants.nakshatraOf(siderealMoon);
        List<SpecialYogaInfo> specialYogas = SpecialYogas.computeSpecialYogas(vara.index(), tithi.index(),
            nakshatraIndex, suryaNakshatra.index(), type -> Resolver.resolveSpecialYogaName(type, lang));

        int solarMasaIndex = Constants.rashiOf(siderealSun) % 12;
        FestivalComputeContext ctx = new FestivalComputeContext();
        ctx.tithiIndex = tithi.index();
        ctx.nakshatraIndex = nakshatraIndex;
        ctx.chandraMasaIndex = chandramasa.amantaIndex();
        ctx.varaMasaIndex =
            options.region() == FestivalRegion.NEPAL ? (solarMasaIndex + 1) % 12 : chandramasa.index();
        ctx.isAdhika = chandramasa.isAdhika();
        ctx.lostMasaIndex = () -> Chandramasa.lostMasaIndex(ms, getSun, getBounds);
        ctx.isNextMasaAdhika = () -> Chandramasa.isNextMasaAdhika(ms, getSun, getBounds);
        ctx.varaIndex = vara.index();
        ctx.solarMasaIndex = solarMasaIndex;
        ctx.region = options.region();
        List<FestivalInfo> festivals = Festivals.computeFestivals(ctx, key -> Resolver.resolveFestivalName(key, lang),
            index -> Resolver.resolveMasaName(index, lang));

        ChandraBalamInfo chandraBalam = options.janmaRashi() == null ? null
            : ChandraBalam.computeChandraBalam(options.janmaRashi(), chandraRashi.index(), lang);
        TarabalaInfo tarabala = options.janmaNakshatra() == null ? null
            : Tarabala.computeTarabala(options.janmaNakshatra(), nakshatraIndex, lang);
        GandaMulaInfo gandaMula = GandaMula.computeGandaMula(nakshatraIndex, lang);
        AnandadiYogaInfo anandadiYoga = AnandadiYoga.computeAnandadiYoga(vara.index(), nakshatraIndex, lang);

        PanchakaInfo panchakaInfo = buildPanchakaInfo(ms, siderealMoon, getMoon,
            t -> varaIndexAtInstant(ephemeris, t, location, lmtOffsetMinutes, lang), lang);

        return new InstantPanchangResult(
            Instant.ofEpochMilli(ms),
            location,
            ayanamsa,
            new SunPosition(siderealSun, suryaNakshatra),
            new MoonPosition(siderealMoon, chandraRashi),
            new InstantAngas(tithi, nakshatra, yoga, karana, vara),
            new CalendarLabels(chandramasa, samvat),
            new InstantInauspicious(Panchaka.computePanchaka(siderealMoon), panchakaInfo, gandaMula),
            specialYogas,
            anandadiYoga,
            festivals,
            chandraBalam,
            tarabala);
    }

    private static Instant endOf(
        long ms, int searchHours, int index, LongToIntFunction indexAt, ElementAngle angle) {
        return Instant.ofEpochMilli(Search.findTransitionTime(
            ms, ms + searchHours * HOUR_MS, index, indexAt, Search.STANDARD_PRECISION, angle));
    }

    /**
     * The full Hindu Panchang for one local sunrise → next sunrise day.
     *
     * <p>Null when the Hindu day cannot be formed: the local calendar day holds no sunrise (polar night or polar day,
     * including the day each ends, or a fixed offset far from the location's solar time), or no sunset and next sunrise
     * follow within two days (the last day before polar night or polar day).
     *
     * @param ms Any instant in the local calendar day wanted; the time is ignored
     */
    public static DailyPanchangResult getDailyPanchang(
        Ephemeris ephemeris, Zones zones, long ms, GeoLocation location, PanchangOptions options) {
        LongitudeCache cache = new LongitudeCache(ephemeris, options.ayanamsa(), LongitudeCacheMode.INTERPOLATED);
        DayStart start = startDay(ephemeris, zones, cache, ms, location, options);
        return start == null ? null : finishDay(ephemeris, cache, start, location, options);
    }

    /**
     * The part of a day the festival walks and the calendar converters read.
     *
     * @param tithi The tithi at sunrise, as {@code angas.tithis[0]} names and numbers it
     * @param festivals {@code festivals} of the same call, eclipse first
     */
    public record DayLabels(Instant date, TithiInfo tithi, VaraInfo vara, ChandraMasaInfo chandramasa,
        SamvatInfo samvat, List<FestivalInfo> festivals) {
    }

    /**
     * What {@link #getDailyPanchang} puts in the fields {@link DayLabels} names, for the same arguments, with the same
     * null and the same errors. It runs the same code and returns once the festival list is complete: everything after
     * that point (the day periods, muhurtas, inauspicious windows, anga spans and local strings) is never built, and
     * none of it feeds a label.
     */
    public static DayLabels getDailyLabels(
        Ephemeris ephemeris, Zones zones, long ms, GeoLocation location, PanchangOptions options) {
        LongitudeCache cache = new LongitudeCache(ephemeris, options.ayanamsa(), LongitudeCacheMode.INTERPOLATED);
        DayStart start = startDay(ephemeris, zones, cache, ms, location, options);
        return start == null ? null
            : new DayLabels(Instant.ofEpochMilli(ms), start.tithi, start.vara, start.chandramasa, start.samvat,
                start.festivals);
    }

    /** {@code computeDay} of the TypeScript up to where it returns the labels: all that the rest of it reads. */
    private record DayStart(
        long ms,
        int offsetMinutes,
        long localMidnight,
        long sunrise,
        long sunset,
        long nextSunrise,
        double siderealMoon,
        double siderealSun,
        double ayanamsa,
        TithiInfo tithi,
        NakshatraInfo nakshatra,
        YogaInfo yoga,
        KaranaInfo karana,
        VaraInfo vara,
        MasaInfo masa,
        ChandraMasaInfo chandramasa,
        SamvatInfo samvat,
        RashiInfo chandraRashi,
        NakshatraIndexInfo suryaNakshatra,
        OptionalLong moonrise,
        UnlocalizedBhadraInfo bhadra,
        GandaMulaInfo gandaMula,
        AnandadiYogaInfo anandadiYoga,
        List<FestivalInfo> festivals,
        EclipseInfo eclipse,
        ChandraBalamInfo chandraBalam,
        TarabalaInfo tarabala) {
    }

    /** Whether a section is asked for. No list is all of them, an empty one none. */
    private static boolean wants(PanchangOptions options, PanchangSection section) {
        return options.sections() == null || options.sections().contains(section);
    }

    private static DayStart startDay(Ephemeris ephemeris, Zones zones, LongitudeCache cache, long ms,
        GeoLocation location, PanchangOptions options) {
        Validation.validateDate(ms, Years.SUPPORTED);
        Validation.validateLocation(location);
        int offsetMinutes = Timezones.resolveUtcOffset(options.timezone(), ms, zones);
        Language lang = options.language();

        boolean wantFestivals = wants(options, PanchangSection.FESTIVALS);
        boolean needBhadra = wants(options, PanchangSection.LUNAR_WINDOWS) || wantFestivals;

        LongToDoubleFunction getMoon = cache::getMoon;
        LongToDoubleFunction getSun = cache::getSun;
        NewMoonCache newMoons = new NewMoonCache();
        LongFunction<NewMoonBounds> getBounds = t -> newMoons.bounding(ephemeris, t);
        Angas angas = new Angas(getMoon, getSun, lang);

        long localMidnight = Timezones.getLocalMidnightUtc(ms, offsetMinutes);
        long sunrise;
        long sunset;
        long nextSunrise;
        try {
            sunrise = Sunrise.computeSunrise(ephemeris, localMidnight, location, DEFAULT_LIMIT_DAYS);
            if (sunrise >= localMidnight + DAY_MS) {
                return null;
            }
            sunset = Sunrise.computeSunset(ephemeris, sunrise, location, DEFAULT_LIMIT_DAYS);
            nextSunrise = Sunrise.computeSunrise(ephemeris, sunset, location, DEFAULT_LIMIT_DAYS);
        } catch (PanchangException e) {
            if (DayFestivals.isPolarRiseSet(e)) {
                return null;
            }
            throw e;
        }

        double siderealMoon = cache.getMoon(sunrise);
        double siderealSun = cache.getSun(sunrise);
        double ayanamsa = Ayanamsa.computeAyanamsa(sunrise, options.ayanamsa());

        TithiInfo tithi = angas.tithi(siderealMoon, siderealSun);
        NakshatraInfo nakshatra = angas.nakshatra(siderealMoon);
        YogaInfo yoga = angas.yoga(siderealMoon, siderealSun);
        KaranaInfo karana = angas.karana(siderealMoon, siderealSun);
        long sunriseLocal = Timezones.utcToLocalDisplay(sunrise, offsetMinutes);
        VaraInfo vara = Vara.computeVara(sunriseLocal, sunriseLocal, Resolver.getTranslations(lang).varaNames());
        MasaInfo masa = Masa.computeMasa(siderealSun, index -> Resolver.resolveMasaName(index, lang));
        LongFunction<ChandraMasaInfo> chandraMasaAt = t -> Chandramasa.computeChandraMasa(cache.getSun(t),
            cache.getMoon(t), (index, isAdhika) -> Resolver.resolveChandraMasaName(index, lang, isAdhika),
            options.masaSystem(), t, getSun, getBounds);
        ChandraMasaInfo chandramasa = chandraMasaAt.apply(sunrise);
        SamvatInfo samvat = Samvat.computeSamvat(ephemeris, sunrise);
        RashiInfo chandraRashi =
            Rashi.computeChandraRashi(siderealMoon, index -> Resolver.resolveMasaName(index, lang));
        NakshatraIndexInfo suryaNakshatra =
            Rashi.computeSuryaNakshatra(siderealSun, index -> Resolver.resolveNakshatraName(index, lang));
        OptionalLong moonriseSearch = wants(options, PanchangSection.MOON_TIMES) || wantFestivals
            ? Moonrise.getMoonrise(ephemeris, localMidnight, location, DEFAULT_LIMIT_DAYS)
            : OptionalLong.empty();
        OptionalLong moonrise = moonriseSearch.isPresent() && moonriseSearch.getAsLong() < localMidnight + DAY_MS
            ? moonriseSearch : OptionalLong.empty();

        UnlocalizedBhadraInfo bhadra = !needBhadra ? null
            : Bhadra.computeBhadraKaal(sunrise, nextSunrise, getMoon, getSun,
                bhadraLocation -> Resolver.resolveBhadraLocationName(bhadraLocation, lang));

        GandaMulaInfo gandaMula = GandaMula.computeGandaMula(nakshatra.index(), lang);

        AnandadiYogaInfo anandadiYoga = AnandadiYoga.computeAnandadiYoga(vara.index(), nakshatra.index(), lang);

        List<FestivalInfo> festivals = List.of();
        if (wantFestivals) {
            festivals = DayFestivals.computeDayFestivals(ephemeris, new DayFestivalInputs(
                sunrise,
                sunset,
                nextSunrise,
                location,
                offsetMinutes,
                tithi.index(),
                siderealMoon,
                siderealSun,
                vara.index(),
                chandramasa,
                () -> {
                    ChandraMasaInfo next = chandraMasaAt.apply(nextSunrise);
                    return new MonthOfDay(next.amantaIndex(), next.isAdhika());
                },
                () -> Chandramasa.lostMasaIndex(sunrise, getSun, getBounds),
                () -> Chandramasa.isNextMasaAdhika(sunrise, getSun, getBounds),
                lang,
                options.region(),
                moonriseSearch,
                bhadra == null ? null : new UtcWindow(bhadra.start(), bhadra.end()),
                getMoon,
                getSun));
        }

        EclipseInfo eclipse = !wants(options, PanchangSection.ECLIPSE) ? null
            : Eclipse.getEclipseDuringDay(ephemeris, sunrise, nextSunrise, location, lang,
                new SyzygyLongitudes(cache::getTropicalMoon, cache::getTropicalSun));
        if (eclipse != null) {
            String key = eclipse.kind() == EclipseKind.SOLAR ? "surya_grahan" : "chandra_grahan";
            List<FestivalInfo> withEclipse = new ArrayList<>();
            withEclipse.add(new FestivalInfo(
                key, Resolver.resolveFestivalName(key, lang), FestivalType.ECLIPSE, eclipse.description()));
            withEclipse.addAll(festivals);
            festivals = Collections.unmodifiableList(withEclipse);
        }
        // Before the labels exit, so both paths reject a stray bad janmaRashi alike.
        ChandraBalamInfo chandraBalam = options.janmaRashi() == null ? null
            : ChandraBalam.computeChandraBalam(options.janmaRashi(), chandraRashi.index(), lang);
        TarabalaInfo tarabala = options.janmaNakshatra() == null ? null
            : Tarabala.computeTarabala(options.janmaNakshatra(), Constants.nakshatraOf(siderealMoon), lang);
        return new DayStart(ms, offsetMinutes, localMidnight, sunrise, sunset, nextSunrise, siderealMoon, siderealSun,
            ayanamsa, tithi, nakshatra, yoga, karana, vara, masa, chandramasa, samvat, chandraRashi, suryaNakshatra,
            moonrise, bhadra, gandaMula, anandadiYoga, festivals, eclipse, chandraBalam, tarabala);
    }

    /** Instants as the result has them: with the zone's own text. */
    private record Local(int offsetMinutes) {
        String text(Instant instant) {
            return instant == null ? null : Timezones.formatInZone(instant.toEpochMilli(), offsetMinutes);
        }

        TimePeriod period(UtcWindow w) {
            return w == null ? null : new TimePeriod(w.start(), w.end(), text(w.start()), text(w.end()));
        }

        List<TimePeriod> periods(List<UtcWindow> windows) {
            return windows.stream().map(this::period).toList();
        }
    }

    /** When an anga of a day starts and ends. All are null when the end times were not asked for. */
    private record AngaTimes(Instant startTime, Instant endTime, boolean isActiveAtSunrise, String startTimeLocal,
        String endTimeLocal) {
    }

    private interface WithTimes<T, D> {
        D of(T element, AngaTimes times);
    }

    /**
     * Each of a day's anga with its times, as {@code into} puts them together. When {@code found} is null there is only
     * the one at sunrise, with no times.
     */
    private static <T, D> List<D> dailyAngas(
        T atSunrise, List<DailyElement<T>> found, Local local, WithTimes<T, D> into) {
        if (found == null) {
            return List.of(into.of(atSunrise, new AngaTimes(null, null, true, null, null)));
        }
        return found.stream().map(e -> {
            Instant start = Instant.ofEpochMilli(e.startMs());
            Instant end = Instant.ofEpochMilli(e.endMs());
            return into.of(e.element(),
                new AngaTimes(start, end, e.isActiveAtSunrise(), local.text(start), local.text(end)));
        }).toList();
    }

    private static <S, T> UnlocalizedInfo<T> localizeSlots(UnlocalizedInfo<S> info, Function<S, T> into) {
        return new UnlocalizedInfo<>(info.day().stream().map(into).toList(), info.night().stream().map(into).toList());
    }

    private static DailyPanchangResult finishDay(Ephemeris ephemeris, LongitudeCache cache, DayStart start,
        GeoLocation location, PanchangOptions options) {
        Language lang = options.language();
        PanchangTranslations t = Resolver.getTranslations(lang);
        boolean wantLunarWindows = wants(options, PanchangSection.LUNAR_WINDOWS);
        long sunrise = start.sunrise;
        long sunset = start.sunset;
        long nextSunrise = start.nextSunrise;
        double siderealMoon = start.siderealMoon;
        VaraInfo vara = start.vara;

        LongToDoubleFunction getMoon = cache::getMoon;
        LongToDoubleFunction getSun = cache::getSun;
        Angas angas = new Angas(getMoon, getSun, lang);

        UtcWindow brahma = Muhurta.brahmaMuhurtaForNight(sunrise, nextSunrise - sunset);
        Function<ChoghadiyaQuality, String> qualityName = quality -> Resolver.resolveQualityName(quality, lang);
        var choghadiya = Choghadiya.computeChoghadiya(
            sunrise, sunset, nextSunrise, vara.index(), index -> t.choghadiyaNames().get(index), qualityName);
        var hora =
            Hora.computeHora(sunrise, sunset, nextSunrise, vara.index(), index -> t.grahaNames().get(index));
        var gowri = Gowri.computeGowriPanchangam(
            sunrise, sunset, nextSunrise, vara.index(), index -> t.gowriNames().get(index), qualityName);
        Instant moonrise = start.moonrise.isPresent() ? Instant.ofEpochMilli(start.moonrise.getAsLong()) : null;
        Instant moonset = null;
        if (wants(options, PanchangSection.MOON_TIMES)) {
            OptionalLong found = Moonrise.getMoonset(
                ephemeris, start.moonrise.orElse(start.localMidnight), location, DEFAULT_LIMIT_DAYS);
            if (found.isPresent()
                && (start.moonrise.isPresent() || found.getAsLong() < start.localMidnight + DAY_MS)) {
                moonset = Instant.ofEpochMilli(found.getAsLong());
            }
        }
        PanchakaInfo panchakaInfo = buildPanchakaInfo(sunrise, siderealMoon, getMoon,
            ms -> varaIndexAtInstant(ephemeris, ms, location, start.offsetMinutes, lang), lang);
        List<UtcWindow> panchakaRahita =
            wantLunarWindows ? PanchakaRahita.computePanchakaRahita(sunrise, nextSunrise, getMoon) : List.of();
        var doGhati = DoGhati.computeDoGhati(
            sunrise, sunset, nextSunrise, index -> t.doGhatiNames().get(index), qualityName);

        var durMuhurta = DurMuhurta.computeDurMuhurta(sunrise, sunset, nextSunrise, vara.index());

        List<UtcWindow> varjyam =
            wantLunarWindows ? Varjyam.computeVarjyamWindows(sunrise, nextSunrise, getMoon) : List.of();

        List<DailyElement<TithiInfo>> yogaTithis = Search.findDailyElements(
            search(start, Constants.TITHI_SEARCH_HOURS, Constants.MAX_DAILY_TITHIS), start.tithi, TithiInfo::index,
            angas::tithiIndexAt, ms -> angas.tithi(cache.getMoon(ms), cache.getSun(ms)), angas.tithiAngle());
        List<DailyElement<NakshatraInfo>> yogaNakshatras = Search.findDailyElements(
            search(start, Constants.NAKSHATRA_SEARCH_HOURS, Constants.MAX_DAILY_NAKSHATRAS), start.nakshatra,
            NakshatraInfo::index, angas::nakshatraIndexAt, ms -> angas.nakshatra(cache.getMoon(ms)),
            angas.nakshatraAngle());
        List<SpecialYogaInfo> specialYogas = computeSpecialYogasOverDay(vara.index(), yogaTithis, yogaNakshatras,
            start.suryaNakshatra.index(), type -> Resolver.resolveSpecialYogaName(type, lang));
        List<DailyElement<TithiInfo>> tithis = null;
        List<DailyElement<NakshatraInfo>> nakshatras = null;
        List<DailyElement<YogaInfo>> yogas = null;
        List<DailyElement<KaranaInfo>> karanas = null;
        if (options.computeEndTimes()) {
            tithis = yogaTithis;
            nakshatras = yogaNakshatras;
            yogas = Search.findDailyElements(
                search(start, Constants.YOGA_SEARCH_HOURS, Constants.MAX_DAILY_YOGAS), start.yoga, YogaInfo::index,
                angas::yogaIndexAt, ms -> angas.yoga(cache.getMoon(ms), cache.getSun(ms)), angas.yogaAngle());
            karanas = Search.findDailyElements(
                search(start, Constants.KARANA_SEARCH_HOURS, Constants.MAX_DAILY_KARANAS), start.karana,
                KaranaInfo::index, angas::karanaIndexAt, ms -> angas.karana(cache.getMoon(ms), cache.getSun(ms)),
                angas.karanaAngle());
        }

        Local local = new Local(start.offsetMinutes);
        double dayMinutes = JsNum.round((sunset - sunrise) / 60_000.0);
        double nightMinutes = JsNum.round((nextSunrise - sunset) / 60_000.0);
        Instant rise = Instant.ofEpochMilli(sunrise);
        Instant set = Instant.ofEpochMilli(sunset);
        Instant nextRise = Instant.ofEpochMilli(nextSunrise);

        var doGhatiSlots = localizeSlots(doGhati, s -> new DoGhatiSlot(s.start(), s.end(), s.index(), s.name(),
            s.quality(), s.qualityName(), local.text(s.start()), local.text(s.end())));
        var choghadiyaSlots = localizeSlots(choghadiya, s -> new ChoghadiyaSlot(s.start(), s.end(), s.index(),
            s.name(), s.quality(), s.qualityName(), local.text(s.start()), local.text(s.end())));
        var horaSlots = localizeSlots(hora, s -> new HoraSlot(
            s.start(), s.end(), s.planetIndex(), s.planet(), local.text(s.start()), local.text(s.end())));
        var gowriSlots = localizeSlots(gowri, s -> new GowriSlot(s.start(), s.end(), s.index(), s.name(), s.quality(),
            s.qualityName(), local.text(s.start()), local.text(s.end())));

        return new DailyPanchangResult(
            Instant.ofEpochMilli(start.ms),
            location,
            new ResolvedTimezone(
                start.offsetMinutes, options.timezone() instanceof Timezone.Name zone ? zone.name() : null),
            start.ayanamsa,
            new DailySun(rise, set, nextRise, local.text(rise), local.text(set), local.text(nextRise), dayMinutes,
                nightMinutes, dayMinutes, nightMinutes, start.siderealSun, start.suryaNakshatra),
            new DailyMoon(
                moonrise, moonset, local.text(moonrise), local.text(moonset), siderealMoon, start.chandraRashi),
            new DailyAngas(
                dailyAngas(start.tithi, tithis, local, (e, times) -> new DailyTithiInfo(e.index(), e.name(),
                    e.paksha(), e.number(), e.completionPercentage(), times.endTime, times.startTime,
                    times.isActiveAtSunrise, times.startTimeLocal, times.endTimeLocal)),
                dailyAngas(start.nakshatra, nakshatras, local, (e, times) -> new DailyNakshatraInfo(e.index(),
                    e.name(), e.pada(), e.degreesInNakshatra(), e.completionPercentage(), times.endTime,
                    times.startTime, times.isActiveAtSunrise, times.startTimeLocal, times.endTimeLocal)),
                dailyAngas(start.yoga, yogas, local, (e, times) -> new DailyYogaInfo(e.index(), e.name(),
                    e.completionPercentage(), times.endTime, times.startTime, times.isActiveAtSunrise,
                    times.startTimeLocal, times.endTimeLocal)),
                dailyAngas(start.karana, karanas, local, (e, times) -> new DailyKaranaInfo(e.index(), e.name(),
                    e.type(), e.completionPercentage(), times.endTime, times.startTime, times.isActiveAtSunrise,
                    times.startTimeLocal, times.endTimeLocal)),
                vara),
            new DailyCalendarLabels(start.masa, start.chandramasa, start.samvat),
            new MuhurtaWindows(
                local.period(Muhurta.computeAbhijitMuhurta(sunrise, sunset, vara.index())),
                local.period(brahma),
                local.period(Muhurta.computeVijayaMuhurta(sunrise, sunset)),
                local.period(Muhurta.computeGodhuliMuhurta(sunset)),
                local.period(Muhurta.computeNishitaMuhurta(sunset, nextSunrise)),
                local.periods(Muhurta.computeAmritKalaWindows(sunrise, nextSunrise, getMoon)),
                local.period(Muhurta.computeMadhyahna(sunrise, sunset)),
                local.period(Muhurta.computePratahSandhya(sunrise, sunset, nextSunrise)),
                local.period(Muhurta.computeSayahnaSandhya(sunset, nextSunrise)),
                new DoGhatiInfo(doGhatiSlots.day(), doGhatiSlots.night())),
            new InauspiciousWindows(
                local.period(Inauspicious.computeRahuKalam(sunrise, sunset, vara.index())),
                local.period(Inauspicious.computeGulikaKalam(sunrise, sunset, vara.index())),
                local.period(Inauspicious.computeYamaganda(sunrise, sunset, vara.index())),
                durMuhurta.stream().map(w -> new DurMuhurtaPeriod(
                    w.start(), w.end(), local.text(w.start()), local.text(w.end()), w.segment())).toList(),
                local.periods(varjyam),
                localizeBhadra(start.bhadra, local),
                start.gandaMula,
                Panchaka.computePanchaka(siderealMoon),
                panchakaInfo,
                local.periods(panchakaRahita)),
            new DayPeriods(
                new ChoghadiyaInfo(choghadiyaSlots.day(), choghadiyaSlots.night()),
                new HoraInfo(horaSlots.day(), horaSlots.night()),
                new GowriInfo(gowriSlots.day(), gowriSlots.night())),
            specialYogas,
            start.anandadiYoga,
            start.festivals,
            localizeEclipse(start.eclipse, local),
            start.chandraBalam,
            start.tarabala);
    }

    private static DailySearch search(DayStart start, double searchWindowHours, int maxPerDay) {
        return new DailySearch(
            start.sunrise, start.nextSunrise, searchWindowHours, Search.STANDARD_PRECISION, maxPerDay);
    }

    private static BhadraInfo localizeBhadra(UnlocalizedBhadraInfo b, Local local) {
        if (b == null) {
            return null;
        }
        List<BhadraVasaSegment> vasa = b.vasa().stream().map(s -> new BhadraVasaSegment(s.start(), s.end(),
            s.location(), s.locationName(), local.text(s.start()), local.text(s.end()))).toList();
        return new BhadraInfo(b.start(), b.end(), local.text(b.start()), local.text(b.end()), b.location(),
            b.locationName(), vasa, b.isActive());
    }

    private static DailyEclipseInfo localizeEclipse(EclipseInfo e, Local local) {
        if (e == null) {
            return null;
        }
        return new DailyEclipseInfo(e.kind(), e.subtype(), e.start(), e.peak(), e.end(), local.text(e.start()),
            local.text(e.peak()), local.text(e.end()), e.visibleFromLocation(), e.obscuration(), e.magnitude(),
            e.sutakStart(), e.sutakEnd(), local.text(e.sutakStart()), local.text(e.sutakEnd()), e.description());
    }
}

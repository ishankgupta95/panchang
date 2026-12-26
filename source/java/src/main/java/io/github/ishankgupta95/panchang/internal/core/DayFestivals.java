package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.astronomy.Sunrise.DEFAULT_LIMIT_DAYS;
import static io.github.ishankgupta95.panchang.internal.utils.Constants.TOTAL_TITHIS;

import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Horizon.HorizonBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Lunation;
import io.github.ishankgupta95.panchang.internal.astronomy.Moonrise;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.core.Festivals.DayGeometry;
import io.github.ishankgupta95.panchang.internal.core.Festivals.FestivalComputeContext;
import io.github.ishankgupta95.panchang.internal.core.Festivals.FestivalDateRule;
import io.github.ishankgupta95.panchang.internal.core.Festivals.JanmashtamiNishita;
import io.github.ishankgupta95.panchang.internal.core.Festivals.KalaDay;
import io.github.ishankgupta95.panchang.internal.core.Festivals.KalaSamples;
import io.github.ishankgupta95.panchang.internal.core.Festivals.MonthOfDay;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.types.Elements.ChandraMasaInfo;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.Elements.UtcWindow;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.LongToDoubleFunction;
import java.util.function.LongToIntFunction;
import java.util.function.Supplier;

public final class DayFestivals {
    private static final long HOUR_MS = 3_600_000;
    private static final long DAY_MS = 86_400_000;

    /**
     * The Sun's entry into Mithuna in most Odia almanacs, 2016-06-15 07:52 IST (Bhagyajyoti almanac). They use the
     * classical Sun, hours behind the modern one (8 h in 2016) and a little later each year, so the modern transit
     * gives the wrong day in some years. Almanacs differ among themselves by about an hour.
     */
    private static final long ODIA_MITHUNA_TRANSIT_MS = 1_465_957_320_000L;
    /** 1577917828 days in 4320000 years. */
    private static final long SIDDHANTIC_YEAR_MS = 31_558_356_560L;
    private static final GeoLocation PURI = new GeoLocation(19.8135, 85.8312);
    private static final long IST_MS = 330 * 60_000;

    private static final int SIMHA = 4;
    private static final int MAKARA = 9;
    private static final int KRITTIKA = 2;
    private static final int VRISCHIKA = 7;
    private static final int KRISHNA_ASHTAMI = 22;
    private static final int KRISHNA_SAPTAMI = 21;
    private static final int ROHINI = 3;

    /**
     * @param nextDayMasa Lazy: costs a bounding-new-moon search, and only a kshaya Shukla Pratipada reads it
     * @param lostMasaIndex Lazy: the amanta month today's lunation swallows, or null
     * @param isNextMasaAdhika Lazy: whether the lunation after today's is adhika
     * @param moonrise First moonrise at/after local midnight, or empty when there is none
     * @param bhadra Null when there is none
     */
    public record DayFestivalInputs(
        long sunrise,
        long sunset,
        long nextSunrise,
        GeoLocation location,
        int offsetMinutes,
        int tithiIndexAtSunrise,
        double siderealMoonAtSunrise,
        double siderealSunAtSunrise,
        int varaIndex,
        ChandraMasaInfo chandramasa,
        Supplier<MonthOfDay> nextDayMasa,
        Supplier<Integer> lostMasaIndex,
        Supplier<Boolean> isNextMasaAdhika,
        Language lang,
        FestivalRegion region,
        OptionalLong moonrise,
        UtcWindow bhadra,
        LongToDoubleFunction getMoon,
        LongToDoubleFunction getSun) {
    }

    /** {@code new Date(from + (span * num) / den)}, which cuts the fraction off. */
    private static long part(long from, long span, long num, long den) {
        return (long) (from + (double) (span * num) / den);
    }

    /**
     * The instants a day's kalas are sampled at. Each kala is anchored near its END, so a tithi that only just entered
     * it does not count as "pervading" it.
     */
    record KalaAnchors(long madhyahna, long aparahna, long pradosha, long nishita, long arunodaya, long madhyahnaStart,
        long aparahnaStart, long pradoshaStart, long nishitaStart) {
        static KalaAnchors of(long sunrise, long sunset, long nextSunrise) {
            long dayLength = sunset - sunrise;
            return new KalaAnchors(
                part(sunrise, dayLength, 1, 2),
                part(sunrise, dayLength, 8, 10),
                sunset + 60 * 60_000,
                (long) ((sunset + nextSunrise) / 2.0),
                sunrise - 96 * 60_000,
                part(sunrise, dayLength, 1, 4),
                part(sunrise, dayLength, 3, 5),
                sunset,
                (long) (sunset + (nextSunrise - sunset) * 0.3));
        }
    }

    private static Map<FestivalDateRule, Integer> fourKalas(int madhyahna, int aparahna, int pradosha, int nishita) {
        Map<FestivalDateRule, Integer> out = new EnumMap<>(FestivalDateRule.class);
        out.put(FestivalDateRule.MADHYAHNA, madhyahna);
        out.put(FestivalDateRule.APARAHNA, aparahna);
        out.put(FestivalDateRule.PRADOSHA, pradosha);
        out.put(FestivalDateRule.NISHITA, nishita);
        return out;
    }

    /** {@code at} over the start and the end of a day's madhyahna and aparahna. */
    private static KalaSamples samplesOfDay(long sunrise, long sunset, LongToIntFunction at) {
        long span = sunset - sunrise;
        return new KalaSamples(
            Map.of(FestivalDateRule.MADHYAHNA, at.applyAsInt(part(sunrise, span, 1, 4)),
                FestivalDateRule.APARAHNA, at.applyAsInt(part(sunrise, span, 3, 5))),
            Map.of(FestivalDateRule.MADHYAHNA, at.applyAsInt(part(sunrise, span, 1, 2)),
                FestivalDateRule.APARAHNA, at.applyAsInt(part(sunrise, span, 8, 10))));
    }

    /** The value, or null where the Sun does not rise or set. */
    private static <T> T unlessPolar(Supplier<T> search) {
        try {
            return search.get();
        } catch (PanchangException e) {
            if (isPolarRiseSet(e)) {
                return null;
            }
            throw e;
        }
    }

    static boolean isPolarRiseSet(PanchangException e) {
        return e.code() == PanchangErrorCode.NO_SUNRISE || e.code() == PanchangErrorCode.NO_SUNSET;
    }

    private static <T> Supplier<T> memo(Supplier<T> compute) {
        return new Supplier<>() {
            private T value;

            @Override
            public T get() {
                if (value == null) {
                    value = compute.get();
                }
                return value;
            }
        };
    }

    private final Ephemeris ephemeris;
    private final DayFestivalInputs in;
    private final long sunrise;
    private final long sunset;
    private final long nextSunrise;

    private DayFestivals(Ephemeris ephemeris, DayFestivalInputs in) {
        this.ephemeris = ephemeris;
        this.in = in;
        this.sunrise = in.sunrise;
        this.sunset = in.sunset;
        this.nextSunrise = in.nextSunrise;
    }

    public static List<FestivalInfo> computeDayFestivals(Ephemeris ephemeris, DayFestivalInputs in) {
        return new DayFestivals(ephemeris, in).compute();
    }

    private long sunriseFrom(long ms) {
        return Sunrise.computeSunrise(ephemeris, ms, in.location, DEFAULT_LIMIT_DAYS);
    }

    private long sunsetFrom(long ms) {
        return Sunrise.computeSunset(ephemeris, ms, in.location, DEFAULT_LIMIT_DAYS);
    }

    private OptionalLong moonriseFrom(long ms) {
        return Moonrise.getMoonrise(ephemeris, ms, in.location, DEFAULT_LIMIT_DAYS);
    }

    private int tithiAt(long ms) {
        return Tithi.getTithiIndexFromLons(in.getMoon.applyAsDouble(ms), in.getSun.applyAsDouble(ms));
    }

    private int nakshatraAt(long ms) {
        return Constants.nakshatraOf(in.getMoon.applyAsDouble(ms));
    }

    private int rashiAt(long ms) {
        return Constants.rashiOf(in.getSun.applyAsDouble(ms)) % 12;
    }

    /**
     * Where the Odia calendar cuts the night for a Sankranti: 22:00 local mean time, kept within the night. A later
     * transit is the next day's, Makara included. Fitted to its published dates; no source states it.
     */
    public static long odiaSankrantiCutMs(long sunset, long nextSunrise, GeoLocation location) {
        long meanTime = (long) (location.longitude() * 240_000);
        long date = Math.floorDiv(sunset + meanTime, DAY_MS) * DAY_MS;
        return Math.max(sunset, Math.min(nextSunrise, date + 22 * HOUR_MS - meanTime));
    }

    /**
     * Simha Sankranti, or an umbral lunar eclipse seen here, begins on the day before the middle of its night. An
     * eclipse is seen here when the Moon is up as it leaves the umbra: it began before the middle of the night.
     */
    private boolean upakarmaBarred(KalaDay d) {
        long middle = (long) ((d.sunset() + d.nextSunrise()) / 2.0);
        if (rashiAt(middle) == SIMHA && rashiAt(d.sunrise()) != SIMHA) {
            return true;
        }
        EclipseInfo eclipse = Eclipse.getUpcomingLunarEclipse(ephemeris, d.sunrise(), in.location, 1, Language.EN);
        if (eclipse == null || eclipse.sutakStart() == null || eclipse.sutakEnd() == null) {
            return false;
        }
        long umbra = eclipse.sutakStart().toEpochMilli() + Eclipse.LUNAR_SUTAK_MS;
        return umbra >= d.sunrise() && umbra < middle && Eclipse.isBodyAboveHorizon(
            ephemeris, eclipse.sutakEnd().toEpochMilli(), in.location, HorizonBody.MOON);
    }

    /** The yearly return of that transit nearest to {@code ms}. */
    private static long odiaMithunaTransitNear(long ms) {
        double years = Math.floor((double) (ms - ODIA_MITHUNA_TRANSIT_MS) / SIDDHANTIC_YEAR_MS + 0.5);
        return ODIA_MITHUNA_TRANSIT_MS + (long) years * SIDDHANTIC_YEAR_MS;
    }

    /**
     * The date of Raja Sankranti nearest to {@code near}, as that date's UTC midnight: the day, from sunrise to
     * sunrise, that holds the transit. The sunrise is Puri's wherever the caller is, because Odisha keeps one date.
     */
    private static long rajaSankrantiDate(Ephemeris ephemeris, long near) {
        long nearest = odiaMithunaTransitNear(near);
        long date = Math.floorDiv(nearest + IST_MS, DAY_MS) * DAY_MS;
        long daybreak = Sunrise.computeSunrise(ephemeris, date - IST_MS, PURI, DEFAULT_LIMIT_DAYS);
        return nearest < daybreak ? date - DAY_MS : date;
    }

    /** Raja keeps Odisha's dates everywhere, so it goes by the calendar date and not by the sunrise here. */
    private String rajaParbaDay() {
        if (Math.abs(odiaMithunaTransitNear(sunrise) - sunrise) >= 3 * DAY_MS) {
            return null;
        }
        long date = Math.floorDiv(sunrise + in.offsetMinutes * 60_000L, DAY_MS) * DAY_MS;
        long sankranti = rajaSankrantiDate(ephemeris, sunrise);
        if (date == sankranti - DAY_MS) {
            return "raja_pahili";
        }
        if (date == sankranti) {
            return "raja_sankranti";
        }
        return date == sankranti + DAY_MS ? "raja_basi" : null;
    }

    /** Whatever stops the search for tomorrow's sunset leaves the samples empty. */
    private KalaSamples nextDaySamples(LongToIntFunction at) {
        long nextSunset;
        try {
            nextSunset = sunsetFrom(nextSunrise);
        } catch (PanchangException e) {
            return KalaSamples.NONE;
        }
        return samplesOfDay(nextSunrise, nextSunset, at);
    }

    private Set<Integer> remainingPakshaSunriseNakshatras() {
        boolean startedShukla = in.tithiIndexAtSunrise < TOTAL_TITHIS / 2;
        Set<Integer> found = new HashSet<>();
        found.add(Constants.nakshatraOf(in.siderealMoonAtSunrise));
        long cursor = sunrise;
        // 16 is a backstop; the paksha test is the exit.
        for (int i = 0; i < 16; i++) {
            long next;
            try {
                next = sunriseFrom(cursor + 22 * HOUR_MS);
            } catch (PanchangException e) {
                break;
            }
            if (tithiAt(next) < TOTAL_TITHIS / 2 != startedShukla) {
                break;
            }
            found.add(nakshatraAt(next));
            cursor = next;
        }
        return found;
    }

    /**
     * Sunset of the Masik Karthigai day of the first Krittika transit from {@code startDays} days away, or null, also
     * where any search fails.
     */
    private Long masikKarthigaiSunsetFrom(int startDays) {
        try {
            long rise = sunriseFrom(sunrise + startDays * DAY_MS - 2 * HOUR_MS);
            for (int i = 0; i < 10; i++) {
                long set = sunsetFrom(rise);
                long nextRise = sunriseFrom(set);
                int riseNakshatra = nakshatraAt(rise);
                if (riseNakshatra == KRITTIKA || nakshatraAt(set) == KRITTIKA
                    || (riseNakshatra == KRITTIKA - 1 && nakshatraAt(nextRise) == KRITTIKA + 1)) {
                    return set;
                }
                rise = nextRise;
            }
        } catch (PanchangException e) {
            return null;
        }
        return null;
    }

    /** In-month full moon first, then the nearer full moon; ties go to the earlier day. */
    private record DeepamKey(int outOfMonth, long distance) implements Comparable<DeepamKey> {
        @Override
        public int compareTo(DeepamKey other) {
            int byMonth = Integer.compare(outOfMonth, other.outOfMonth);
            return byMonth != 0 ? byMonth : Long.compare(distance, other.distance);
        }
    }

    private DeepamKey karthigaiDeepamKey(long set) {
        OptionalLong full = Lunation.searchMoonPhase(ephemeris, 180, set - 5 * DAY_MS, 10);
        if (full.isEmpty()) {
            return new DeepamKey(1, Long.MAX_VALUE);
        }
        long ms = full.getAsLong();
        return new DeepamKey(rashiAt(ms) == VRISCHIKA ? 0 : 1, Math.abs(ms - set));
    }

    private boolean karthigaiDeepamToday() {
        if (rashiAt(sunset) != VRISCHIKA) {
            return false;
        }
        DeepamKey mine = karthigaiDeepamKey(sunset);
        for (int startDays : new int[] {-31, 24}) {
            Long other = masikKarthigaiSunsetFrom(startDays);
            if (other == null || rashiAt(other) != VRISCHIKA) {
                continue;
            }
            int order = karthigaiDeepamKey(other).compareTo(mine);
            if (order < 0 || (order == 0 && startDays < 0)) {
                return false;
            }
        }
        return true;
    }

    /** Walks sunrises from 20 days ahead while the Sun stays in today's sunrise rashi. */
    private boolean nakshatraLaterInSolarMonth(int nakshatra, int rashiAtSunrise) {
        int before = (nakshatra + 26) % 27;
        int after = (nakshatra + 1) % 27;
        try {
            long prev = sunriseFrom(sunrise + 20 * DAY_MS - 2 * HOUR_MS);
            if (rashiAt(prev) != rashiAtSunrise) {
                return false;
            }
            int prevNakshatra = nakshatraAt(prev);
            // 16 is a backstop; the month test is the exit.
            for (int i = 0; i < 16; i++) {
                long next = sunriseFrom(prev + 22 * HOUR_MS);
                int nextNakshatra = nakshatraAt(next);
                if (prevNakshatra == before && nextNakshatra == after) {
                    return true;
                }
                if (rashiAt(next) != rashiAtSunrise) {
                    return false;
                }
                if (nextNakshatra == nakshatra && prevNakshatra != nakshatra) {
                    return true;
                }
                prev = next;
                prevNakshatra = nextNakshatra;
            }
        } catch (PanchangException e) {
            return false;
        }
        return false;
    }

    /** Midnight of the local civil day {@code dayOffset} days from the sunrise's. */
    private long localMidnight(int dayOffset) {
        return Timezones.getLocalMidnightUtc(sunrise, in.offsetMinutes) + dayOffset * DAY_MS;
    }

    /** The tithi at the sunrise after tomorrow's, or null. */
    private Integer tithiAtDayAfterSunrise() {
        return unlessPolar(() -> tithiAt(sunriseFrom(sunsetFrom(nextSunrise))));
    }

    /** The first and the last instant of the nishita muhurta. */
    private record NishitaWindow(long from, long to) {
        static NishitaWindow of(long set, long riseAfter) {
            double center = (set + riseAfter) / 2.0;
            double half = (riseAfter - set) / 30.0;
            return new NishitaWindow((long) (center - half), (long) (center + half));
        }

        boolean has(LongToIntFunction at, int index) {
            return at.applyAsInt(from) == index || at.applyAsInt(to) == index;
        }
    }

    private JanmashtamiNishita janmashtamiNishita(
        long yesterdaySunset, int tithiAtYesterdaySunrise, int tithiAtNextSunrise) {
        NishitaWindow tonight = NishitaWindow.of(sunset, nextSunrise);
        boolean ashtamiAtNishita = tonight.has(this::tithiAt, KRISHNA_ASHTAMI);
        boolean rohiniAtNishita = tonight.has(this::nakshatraAt, ROHINI);
        boolean nextDayClaims = false;
        boolean prevDayClaimed = false;
        boolean ashtamiBetweenNishitas = false;
        if (in.tithiIndexAtSunrise == KRISHNA_ASHTAMI) {
            NishitaWindow lastNight = NishitaWindow.of(yesterdaySunset, sunrise);
            boolean ashtamiLastNight = lastNight.has(this::tithiAt, KRISHNA_ASHTAMI);
            prevDayClaimed = tithiAtYesterdaySunrise == KRISHNA_ASHTAMI
                && (ashtamiLastNight || lastNight.has(this::nakshatraAt, ROHINI));
            ashtamiBetweenNishitas = !ashtamiAtNishita && !ashtamiLastNight;
        } else if (ashtamiAtNishita && tithiAtNextSunrise == KRISHNA_ASHTAMI) {
            NishitaWindow tomorrowNight = unlessPolar(() -> {
                long tomorrowSunset = sunsetFrom(nextSunrise);
                return NishitaWindow.of(tomorrowSunset, sunriseFrom(tomorrowSunset));
            });
            nextDayClaims = tomorrowNight != null && (tomorrowNight.has(this::tithiAt, KRISHNA_ASHTAMI)
                || tomorrowNight.has(this::nakshatraAt, ROHINI));
        }
        return new JanmashtamiNishita(
            ashtamiAtNishita, rohiniAtNishita, nextDayClaims, prevDayClaimed, ashtamiBetweenNishitas);
    }

    private static boolean is(Integer value, int wanted) {
        return value != null && value == wanted;
    }

    private String formatClock(Instant local) {
        JsDate.Fields f = JsDate.fields(local.toEpochMilli());
        return twoDigits(f.hours()) + ":" + twoDigits(f.minutes());
    }

    private static String twoDigits(long value) {
        return value < 10 ? "0" + value : Long.toString(value);
    }

    private Instant toLocal(Instant utc) {
        return Instant.ofEpochMilli(Timezones.utcToLocalDisplay(utc.toEpochMilli(), in.offsetMinutes));
    }

    private List<FestivalInfo> compute() {
        int tithiIndexAtSunrise = in.tithiIndexAtSunrise;
        ChandraMasaInfo chandramasa = in.chandramasa;
        KalaAnchors anchors = KalaAnchors.of(sunrise, sunset, nextSunrise);

        Map<FestivalDateRule, Integer> tithiByRule = fourKalas(tithiAt(anchors.madhyahna), tithiAt(anchors.aparahna),
            tithiAt(anchors.pradosha), tithiAt(anchors.nishita));
        Map<FestivalDateRule, Integer> tithiByRuleStart = fourKalas(tithiAt(anchors.madhyahnaStart),
            tithiAt(anchors.aparahnaStart), tithiAt(anchors.pradoshaStart), tithiAt(anchors.nishitaStart));

        OptionalLong moonriseInDay =
            in.moonrise.isPresent() && in.moonrise.getAsLong() >= sunrise ? in.moonrise : moonriseFrom(sunrise);
        if (moonriseInDay.isPresent() && moonriseInDay.getAsLong() < nextSunrise) {
            int tithi = tithiAt(moonriseInDay.getAsLong());
            tithiByRule.put(FestivalDateRule.CHANDRODAYA, tithi);
            tithiByRuleStart.put(FestivalDateRule.CHANDRODAYA, tithi);
        }

        KalaSamples nakshatras = samplesOfDay(sunrise, sunset, this::nakshatraAt);

        long yesterdaySunrise = sunriseFrom(sunrise - 24 * HOUR_MS - 2 * HOUR_MS);
        int priorDayNakshatraIndex = nakshatraAt(yesterdaySunrise);

        long yesterdaySunset = sunsetFrom(yesterdaySunrise);
        KalaAnchors yesterday = KalaAnchors.of(yesterdaySunrise, yesterdaySunset, sunrise);

        Map<FestivalDateRule, Integer> priorDayTithiByRule = fourKalas(tithiAt(yesterday.madhyahna),
            tithiAt(yesterday.aparahna), tithiAt(yesterday.pradosha), tithiAt(yesterday.nishita));
        if (is(tithiByRule.get(FestivalDateRule.CHANDRODAYA), 18) || tithiIndexAtSunrise == 18) {
            OptionalLong priorMoonrise = moonriseFrom(yesterdaySunrise);
            if (priorMoonrise.isPresent() && priorMoonrise.getAsLong() < sunrise) {
                priorDayTithiByRule.put(FestivalDateRule.CHANDRODAYA, tithiAt(priorMoonrise.getAsLong()));
            }
        }

        int rashiAtSunset = rashiAt(sunset);
        int rashiAtYesterdaySunset = rashiAt(yesterdaySunset);
        Integer sunsetSankrantiRashi = rashiAtYesterdaySunset != rashiAtSunset ? (Integer) rashiAtSunset : null;
        // A Sankranti keeps its day until the middle of the night. Makara, whose rites need daylight, only until
        // sunset.
        boolean isOdisha = in.region == FestivalRegion.ODISHA;
        int rashiAtCut = rashiAt(isOdisha ? odiaSankrantiCutMs(sunset, nextSunrise, in.location) : anchors.nishita);
        int rashiAtYesterdayCut =
            rashiAt(isOdisha ? odiaSankrantiCutMs(yesterdaySunset, sunrise, in.location) : yesterday.nishita);
        Integer sankrantiRashi = !isOdisha && is(sunsetSankrantiRashi, MAKARA) ? sunsetSankrantiRashi : null;
        if (rashiAtCut != rashiAtYesterdayCut && (isOdisha || rashiAtCut != MAKARA)) {
            sankrantiRashi = rashiAtCut;
        }

        Integer nextDaySankrantiRashi = unlessPolar(() -> rashiAt(sunsetFrom(nextSunrise)));
        if (is(nextDaySankrantiRashi, rashiAtSunset)) {
            nextDaySankrantiRashi = null;
        }

        int rashiAtSunrise = Constants.rashiOf(in.siderealSunAtSunrise) % 12;
        int rashiAtYesterdaySunrise = rashiAt(yesterdaySunrise);
        Integer prevDaySankrantiRashi = null;
        if (rashiAtYesterdaySunrise != rashiAtYesterdaySunset) {
            prevDaySankrantiRashi = rashiAtYesterdaySunset;
        } else if (rashiAt(yesterdaySunrise - 24 * HOUR_MS) != rashiAtYesterdaySunrise) {
            Integer rashiBefore =
                unlessPolar(() -> rashiAt(sunsetFrom(sunriseFrom(yesterdaySunrise - 30 * HOUR_MS))));
            if (rashiBefore != null && rashiBefore != rashiAtYesterdaySunrise) {
                prevDaySankrantiRashi = rashiAtYesterdaySunrise;
            }
        }

        int nakshatraAtSunrise = Constants.nakshatraOf(in.siderealMoonAtSunrise);
        int nakshatraAtSunset = nakshatraAt(sunset);
        int nextDayNakshatraIndex = nakshatraAt(nextSunrise);

        // Krittika's first sunrise-or-sunset day; a transit touching neither (polar) belongs to the day holding it.
        boolean masikKarthigaiToday = (nakshatraAt(yesterdaySunset) != KRITTIKA
            && (nakshatraAtSunrise == KRITTIKA || nakshatraAtSunset == KRITTIKA))
            || (nakshatraAtSunrise == KRITTIKA - 1 && nakshatraAtSunset != KRITTIKA
                && nextDayNakshatraIndex == KRITTIKA + 1);

        // Nepali months are solar, and the civil day holding the Sankranti opens the new one.
        int varaMasaIndex =
            in.region == FestivalRegion.NEPAL ? (rashiAt(localMidnight(1)) + 1) % 12 : chandramasa.index();

        boolean vaisakhiToday = false;
        boolean vishuToday = false;
        boolean pohelaBoishakhToday = false;
        if (is(sunsetSankrantiRashi, 0) || is(nextDaySankrantiRashi, 0) || is(prevDaySankrantiRashi, 0)) {
            int midnightToday = rashiAt(localMidnight(0));
            vaisakhiToday = midnightToday != 0 && rashiAt(localMidnight(1)) == 0;
            pohelaBoishakhToday = midnightToday == 0 && rashiAt(localMidnight(-1)) != 0;
            vishuToday = rashiAtSunrise == 0 && rashiAtYesterdaySunrise != 0;
        }

        // Dashami, Ekadashi, Dwadashi and Trayodashi of the paksha the sunrise tithi is in.
        int pakshaStart = tithiIndexAtSunrise / 15 * 15;
        final int dashami = pakshaStart + 9;
        final int ekadashi = pakshaStart + 10;
        final int dwadashi = pakshaStart + 11;
        final int trayodashi = pakshaStart + 12;
        boolean isDashami = tithiIndexAtSunrise == dashami;
        boolean isEkadashi = tithiIndexAtSunrise == ekadashi;
        boolean isDwadashi = tithiIndexAtSunrise == dwadashi;

        int tithiAtYesterdaySunrise = tithiAt(yesterdaySunrise);
        int tithiAtNextSunrise = tithiAt(nextSunrise);

        Set<Integer> kshayaTithiIndices = new LinkedHashSet<>();
        if (tithiIndexAtSunrise != tithiAtNextSunrise) {
            int i = (tithiIndexAtSunrise + 1) % TOTAL_TITHIS;
            while (i != tithiAtNextSunrise && kshayaTithiIndices.size() < TOTAL_TITHIS) {
                kshayaTithiIndices.add(i);
                i = (i + 1) % TOTAL_TITHIS;
            }
        }
        MonthOfDay nextDayMasaForKshaya = kshayaTithiIndices.contains(0) ? in.nextDayMasa.get() : null;

        FestivalComputeContext ctx = new FestivalComputeContext();
        ctx.tithiIndex = tithiIndexAtSunrise;
        ctx.nakshatraIndex = nakshatraAtSunrise;
        ctx.chandraMasaIndex = chandramasa.amantaIndex();
        ctx.varaMasaIndex = varaMasaIndex;
        ctx.amantaMasaName = chandramasa.amantaName();
        ctx.purnimantaMasaName = chandramasa.purnimantaName();
        ctx.isAdhika = chandramasa.isAdhika();
        ctx.varaIndex = in.varaIndex;
        ctx.solarMasaIndex = rashiAtSunrise;
        ctx.tithiByRule = tithiByRule;
        ctx.tithiByRuleStart = tithiByRuleStart;
        ctx.priorDayTithiByRule = priorDayTithiByRule;
        ctx.priorDayTithiByRuleStart = Map.of(FestivalDateRule.APARAHNA, tithiAt(yesterday.aparahnaStart));
        ctx.masikKarthigaiToday = masikKarthigaiToday;
        ctx.karthigaiDeepamToday = this::karthigaiDeepamToday;
        ctx.nakshatraByRule = nakshatras.end();
        ctx.nakshatraByRuleStart = nakshatras.start();
        ctx.priorDayNakshatraIndex = priorDayNakshatraIndex;
        ctx.nextDayNakshatraIndex = nextDayNakshatraIndex;
        ctx.priorDaySolarMasaIndex = rashiAtYesterdaySunrise;
        ctx.nakshatraLaterInSolarMonth = nakshatra -> nakshatraLaterInSolarMonth(nakshatra, rashiAtSunrise);
        ctx.remainingPakshaSunriseNakshatras = memo(this::remainingPakshaSunriseNakshatras);
        ctx.nextDayTithiByRule = memo(() -> nextDaySamples(this::tithiAt));
        ctx.nextDayNakshatraByRule = memo(() -> nextDaySamples(this::nakshatraAt));
        ctx.priorDayNakshatraByRule =
            () -> samplesOfDay(yesterdaySunrise, yesterdaySunset, this::nakshatraAt);
        ctx.kshayaTithiIndices = kshayaTithiIndices;
        ctx.nextDayMasa = in.nextDayMasa;
        ctx.lostMasaIndex = in.lostMasaIndex;
        ctx.isNextMasaAdhika = in.isNextMasaAdhika;
        ctx.sankrantiRashi = sankrantiRashi;
        ctx.sunsetSankrantiRashi = sunsetSankrantiRashi;
        ctx.nextDaySankrantiRashi = nextDaySankrantiRashi;
        ctx.rajaParbaDay = rajaParbaDay();
        ctx.vaisakhiToday = vaisakhiToday;
        ctx.vishuToday = vishuToday;
        ctx.pohelaBoishakhToday = pohelaBoishakhToday;
        ctx.region = in.region;

        ctx.ekadashiDashamiViddha = isEkadashi && tithiAt(anchors.arunodaya) == dashami;
        ctx.vaishnavaDwadashiToday =
            isDwadashi && tithiAtYesterdaySunrise == ekadashi && tithiAt(yesterday.arunodaya) == dashami;
        ctx.ekadashiKshayaToday = isDashami && tithiAtNextSunrise == dwadashi;
        ctx.ekadashiGaunaToday = isDwadashi && tithiAtYesterdaySunrise == dashami;
        ctx.ekadashiVriddhaDwadashiToday =
            isDwadashi && tithiAtNextSunrise == tithiIndexAtSunrise && tithiAtYesterdaySunrise == ekadashi;
        ctx.ekadashiVriddhaFirstDay = isEkadashi && tithiAtNextSunrise == tithiIndexAtSunrise;
        ctx.ekadashiTrisprishaToday =
            isDashami && tithiAtNextSunrise == ekadashi && is(tithiAtDayAfterSunrise(), trayodashi);
        ctx.ekadashiVriddhaDwadashiTomorrow =
            isEkadashi && tithiAtNextSunrise == dwadashi && is(tithiAtDayAfterSunrise(), dwadashi);
        ctx.ekadashiTrisprishaYesterday = isEkadashi && tithiAtNextSunrise == trayodashi;
        ctx.ekadashiVriddhaTrisprisha = ctx.ekadashiVriddhaFirstDay && is(tithiAtDayAfterSunrise(), trayodashi);

        if (nextDayMasaForKshaya != null) {
            ctx.nextDayMasaIndex = nextDayMasaForKshaya.index();
            ctx.nextDayIsAdhika = nextDayMasaForKshaya.isAdhika();
        }
        if (tithiIndexAtSunrise == KRISHNA_ASHTAMI || tithiIndexAtSunrise == KRISHNA_SAPTAMI) {
            ctx.janmashtamiNishita = janmashtamiNishita(yesterdaySunset, tithiAtYesterdaySunrise, tithiAtNextSunrise);
        }
        ctx.upakarmaBarred = this::upakarmaBarred;
        ctx.dayGeometry = new Geometry();
        if (in.bhadra != null) {
            ctx.bhadra = new UtcWindow(toLocal(in.bhadra.start()), toLocal(in.bhadra.end()));
        }
        ctx.formatClock = this::formatClock;

        return Festivals.computeFestivals(ctx, key -> Resolver.resolveFestivalName(key, in.lang),
            index -> Resolver.resolveMasaName(index, in.lang));
    }

    /** The elongation solver's fixed bracket grid: one crossing per cell, the same cell whoever asks. */
    private static final long CROSSING_CELL_MS = 6 * HOUR_MS;
    private static final long CROSSING_TOLERANCE_MS = 1000;
    /** Mean Moon-Sun elongation rate, degrees per day: only seeds the grid walk. */
    private static final double MEAN_ELONGATION_DEG_PER_DAY = 12.19;

    /** What {@code buildDayGeometry} makes. */
    private final class Geometry implements DayGeometry {
        private final KalaDay today = new KalaDay(sunrise, sunset, nextSunrise);
        private final Map<Integer, KalaDay> days = new HashMap<>();
        private final Map<Integer, Long> reached = new HashMap<>();

        Geometry() {
            days.put(0, today);
        }

        @Override
        public KalaDay today() {
            return today;
        }

        /**
         * Days are chained from today through each day's own sunset and next sunrise, the triple
         * {@code getDailyPanchang} builds for that day, so every day measures the same windows. A previous sunrise
         * closer than 12 h, or one whose day does not end at the next day's sunrise, is a polar gap.
         */
        @Override
        public KalaDay day(int k) {
            if (!days.containsKey(k)) {
                KalaDay neighbour = day(k > 0 ? k - 1 : k + 1);
                KalaDay found = null;
                if (neighbour != null) {
                    found = unlessPolar(() -> k > 0 ? dayFrom(neighbour.nextSunrise()) : dayBefore(neighbour));
                }
                days.put(k, found);
            }
            return days.get(k);
        }

        private KalaDay dayFrom(long rise) {
            long set = sunsetFrom(rise);
            return new KalaDay(rise, set, sunriseFrom(set));
        }

        private KalaDay dayBefore(KalaDay next) {
            long rise = sunriseFrom(next.sunrise() - 26 * HOUR_MS);
            if (next.sunrise() - rise < 12 * HOUR_MS) {
                return null;
            }
            KalaDay day = dayFrom(rise);
            return day.nextSunrise() == next.sunrise() ? day : null;
        }

        @Override
        public int tithiAt(long ms) {
            return DayFestivals.this.tithiAt(ms);
        }

        @Override
        public int nakshatraAt(long ms) {
            return DayFestivals.this.nakshatraAt(ms);
        }

        private double elongation(long ms) {
            return Angle.normalize360(in.getMoon.applyAsDouble(ms) - in.getSun.applyAsDouble(ms));
        }

        private boolean isBefore(int deg, long ms) {
            return Angle.normalize360(elongation(ms) - deg) > 180;
        }

        @Override
        public long elongationReaches(int deg, long nearMs) {
            Long known = reached.get(deg);
            if (known != null) {
                return known;
            }
            double lead = Angle.normalize360(deg - elongation(nearMs));
            double aheadDays = (lead > 180 ? lead - 360 : lead) / MEAN_ELONGATION_DEG_PER_DAY;
            long lo = (long) Math.floor((nearMs + aheadDays * DAY_MS) / CROSSING_CELL_MS) * CROSSING_CELL_MS;
            for (int i = 0; i < 64 && !isBefore(deg, lo); i++) {
                lo -= CROSSING_CELL_MS;
            }
            for (int i = 0; i < 64 && isBefore(deg, lo + CROSSING_CELL_MS); i++) {
                lo += CROSSING_CELL_MS;
            }
            long hi = lo + CROSSING_CELL_MS;
            while (hi - lo > CROSSING_TOLERANCE_MS) {
                long mid = lo + (hi - lo) / 2;
                if (isBefore(deg, mid)) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            reached.put(deg, hi);
            return hi;
        }

        @Override
        public long localDay(long ms) {
            return Math.floorDiv(Timezones.utcToLocalDisplay(ms, in.offsetMinutes), DAY_MS);
        }
    }
}

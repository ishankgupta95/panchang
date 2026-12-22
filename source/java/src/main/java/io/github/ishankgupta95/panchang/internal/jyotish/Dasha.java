package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.AntarDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.CharaDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.CharaMahaDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.DashaLord;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.MahaDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.NarayanDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.NarayanDirection;
import io.github.ishankgupta95.panchang.types.Jyotish.NarayanMahaDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.PratyantarDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.VimshottariDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.YoginiAntarDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.YoginiDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.YoginiMahaDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.YoginiName;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.NodeType;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class Dasha {
    private Dasha() {
    }

    /** In the order of {@link #DASHA_ORDER}. */
    public static final List<Double> DASHA_YEARS = List.of(7.0, 20.0, 6.0, 10.0, 7.0, 18.0, 16.0, 19.0, 17.0);

    /** The order of {@link DashaLord} too, so a lord's place here is its {@code ordinal()}. */
    public static final List<DashaLord> DASHA_ORDER = List.of(DashaLord.values());

    /** {@link #DASHA_ORDER} three times over. */
    public static final List<DashaLord> NAKSHATRA_LORD =
        IntStream.range(0, 27).mapToObj(i -> DASHA_ORDER.get(i % 9)).toList();

    private static final double MS_PER_YEAR = 365.25 * 24 * 3600 * 1000;

    /** Wraps a finite longitude into [0, 360), so 360 reads as 0 and -0.5 as 359.5; the identity on [0, 360). */
    private static double resolveMoonLongitude(double moonSiderealLon) {
        if (!Double.isFinite(moonSiderealLon)) {
            throw new PanchangException("moonSiderealLon must be a finite number, got " + JsNum.toText(moonSiderealLon),
                PanchangErrorCode.INVALID_INPUT);
        }
        return Angle.normalize360(moonSiderealLon);
    }

    /**
     * The place in the list of the period that is running, 0 when none is.
     *
     * <p>The instant is not held to 1900 to 2100: that bound guards ephemeris accuracy, not table lookup. It is checked
     * here, after the periods are worked out, because the TypeScript refuses it last.
     */
    private static <T> int indexAsOf(long asOf, List<T> periods, Function<T, Instant> start, Function<T, Instant> end) {
        if (JsNum.timeClip(asOf) == JsNum.INVALID_DATE) {
            throw new PanchangException("Invalid asOfDate: Invalid Date", PanchangErrorCode.INVALID_DATE);
        }
        for (int i = 0; i < periods.size(); i++) {
            T period = periods.get(i);
            if (asOf >= start.apply(period).toEpochMilli() && asOf < end.apply(period).toEpochMilli()) {
                return i;
            }
        }
        return 0;
    }

    /** {@code new Date(t)} for an instant known to be a valid one: a fraction is cut off towards zero. */
    private static Instant date(double t) {
        return Instant.ofEpochMilli((long) t);
    }

    /** A mahadasha of a cycle that starts at the Moon's nakshatra, before its lord has a name. */
    private record CyclePeriod(Instant startDate, Instant endDate, double years, List<SubPeriod> subPeriods) {
    }

    /**
     * One mahadasha for each of {@code allYears}, from the lord at {@code first}, whose period is the balance left at
     * birth. The antardashas of each go round the same cycle from its own place in it.
     *
     * <p>Each mahadasha starts at the published end of the one before, a whole millisecond, so the sum is cut at every
     * step and not once at the end. The TypeScript has this loop in three functions, for Vimshottari, Ashtottari and
     * Yogini.
     */
    private static List<CyclePeriod> layOutCycle(
        long birthDate, double elapsedFraction, List<Double> allYears, int first, double totalYears) {
        int count = allYears.size();
        double balanceMs = (1 - elapsedFraction) * allYears.get(first) * MS_PER_YEAR;
        List<CyclePeriod> out = new ArrayList<>(count);
        long cursor = birthDate;
        for (int i = 0; i < count; i++) {
            double years = allYears.get((first + i) % count);
            double fullDurationMs = years * MS_PER_YEAR;
            long start = cursor;
            long end = (long) (cursor + (i == 0 ? balanceMs : fullDurationMs));
            long virtualStart = i == 0 ? (long) (birthDate - (fullDurationMs - balanceMs)) : start;
            double[] lengthsMs = new double[count];
            for (int k = 0; k < count; k++) {
                lengthsMs[k] = (allYears.get((first + i + k) % count) / totalYears) * fullDurationMs;
            }
            out.add(new CyclePeriod(Instant.ofEpochMilli(start), Instant.ofEpochMilli(end), years,
                tileSubPeriods(lengthsMs, virtualStart, start, end)));
            cursor = end;
        }
        return out;
    }

    /** The mahadashas of a cycle of planets that begins with the lord at {@code first} in {@code order}. */
    private static List<MahaDasha> mahaDashas(List<CyclePeriod> cycle, List<DashaLord> order, int first) {
        List<MahaDasha> out = new ArrayList<>(cycle.size());
        for (int i = 0; i < cycle.size(); i++) {
            CyclePeriod period = cycle.get(i);
            int place = first + i;
            out.add(new MahaDasha(order.get(place % order.size()), period.startDate(), period.endDate(), period.years(),
                period.subPeriods().stream()
                    .map(sub -> new AntarDasha(
                        order.get((place + sub.index()) % order.size()), sub.startDate(), sub.endDate()))
                    .toList()));
        }
        return List.copyOf(out);
    }

    private static VimshottariDashaResult planetaryResult(List<MahaDasha> mahaDashas, long asOf) {
        int currentIndex = indexAsOf(asOf, mahaDashas, MahaDasha::startDate, MahaDasha::endDate);
        return new VimshottariDashaResult(mahaDashas.get(currentIndex).lord(), currentIndex, mahaDashas);
    }

    /**
     * Vimshottari Dasha from birth: 9 mahadashas over 120 years, the first being the balance of the birth-nakshatra
     * lord. {@code currentIndex} is as of the instant {@code asOf}.
     *
     * @param moonSiderealLon sidereal Moon longitude at birth in degrees, [0, 360). A finite value outside that range
     *     is wrapped into it; NaN or an infinity gives {@code INVALID_INPUT}.
     */
    public static VimshottariDashaResult computeVimshottariDasha(long birthDate, double moonSiderealLon, long asOf) {
        moonSiderealLon = resolveMoonLongitude(moonSiderealLon);
        Validation.validateDate(birthDate, Years.SUPPORTED);
        int nakIdx = Constants.nakshatraOf(moonSiderealLon);
        double degInNak = moonSiderealLon - nakIdx * Constants.NAKSHATRA_SPAN;
        double elapsedFraction = degInNak / Constants.NAKSHATRA_SPAN;

        int startLordIdx = NAKSHATRA_LORD.get(nakIdx).ordinal();
        List<CyclePeriod> cycle = layOutCycle(birthDate, elapsedFraction, DASHA_YEARS, startLordIdx, 120);
        return planetaryResult(mahaDashas(cycle, DASHA_ORDER, startLordIdx), asOf);
    }

    /** {@link #computeVimshottariDasha} with the sidereal Moon longitude computed from the birth instant. */
    public static VimshottariDashaResult computeVimshottariDashaFromBirth(
        Ephemeris ephemeris, long birthDate, AyanamsaType ayanamsaType, long asOf) {
        double moonSid = Moon.getSiderealMoonLongitude(ephemeris, birthDate, ayanamsaType);
        return computeVimshottariDasha(birthDate, moonSid, asOf);
    }

    /**
     * The 9 pratyantar (third-level) dashas filling an antardasha, cycling from the antardasha lord.
     *
     * <p>The span given is split as if it were a whole antardasha, so the birth antardasha (the first of the first
     * mahadasha, clipped at birth) needs {@link #computeVimshottariPratyantarIn}. {@code INVALID_DATE} for an instant
     * past the range of JavaScript's {@code Date}.
     */
    public static List<PratyantarDasha> computeVimshottariPratyantar(AntarDasha antardasha) {
        long startMs = instantMs(antardasha.startDate());
        long endMs = instantMs(antardasha.endDate());
        return buildPratyantars(antardasha.lord(), endMs - startMs, startMs, startMs, endMs);
    }

    /**
     * The pratyantars of an antardasha of {@code mahaDasha} (only its lord is read): the full antardasha, ending at
     * {@code antardasha.endDate}, is split and those over before {@code antardasha.startDate} dropped, so the birth
     * antardasha's list starts with the pratyantar running at birth. An antardasha within a millisecond of its full
     * length gets exactly {@link #computeVimshottariPratyantar}'s list. {@code INVALID_DATE} for an instant past the
     * range of JavaScript's {@code Date}.
     */
    public static List<PratyantarDasha> computeVimshottariPratyantarIn(MahaDasha mahaDasha, AntarDasha antardasha) {
        long startMs = instantMs(antardasha.startDate());
        long endMs = instantMs(antardasha.endDate());
        double spanMs = endMs - startMs;
        double fullMs = (DASHA_YEARS.get(antardasha.lord().ordinal()) / 120)
            * (DASHA_YEARS.get(mahaDasha.lord().ordinal()) * MS_PER_YEAR);
        double splitMs = fullMs - spanMs > 1 ? fullMs : spanMs;
        return buildPratyantars(antardasha.lord(), splitMs, endMs - splitMs, startMs, endMs);
    }

    /** An {@link Instant} can hold more than a {@code long} of milliseconds, and that is no valid date either. */
    private static long instantMs(Instant instant) {
        long ms;
        try {
            ms = instant.toEpochMilli();
        } catch (ArithmeticException e) {
            ms = Long.MAX_VALUE;
        }
        Validation.validateDate(ms, Years.ANY);
        return ms;
    }

    private static List<PratyantarDasha> buildPratyantars(
        DashaLord lord, double fullMs, double virtualStartMs, long clipStartMs, long endMs) {
        double[] lengthsMs = new double[9];
        for (int i = 0; i < 9; i++) {
            lengthsMs[i] = (DASHA_YEARS.get((lord.ordinal() + i) % 9) / 120) * fullMs;
        }
        return tileSubPeriods(lengthsMs, virtualStartMs, clipStartMs, endMs).stream()
            .map(p -> new PratyantarDasha(
                DASHA_ORDER.get((lord.ordinal() + p.index()) % 9), p.startDate(), p.endDate()))
            .toList();
    }

    /** A part of a period, by its place in the list of lengths it came from. */
    private record SubPeriod(int index, Instant startDate, Instant endDate) {
    }

    /**
     * Lays sub-periods of {@code lengthsMs} end to end from {@code virtualStartMs}, drops those over by
     * {@code clipStartMs}, starts the next there and ends the last exactly at {@code endMs}, so the list tiles its
     * parent. The cursor keeps its fraction; only the published dates are cut to a millisecond.
     */
    private static List<SubPeriod> tileSubPeriods(
        double[] lengthsMs, double virtualStartMs, double clipStartMs, double endMs) {
        List<SubPeriod> out = new ArrayList<>(lengthsMs.length);
        int last = lengthsMs.length - 1;
        double cursor = virtualStartMs;
        for (int i = 0; i <= last; i++) {
            double start = cursor;
            cursor = cursor + lengthsMs[i];
            double end = i == last ? endMs : cursor;
            if (end <= clipStartMs) {
                continue;
            }
            out.add(new SubPeriod(i, date(start < clipStartMs ? clipStartMs : start), date(end)));
        }
        return out;
    }

    /** Satya Acharya's eight-lord sequence (no Ketu). */
    public static final List<DashaLord> ASHTOTTARI_ORDER = List.of(
        DashaLord.SUN, DashaLord.MOON, DashaLord.MARS, DashaLord.MERCURY,
        DashaLord.SATURN, DashaLord.JUPITER, DashaLord.RAHU, DashaLord.VENUS);

    /** In the order of {@link #ASHTOTTARI_ORDER}. */
    public static final List<Double> ASHTOTTARI_YEARS = List.of(6.0, 15.0, 8.0, 17.0, 10.0, 19.0, 12.0, 21.0);

    private static final double ASHTOTTARI_TOTAL_YEARS = 108;

    /**
     * The classical Ardradi allocation: nakshatra indices (0 = Ashwini) per {@link #ASHTOTTARI_ORDER} lord.
     */
    public static final List<List<Integer>> ASHTOTTARI_NAKSHATRA_GROUPS = List.of(
        List.of(5, 6, 7, 8),
        List.of(9, 10, 11),
        List.of(12, 13, 14, 15),
        List.of(16, 17, 18),
        List.of(19, 20, 21),
        List.of(22, 23, 24),
        List.of(25, 26, 0, 1),
        List.of(2, 3, 4));

    /**
     * Ashtottari Dasha from birth: a 108-year, 8-planet cycle prescribed for Krishna Paksha births.
     * {@code currentIndex} is as of the instant {@code asOf}.
     *
     * @param moonSiderealLon sidereal Moon longitude at birth in degrees, [0, 360). A finite value outside that range
     *     is wrapped into it; NaN or an infinity gives {@code INVALID_INPUT}.
     */
    public static VimshottariDashaResult computeAshtottariDasha(long birthDate, double moonSiderealLon, long asOf) {
        moonSiderealLon = resolveMoonLongitude(moonSiderealLon);
        Validation.validateDate(birthDate, Years.SUPPORTED);
        int nakIdx = Constants.nakshatraOf(moonSiderealLon);
        double degInNak = moonSiderealLon - nakIdx * Constants.NAKSHATRA_SPAN;
        double elapsedInNak = degInNak / Constants.NAKSHATRA_SPAN;

        // The groups hold all 27 nakshatras.
        int lordIdx = 0;
        while (!ASHTOTTARI_NAKSHATRA_GROUPS.get(lordIdx).contains(nakIdx)) {
            lordIdx++;
        }
        List<Integer> group = ASHTOTTARI_NAKSHATRA_GROUPS.get(lordIdx);
        int posInGroup = group.indexOf(nakIdx);
        double elapsedInLord = (posInGroup + elapsedInNak) / group.size();

        List<CyclePeriod> cycle =
            layOutCycle(birthDate, elapsedInLord, ASHTOTTARI_YEARS, lordIdx, ASHTOTTARI_TOTAL_YEARS);
        return planetaryResult(mahaDashas(cycle, ASHTOTTARI_ORDER, lordIdx), asOf);
    }

    /** In the order of {@link #YOGINI_ORDER}. */
    public static final List<Double> YOGINI_YEARS = List.of(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0);

    /** The order of {@link YoginiName} too, so a Yogini's place here is its {@code ordinal()}. */
    public static final List<YoginiName> YOGINI_ORDER = List.of(YoginiName.values());

    /** In the order of {@link #YOGINI_ORDER}. */
    public static final List<DashaLord> YOGINI_PLANET = List.of(
        DashaLord.MOON, DashaLord.SUN, DashaLord.JUPITER, DashaLord.MARS,
        DashaLord.MERCURY, DashaLord.SATURN, DashaLord.VENUS, DashaLord.RAHU);

    private static final double YOGINI_TOTAL_YEARS = 36;

    /**
     * Yogini Dasha from birth: a 36-year cycle of eight Yoginis (Sanjay Rath, <i>Yogini Dashas</i>).
     * {@code currentIndex} is as of the instant {@code asOf}.
     *
     * @param moonSiderealLon sidereal Moon longitude at birth in degrees, [0, 360). A finite value outside that range
     *     is wrapped into it; NaN or an infinity gives {@code INVALID_INPUT}.
     */
    public static YoginiDashaResult computeYoginiDasha(long birthDate, double moonSiderealLon, long asOf) {
        moonSiderealLon = resolveMoonLongitude(moonSiderealLon);
        Validation.validateDate(birthDate, Years.SUPPORTED);
        int nakIdx = Constants.nakshatraOf(moonSiderealLon);
        double degInNak = moonSiderealLon - nakIdx * Constants.NAKSHATRA_SPAN;
        double elapsedFraction = degInNak / Constants.NAKSHATRA_SPAN;

        int startYoginiIdx = (nakIdx + 3) % 8;
        List<CyclePeriod> cycle =
            layOutCycle(birthDate, elapsedFraction, YOGINI_YEARS, startYoginiIdx, YOGINI_TOTAL_YEARS);
        List<YoginiMahaDasha> mahaDashas = IntStream.range(0, 8).mapToObj(i -> {
            CyclePeriod period = cycle.get(i);
            int place = startYoginiIdx + i;
            return new YoginiMahaDasha(YOGINI_ORDER.get(place % 8), YOGINI_PLANET.get(place % 8),
                period.startDate(), period.endDate(), period.years(),
                period.subPeriods().stream().map(sub -> yoginiAntarDasha(place, sub)).toList());
        }).toList();

        int currentIndex = indexAsOf(asOf, mahaDashas, YoginiMahaDasha::startDate, YoginiMahaDasha::endDate);
        return new YoginiDashaResult(mahaDashas.get(currentIndex).yogini(), currentIndex, mahaDashas);
    }

    private static YoginiAntarDasha yoginiAntarDasha(int mahaIdx, SubPeriod sub) {
        int place = (mahaIdx + sub.index()) % 8;
        return new YoginiAntarDasha(
            YOGINI_ORDER.get(place), YOGINI_PLANET.get(place), sub.startDate(), sub.endDate());
    }

    /**
     * Per-rashi Chara years, fixed by modality whatever the chart: movable 9, fixed 8, dual 7 (96 in all). Not the
     * Jaimini count (J.S. 1.1.28: signs from the rashi to its lord, less one) of K.N. Rao's Chara or Sanjay Rath's
     * Narayana dasha; {@link #computeNarayanDashaVariable} implements that.
     */
    public static final List<Double> CHARA_RASHI_YEARS =
        List.of(9.0, 8.0, 7.0, 9.0, 8.0, 7.0, 9.0, 8.0, 7.0, 9.0, 8.0, 7.0);

    private static final List<DashaLord> CHARA_RASHI_LORD = List.of(
        DashaLord.MARS, DashaLord.VENUS, DashaLord.MERCURY, DashaLord.MOON, DashaLord.SUN, DashaLord.MERCURY,
        DashaLord.VENUS, DashaLord.MARS, DashaLord.JUPITER, DashaLord.SATURN, DashaLord.SATURN, DashaLord.JUPITER);

    /**
     * Chara (Jaimini) Dasha from birth: twelve rashi periods from the lagna's rashi, always running forward, each
     * lasting its {@link #CHARA_RASHI_YEARS} entry. {@code currentIndex} is as of the instant {@code asOf}.
     *
     * <p>A fixed scheme: the chart only picks the starting rashi. It is not the Chara dasha of K.N. Rao or P.V.R.
     * Narasimha Rao, whose years come from each sign's lord and whose direction depends on the chart.
     */
    public static CharaDashaResult computeCharaDasha(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsa, long asOf) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);

        int startRashi = Lagna.computeLagna(ephemeris, birthDate, location, ayanamsa, Language.EN).rashi().index();

        List<CharaMahaDasha> mahaDashas = new ArrayList<>(12);
        Instant cursor = Instant.ofEpochMilli(birthDate);
        for (int i = 0; i < 12; i++) {
            int rashi = (startRashi + i) % 12;
            double years = CHARA_RASHI_YEARS.get(rashi);
            Instant endDate = date(cursor.toEpochMilli() + years * MS_PER_YEAR);
            mahaDashas.add(new CharaMahaDasha(rashi, CHARA_RASHI_LORD.get(rashi), cursor, endDate, years));
            cursor = endDate;
        }

        int currentIndex = indexAsOf(asOf, mahaDashas, CharaMahaDasha::startDate, CharaMahaDasha::endDate);
        return new CharaDashaResult(currentIndex, mahaDashas.get(currentIndex).rashi(), List.copyOf(mahaDashas));
    }

    /** Vishama-pada rashis (first navamsa in a movable sign), whose cycle runs forward from lagna. */
    public static final List<Integer> VISHAMA_PADA_RASHIS = List.of(0, 1, 2, 6, 7, 8);

    /** Sama-pada (even-padi) rashis, whose cycle runs backward from lagna. */
    public static final List<Integer> SAMA_PADA_RASHIS = List.of(3, 4, 5, 9, 10, 11);

    /**
     * Narayan-style Jaimini Dasha: a Chara skeleton run in the direction set by the lagna's pada parity, each rashi
     * taking its fixed {@link #CHARA_RASHI_YEARS} entry. {@code currentIndex} is as of the instant {@code asOf}.
     */
    public static NarayanDashaResult computeNarayanDasha(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsa, long asOf) {
        return narayanDasha(ephemeris, birthDate, location, ayanamsa, false, asOf);
    }

    /**
     * {@link #computeNarayanDasha} by Sanjay Rath's sign-to-lord-distance rules instead of the fixed years (a lord in
     * its own rashi gives 12): what the TypeScript does for {@code { duration: 'variable' }}.
     */
    public static NarayanDashaResult computeNarayanDashaVariable(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsa, long asOf) {
        return narayanDasha(ephemeris, birthDate, location, ayanamsa, true, asOf);
    }

    private static NarayanDashaResult narayanDasha(Ephemeris ephemeris, long birthDate, GeoLocation location,
        AyanamsaType ayanamsa, boolean variable, long asOf) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);

        int startingRashi = Lagna.computeLagna(ephemeris, birthDate, location, ayanamsa, Language.EN).rashi().index();
        NarayanDirection direction =
            VISHAMA_PADA_RASHIS.contains(startingRashi) ? NarayanDirection.FORWARD : NarayanDirection.BACKWARD;

        List<Double> yearsOf = variable ? variableDurations(ephemeris, birthDate, ayanamsa) : CHARA_RASHI_YEARS;

        List<NarayanMahaDasha> mahaDashas = new ArrayList<>(12);
        Instant cursor = Instant.ofEpochMilli(birthDate);
        for (int i = 0; i < 12; i++) {
            int rashi = switch (direction) {
                case FORWARD -> (startingRashi + i) % 12;
                case BACKWARD -> (startingRashi - i + 12) % 12;
            };
            double years = yearsOf.get(rashi);
            Instant endDate = date(cursor.toEpochMilli() + years * MS_PER_YEAR);
            mahaDashas.add(new NarayanMahaDasha(rashi, CHARA_RASHI_LORD.get(rashi), cursor, endDate, years));
            cursor = endDate;
        }

        int currentIndex = indexAsOf(asOf, mahaDashas, NarayanMahaDasha::startDate, NarayanMahaDasha::endDate);
        return new NarayanDashaResult(
            direction, startingRashi, currentIndex, mahaDashas.get(currentIndex).rashi(), List.copyOf(mahaDashas));
    }

    /**
     * In the order of {@link GrahaName}. Manteswara convention (Sanjay Rath, Phalita Dasa): Rahu exalted in Gemini, not
     * Taurus as in {@link Dignity}.
     */
    private static final int[] NARAYAN_EXALTATION_RASHI = {0, 1, 9, 5, 3, 11, 6, 2, 8};
    private static final int[] NARAYAN_DEBILITATION_RASHI = {6, 7, 3, 11, 9, 5, 0, 8, 2};

    private static final List<GrahaName> RASHI_PRIMARY_LORD = List.of(
        GrahaName.MARS, GrahaName.VENUS, GrahaName.MERCURY, GrahaName.MOON, GrahaName.SUN, GrahaName.MERCURY,
        GrahaName.VENUS, GrahaName.MARS, GrahaName.JUPITER, GrahaName.SATURN, GrahaName.SATURN, GrahaName.JUPITER);

    /** Rasi Drishti (Sanjay Rath, <i>Narayana Dasa</i> Table 4): each sign aspects exactly 3 others. */
    private static boolean rasiDrishti(int aspectingRashi, int targetRashi) {
        if (aspectingRashi == targetRashi) {
            return false;
        }
        if ((aspectingRashi + 1) % 12 == targetRashi || (targetRashi + 1) % 12 == aspectingRashi) {
            return false;
        }
        // Modality per rashi: 0 = movable, 1 = fixed, 2 = dual.
        return switch (aspectingRashi % 3) {
            case 2 -> targetRashi % 3 == 2;
            case 0 -> targetRashi % 3 == 1;
            default -> targetRashi % 3 == 0;
        };
    }

    private static int inclusiveSignCount(int src, int dst, boolean anti) {
        return anti ? ((src - dst + 12) % 12) + 1 : ((dst - src + 12) % 12) + 1;
    }

    /** {@code planetRashi} is the rashi each graha is in, in the order of {@link GrahaName}, here and below. */
    private static int planetsInRashi(int[] planetRashi, int rashi) {
        return (int) IntStream.of(planetRashi).filter(r -> r == rashi).count();
    }

    /**
     * Mercury, Jupiter and the rashi's own lord, those that aspect the rashi. One that is the lord too counts twice.
     */
    private static int countMjlAspectFactors(int rashi, int[] planetRashi) {
        return (int) Stream.of(GrahaName.MERCURY, GrahaName.JUPITER, RASHI_PRIMARY_LORD.get(rashi))
            .filter(planet -> rasiDrishti(planetRashi[planet.ordinal()], rashi))
            .count();
    }

    /** Whether {@code rashiB} is the stronger; on a tie {@code rashiA} is taken. */
    private static boolean secondIsStronger(int rashiA, int rashiB, int[] planetRashi) {
        int byPlanets = Integer.compare(planetsInRashi(planetRashi, rashiB), planetsInRashi(planetRashi, rashiA));
        if (byPlanets != 0) {
            return byPlanets > 0;
        }
        return countMjlAspectFactors(rashiB, planetRashi) > countMjlAspectFactors(rashiA, planetRashi);
    }

    /** Sanjay Rath's variable-duration rules (<i>Narayana Dasa</i>): the years of each rashi. */
    private static List<Double> variableDurations(Ephemeris ephemeris, long birthDate, AyanamsaType ayanamsa) {
        double[] longitudes = Planets.siderealGrahaLongitudes(ephemeris, birthDate, ayanamsa, NodeType.MEAN);
        int[] planetRashi = new int[9];
        for (int i = 0; i < 9; i++) {
            planetRashi[i] = (int) Math.floor(longitudes[i] / 30);
        }
        return IntStream.range(0, 12).mapToObj(rashi -> (double) durationFor(rashi, planetRashi)).toList();
    }

    private static int durationFor(int rashi, int[] planetRashi) {
        if (rashi == 7 || rashi == 10) {
            GrahaName lordA = rashi == 7 ? GrahaName.MARS : GrahaName.SATURN;
            GrahaName lordB = rashi == 7 ? GrahaName.KETU : GrahaName.RAHU;
            int ra = planetRashi[lordA.ordinal()];
            int rb = planetRashi[lordB.ordinal()];

            if (ra == rashi && rb == rashi) {
                return 12;
            }
            boolean takesB;
            if (ra == rb) {
                takesB = false;
            } else if (ra == rashi) {
                takesB = true;
            } else if (rb == rashi) {
                takesB = false;
            } else {
                takesB = secondIsStronger(ra, rb, planetRashi);
            }
            return takesB ? baseAndAdjust(rashi, lordB, rb) : baseAndAdjust(rashi, lordA, ra);
        }

        GrahaName lord = RASHI_PRIMARY_LORD.get(rashi);
        return baseAndAdjust(rashi, lord, planetRashi[lord.ordinal()]);
    }

    /**
     * Rule 2 counts a lord in the rashi itself round the whole zodiac, 13 - 1 = 12; Rule 3(b) caps exalted Mercury in
     * Virgo at 12. The floor is never crossed: the least is 0, Jupiter debilitated in Capricorn for Sagittarius.
     */
    private static int baseAndAdjust(int rashi, GrahaName lord, int lordRashi) {
        boolean anti = !VISHAMA_PADA_RASHIS.contains(rashi);
        int years = lordRashi == rashi ? 12 : inclusiveSignCount(rashi, lordRashi, anti) - 1;
        if (NARAYAN_EXALTATION_RASHI[lord.ordinal()] == lordRashi) {
            years += 1;
        } else if (NARAYAN_DEBILITATION_RASHI[lord.ordinal()] == lordRashi) {
            years -= 1;
        }
        return Math.min(12, Math.max(0, years));
    }
}

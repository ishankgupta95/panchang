package io.github.ishankgupta95.panchang;

import static java.util.Objects.requireNonNull;

import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.astronomy.MoonPhase;
import io.github.ishankgupta95.panchang.internal.astronomy.Moonrise;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.calendar.BuildEclipsesTable;
import io.github.ishankgupta95.panchang.internal.calendar.BuildFestivalsTable;
import io.github.ishankgupta95.panchang.internal.calendar.BuildMoonPhasesTable;
import io.github.ishankgupta95.panchang.internal.calendar.Convert;
import io.github.ishankgupta95.panchang.internal.calendar.Yearly;
import io.github.ishankgupta95.panchang.internal.core.Samvat;
import io.github.ishankgupta95.panchang.internal.jyotish.Bhava;
import io.github.ishankgupta95.panchang.internal.jyotish.Charts;
import io.github.ishankgupta95.panchang.internal.jyotish.Dasha;
import io.github.ishankgupta95.panchang.internal.jyotish.Divisionals;
import io.github.ishankgupta95.panchang.internal.jyotish.KpSubLord;
import io.github.ishankgupta95.panchang.internal.jyotish.Lagna;
import io.github.ishankgupta95.panchang.internal.jyotish.Planets;
import io.github.ishankgupta95.panchang.internal.jyotish.Prashna;
import io.github.ishankgupta95.panchang.internal.jyotish.SadeSati;
import io.github.ishankgupta95.panchang.internal.jyotish.Shadbala;
import io.github.ishankgupta95.panchang.internal.jyotish.TithiPravesha;
import io.github.ishankgupta95.panchang.internal.jyotish.Upagrahas;
import io.github.ishankgupta95.panchang.internal.jyotish.Varshaphala;
import io.github.ishankgupta95.panchang.internal.muhurta.BuildMuhurtaTable;
import io.github.ishankgupta95.panchang.internal.muhurta.Engine;
import io.github.ishankgupta95.panchang.internal.utils.Cancel;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Calendar.BuildEclipsesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildMoonPhasesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.ConvertOptions;
import io.github.ishankgupta95.panchang.types.Calendar.FestivalDay;
import io.github.ishankgupta95.panchang.types.Calendar.HinduCalendarCoords;
import io.github.ishankgupta95.panchang.types.Calendar.HinduDateCoords;
import io.github.ishankgupta95.panchang.types.Calendar.SankrantiEvent;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipsesFile;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseEvent;
import io.github.ishankgupta95.panchang.types.Elements.SamvatInfo;
import io.github.ishankgupta95.panchang.types.Elements.SyzygyLongitudes;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalsFile;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish;
import io.github.ishankgupta95.panchang.types.Jyotish.BhavaBalaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.BhavaChart;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.CharaDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.Divisional;
import io.github.ishankgupta95.panchang.types.Jyotish.DivisionalChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.KpCuspalSubLords;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.NarayanDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetShadbala;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetaryPositions;
import io.github.ishankgupta95.panchang.types.Jyotish.SadeSatiInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.SripatiLagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.TithiPraveshaChart;
import io.github.ishankgupta95.panchang.types.Jyotish.VarshaphalaChart;
import io.github.ishankgupta95.panchang.types.Jyotish.VimshottariDashaResult;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhasesFile;
import io.github.ishankgupta95.panchang.types.Muhurta.BuildMuhurtaTableOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaDay;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScore;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFile;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.InstantPanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.NodeType;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import io.github.ishankgupta95.panchang.types.Results.InstantPanchangResult;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;

/**
 * Where the calculations are made. It keeps what several of them need, such as the Moon's path over a month, so days
 * near each other are faster on one session than on one each. What it keeps never changes a result, and it stops
 * growing at a few megabytes.
 *
 * <p>Threads can share one: it needs no lock around it.
 *
 * <p>What cannot be answered throws a {@link PanchangException}, which has a code. An argument may be null only where
 * its description says so.
 *
 * <p>{@link Panchang} has the functions that need no session, and {@link Tables} reads table files.
 */
public final class Session {
    private final Ephemeris ephemeris;
    private final Zones zones;
    private final BooleanSupplier shouldStop;

    /** With the time zones of the JDK. */
    public Session() {
        this(new Ephemeris(), Zones.system(), Cancel.NEVER);
    }

    private Session(Ephemeris ephemeris, Zones zones, BooleanSupplier shouldStop) {
        this.ephemeris = ephemeris;
        this.zones = zones;
        this.shouldStop = shouldStop;
    }

    /**
     * The same session, whose long calls end with {@code CANCELLED} once {@code shouldStop} is true. It shares what
     * this one keeps, and this one is not changed. To stop with the thread:
     *
     * <pre>{@code
     * Session guarded = session.stoppingWhen(Thread.currentThread()::isInterrupted);
     * }</pre>
     *
     * @param shouldStop asked before each civil day and each eclipse of a listing, a muhurta search or a table, so it
     *     must be quick. The Moon's phases, and every call for a single day or chart, take too little time to ask
     * @return a session that can be stopped
     */
    public Session stoppingWhen(BooleanSupplier shouldStop) {
        return new Session(ephemeris, zones, requireNonNull(shouldStop, "shouldStop"));
    }

    /**
     * The full Hindu Panchang for one local sunrise → next sunrise day. {@code date} is any instant in the local
     * calendar day wanted; the time is ignored.
     *
     * <p>Null when the Hindu day cannot be formed: the local calendar day holds no sunrise (polar night or polar day,
     * including the day each ends, or a fixed offset far from the location's solar time), or no sunset and next sunrise
     * follow within two days (the last day before polar night or polar day).
     *
     * @param date the day wanted, as any instant in it
     * @param location the place
     * @param options the options
     * @return the day, or null
     */
    public DailyPanchangResult dailyPanchang(Instant date, GeoLocation location, PanchangOptions options) {
        return io.github.ishankgupta95.panchang.internal.core.Panchang.getDailyPanchang(
            ephemeris, zones, Edge.ms(date, "date"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * The Panchang elements active at a single instant, not over a sunrise-to-sunrise day.
     *
     * <p>Null when the last sunrise at or before the instant, which gives the vara, cannot be settled: none falls in
     * the 26 h before it, or the last one is not followed by another within two days (polar night or polar day).
     *
     * @param date the instant
     * @param location the place
     * @param options the options
     * @return the elements, or null
     */
    public InstantPanchangResult instantPanchang(Instant date, GeoLocation location, InstantPanchangOptions options) {
        return io.github.ishankgupta95.panchang.internal.core.Panchang.getInstantPanchang(
            ephemeris, Edge.ms(date, "date"), requireNonNull(location, "location"), requireNonNull(options, "options"));
    }

    /**
     * Geocentric sidereal positions for all 9 grahas. {@code INVALID_DATE} past the range of JavaScript's {@code Date}.
     *
     * <p>{@code nakshatraName} and {@code rashiName} give the names in the result from an index, 0 = Ashwini and 0 =
     * Mesha. Without them a name is the index as text; the charts have names in the language of their options.
     *
     * @param at the instant
     * @param ayanamsa the ayanamsa to go by
     * @param nakshatraName gives the name of a nakshatra from its index; null for the index as text
     * @param rashiName gives the name of a rashi from its index; null for the index as text
     * @param nodeType the mean or the true node
     * @return the result
     */
    public PlanetaryPositions planetaryPositions(
        Instant at, AyanamsaType ayanamsa, IntFunction<String> nakshatraName, IntFunction<String> rashiName,
        NodeType nodeType) {
        return Planets.computePlanetaryPositions(
            ephemeris, Edge.ms(at, "at"), requireNonNull(ayanamsa, "ayanamsa"),
            nakshatraName == null ? Integer::toString : nakshatraName,
            rashiName == null ? Integer::toString : rashiName, requireNonNull(nodeType, "nodeType"));
    }

    /**
     * Natal D1 (Rashi) chart: sidereal lagna, bhava cusps, 9 grahas. Whole-sign houses by default.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param options the options
     * @return the chart
     */
    public BirthChart rashiChart(Instant birth, GeoLocation location, BirthChartOptions options) {
        return Charts.computeRashiChart(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * D9 (Navamsa) chart: nine 3°20' arcs per rashi, whole-sign houses from the navamsa lagna.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param options the options
     * @return the chart
     */
    public DivisionalChart navamsa(Instant birth, GeoLocation location, BirthChartOptions options) {
        return Charts.computeNavamsa(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * A divisional (varga) chart per the BPHS Ch. 6 rules, whole-sign anchored to its own divisional lagna.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param divisional which varga
     * @param options the options
     * @return the chart
     */
    public DivisionalChart divisionalChart(
        Instant birth, GeoLocation location, Divisional divisional, BirthChartOptions options) {
        return Divisionals.computeDivisionalChart(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(divisional, "divisional"), requireNonNull(options, "options"));
    }

    /**
     * The 12 house cusps (bhavas): whole-sign (default), equal, Placidus.
     *
     * <p>{@code CIRCUMPOLAR} when a Placidus intermediate cusp is circumpolar and {@code PLACIDUS_DIVERGED} when its
     * iteration does not settle; both happen only beyond the polar circles (|φ| > 90° - ε, about 66.56°), where
     * whole-sign and equal still work.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param options the options
     * @return the chart
     */
    public BhavaChart bhava(Instant birth, GeoLocation location, BirthChartOptions options) {
        return Bhava.computeBhava(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * Prashna (horary) chart for the moment a question is asked, with KP defaults ({@code PLACIDUS_KP} houses,
     * {@code KRISHNAMURTI} ayanamsa) that {@code options} can override.
     *
     * @param question the moment the question is asked
     * @param location the place
     * @param options the options
     * @return the chart
     */
    public BirthChart prashnaChart(Instant question, GeoLocation location, BirthChartOptions options) {
        return Prashna.computePrashnaChart(
            ephemeris, Edge.ms(question, "question"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * KP cuspal sub-lords for the 12 Placidus-KP cusps; the house system is forced to {@code PLACIDUS_KP} over any
     * caller value, and the ayanamsa defaults to {@code KRISHNAMURTI}.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param options the options
     * @return the result
     */
    public KpCuspalSubLords kpCuspalSubLords(Instant birth, GeoLocation location, BirthChartOptions options) {
        return KpSubLord.computeKpCuspalSubLords(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * Lagna (ascendant): the sidereal ecliptic longitude rising on the eastern horizon. Meeus, <i>Astronomical
     * Algorithms</i> 2nd ed. eq. 13.6, less ayanamsa.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param lang the language of the names
     * @return the lagna
     */
    public LagnaInfo lagna(Instant birth, GeoLocation location, AyanamsaType ayanamsa, Language lang) {
        return Lagna.computeLagna(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), requireNonNull(lang, "lang"));
    }

    /**
     * Hora Lagna: 30 deg/hour (one rashi per hour) from sunrise, BPHS Ch. 4.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param lang the language of the names
     * @return the lagna
     */
    public LagnaInfo horaLagna(Instant birth, GeoLocation location, AyanamsaType ayanamsa, Language lang) {
        return Lagna.computeHoraLagna(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), requireNonNull(lang, "lang"));
    }

    /**
     * Ghati Lagna: one rashi per ghatika (24 min) from sunrise, 75 deg/hour.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param lang the language of the names
     * @return the lagna
     */
    public LagnaInfo ghatiLagna(Instant birth, GeoLocation location, AyanamsaType ayanamsa, Language lang) {
        return Lagna.computeGhatiLagna(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), requireNonNull(lang, "lang"));
    }

    /**
     * Bhava Lagna: one rashi per 5 ghatikas (2 h) from sunrise, 15 deg/hour.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param lang the language of the names
     * @return the lagna
     */
    public LagnaInfo bhavaLagna(Instant birth, GeoLocation location, AyanamsaType ayanamsa, Language lang) {
        return Lagna.computeBhavaLagna(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), requireNonNull(lang, "lang"));
    }

    /**
     * Sripati Lagna: cusp 1 of the Sripati Paddhati, which trisects each of the four ASC/IC/DSC/MC quadrants into the
     * 12 bhava madhyas (BPHS Ch. 5). This is the lagna itself; {@link #sripatiLagnaWithCusps} gives the 12 as well.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param lang the language of the names
     * @return the lagna
     */
    public LagnaInfo sripatiLagna(Instant birth, GeoLocation location, AyanamsaType ayanamsa, Language lang) {
        return Lagna.computeSripatiLagna(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), requireNonNull(lang, "lang"));
    }

    /**
     * {@link #sripatiLagna} and the 12 bhava madhyas.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param lang the language of the names
     * @return the lagna
     */
    public SripatiLagnaInfo sripatiLagnaWithCusps(
        Instant birth, GeoLocation location, AyanamsaType ayanamsa, Language lang) {
        return Lagna.computeSripatiLagnaWithCusps(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), requireNonNull(lang, "lang"));
    }

    /**
     * The seven Upagrahas: Gulika is the ascendant at the <i>start</i> of Saturn's one-eighth day or night segment,
     * Mandi at its <i>midpoint</i>, the other five fixed offsets from the sidereal Sun.
     *
     * <p>Houses are whole-sign from the natal lagna whatever {@code options.houseSystem()} says. {@code NO_SUNRISE} or
     * {@code NO_SUNSET} where the Sun does not rise or set.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param options the options
     * @return the result
     */
    public Jyotish.Upagrahas upagrahas(Instant birth, GeoLocation location, BirthChartOptions options) {
        return Upagrahas.computeUpagrahas(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * Shadbala: six-fold strength of the seven visible grahas, in Virupas (60 V = 1 Rupa), per BPHS Ch. 27.
     * {@code NO_SUNRISE} or {@code NO_SUNSET} where the Sun does not rise or set.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param options the options
     * @return the result
     */
    public Map<GrahaName, PlanetShadbala> shadbala(Instant birth, GeoLocation location, BirthChartOptions options) {
        return Shadbala.computeShadbala(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * Bhava Bala, the per-house strength in Virupas, BPHS Ch. 27: Bhavadhipati + Bhava Dik + Bhava Drik + Bhavasthana.
     * Errors as in {@link #shadbala}.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param options the options
     * @return the result
     */
    public BhavaBalaResult bhavaBala(Instant birth, GeoLocation location, BirthChartOptions options) {
        return Shadbala.computeBhavaBala(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * {@link Panchang#vimshottariDasha} with the sidereal Moon longitude computed from the birth instant.
     *
     * @param birth the instant of birth
     * @param ayanamsa the ayanamsa to go by
     * @param asOf the instant {@code currentIndex} is for, such as {@code Instant.now()}
     * @return the periods
     */
    public VimshottariDashaResult vimshottariDashaFromBirth(Instant birth, AyanamsaType ayanamsa, Instant asOf) {
        return Dasha.computeVimshottariDashaFromBirth(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(ayanamsa, "ayanamsa"), Edge.ms(asOf, "asOf"));
    }

    /**
     * Chara (Jaimini) Dasha from birth: twelve rashi periods from the lagna's rashi, always running forward, each
     * lasting its {@link Panchang#CHARA_RASHI_YEARS} entry. {@code currentIndex} is as of {@code asOf}.
     *
     * <p>A fixed scheme: the chart only picks the starting rashi. It is not the Chara dasha of K.N. Rao or P.V.R.
     * Narasimha Rao, whose years come from each sign's lord and whose direction depends on the chart.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param asOf the instant {@code currentIndex} is for, such as {@code Instant.now()}
     * @return the periods
     */
    public CharaDashaResult charaDasha(Instant birth, GeoLocation location, AyanamsaType ayanamsa, Instant asOf) {
        return Dasha.computeCharaDasha(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), Edge.ms(asOf, "asOf"));
    }

    /**
     * Narayan-style Jaimini Dasha: a Chara skeleton run in the direction set by the lagna's pada parity, each rashi
     * taking its fixed {@link Panchang#CHARA_RASHI_YEARS} entry. {@code currentIndex} is as of {@code asOf}.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param asOf the instant {@code currentIndex} is for, such as {@code Instant.now()}
     * @return the periods
     */
    public NarayanDashaResult narayanDasha(Instant birth, GeoLocation location, AyanamsaType ayanamsa, Instant asOf) {
        return Dasha.computeNarayanDasha(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), Edge.ms(asOf, "asOf"));
    }

    /**
     * {@link #narayanDasha} by Sanjay Rath's sign-to-lord-distance rules instead of the fixed years. A lord in its own
     * rashi gives 12.
     *
     * @param birth the instant of birth
     * @param location the place
     * @param ayanamsa the ayanamsa to go by
     * @param asOf the instant {@code currentIndex} is for, such as {@code Instant.now()}
     * @return the periods
     */
    public NarayanDashaResult narayanDashaVariable(
        Instant birth, GeoLocation location, AyanamsaType ayanamsa, Instant asOf) {
        return Dasha.computeNarayanDashaVariable(
            ephemeris, Edge.ms(birth, "birth"), requireNonNull(location, "location"),
            requireNonNull(ayanamsa, "ayanamsa"), Edge.ms(asOf, "asOf"));
    }

    /**
     * Sade Sati status at {@code asOf}: active while Saturn transits {M−1, M, M+1} for the natal Moon rashi M
     * ({@code natalMoonRashi}, 0..11), to ±7-day precision.
     *
     * @param natalMoonRashi the rashi of the natal Moon, 0 = Mesha … 11 = Meena
     * @param asOf the instant to look at, such as {@code Instant.now()}
     * @param ayanamsa the ayanamsa to go by
     * @return the result
     */
    public SadeSatiInfo sadeSati(int natalMoonRashi, Instant asOf, AyanamsaType ayanamsa) {
        return SadeSati.computeSadeSati(
            ephemeris, natalMoonRashi, Edge.ms(asOf, "asOf"), requireNonNull(ayanamsa, "ayanamsa"));
    }

    /**
     * Varshaphala (Tajik annual horoscope) for one solar-return year: varsha lagna, Muntha, year lord and the 27 Sahams
     * of Neelakantha's <i>Tajika Neelakanthi</i>. {@code INVALID_DATE} for a solar return after 2100, and
     * {@code NO_SUNRISE} or {@code NO_SUNSET} where the Sun does not rise or set.
     *
     * @param birth the instant of birth
     * @param yearAge 1-indexed solar-return year; must be a positive integer
     * @param location Location for the varsha cusps, natal by classical convention
     * @param options the options
     * @return the chart
     */
    public VarshaphalaChart varshaphala(Instant birth, int yearAge, GeoLocation location, BirthChartOptions options) {
        return Varshaphala.computeVarshaphala(
            ephemeris, Edge.ms(birth, "birth"), yearAge, requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * Tithi-Pravesha chart for the native's {@code yearAge}-th annual cycle. {@code INVALID_DATE} for one after 2100.
     *
     * @param birth the instant of birth
     * @param yearAge 1-indexed annual cycle (1 = first tithi-pravesha)
     * @param location the place
     * @param options the options
     * @return the chart
     */
    public TithiPraveshaChart tithiPravesha(
        Instant birth, int yearAge, GeoLocation location, BirthChartOptions options) {
        return TithiPravesha.computeTithiPravesha(
            ephemeris, Edge.ms(birth, "birth"), yearAge, requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * First sunrise at or after {@code searchFrom}; {@code NO_SUNRISE} when none comes within {@code limitDays}, under
     * midnight sun or in polar night. 2 days are enough anywhere the Sun rises daily. A search that would reach 2^52 ms
     * from 1970 gives {@code INVALID_DATE}.
     *
     * @param searchFrom where the search starts
     * @param location the place
     * @param limitDays how many days to look ahead
     * @return when the Sun rises
     */
    public Instant sunrise(Instant searchFrom, GeoLocation location, double limitDays) {
        return Instant.ofEpochMilli(Sunrise.computeSunrise(
            ephemeris, Edge.ms(searchFrom, "searchFrom"), requireNonNull(location, "location"), limitDays));
    }

    /**
     * First sunset at or after {@code searchFrom}; {@code NO_SUNSET} when none comes within {@code limitDays}, under
     * midnight sun or in polar night. 2 days are enough anywhere the Sun sets daily. A search that would reach 2^52 ms
     * from 1970 gives {@code INVALID_DATE}.
     *
     * @param searchFrom where the search starts
     * @param location the place
     * @param limitDays how many days to look ahead
     * @return when the Sun sets
     */
    public Instant sunset(Instant searchFrom, GeoLocation location, double limitDays) {
        return Instant.ofEpochMilli(Sunrise.computeSunset(
            ephemeris, Edge.ms(searchFrom, "searchFrom"), requireNonNull(location, "location"), limitDays));
    }

    /**
     * First moonrise at or after {@code searchFrom}, or null if none comes within {@code limitDays}. Some days have
     * none, so look at least 2 days ahead. A search that would reach 2^52 ms from 1970 gives {@code INVALID_DATE}.
     *
     * @param searchFrom where the search starts
     * @param location the place
     * @param limitDays how many days to look ahead
     * @return when the Moon rises, or null
     */
    public Instant moonrise(Instant searchFrom, GeoLocation location, double limitDays) {
        return Edge.instant(Moonrise.getMoonrise(
            ephemeris, Edge.ms(searchFrom, "searchFrom"), requireNonNull(location, "location"), limitDays));
    }

    /**
     * First moonset at or after {@code searchFrom}, or null if none comes within {@code limitDays}. Some days have
     * none, so look at least 2 days ahead. A search that would reach 2^52 ms from 1970 gives {@code INVALID_DATE}.
     *
     * @param searchFrom where the search starts
     * @param location the place
     * @param limitDays how many days to look ahead
     * @return when the Moon sets, or null
     */
    public Instant moonset(Instant searchFrom, GeoLocation location, double limitDays) {
        return Edge.instant(Moonrise.getMoonset(
            ephemeris, Edge.ms(searchFrom, "searchFrom"), requireNonNull(location, "location"), limitDays));
    }

    /**
     * Sidereal longitude of the Sun at a UTC instant, degrees in [0, 360). {@code INVALID_DATE} past the range of
     * JavaScript's {@code Date}.
     *
     * @param at the instant
     * @param ayanamsa the ayanamsa to go by
     * @return degrees, from 0 up to 360
     */
    public double siderealSunLongitude(Instant at, AyanamsaType ayanamsa) {
        return Sun.getSiderealSunLongitude(ephemeris, Edge.ms(at, "at"), requireNonNull(ayanamsa, "ayanamsa"));
    }

    /**
     * Sidereal longitude of the Moon at a UTC instant, degrees in [0, 360). {@code INVALID_DATE} past the range of
     * JavaScript's {@code Date}.
     *
     * @param at the instant
     * @param ayanamsa the ayanamsa to go by
     * @return degrees, from 0 up to 360
     */
    public double siderealMoonLongitude(Instant at, AyanamsaType ayanamsa) {
        return Moon.getSiderealMoonLongitude(ephemeris, Edge.ms(at, "at"), requireNonNull(ayanamsa, "ayanamsa"));
    }

    /**
     * Every lunar-phase event whose instant falls within {@code [start, end]} inclusive, ascending.
     *
     * @param start the first instant of the range
     * @param end the last instant of the range, included
     * @return the phases, in order of time
     */
    public List<MoonPhaseEvent> moonPhasesInRange(Instant start, Instant end) {
        return MoonPhase.computeMoonPhasesInRange(ephemeris, Edge.ms(start, "start"), Edge.ms(end, "end"));
    }

    /**
     * Every principal phase whose instant falls in local calendar year {@code year}, each boundary at its own offset.
     *
     * @param year the Gregorian year
     * @param timezone the time zone whose year it is
     * @return the phases, in order of time
     */
    public List<MoonPhaseEvent> moonPhasesForYear(int year, Timezone timezone) {
        return MoonPhase.computeMoonPhasesForYear(ephemeris, year, requireNonNull(timezone, "timezone"), zones);
    }

    /**
     * Next solar eclipse whose local partial phase begins within {@code withinDays} days after {@code from} with the
     * Sun above the horizon at first or last contact from {@code location}, or null; one entirely below the horizon is
     * skipped, not flagged.
     *
     * @param from where the search starts
     * @param location the place
     * @param withinDays how many days to look ahead
     * @param lang the language of the names
     * @return the eclipse, or null
     */
    public EclipseInfo upcomingSolarEclipse(Instant from, GeoLocation location, double withinDays, Language lang) {
        return Eclipse.getUpcomingSolarEclipse(
            ephemeris, Edge.ms(from, "from"), requireNonNull(location, "location"), withinDays,
            requireNonNull(lang, "lang"));
    }

    /**
     * Next lunar eclipse whose penumbral phase begins within {@code withinDays} days after {@code from}, or null.
     *
     * @param from where the search starts
     * @param location only sets {@code visibleFromLocation}; never filters the result
     * @param withinDays how many days to look ahead
     * @param lang the language of the names
     * @return the eclipse, or null
     */
    public EclipseInfo upcomingLunarEclipse(Instant from, GeoLocation location, double withinDays, Language lang) {
        return Eclipse.getUpcomingLunarEclipse(
            ephemeris, Edge.ms(from, "from"), requireNonNull(location, "location"), withinDays,
            requireNonNull(lang, "lang"));
    }

    /**
     * The next {@code count} eclipses after {@code from}, solar and lunar merged by peak. Only {@code from} is checked
     * against 1900..2100: the walk is not clipped at 2100 and runs until it has {@code count} eclipses.
     *
     * @param from where the search starts
     * @param location the place
     * @param count how many
     * @return the eclipses
     */
    public List<EclipseInfo> upcomingEclipses(Instant from, GeoLocation location, int count) {
        return Yearly.getUpcomingEclipses(
            ephemeris, Edge.ms(from, "from"), requireNonNull(location, "location"), count, shouldStop);
    }

    /**
     * The eclipse of the Hindu day {@code [sunrise, nextSunrise)}, or null: a lunar eclipse whose peak falls in the
     * day, or a solar eclipse first seen in it (at its peak, else at first contact, else at last contact, whichever
     * first has the Sun up), so one in progress at sunrise belongs to that sunrise's day. A syzygy shortly before
     * sunrise is searched from 12 h earlier, since its eclipse can still peak, or first be seen, after sunrise.
     *
     * @param sunrise sunrise of the day
     * @param nextSunrise sunrise of the next day
     * @param location the place
     * @param lang the language of the names
     * @param longitudes the longitudes to go by; null to calculate them
     * @return the eclipse, or null
     */
    public EclipseInfo eclipseDuringDay(
        Instant sunrise, Instant nextSunrise, GeoLocation location, Language lang, SyzygyLongitudes longitudes) {
        long from = Edge.ms(sunrise, "sunrise");
        long to = Edge.ms(nextSunrise, "nextSunrise");
        requireNonNull(location, "location");
        requireNonNull(lang, "lang");
        return longitudes == null
            ? Eclipse.getEclipseDuringDay(ephemeris, from, to, location, lang)
            : Eclipse.getEclipseDuringDay(ephemeris, from, to, location, lang, Edge.ofMs(longitudes));
    }

    /**
     * Whether an eclipse is observable from {@code location} during <i>any</i> phase, not only at peak as
     * {@link EclipseInfo#visibleFromLocation} reports.
     *
     * @param eclipse an eclipse one of the searches found
     * @param location the place
     * @return whether any phase can be seen
     */
    public boolean isEclipseVisibleAnyPhase(EclipseInfo eclipse, GeoLocation location) {
        return Eclipse.isEclipseVisibleAnyPhase(
            ephemeris, requireNonNull(eclipse, "eclipse"), requireNonNull(location, "location"));
    }

    /**
     * Every eclipse peaking in a range, sorted by {@code peak}; solar ones are location-filtered.
     *
     * @param start the first instant of the range
     * @param end the last instant of the range, included
     * @param location the place
     * @return the eclipses
     */
    public List<EclipseInfo> eclipsesInRange(Instant start, Instant end, GeoLocation location) {
        return Yearly.computeEclipsesInRange(
            ephemeris, Edge.ms(start, "start"), Edge.ms(end, "end"), requireNonNull(location, "location"), shouldStop);
    }

    /**
     * Every eclipse peaking in local calendar year {@code year}, as {@link #eclipsesInRange} lists them.
     *
     * @param year the Gregorian year
     * @param location the place
     * @param timezone the time zone whose year it is
     * @return the eclipses
     */
    public List<EclipseInfo> eclipsesForYear(int year, GeoLocation location, Timezone timezone) {
        return Yearly.computeEclipsesForYear(
            ephemeris, zones, year, requireNonNull(location, "location"), requireNonNull(timezone, "timezone"),
            shouldStop);
    }

    /**
     * Gregorian date → Hindu lunisolar coordinates at sunrise of the calendar day containing {@code date} in
     * {@code options.timezone}. West of UTC a UTC-midnight label names the day before; pass an instant inside the
     * wanted local day, such as a date {@link #convertHinduToGregorian} returns.
     *
     * @param date the day wanted, as any instant in it
     * @param location the place
     * @param options the options
     * @return the Hindu date
     */
    public HinduCalendarCoords convertGregorianToHindu(Instant date, GeoLocation location, ConvertOptions options) {
        return Convert.convertGregorianToHindu(
            ephemeris, zones, Edge.ms(date, "date"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * Hindu lunisolar coordinates → Gregorian dates, each the UTC midnight that falls within a local day whose sunrise
     * carries them (that date's own UTC midnight at or east of UTC, the next one west of it, so read them in
     * {@code options.timezone}); more than one when the tithi repeats. A {@code vikramSamvat} whose scan window leaves
     * 1900..2100 (or the range of JavaScript's {@code Date}) gives {@code INVALID_DATE}.
     *
     * @param coords the Hindu date
     * @param location the place
     * @param options the options
     * @return the days, earliest first
     */
    public List<Instant> convertHinduToGregorian(HinduDateCoords coords, GeoLocation location, ConvertOptions options) {
        return Convert.convertHinduToGregorian(
            ephemeris, zones, requireNonNull(coords, "coords"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * Kali Yuga year, incrementing at Chaitra Shukla Pratipada, not on the Gregorian anniversary.
     *
     * @param date the instant
     * @return the year
     */
    public int kaliYugaYear(Instant date) {
        return Convert.getKaliYugaYear(ephemeris, Edge.ms(date, "date"));
    }

    /**
     * The day the Hindu year begins: Chaitra Shukla Pratipada (the day containing it when no sunrise does, as for
     * Ugadi), or, in Tamil Nadu, Kerala, Punjab, Bengal, Assam, Odisha and Nepal, the Mesha Sankranti day by that
     * region's rule (Nepal's Baisakh 1: the transit's civil date; Odisha's Pana Sankranti: the same, or the next date
     * when the transit falls later than 0.315 of the night after sunset). Either way the value is the UTC midnight that
     * falls within that local day, the date's own UTC midnight at or east of UTC and the next one west of it, so read
     * it in {@code options.timezone}. Null when there is none, near the poles.
     *
     * @param gregorianYear the Gregorian year the Hindu year begins in
     * @param region whose new year
     * @param location the place
     * @param options the options
     * @return the day, or null when the year has none
     */
    public Instant hinduNewYear(
        int gregorianYear, FestivalRegion region, GeoLocation location, ConvertOptions options) {
        return Convert.getHinduNewYear(
            ephemeris, zones, gregorianYear, requireNonNull(region, "region"), requireNonNull(location, "location"),
            requireNonNull(options, "options"));
    }

    /**
     * The Vikram and Shaka years and their samvatsaras at an instant. Both eras turn over at Chaitra Shukla Pratipada,
     * not on 1 January.
     *
     * @param date the instant
     * @return the two years
     */
    public SamvatInfo samvat(Instant date) {
        return Samvat.computeSamvat(ephemeris, Edge.ms(date, "date"));
    }

    /**
     * Smarta Ekadashi fast dates in a Gregorian year (the local calendar year in {@code options.timezone}); no
     * arunodaya (Dashami-viddha) deferral. Each is the UTC midnight that falls within the local day of the fast, so
     * read it in that zone: the UTC midnight of the fast's own date at every offset at or east of UTC, and the next UTC
     * midnight west of it.
     *
     * @param year the Gregorian year
     * @param location the place
     * @param options the options
     * @return the days
     */
    public List<Instant> ekadashiDatesForYear(int year, GeoLocation location, YearlyListingOptions options) {
        return Yearly.computeEkadashiDatesForYear(
            ephemeris, zones, year, requireNonNull(location, "location"), requireNonNull(options, "options"),
            shouldStop);
    }

    /**
     * All 12 Sankranti (solar transit) dates for a Gregorian year, one per rashi.
     *
     * @param year the Gregorian year
     * @param location the place
     * @param options the options
     * @return the days
     */
    public List<SankrantiEvent> sankrantisForYear(int year, GeoLocation location, YearlyListingOptions options) {
        return Yearly.computeSankrantisForYear(
            ephemeris, zones, year, requireNonNull(location, "location"), requireNonNull(options, "options"),
            shouldStop);
    }

    /**
     * Every festival emission in an inclusive range, one civil day of {@code options.timezone} at a time.
     *
     * @param start the first instant of the range
     * @param end the last instant of the range, included
     * @param location the place
     * @param options the options
     * @return the days
     */
    public List<FestivalDay> festivalsInRange(
        Instant start, Instant end, GeoLocation location, YearlyListingOptions options) {
        return Yearly.computeFestivalsInRange(
            ephemeris, zones, Edge.ms(start, "start"), Edge.ms(end, "end"), requireNonNull(location, "location"),
            requireNonNull(options, "options"), shouldStop);
    }

    /**
     * Every festival emission in local calendar year {@code year}, each day queried at its local midnight.
     *
     * @param year the Gregorian year
     * @param location the place
     * @param options the options
     * @return the days
     */
    public List<FestivalDay> festivalsForYear(int year, GeoLocation location, YearlyListingOptions options) {
        return Yearly.computeFestivalsForYear(
            ephemeris, zones, year, requireNonNull(location, "location"), requireNonNull(options, "options"),
            shouldStop);
    }

    /**
     * Score one day against a muhurta rule; baseline 50, exclusions zero it outright. {@code date} is any instant
     * within the local calendar day to evaluate. {@code NO_SUNRISE} when the day cannot be formed.
     *
     * @param date the day wanted, as any instant in it
     * @param location the place
     * @param rule what makes a day fit
     * @param options the options
     * @return the score and what made it
     */
    public MuhurtaScore scoreMuhurta(
        Instant date, GeoLocation location, MuhurtaRule rule, MuhurtaScoreOptions options) {
        return Engine.scoreMuhurta(
            ephemeris, zones, Edge.ms(date, "date"), requireNonNull(location, "location"), requireNonNull(rule, "rule"),
            requireNonNull(options, "options"));
    }

    /**
     * Every civil day of {@code options.timezone} from {@code start} to {@code end} inclusive, each at start's local
     * time of day, best score first. Days that do not pass are left out unless {@code options.includeFailures} is set.
     *
     * @param rule what makes a day fit
     * @param start the first instant of the range
     * @param end the last instant of the range, included
     * @param location the place
     * @param options the options
     * @return the days
     */
    public List<MuhurtaDay> auspiciousDatesInRange(
        MuhurtaRule rule, Instant start, Instant end, GeoLocation location, MuhurtaScoreOptions options) {
        return Engine.computeAuspiciousDatesInRange(
            ephemeris, zones, requireNonNull(rule, "rule"), Edge.ms(start, "start"), Edge.ms(end, "end"),
            requireNonNull(location, "location"), requireNonNull(options, "options"), shouldStop);
    }

    /**
     * Every scored day in the local calendar year {@code year}, each queried at its local midnight.
     *
     * @param year the Gregorian year
     * @param rule what makes a day fit
     * @param location the place
     * @param options the options
     * @return the days
     */
    public List<MuhurtaDay> auspiciousDatesForYear(
        int year, MuhurtaRule rule, GeoLocation location, MuhurtaScoreOptions options) {
        return Engine.computeAuspiciousDatesForYear(
            ephemeris, zones, year, requireNonNull(rule, "rule"), requireNonNull(location, "location"),
            requireNonNull(options, "options"), shouldStop);
    }

    /**
     * Dictionary-encoded festival table for an inclusive year range; eclipses are dropped.
     *
     * @param options the options
     * @return the table, ready for {@link Panchang#toJsonPretty}
     */
    public FestivalsFile buildFestivalsTable(BuildFestivalsTableOptions options) {
        return BuildFestivalsTable.buildFestivalsTable(
            ephemeris, zones, requireNonNull(options, "options"), shouldStop);
    }

    /**
     * Eclipse table for a location over an inclusive year range, bucketed by local peak date.
     *
     * @param options the options
     * @return the table, ready for {@link Panchang#toJsonPretty}
     */
    public EclipsesFile buildEclipsesTable(BuildEclipsesTableOptions options) {
        return BuildEclipsesTable.buildEclipsesTable(ephemeris, zones, requireNonNull(options, "options"), shouldStop);
    }

    /**
     * Moon-phases table for a time zone over an inclusive year range, bucketed by the local date each instant falls on.
     *
     * @param options the options
     * @return the table, ready for {@link Panchang#toJsonPretty}
     */
    public MoonPhasesFile buildMoonPhasesTable(BuildMoonPhasesTableOptions options) {
        return BuildMoonPhasesTable.buildMoonPhasesTable(ephemeris, zones, requireNonNull(options, "options"));
    }

    /**
     * Muhurta table for one rule, location and year range.
     *
     * @param options the options
     * @return the table, ready for {@link Panchang#toJsonPretty}
     */
    public MuhurtaFile buildMuhurtaTable(BuildMuhurtaTableOptions options) {
        return BuildMuhurtaTable.buildMuhurtaTable(ephemeris, zones, requireNonNull(options, "options"), shouldStop);
    }
}

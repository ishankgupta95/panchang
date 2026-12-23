package io.github.ishankgupta95.panchang;

import static java.util.Objects.requireNonNull;

import io.github.ishankgupta95.panchang.internal.astronomy.Ayanamsa;
import io.github.ishankgupta95.panchang.internal.core.AnandadiYoga;
import io.github.ishankgupta95.panchang.internal.core.DefaultLocation;
import io.github.ishankgupta95.panchang.internal.core.DoGhati;
import io.github.ishankgupta95.panchang.internal.core.GandaMula;
import io.github.ishankgupta95.panchang.internal.core.Gowri;
import io.github.ishankgupta95.panchang.internal.core.Inauspicious;
import io.github.ishankgupta95.panchang.internal.core.Muhurta;
import io.github.ishankgupta95.panchang.internal.core.Panchaka;
import io.github.ishankgupta95.panchang.internal.core.PanchakaRahita;
import io.github.ishankgupta95.panchang.internal.core.Varjyam;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.jyotish.Argala;
import io.github.ishankgupta95.panchang.internal.jyotish.Arudha;
import io.github.ishankgupta95.panchang.internal.jyotish.Ashtakavarga;
import io.github.ishankgupta95.panchang.internal.jyotish.Aspects;
import io.github.ishankgupta95.panchang.internal.jyotish.ChandraBalam;
import io.github.ishankgupta95.panchang.internal.jyotish.Dasha;
import io.github.ishankgupta95.panchang.internal.jyotish.Dignity;
import io.github.ishankgupta95.panchang.internal.jyotish.Doshas;
import io.github.ishankgupta95.panchang.internal.jyotish.Karakas;
import io.github.ishankgupta95.panchang.internal.jyotish.KpSubLord;
import io.github.ishankgupta95.panchang.internal.jyotish.Matching;
import io.github.ishankgupta95.panchang.internal.jyotish.PathuPorutham;
import io.github.ishankgupta95.panchang.internal.jyotish.Planets;
import io.github.ishankgupta95.panchang.internal.jyotish.SahamsTables;
import io.github.ishankgupta95.panchang.internal.jyotish.Tarabala;
import io.github.ishankgupta95.panchang.internal.jyotish.Yogas;
import io.github.ishankgupta95.panchang.internal.muhurta.Engine;
import io.github.ishankgupta95.panchang.internal.muhurta.Rules;
import io.github.ishankgupta95.panchang.internal.muhurta.Rules.StockMuhurtaRule;
import io.github.ishankgupta95.panchang.internal.muhurta.VaraTithiYogas;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.types.Elements.AnandadiYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import io.github.ishankgupta95.panchang.types.Elements.GandaMulaInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaType;
import io.github.ishankgupta95.panchang.types.Elements.UnlocalizedDoGhatiSlot;
import io.github.ishankgupta95.panchang.types.Elements.UnlocalizedGowriSlot;
import io.github.ishankgupta95.panchang.types.Elements.UnlocalizedInfo;
import io.github.ishankgupta95.panchang.types.Elements.UtcWindow;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish;
import io.github.ishankgupta95.panchang.types.Jyotish.AntarDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaPerBhava;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootResult;
import io.github.ishankgupta95.panchang.types.Jyotish.AspectsOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.ChandraBalamInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.ComputeYogasOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.DashaLord;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.KaalSarpDoshaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.Karaka8Name;
import io.github.ishankgupta95.panchang.types.Jyotish.KarakaName;
import io.github.ishankgupta95.panchang.types.Jyotish.KpSignificators;
import io.github.ishankgupta95.panchang.types.Jyotish.KpSubLordInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.MahaDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.MangalCompatibility;
import io.github.ishankgupta95.panchang.types.Jyotish.MangalDoshaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.NatalMoon;
import io.github.ishankgupta95.panchang.types.Jyotish.PathuPoruthamResult;
import io.github.ishankgupta95.panchang.types.Jyotish.PitruDoshaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.PratyantarDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.SahamName;
import io.github.ishankgupta95.panchang.types.Jyotish.TarabalaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.VimshottariDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.YoginiDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.YoginiName;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.VaraTithiYoga;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.References.ReferenceMode;
import io.github.ishankgupta95.panchang.types.References.ResolvedLocation;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ToDoubleFunction;

/**
 * The functions that need no {@link Session}: no caches and no time zones. The constants are here too, and the JSON of
 * a result.
 *
 * <p>What cannot be answered throws a {@link PanchangException}, which has a code. An argument may be null only where
 * its description says so.
 */
public final class Panchang {
    /** Ujjain, the classical madhya rekha of the Surya Siddhanta. */
    public static final GeoLocation TRADITIONAL_REFERENCE = DefaultLocation.TRADITIONAL_REFERENCE;

    /** The Central Station, the 1955 Calendar Reform Committee reference for the Rashtriya Panchang. */
    public static final GeoLocation MODERN_REFERENCE = DefaultLocation.MODERN_REFERENCE;

    /** IANA zone for both reference points. */
    public static final String IST_TIMEZONE = DefaultLocation.IST_TIMEZONE;

    /** The civil offset for either reference point, in minutes. */
    public static final int IST_OFFSET_MINUTES = DefaultLocation.IST_OFFSET_MINUTES;

    /** Two-letter abbreviations for the 9 grahas, in the order of {@code GrahaName}. */
    public static final List<String> GRAHA_ABBR = Planets.GRAHA_ABBR;

    /** Satya Acharya's eight-lord sequence (no Ketu). */
    public static final List<DashaLord> ASHTOTTARI_ORDER = Dasha.ASHTOTTARI_ORDER;

    /** In the order of {@link #ASHTOTTARI_ORDER}. */
    public static final List<Double> ASHTOTTARI_YEARS = Dasha.ASHTOTTARI_YEARS;

    /** The eight Yoginis in the order of their dashas. */
    public static final List<YoginiName> YOGINI_ORDER = Dasha.YOGINI_ORDER;

    /** In the order of {@link #YOGINI_ORDER}. */
    public static final List<Double> YOGINI_YEARS = Dasha.YOGINI_YEARS;

    /** The graha of each Yogini, in the order of {@link #YOGINI_ORDER}. */
    public static final List<DashaLord> YOGINI_PLANET = Dasha.YOGINI_PLANET;

    /** Years of the Chara dasha for each rashi, fixed by modality: movable 9, fixed 8, dual 7. */
    public static final List<Double> CHARA_RASHI_YEARS = Dasha.CHARA_RASHI_YEARS;

    /** Vishama-pada rashis, whose Narayan cycle runs forward from the lagna. */
    public static final List<Integer> VISHAMA_PADA_RASHIS = Dasha.VISHAMA_PADA_RASHIS;

    /** Sama-pada rashis, whose Narayan cycle runs backward from the lagna. */
    public static final List<Integer> SAMA_PADA_RASHIS = Dasha.SAMA_PADA_RASHIS;

    /** The 27 Sahams, in the order a varshaphala lists them. */
    public static final List<SahamName> ALL_SAHAM_NAMES = SahamsTables.ALL_SAHAM_NAMES;

    private Panchang() {
    }

    /**
     * The reference point for a mode: {@code TRADITIONAL} is Ujjain, {@code MODERN} is the Central Station.
     *
     * @param mode which reference point
     * @return the place
     */
    public static GeoLocation referenceLocation(ReferenceMode mode) {
        return DefaultLocation.referenceLocation(requireNonNull(mode, "mode"));
    }

    /**
     * Resolves a possibly-absent location and reports which frame the answer is in. A supplied location comes back
     * unchanged as {@code PRACTICAL}; an absent one falls back to {@code mode}. A location out of range is an error,
     * and latitude 0 with longitude 0 is the real place it is.
     *
     * @param location the place, or null for none
     * @param mode the reference point to fall back to
     * @return the place and its frame
     */
    public static ResolvedLocation resolveLocation(GeoLocation location, ReferenceMode mode) {
        return DefaultLocation.resolveLocation(location, requireNonNull(mode, "mode"));
    }

    /**
     * An instant as an ISO 8601 text with an offset, such as {@code 2025-01-14T07:09:44.172+05:30}. An offset of 100
     * hours or more gets as many hour digits as it needs. It differs from the text of an {@code Instant}: a year past
     * 9999 has no sign, and a negative one is only padded.
     *
     * @param at the instant
     * @param offsetMinutes minutes east of UTC
     * @return the text
     */
    public static String formatInZone(Instant at, int offsetMinutes) {
        return Timezones.formatInZone(Edge.ms(at, "at"), offsetMinutes);
    }

    /**
     * Precession offset in degrees, subtracted from a tropical longitude to get the sidereal one. {@code INVALID_DATE}
     * past the range of JavaScript's {@code Date}.
     *
     * @param at the instant
     * @param type which ayanamsa
     * @return degrees
     */
    public static double ayanamsa(Instant at, AyanamsaType type) {
        return Ayanamsa.computeAyanamsa(Edge.ms(at, "at"), requireNonNull(type, "type"));
    }

    /**
     * Houses aspected by each graha: the universal 7th plus the special BPHS Ch. 26 aspects. Counted from the graha's
     * own house, not from the lagna.
     *
     * @param chart a rashi chart
     * @param options the options
     * @return the houses each graha aspects, 1 to 12
     */
    public static Map<GrahaName, List<Integer>> aspects(BirthChart chart, AspectsOptions options) {
        return Aspects.computeAspects(requireNonNull(chart, "chart"), requireNonNull(options, "options"));
    }

    /**
     * Per-bhava Argala (planets in the 2nd / 4th / 11th) and Virodhargala (3rd / 10th / 12th), primary form only, per
     * Jaimini <i>Upadesa Sutras</i> Ch. 1 and BPHS Ch. 51; all 9 grahas participate, with no benefic / malefic filter.
     *
     * <p>{@code includeTrikonargala} also fills {@code trikona} from the 5th (sources) and 9th (virodhakas), Ketu's
     * role reversed; the 5/9 trine, not Rath's competing 5/8 "Secondary Argala".
     *
     * @param chart a rashi chart
     * @param options the options
     * @return the result
     */
    public static List<ArgalaPerBhava> argala(BirthChart chart, ArgalaOptions options) {
        return Argala.computeArgala(requireNonNull(chart, "chart"), requireNonNull(options, "options"));
    }

    /**
     * The 12 Arudha padas, one per bhava (Jaimini <i>Upadesa Sutras</i> Ch. 1, Rath commentary). A lagna rashi index of
     * 12 or more wraps modulo 12. A negative one gives {@code INVALID_INPUT}, and so does a chart that lacks one of the
     * seven visible grahas or has it where a pada gets no rashi.
     *
     * @param chart a rashi chart
     * @param lang the language of the names
     * @return the result
     */
    public static List<Jyotish.Arudha> arudhas(BirthChart chart, Language lang) {
        return Arudha.computeArudhas(requireNonNull(chart, "chart"), requireNonNull(lang, "lang"));
    }

    /**
     * The per-graha Bhinnashtaka grids and their Sarvashtaka sum (BPHS Ch. 66); Rahu and Ketu neither receive nor
     * contribute.
     *
     * <p>{@code reductions} adds the Trikona- and Ekadhipatya-Sodhana grids (BPHS Ch. 67, Santhanam recension). A graha
     * that the chart lacks contributes nothing.
     *
     * @param chart a rashi chart
     * @param options the options
     * @return the result
     */
    public static AshtakavargaResult ashtakavarga(BirthChart chart, AshtakavargaOptions options) {
        return Ashtakavarga.computeAshtakavarga(requireNonNull(chart, "chart"), requireNonNull(options, "options"));
    }

    /**
     * Chara (movable) Jaimini Karakas, the 7-Karaka Parashara variant of BPHS Ch. 32: grahas ranked by descending
     * {@code degreeInRashi}, highest first; Rahu and Ketu are not in it. {@code INVALID_INPUT} when the chart lacks one
     * of the seven.
     *
     * @param chart a rashi chart
     * @return the graha of each karaka
     */
    public static Map<KarakaName, GrahaName> jaiminiKarakas(BirthChart chart) {
        return Karakas.computeJaiminiKarakas(requireNonNull(chart, "chart"));
    }

    /**
     * The 8-Karaka variant (Upadesa Sutras Ch. 1, per Sanjay Rath). It adds Rahu with its degree reversed, 30 - deg,
     * for its permanent retrogression, and makes Pitrukaraka the 5th role.
     *
     * @param chart a rashi chart
     * @return the graha of each karaka
     */
    public static Map<Karaka8Name, GrahaName> jaimini8Karakas(BirthChart chart) {
        return Karakas.computeJaimini8Karakas(requireNonNull(chart, "chart"));
    }

    /**
     * Named classical yogas present in a natal D1 chart; names are transliterated proper nouns, not locale-resolved. A
     * chart that lacks a graha, or a rashi index outside 0..11, gives {@code INVALID_INPUT}.
     *
     * @param chart a rashi chart
     * @param options the options
     * @return the yogas; an empty list when there are none
     */
    public static List<Jyotish.Yoga> yogas(BirthChart chart, ComputeYogasOptions options) {
        return Yogas.computeYogas(requireNonNull(chart, "chart"), requireNonNull(options, "options"));
    }

    /**
     * Mangal Dosha (Manglik) status: Mars in house 1, 2, 4, 7, 8 or 12 from the lagna, the Moon or Venus, less the
     * classical cancellations. {@code INVALID_INPUT} when the chart lacks one of the grahas it reads.
     *
     * @param chart a rashi chart
     * @return the result
     */
    public static MangalDoshaInfo mangalDosha(BirthChart chart) {
        return Doshas.computeMangalDosha(requireNonNull(chart, "chart"));
    }

    /**
     * Mangal Dosha for a couple: two Manglik natives cancel each other, so only a Manglik matched with a non-Manglik
     * carries the dosha. {@code INVALID_INPUT} as in {@link #mangalDosha}.
     *
     * @param boyChart the groom's rashi chart
     * @param girlChart the bride's rashi chart
     * @return the result
     */
    public static MangalCompatibility mangalCompatibility(BirthChart boyChart, BirthChart girlChart) {
        return Doshas.computeMangalCompatibility(
            requireNonNull(boyChart, "boyChart"), requireNonNull(girlChart, "girlChart"));
    }

    /**
     * Kaal Sarp Dosha: all seven visible grahas inside one 180 deg arc bounded by Rahu and Ketu, either direction;
     * {@code partial} (exactly one graha outside) is informational and sets neither {@code afflicted} nor
     * {@code subtype}. {@code INVALID_INPUT} when the chart lacks a node, or Rahu's house has no subtype.
     *
     * @param chart a rashi chart
     * @return the result
     */
    public static KaalSarpDoshaInfo kaalSarp(BirthChart chart) {
        return Doshas.computeKaalSarp(requireNonNull(chart, "chart"));
    }

    /**
     * Pitru Dosha, on the pandit-consensus subset of triggers. {@code INVALID_INPUT} when the chart lacks a graha it
     * reads or the 9th house.
     *
     * @param chart a rashi chart
     * @return the result
     */
    public static PitruDoshaInfo pitruDosha(BirthChart chart) {
        return Doshas.computePitruDosha(requireNonNull(chart, "chart"));
    }

    /**
     * The 4-fold KP significators, keyed both by planet and by house. A planet longitude outside [0, 360) is wrapped
     * into it; a non-finite one gives that planet no star lord. {@code INVALID_INPUT} for a chart with a house that is
     * not one of the 12.
     *
     * @param chart a rashi chart
     * @return the result
     */
    public static KpSignificators kpSignificators(BirthChart chart) {
        return KpSubLord.computeKpSignificators(requireNonNull(chart, "chart"));
    }

    /**
     * KP-Paddhati sub-lord of a sidereal longitude: the nakshatra split into 9 sub-portions proportional to the
     * Vimshottari dasha years, starting from the nakshatra's own lord. A longitude that is not finite gives
     * {@code INVALID_INPUT}.
     *
     * @param siderealLongitude degrees
     * @return the result
     */
    public static KpSubLordInfo kpSubLord(double siderealLongitude) {
        return KpSubLord.computeKpSubLord(siderealLongitude);
    }

    /**
     * Dignity of a graha in a rashi (0 = Mesha … 11 = Meena, and any other is an error); friend / neutral / enemy come
     * from the rashi lord's Naisargika Maitri (BPHS ch. 4).
     *
     * @param graha the graha
     * @param rashi 0 = Mesha … 11 = Meena
     * @return the dignity
     */
    public static Jyotish.Dignity dignity(GrahaName graha, int rashi) {
        return Dignity.computeDignity(requireNonNull(graha, "graha"), rashi);
    }

    /**
     * Vimshottari Dasha from birth: 9 mahadashas over 120 years, the first being the balance of the birth-nakshatra
     * lord. {@code currentIndex} is as of {@code asOf}.
     *
     * @param birth the instant of birth
     * @param moonSiderealLon sidereal Moon longitude at birth in degrees, [0, 360). A finite value outside that range
     *     is wrapped into it; NaN or an infinity gives {@code INVALID_INPUT}.
     * @param asOf the instant {@code currentIndex} is for, such as {@code Instant.now()}
     * @return the periods
     */
    public static VimshottariDashaResult vimshottariDasha(Instant birth, double moonSiderealLon, Instant asOf) {
        return Dasha.computeVimshottariDasha(Edge.ms(birth, "birth"), moonSiderealLon, Edge.ms(asOf, "asOf"));
    }

    /**
     * The 9 pratyantar (third-level) dashas filling an antardasha, cycling from the antardasha lord.
     *
     * <p>The span given is split as if it were a whole antardasha, so the birth antardasha (the first of the first
     * mahadasha, clipped at birth) needs {@link #vimshottariPratyantarIn}. {@code INVALID_DATE} for an instant past the
     * range of JavaScript's {@code Date}.
     *
     * @param antardasha one of the antardashas of a dasha
     * @return the periods
     */
    public static List<PratyantarDasha> vimshottariPratyantar(AntarDasha antardasha) {
        return Dasha.computeVimshottariPratyantar(requireNonNull(antardasha, "antardasha"));
    }

    /**
     * The pratyantars of an antardasha of {@code mahaDasha} (only its lord is read): the full antardasha, ending at
     * {@code antardasha.endDate}, is split and those over before {@code antardasha.startDate} dropped, so the birth
     * antardasha's list starts with the pratyantar running at birth. An antardasha within a millisecond of its full
     * length gets exactly {@link #vimshottariPratyantar}'s list. {@code INVALID_DATE} for an instant past the range of
     * JavaScript's {@code Date}.
     *
     * @param mahaDasha the mahadasha it belongs to
     * @param antardasha one of the antardashas of a dasha
     * @return the periods
     */
    public static List<PratyantarDasha> vimshottariPratyantarIn(MahaDasha mahaDasha, AntarDasha antardasha) {
        return Dasha.computeVimshottariPratyantarIn(
            requireNonNull(mahaDasha, "mahaDasha"), requireNonNull(antardasha, "antardasha"));
    }

    /**
     * Ashtottari Dasha from birth: a 108-year, 8-planet cycle prescribed for Krishna Paksha births.
     * {@code currentIndex} is as of {@code asOf}.
     *
     * @param birth the instant of birth
     * @param moonSiderealLon sidereal Moon longitude at birth in degrees, [0, 360). A finite value outside that range
     *     is wrapped into it; NaN or an infinity gives {@code INVALID_INPUT}.
     * @param asOf the instant {@code currentIndex} is for, such as {@code Instant.now()}
     * @return the periods
     */
    public static VimshottariDashaResult ashtottariDasha(Instant birth, double moonSiderealLon, Instant asOf) {
        return Dasha.computeAshtottariDasha(Edge.ms(birth, "birth"), moonSiderealLon, Edge.ms(asOf, "asOf"));
    }

    /**
     * Yogini Dasha from birth: a 36-year cycle of eight Yoginis (Sanjay Rath, <i>Yogini Dashas</i>).
     * {@code currentIndex} is as of {@code asOf}.
     *
     * @param birth the instant of birth
     * @param moonSiderealLon sidereal Moon longitude at birth in degrees, [0, 360). A finite value outside that range
     *     is wrapped into it; NaN or an infinity gives {@code INVALID_INPUT}.
     * @param asOf the instant {@code currentIndex} is for, such as {@code Instant.now()}
     * @return the periods
     */
    public static YoginiDashaResult yoginiDasha(Instant birth, double moonSiderealLon, Instant asOf) {
        return Dasha.computeYoginiDasha(Edge.ms(birth, "birth"), moonSiderealLon, Edge.ms(asOf, "asOf"));
    }

    /**
     * Ashtakoot Guna Milan: the 36-point compatibility test between groom (vara) and bride (vadhu), scored from each
     * native's natal Moon rashi and nakshatra. {@code INVALID_INPUT} for an index out of its range.
     *
     * @param boy the groom's natal Moon
     * @param girl the bride's natal Moon
     * @param options the options
     * @return the result
     */
    public static AshtakootResult ashtakoot(NatalMoon boy, NatalMoon girl, AshtakootOptions options) {
        return Matching.computeAshtakoot(
            requireNonNull(boy, "boy"), requireNonNull(girl, "girl"), requireNonNull(options, "options"));
    }

    /**
     * Pathu Porutham, the Tamil 10-fold pass/fail marriage compatibility test; Dina, Mahendra and Sthree Deergha count
     * nakshatra distance girl to boy, per Tamil convention. {@code INVALID_INPUT} for an index out of its range.
     *
     * @param boy the groom's natal Moon
     * @param girl the bride's natal Moon
     * @return the result
     */
    public static PathuPoruthamResult pathuPorutham(NatalMoon boy, NatalMoon girl) {
        return PathuPorutham.computePathuPorutham(requireNonNull(boy, "boy"), requireNonNull(girl, "girl"));
    }

    /**
     * The transit Moon's favorability from the native's janma rashi; both rashi indices are 0 = Mesha … 11 = Meena, and
     * any other is an error.
     *
     * @param janmaRashiIndex the rashi of the natal Moon, 0 = Mesha … 11 = Meena
     * @param transitMoonRashiIndex the rashi the Moon is in now
     * @param lang the language of the names
     * @return the result
     */
    public static ChandraBalamInfo chandraBalam(int janmaRashiIndex, int transitMoonRashiIndex, Language lang) {
        return ChandraBalam.computeChandraBalam(janmaRashiIndex, transitMoonRashiIndex, requireNonNull(lang, "lang"));
    }

    /**
     * The transit Moon's tara relative to the native's janma nakshatra. Both indices are 0 = Ashwini … 26 = Revati, and
     * any other is an error.
     *
     * @param janmaNakshatraIndex the natal nakshatra, 0 = Ashwini … 26 = Revati
     * @param transitNakshatraIndex the nakshatra the Moon is in now
     * @param lang the language of the names
     * @return the result
     */
    public static TarabalaInfo tarabala(int janmaNakshatraIndex, int transitNakshatraIndex, Language lang) {
        return Tarabala.computeTarabala(janmaNakshatraIndex, transitNakshatraIndex, requireNonNull(lang, "lang"));
    }

    /**
     * Rahu Kalam: one of the 8 equal daytime slots, chosen by weekday ({@code varaIndex} 0 = Sunday … 6 = Saturday; any
     * other value is {@code INVALID_INPUT}, an instant that is no date {@code INVALID_DATE}).
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @param varaIndex 0 = Sunday … 6 = Saturday
     * @return the window
     */
    public static UtcWindow rahuKalam(Instant sunrise, Instant sunset, int varaIndex) {
        return Inauspicious.computeRahuKalam(Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"), varaIndex);
    }

    /**
     * Gulika Kalam: the inauspicious period ruled by Saturn's son Gulika ({@code varaIndex} 0 = Sunday … 6 = Saturday;
     * any other value is {@code INVALID_INPUT}).
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @param varaIndex 0 = Sunday … 6 = Saturday
     * @return the window
     */
    public static UtcWindow gulikaKalam(Instant sunrise, Instant sunset, int varaIndex) {
        return Inauspicious.computeGulikaKalam(Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"), varaIndex);
    }

    /**
     * Yamaganda: the inauspicious period associated with Yama ({@code varaIndex} 0 = Sunday … 6 = Saturday; any other
     * value is {@code INVALID_INPUT}).
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @param varaIndex 0 = Sunday … 6 = Saturday
     * @return the window
     */
    public static UtcWindow yamaganda(Instant sunrise, Instant sunset, int varaIndex) {
        return Inauspicious.computeYamaganda(Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"), varaIndex);
    }

    /**
     * Abhijit Muhurta: the 8th of 15 equal day-muhurtas, centred on local noon; null on Wednesday ({@code varaIndex} 3,
     * counting 0 = Sunday), held inauspicious. {@code varaIndex} may be null.
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @param varaIndex 0 = Sunday … 6 = Saturday; null when it is not known, which leaves out the rule for Wednesday
     * @return the window, or null
     */
    public static UtcWindow abhijitMuhurta(Instant sunrise, Instant sunset, Integer varaIndex) {
        return Muhurta.computeAbhijitMuhurta(Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"), varaIndex);
    }

    /**
     * Brahma Muhurta: the 14th of the 15 night-muhurtas, from two night-muhurtas to one before sunrise (about 96 to 48
     * min at an equinox). With only these two instants the night is taken as 24 h minus the daylight.
     * {@link Session#dailyPanchang} measures it from sunset to the next sunrise instead, which moves the window by
     * seconds.
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @return the window
     */
    public static UtcWindow brahmaMuhurta(Instant sunrise, Instant sunset) {
        return Muhurta.computeBrahmaMuhurta(Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"));
    }

    /**
     * Vijaya Muhurta: the 11th of 15 equal day-muhurtas.
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @return the window
     */
    public static UtcWindow vijayaMuhurta(Instant sunrise, Instant sunset) {
        return Muhurta.computeVijayaMuhurta(Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"));
    }

    /**
     * Godhuli Muhurta: a fixed 48 min symmetric about sunset, the modern panchang convention.
     *
     * @param sunset sunset of the day
     * @return the window
     */
    public static UtcWindow godhuliMuhurta(Instant sunset) {
        return Muhurta.computeGodhuliMuhurta(Edge.ms(sunset, "sunset"));
    }

    /**
     * Nishita Muhurta: the 8th of 15 night-muhurtas; Janmashtami anchors here.
     *
     * @param sunset sunset of the day
     * @param nextSunrise sunrise of the next day
     * @return the window
     */
    public static UtcWindow nishitaMuhurta(Instant sunset, Instant nextSunrise) {
        return Muhurta.computeNishitaMuhurta(Edge.ms(sunset, "sunset"), Edge.ms(nextSunrise, "nextSunrise"));
    }

    /**
     * Madhyahna: solar noon ±24 min (one muhurta); Ganesh Chaturthi anchors here.
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @return the window
     */
    public static UtcWindow madhyahna(Instant sunrise, Instant sunset) {
        return Muhurta.computeMadhyahna(Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"));
    }

    /**
     * Pratah Sandhya: a tenth of the night ending exactly at sunrise; asymmetric by convention.
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @param nextSunrise sunrise of the next day
     * @return the window
     */
    public static UtcWindow pratahSandhya(Instant sunrise, Instant sunset, Instant nextSunrise) {
        return Muhurta.computePratahSandhya(
            Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"), Edge.ms(nextSunrise, "nextSunrise"));
    }

    /**
     * Sayahna Sandhya: a tenth of the night starting exactly at sunset; asymmetric by convention.
     *
     * @param sunset sunset of the day
     * @param nextSunrise sunrise of the next day
     * @return the window
     */
    public static UtcWindow sayahnaSandhya(Instant sunset, Instant nextSunrise) {
        return Muhurta.computeSayahnaSandhya(Edge.ms(sunset, "sunset"), Edge.ms(nextSunrise, "nextSunrise"));
    }

    /**
     * The 30 Do Ghati Muhurta slots for a Hindu day, day and night each split into 15 equal slots.
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @param nextSunrise sunrise of the next day
     * @param nameFn Translated muhurta name for index 0-29
     * @param qualityNameFn gives the name of a quality
     * @return the slots of the day and of the night
     */
    public static UnlocalizedInfo<UnlocalizedDoGhatiSlot> doGhati(
        Instant sunrise, Instant sunset, Instant nextSunrise, IntFunction<String> nameFn,
        Function<ChoghadiyaQuality, String> qualityNameFn) {
        return DoGhati.computeDoGhati(
            Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"), Edge.ms(nextSunrise, "nextSunrise"),
            requireNonNull(nameFn, "nameFn"), requireNonNull(qualityNameFn, "qualityNameFn"));
    }

    /**
     * The 16 Gowri Panchangam (Gowri Nalla Neram) slots for a day, 8 per half; {@code varaIndex} 0 = Sunday … 6 =
     * Saturday (any other value is {@code INVALID_INPUT}, an instant that is no date {@code INVALID_DATE}),
     * {@code nameFn} names slot index 0-7.
     *
     * @param sunrise sunrise of the day
     * @param sunset sunset of the day
     * @param nextSunrise sunrise of the next day
     * @param varaIndex 0 = Sunday … 6 = Saturday
     * @param nameFn gives the name of a slot from its index
     * @param qualityNameFn gives the name of a quality
     * @return the slots of the day and of the night
     */
    public static UnlocalizedInfo<UnlocalizedGowriSlot> gowriPanchangam(
        Instant sunrise, Instant sunset, Instant nextSunrise, int varaIndex, IntFunction<String> nameFn,
        Function<ChoghadiyaQuality, String> qualityNameFn) {
        return Gowri.computeGowriPanchangam(
            Edge.ms(sunrise, "sunrise"), Edge.ms(sunset, "sunset"), Edge.ms(nextSunrise, "nextSunrise"), varaIndex,
            requireNonNull(nameFn, "nameFn"), requireNonNull(qualityNameFn, "qualityNameFn"));
    }

    /**
     * Amrit Kala windows of a Hindu day, anchored at each nakshatra's OWN start and belonging to the day their START
     * falls in. {@code getMoon} returns degrees in [0, 360); a nakshatra read outside 0..26 from an unwrapped value
     * contributes none.
     *
     * @param sunrise sunrise of the day
     * @param nextSunrise sunrise of the next day
     * @param getMoon gives the Moon's sidereal longitude at an instant, in degrees from 0 up to 360
     * @return the windows, in order of time
     */
    public static List<UtcWindow> amritKalaWindows(
        Instant sunrise, Instant nextSunrise, ToDoubleFunction<Instant> getMoon) {
        return Muhurta.computeAmritKalaWindows(
            Edge.ms(sunrise, "sunrise"), Edge.ms(nextSunrise, "nextSunrise"), Edge.ofMs(getMoon, "getMoon"));
    }

    /**
     * Varjyam (Nakshatra Thyajyam): the earliest forbidden window overlapping the Hindu day, 4 ghatikas of the
     * nakshatra active at sunrise. {@code currentNakshatraIndex} (0..26) must be that nakshatra, as {@code getMoon}
     * gives it at {@code sunrise}; any other index gives null. For every spell of the day, including later nakshatras',
     * use {@link #varjyamWindows}.
     *
     * @param currentNakshatraIndex the nakshatra at sunrise, 0 = Ashwini … 26 = Revati
     * @param sunrise sunrise of the day
     * @param nextSunrise sunrise of the next day
     * @param getMoon gives the Moon's sidereal longitude at an instant, in degrees from 0 up to 360
     * @return the window, or null
     */
    public static UtcWindow varjyam(
        int currentNakshatraIndex, Instant sunrise, Instant nextSunrise, ToDoubleFunction<Instant> getMoon) {
        return Varjyam.computeVarjyam(
            currentNakshatraIndex, Edge.ms(sunrise, "sunrise"), Edge.ms(nextSunrise, "nextSunrise"),
            Edge.ofMs(getMoon, "getMoon"));
    }

    /**
     * All Varjyam windows whose START falls in the Hindu day, in start order; ends are unclamped. {@code getMoon}
     * returns degrees in [0, 360); a nakshatra read outside 0..26 from an unwrapped value contributes no window.
     *
     * @param sunrise sunrise of the day
     * @param nextSunrise sunrise of the next day
     * @param getMoon gives the Moon's sidereal longitude at an instant, in degrees from 0 up to 360
     * @return the windows, in order of time
     */
    public static List<UtcWindow> varjyamWindows(
        Instant sunrise, Instant nextSunrise, ToDoubleFunction<Instant> getMoon) {
        return Varjyam.computeVarjyamWindows(
            Edge.ms(sunrise, "sunrise"), Edge.ms(nextSunrise, "nextSunrise"), Edge.ofMs(getMoon, "getMoon"));
    }

    /**
     * Half-open {@code [start, end)} windows of the Hindu day with the Moon OUTSIDE Panchaka, i.e. sidereal longitude
     * in [0°, 300°).
     *
     * @param sunrise sunrise of the day
     * @param nextSunrise sunrise of the next day
     * @param getMoon gives the Moon's sidereal longitude at an instant, in degrees from 0 up to 360
     * @return the windows, in order of time
     */
    public static List<UtcWindow> panchakaRahita(
        Instant sunrise, Instant nextSunrise, ToDoubleFunction<Instant> getMoon) {
        return PanchakaRahita.computePanchakaRahita(
            Edge.ms(sunrise, "sunrise"), Edge.ms(nextSunrise, "nextSunrise"), Edge.ofMs(getMoon, "getMoon"));
    }

    /**
     * Panchaka: the Moon in the last five nakshatras, Dhanishtha's 3rd pada to the 360° wrap.
     *
     * @param siderealMoon the Moon's sidereal longitude, in degrees
     * @return whether it is active
     */
    public static boolean panchaka(double siderealMoon) {
        return Panchaka.computePanchaka(siderealMoon);
    }

    /**
     * Classify a Panchaka spell from the vara of the Hindu day it began on, 0 = Sunday.
     *
     * @param onsetVaraIndex 0 = Sunday … 6 = Saturday
     * @return the type
     */
    public static PanchakaType classifyPanchaka(int onsetVaraIndex) {
        return Panchaka.classifyPanchaka(onsetVaraIndex);
    }

    /**
     * Whether a Panchaka type carries a dosha: false only for {@code SAMANYA}.
     *
     * @param type the type
     * @return whether it carries one
     */
    public static boolean isPanchakaDosha(PanchakaType type) {
        return Panchaka.isPanchakaDosha(requireNonNull(type, "type"));
    }

    /**
     * The instant the running Panchaka spell began; null when it was not active at {@code reference}.
     *
     * @param reference an instant in the spell
     * @param getMoon gives the Moon's sidereal longitude at an instant, in degrees from 0 up to 360
     * @return when it began, or null
     */
    public static Instant findPanchakaOnset(Instant reference, ToDoubleFunction<Instant> getMoon) {
        return Edge.instant(Panchaka.findPanchakaOnset(Edge.ms(reference, "reference"), Edge.ofMs(getMoon, "getMoon")));
    }

    /**
     * Whether the Moon sits in a Ganda Mula nakshatra, with its severity.
     *
     * @param currentNakshatraIndex 0 = Ashwini … 26 = Revati
     * @param lang the language of the names
     * @return the result
     */
    public static GandaMulaInfo gandaMula(int currentNakshatraIndex, Language lang) {
        return GandaMula.computeGandaMula(currentNakshatraIndex, requireNonNull(lang, "lang"));
    }

    /**
     * Anandadi Yoga: the 28-name weekday × nakshatra cycle of Muhurta-chintamani Ch. 4, reduced to 27 nakshatras by
     * eliding Abhijit. {@code varaIndex} is 0 = Sunday … 6 = Saturday, {@code nakshatraIndex} 0 = Ashwini … 26 =
     * Revati, and any other is an error.
     *
     * @param varaIndex 0 = Sunday … 6 = Saturday
     * @param nakshatraIndex 0 = Ashwini … 26 = Revati
     * @param lang the language of the names
     * @return the result
     */
    public static AnandadiYogaInfo anandadiYoga(int varaIndex, int nakshatraIndex, Language lang) {
        return AnandadiYoga.computeAnandadiYoga(varaIndex, nakshatraIndex, requireNonNull(lang, "lang"));
    }

    /**
     * Every Vara x Tithi yoga formed by a weekday and a tithi, auspicious first.
     *
     * @param varaIndex 0 = Sunday … 6 = Saturday
     * @param tithiIndex 0..29 (0 = Shukla Pratipada … 29 = Amavasya)
     * @return the yogas; an empty list when there are none
     */
    public static List<VaraTithiYoga> varaTithiYogas(int varaIndex, int tithiIndex) {
        return VaraTithiYogas.computeVaraTithiYogas(varaIndex, tithiIndex);
    }

    /**
     * The stock muhurta rules, one for each occasion. A rule cannot be changed; its {@code with} methods make another.
     *
     * @return the rules
     */
    public static List<MuhurtaRule> stockMuhurtaRules() {
        return Rules.STOCK_MUHURTA_RULES.values().stream().map(Engine::ruleOf).toList();
    }

    /**
     * The stock muhurta rule of an occasion. {@link #stockMuhurtaRules} lists them.
     *
     * @param occasion such as {@code vivah} or {@code grihaPravesh}
     * @return the rule, or null for an occasion that has none
     */
    public static MuhurtaRule stockMuhurtaRule(String occasion) {
        StockMuhurtaRule stock = Rules.STOCK_MUHURTA_RULES.get(requireNonNull(occasion, "occasion"));
        return stock == null ? null : Engine.ruleOf(stock);
    }

    /**
     * The JSON of a result, the same text the TypeScript package gives. An instant is ISO 8601 in UTC, and a null
     * component is {@code null} or, where it is marked so, left out.
     *
     * @param value a result of this library, a list or a map of them, or null
     * @return the JSON on one line
     */
    public static String toJson(Object value) {
        return JsonValues.compact(value);
    }

    /**
     * {@link #toJson} with an indent of two spaces, as the table files are written.
     *
     * @param value a result of this library, a list or a map of them, or null
     * @return the JSON
     */
    public static String toJsonPretty(Object value) {
        return JsonValues.indented(value);
    }
}

package io.github.ishankgupta95.panchang.replay;

import io.github.ishankgupta95.panchang.Panchang;
import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.Tables;
import io.github.ishankgupta95.panchang.types.Calendar.BuildEclipsesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildMoonPhasesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.ConvertOptions;
import io.github.ishankgupta95.panchang.types.Calendar.HinduDateCoords;
import io.github.ishankgupta95.panchang.types.Calendar.Paksha;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipsesFile;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaType;
import io.github.ishankgupta95.panchang.types.Elements.SyzygyLongitudes;
import io.github.ishankgupta95.panchang.types.FestivalTables.AnyFestivalsFile;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.AntarDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AspectsOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.ComputeYogasOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.Divisional;
import io.github.ishankgupta95.panchang.types.Jyotish.DivisionalChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.MahaDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.NatalMoon;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.AnyMoonPhasesFile;
import io.github.ishankgupta95.panchang.types.Muhurta.BuildMuhurtaTableOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaWindowRule;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFile;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.InstantPanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.NodeType;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.References.ReferenceMode;
import io.github.ishankgupta95.panchang.types.StringEnum;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Runs the calls of {@code testdata/goldens/api/api-golden.json} through the public API, so that a public method that
 * swaps two arguments or drops an option fails a check. The argument forms are described in {@code parity/api.src.ts}.
 *
 * <p>{@code parity/run.mjs} runs this file by itself, against the library as a module: there it cannot be compiled if
 * it uses anything a user cannot.
 */
public final class ApiReplay {
    /**
     * One entry of the golden: a function with its arguments, or a constant.
     *
     * @param name the TypeScript name
     */
    public record Call(String id, String name, List<Object> args) {
    }

    private final Session session;
    private final Map<String, Call> calls = new HashMap<>();
    private final Map<String, Object> results = new HashMap<>();

    /** Runs calls on one session, in any order. */
    public ApiReplay(Session session, List<Call> calls) {
        this.session = session;
        calls.forEach(call -> this.calls.put(call.id(), call));
    }

    /** Writes one line for each call: {@code {"id", "result"}}. The argument is the golden's path. */
    public static void main(String[] args) throws IOException {
        List<Call> calls = read(Path.of(args[0]));
        ApiReplay replay = new ApiReplay(new Session(), calls);
        StringBuilder out = new StringBuilder();
        for (Call call : calls) {
            out.append("{\"id\":").append(Panchang.toJson(call.id())).append(",\"result\":");
            out.append(replay.run(call)).append("}\n");
        }
        System.out.write(out.toString().getBytes(StandardCharsets.UTF_8));
        System.out.flush();
    }

    /** The calls in the order of the golden. */
    @SuppressWarnings("unchecked")
    public static List<Call> read(Path golden) throws IOException {
        Map<String, Object> file = object(new Parser(Files.readString(golden)).document());
        return ((List<Object>) file.get("calls")).stream().map(ApiReplay::object).map(call -> {
            Object name = call.containsKey("fn") ? call.get("fn") : call.get("value");
            return new Call(
                (String) call.get("id"), (String) name, (List<Object>) call.getOrDefault("args", List.of()));
        }).toList();
    }

    /** The result as JSON, an error being {@code {"_error": code}}. */
    public String run(Call call) {
        try {
            Args args = new Args(call.args());
            Object result = call(call.name(), args);
            args.finish();
            results.put(call.id(), result);
            return Panchang.toJson(result);
        } catch (PanchangException e) {
            return "{\"_error\":" + Panchang.toJson(e.code().value()) + "}";
        } catch (RuntimeException e) {
            throw new IllegalStateException(call.id(), e);
        }
    }

    // ── Results the library has in another form ────────────────────────────

    /** The values under the names they belong to, as the TypeScript has them. */
    private static <K, V> Map<K, V> keyed(List<K> keys, List<V> values) {
        if (keys.size() != values.size()) {
            throw new IllegalStateException(keys.size() + " keys for " + values.size() + " values");
        }
        Map<K, V> out = new LinkedHashMap<>();
        for (int i = 0; i < keys.size(); i++) {
            out.put(keys.get(i), values.get(i));
        }
        return out;
    }

    /** A rule, or the window of one, as TypeScript has it: what is off is left out. */
    private static Map<String, Object> ruleJson(Record rule) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            for (RecordComponent component : rule.getClass().getRecordComponents()) {
                Object value = component.getAccessor().invoke(rule);
                // This one is on unless it is turned off.
                boolean usual = component.getName().equals("varaTithiYogas") == Boolean.TRUE.equals(value);
                boolean off = value == null || value.equals(List.of()) || value instanceof Boolean && usual;
                if (!off) {
                    out.put(component.getName(), value instanceof MuhurtaWindowRule window ? ruleJson(window) : value);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    // ── The public API ─────────────────────────────────────────────────────

    private Object constant(String name) {
        return switch (name) {
            case "ALL_SAHAM_NAMES" -> Panchang.ALL_SAHAM_NAMES;
            case "ASHTOTTARI_ORDER" -> Panchang.ASHTOTTARI_ORDER;
            case "ASHTOTTARI_YEARS" -> keyed(Panchang.ASHTOTTARI_ORDER, Panchang.ASHTOTTARI_YEARS);
            case "CHARA_RASHI_YEARS" -> Panchang.CHARA_RASHI_YEARS;
            case "GRAHA_ABBR" -> keyed(List.of(GrahaName.values()), Panchang.GRAHA_ABBR);
            case "IST_OFFSET_MINUTES" -> Panchang.IST_OFFSET_MINUTES;
            case "IST_TIMEZONE" -> Panchang.IST_TIMEZONE;
            case "MODERN_REFERENCE" -> Panchang.MODERN_REFERENCE;
            case "SAMA_PADA_RASHIS" -> Panchang.SAMA_PADA_RASHIS;
            case "TRADITIONAL_REFERENCE" -> Panchang.TRADITIONAL_REFERENCE;
            case "VISHAMA_PADA_RASHIS" -> Panchang.VISHAMA_PADA_RASHIS;
            case "YOGINI_ORDER" -> Panchang.YOGINI_ORDER;
            case "YOGINI_PLANET" -> keyed(Panchang.YOGINI_ORDER, Panchang.YOGINI_PLANET);
            case "YOGINI_YEARS" -> keyed(Panchang.YOGINI_ORDER, Panchang.YOGINI_YEARS);
            case "STOCK_MUHURTA_RULES" -> {
                Map<String, Object> out = new LinkedHashMap<>();
                Panchang.stockMuhurtaRules().forEach(rule -> out.put(rule.occasion(), ruleJson(rule)));
                yield out;
            }
            // Each stock rule is a constant too, such as vivahRule.
            default -> ruleJson(stockRule(name.replaceFirst("Rule$", "")));
        };
    }

    private static MuhurtaRule stockRule(String occasion) {
        MuhurtaRule rule = Panchang.stockMuhurtaRule(occasion);
        if (rule == null) {
            throw new IllegalStateException("the replay does not know " + occasion);
        }
        return rule;
    }

    private Object call(String name, Args a) {
        Session s = session;
        return switch (name) {
            case "referenceLocation" -> Panchang.referenceLocation(a.member(0, ReferenceMode.class));
            case "resolveLocation" ->
                Panchang.resolveLocation(a.has(0) ? a.location(0) : null, a.member(1, ReferenceMode.class));
            case "formatInZone" -> Panchang.formatInZone(a.date(0), a.integer(1));

            case "getDailyPanchang" ->
                s.dailyPanchang(a.date(0), a.location(1), a.options(2, PanchangOptions.of(a.zone(2)), "timezone"));
            case "getInstantPanchang" ->
                s.instantPanchang(a.date(0), a.location(1), a.options(2, InstantPanchangOptions.defaults()));
            case "getSunrise" -> s.sunrise(a.date(0), a.location(1), a.number(2));
            case "getSunset" -> s.sunset(a.date(0), a.location(1), a.number(2));
            case "getMoonrise" -> s.moonrise(a.date(0), a.location(1), a.number(2));
            case "getMoonset" -> s.moonset(a.date(0), a.location(1), a.number(2));
            case "getAyanamsa" -> Panchang.ayanamsa(a.date(0), a.ayanamsa(1));
            case "getSiderealSunLongitude" -> s.siderealSunLongitude(a.date(0), a.ayanamsa(1));
            case "getSiderealMoonLongitude" -> s.siderealMoonLongitude(a.date(0), a.ayanamsa(1));

            case "computeRashiChart" -> s.rashiChart(a.date(0), a.location(1), a.birthOptions(2));
            case "computeNavamsa" -> s.navamsa(a.date(0), a.location(1), a.birthOptions(2));
            case "computeBhava" -> s.bhava(a.date(0), a.location(1), a.birthOptions(2));
            case "computeShadbala" -> s.shadbala(a.date(0), a.location(1), a.birthOptions(2));
            case "computeBhavaBala" -> s.bhavaBala(a.date(0), a.location(1), a.birthOptions(2));
            case "computeUpagrahas" -> s.upagrahas(a.date(0), a.location(1), a.birthOptions(2));
            case "computeKpCuspalSubLords" -> s.kpCuspalSubLords(a.date(0), a.location(1), a.birthOptions(2));
            case "computePrashnaChart" -> s.prashnaChart(a.date(0), a.location(1), a.birthOptions(2));
            case "computeDivisionalChart" ->
                s.divisionalChart(a.date(0), a.location(1), a.member(2, Divisional.class), a.birthOptions(3));
            case "computeLagna" -> s.lagna(a.date(0), a.location(1), a.ayanamsa(2), a.language(3));
            case "computeHoraLagna" -> s.horaLagna(a.date(0), a.location(1), a.ayanamsa(2), a.language(3));
            case "computeGhatiLagna" -> s.ghatiLagna(a.date(0), a.location(1), a.ayanamsa(2), a.language(3));
            case "computeBhavaLagna" -> s.bhavaLagna(a.date(0), a.location(1), a.ayanamsa(2), a.language(3));
            case "computeSripatiLagna" -> Boolean.TRUE.equals(a.onlyOption(4, "includeCusps"))
                ? s.sripatiLagnaWithCusps(a.date(0), a.location(1), a.ayanamsa(2), a.language(3))
                : s.sripatiLagna(a.date(0), a.location(1), a.ayanamsa(2), a.language(3));
            case "computePlanetaryPositions" -> s.planetaryPositions(
                a.date(0), a.ayanamsa(1), a.indexName(2), a.indexName(3),
                a.has(4) ? a.member(4, NodeType.class) : NodeType.MEAN);
            case "computeVarshaphala" ->
                s.varshaphala(a.date(0), a.integer(1), a.location(2), a.birthOptions(3));
            case "computeTithiPravesha" ->
                s.tithiPravesha(a.date(0), a.integer(1), a.location(2), a.birthOptions(3));

            case "computeArgala" -> Panchang.argala(a.chart(0), a.options(1, ArgalaOptions.defaults()));
            case "computeArudhas" -> Panchang.arudhas(a.chart(0), a.language(1));
            case "computeAshtakavarga" ->
                Panchang.ashtakavarga(a.chart(0), a.options(1, AshtakavargaOptions.defaults()));
            case "computeAspects" -> Panchang.aspects(a.chart(0), a.options(1, AspectsOptions.defaults()));
            case "computeJaiminiKarakas" -> {
                Object variant = a.onlyOption(1, "variant");
                if ("8-jaimini".equals(variant)) {
                    yield Panchang.jaimini8Karakas(a.chart(0));
                }
                if (variant != null && !variant.equals("7-parashara")) {
                    throw new IllegalStateException("no variant is " + variant);
                }
                yield Panchang.jaiminiKarakas(a.chart(0));
            }
            case "computeKaalSarp" -> Panchang.kaalSarp(a.chart(0));
            case "computeMangalDosha" -> Panchang.mangalDosha(a.chart(0));
            case "computePitruDosha" -> Panchang.pitruDosha(a.chart(0));
            case "computeKpSignificators" -> Panchang.kpSignificators(a.chart(0));
            case "computeYogas" -> Panchang.yogas(a.chart(0), a.options(1, ComputeYogasOptions.defaults()));
            case "computeMangalCompatibility" -> Panchang.mangalCompatibility(a.chart(0), a.chart(1));

            case "computeVimshottariDasha" -> Panchang.vimshottariDasha(a.date(0), a.number(1), a.date(2));
            case "computeAshtottariDasha" -> Panchang.ashtottariDasha(a.date(0), a.number(1), a.date(2));
            case "computeYoginiDasha" -> Panchang.yoginiDasha(a.date(0), a.number(1), a.date(2));
            case "computeVimshottariDashaFromBirth" ->
                s.vimshottariDashaFromBirth(a.date(0), a.ayanamsa(1), a.date(2));
            case "computeVimshottariPratyantar" ->
                Panchang.vimshottariPratyantar((AntarDasha) a.result(0));
            case "computeVimshottariPratyantarIn" ->
                Panchang.vimshottariPratyantarIn((MahaDasha) a.result(0), (AntarDasha) a.result(1));
            case "computeCharaDasha" -> s.charaDasha(a.date(0), a.location(1), a.ayanamsa(2), a.date(3));
            case "computeNarayanDasha" -> {
                Map<String, Object> options = new LinkedHashMap<>(object(a.need(3)));
                Instant asOf = date(options.remove("asOfDate"));
                Object duration = options.remove("duration");
                if (!options.isEmpty() || !Arrays.asList(null, "fixed", "variable").contains(duration)) {
                    throw new IllegalStateException("options that are not known: " + a.need(3));
                }
                yield "variable".equals(duration)
                    ? s.narayanDashaVariable(a.date(0), a.location(1), a.ayanamsa(2), asOf)
                    : s.narayanDasha(a.date(0), a.location(1), a.ayanamsa(2), asOf);
            }
            case "computeSadeSati" -> s.sadeSati(a.integer(0), a.date(1), a.ayanamsa(2));

            case "computeAshtakoot" -> Panchang.ashtakoot(
                a.natalMoon(0), a.natalMoon(1), a.options(2, AshtakootOptions.defaults()));
            case "computePathuPorutham" -> Panchang.pathuPorutham(a.natalMoon(0), a.natalMoon(1));
            case "computeKpSubLord" -> Panchang.kpSubLord(a.number(0));
            case "computeDignity" -> Panchang.dignity(a.member(0, GrahaName.class), a.integer(1));
            case "computeChandraBalam" -> Panchang.chandraBalam(a.integer(0), a.integer(1), a.language(2));
            case "computeTarabala" -> Panchang.tarabala(a.integer(0), a.integer(1), a.language(2));
            case "computeAnandadiYoga" -> Panchang.anandadiYoga(a.integer(0), a.integer(1), a.language(2));
            case "computeGandaMula" -> Panchang.gandaMula(a.integer(0), a.language(1));
            case "computePanchaka" -> Panchang.panchaka(a.number(0));
            case "classifyPanchaka" -> Panchang.classifyPanchaka(a.integer(0));
            case "isPanchakaDosha" -> Panchang.isPanchakaDosha(a.member(0, PanchakaType.class));
            case "computeVaraTithiYogas" -> Panchang.varaTithiYogas(a.integer(0), a.integer(1));

            case "computeRahuKalam" -> Panchang.rahuKalam(a.date(0), a.date(1), a.integer(2));
            case "computeGulikaKalam" -> Panchang.gulikaKalam(a.date(0), a.date(1), a.integer(2));
            case "computeYamaganda" -> Panchang.yamaganda(a.date(0), a.date(1), a.integer(2));
            case "computeAbhijitMuhurta" ->
                Panchang.abhijitMuhurta(a.date(0), a.date(1), a.has(2) ? a.integer(2) : null);
            case "computeBrahmaMuhurta" -> Panchang.brahmaMuhurta(a.date(0), a.date(1));
            case "computeVijayaMuhurta" -> Panchang.vijayaMuhurta(a.date(0), a.date(1));
            case "computeMadhyahna" -> Panchang.madhyahna(a.date(0), a.date(1));
            case "computeNishitaMuhurta" -> Panchang.nishitaMuhurta(a.date(0), a.date(1));
            case "computeSayahnaSandhya" -> Panchang.sayahnaSandhya(a.date(0), a.date(1));
            case "computeGodhuliMuhurta" -> Panchang.godhuliMuhurta(a.date(0));
            case "computePratahSandhya" -> Panchang.pratahSandhya(a.date(0), a.date(1), a.date(2));
            case "computeDoGhati" -> Panchang.doGhati(
                a.date(0), a.date(1), a.date(2), a.indexName(3), a.qualityName(4));
            case "computeGowriPanchangam" -> Panchang.gowriPanchangam(
                a.date(0), a.date(1), a.date(2), a.integer(3), a.indexName(4), a.qualityName(5));
            case "computeAmritKalaWindows" -> Panchang.amritKalaWindows(a.date(0), a.date(1), a.longitude(2));
            case "computeVarjyamWindows" -> Panchang.varjyamWindows(a.date(0), a.date(1), a.longitude(2));
            case "computePanchakaRahita" -> Panchang.panchakaRahita(a.date(0), a.date(1), a.longitude(2));
            case "computeVarjyam" -> Panchang.varjyam(a.integer(0), a.date(1), a.date(2), a.longitude(3));
            case "findPanchakaOnset" -> Panchang.findPanchakaOnset(a.date(0), a.longitude(1));

            case "getUpcomingSolarEclipse" ->
                s.upcomingSolarEclipse(a.date(0), a.location(1), a.number(2), a.language(3));
            case "getUpcomingLunarEclipse" ->
                s.upcomingLunarEclipse(a.date(0), a.location(1), a.number(2), a.language(3));
            case "isEclipseVisibleAnyPhase" ->
                s.isEclipseVisibleAnyPhase((EclipseInfo) a.result(0), a.location(1));
            case "getEclipseDuringDay" -> {
                SyzygyLongitudes own = null;
                if (a.has(4)) {
                    Map<String, Object> given = object(a.need(4));
                    own = new SyzygyLongitudes(
                        longitudeOf(given.get("tropicalMoon")), longitudeOf(given.get("tropicalSun")));
                }
                yield s.eclipseDuringDay(a.date(0), a.date(1), a.location(2), a.language(3), own);
            }
            case "computeEclipsesInRange" -> s.eclipsesInRange(a.date(0), a.date(1), a.location(2));
            case "computeEclipsesForYear" -> s.eclipsesForYear(a.integer(0), a.location(1), a.onlyZone(2));
            case "getUpcomingEclipses" -> s.upcomingEclipses(a.date(0), a.location(1), a.integer(2));
            // The first is the deprecated name, which is not ported.
            case "getMoonPhasesInRange", "computeMoonPhasesInRange" -> s.moonPhasesInRange(a.date(0), a.date(1));
            case "computeMoonPhasesForYear" -> s.moonPhasesForYear(a.integer(0), a.onlyZone(1));

            case "computeEkadashiDatesForYear" ->
                s.ekadashiDatesForYear(a.integer(0), a.location(1), a.listingOptions(2));
            case "computeSankrantisForYear" ->
                s.sankrantisForYear(a.integer(0), a.location(1), a.listingOptions(2));
            case "computeFestivalsForYear" ->
                s.festivalsForYear(a.integer(0), a.location(1), a.listingOptions(2));
            case "computeFestivalsInRange" ->
                s.festivalsInRange(a.date(0), a.date(1), a.location(2), a.listingOptions(3));
            case "getHinduNewYear" -> s.hinduNewYear(
                a.integer(0), region(a.need(1)), a.location(2),
                a.options(3, ConvertOptions.of(a.zone(3)), "timezone"));
            case "convertGregorianToHindu" -> s.convertGregorianToHindu(
                a.date(0), a.location(1), a.options(2, ConvertOptions.of(a.zone(2)), "timezone"));
            case "convertHinduToGregorian" -> s.convertHinduToGregorian(
                a.hinduDate(0), a.location(1), a.options(2, ConvertOptions.of(a.zone(2)), "timezone"));
            case "getKaliYugaYear" -> s.kaliYugaYear(a.date(0));
            case "computeSamvat" -> s.samvat(a.date(0));

            case "scoreMuhurta" -> s.scoreMuhurta(a.date(0), a.location(1), a.rule(2), a.scoreOptions(3));
            // The first is the deprecated name, which is not ported.
            case "findAuspiciousDates", "computeAuspiciousDatesInRange" ->
                s.auspiciousDatesInRange(a.rule(0), a.date(1), a.date(2), a.location(3), a.scoreOptions(4));
            case "computeAuspiciousDatesForYear" ->
                s.auspiciousDatesForYear(a.integer(0), a.rule(1), a.location(2), a.scoreOptions(3));

            case "buildFestivalsTable" -> s.buildFestivalsTable(a.options(0, BuildFestivalsTableOptions.of(
                a.place(0), a.whole(0, "timezoneOffsetMinutes"), a.whole(0, "startYear"), a.whole(0, "endYear"))));
            case "buildEclipsesTable" -> s.buildEclipsesTable(a.options(0, BuildEclipsesTableOptions.of(
                a.place(0), a.whole(0, "timezoneOffsetMinutes"), a.whole(0, "startYear"), a.whole(0, "endYear"))));
            case "buildMoonPhasesTable" -> s.buildMoonPhasesTable(a.options(0, BuildMoonPhasesTableOptions.of(
                a.whole(0, "timezoneOffsetMinutes"), a.whole(0, "startYear"), a.whole(0, "endYear"))));
            case "buildMuhurtaTable" -> s.buildMuhurtaTable(a.options(0, BuildMuhurtaTableOptions.of(
                ruleOf(object(a.need(0)).get("rule")), a.place(0), a.whole(0, "timezoneOffsetMinutes"),
                a.whole(0, "startYear"), a.whole(0, "endYear"))));

            case "readFestivalsYearRange" -> Tables.readFestivalsYearRange(a.festivals());
            case "readFestivalsForYear" ->
                Tables.readFestivalsForYear(a.festivals(), a.integer(1), a.language(2));
            case "readFestivalsForDate" -> a.need(1) instanceof String day
                ? Tables.readFestivalsForDate(a.festivals(), day, a.language(2))
                : Tables.readFestivalsForDate(a.festivals(), a.date(1), a.language(2));
            case "readEclipsesYearRange" -> Tables.readEclipsesYearRange((EclipsesFile) a.result(0));
            case "readEclipsesForYear" ->
                Tables.readEclipsesForYear((EclipsesFile) a.result(0), a.integer(1), a.language(2));
            case "readEclipsesForDate" -> a.need(1) instanceof String day
                ? Tables.readEclipsesForDate((EclipsesFile) a.result(0), day, a.language(2))
                : Tables.readEclipsesForDate((EclipsesFile) a.result(0), a.date(1), a.language(2));
            case "readMoonPhasesYearRange" -> Tables.readMoonPhasesYearRange(a.phases());
            case "readMoonPhasesForYear" ->
                Tables.readMoonPhasesForYear(a.phases(), a.integer(1), a.language(2));
            case "readMoonPhasesForDate" -> a.need(1) instanceof String day
                ? Tables.readMoonPhasesForDate(a.phases(), day, a.language(2))
                : Tables.readMoonPhasesForDate(a.phases(), a.date(1), a.language(2));
            case "readMuhurtaYearRange" -> Tables.readMuhurtaYearRange((MuhurtaFile) a.result(0));
            case "readMuhurtaOccasion" -> Tables.readMuhurtaOccasion((MuhurtaFile) a.result(0));
            case "readMuhurtaForYear" -> Tables.readMuhurtaForYear((MuhurtaFile) a.result(0), a.integer(1));
            case "readMuhurtaForDate" -> a.need(1) instanceof String day
                ? Tables.readMuhurtaForDate((MuhurtaFile) a.result(0), day)
                : Tables.readMuhurtaForDate((MuhurtaFile) a.result(0), a.date(1));
            case "readBestMuhurtaDays" -> Tables.readBestMuhurtaDays((MuhurtaFile) a.result(0), a.integer(1));
            default -> constant(name);
        };
    }

    // ── Arguments ──────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object value) {
        return (Map<String, Object>) value;
    }

    /** The value under a key an object must have. */
    private static Object field(Object value, String key) {
        Object found = object(value).get(key);
        if (found == null) {
            throw new IllegalStateException("no " + key + " in " + value);
        }
        return found;
    }

    private static int whole(Object value) {
        int whole = ((Double) value).intValue();
        if (whole != (Double) value) {
            throw new IllegalStateException("not a whole number: " + value);
        }
        return whole;
    }

    private static <E extends Enum<E> & StringEnum> E member(Object text, Class<E> type) {
        for (E member : type.getEnumConstants()) {
            if (member.value().equals(text)) {
                return member;
            }
        }
        throw new IllegalStateException("no " + type.getSimpleName() + " is " + text);
    }

    private static Instant date(Object value) {
        return Instant.parse((String) field(value, "$date"));
    }

    private static Timezone zoneOf(Object value) {
        return value instanceof String name ? Timezone.name(name) : Timezone.offset(whole(value));
    }

    /** The three names from before the states had their own are not ported. */
    private static FestivalRegion region(Object value) {
        return switch ((String) value) {
            case "tamil" -> FestivalRegion.TAMIL_NADU;
            case "bengal" -> FestivalRegion.WEST_BENGAL;
            case "north-india" -> FestivalRegion.ALL;
            default -> member(value, FestivalRegion.class);
        };
    }

    private MuhurtaRule ruleOf(Object value) {
        if (object(value).get("$stockRule") instanceof String occasion) {
            return stockRule(occasion);
        }
        return with(MuhurtaRule.of((String) field(value, "occasion")), value);
    }

    private static GeoLocation locationOf(Object value) {
        Map<String, Object> given = new LinkedHashMap<>(object(value));
        GeoLocation out = new GeoLocation(
            (Double) given.remove("latitude"), (Double) given.remove("longitude"), (Double) given.remove("elevation"));
        if (!given.isEmpty()) {
            throw new IllegalStateException("a location has no " + given.keySet());
        }
        return out;
    }

    /** The result of an earlier call, or a value inside it. The call is made first if it has not been. */
    private Object resultOf(Object value) {
        String id = (String) field(value, "$result");
        if (!results.containsKey(id)) {
            run(calls.get(id));
        }
        Object at = results.get(id);
        for (Object step : (List<?>) object(value).getOrDefault("path", List.of())) {
            try {
                at = step instanceof String name
                    ? at.getClass().getMethod(name).invoke(at) : ((List<?>) at).get(whole(step));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return at;
    }

    private ToDoubleFunction<Instant> longitudeOf(Object value) {
        Map.Entry<String, Object> form = object(value).entrySet().iterator().next();
        return switch (form.getKey()) {
            case "$siderealMoon" -> {
                AyanamsaType ayanamsa = member(form.getValue(), AyanamsaType.class);
                yield at -> session.siderealMoonLongitude(at, ayanamsa);
            }
            case "$tropicalMoon" -> {
                double shift = (Double) form.getValue();
                yield at -> session.siderealMoonLongitude(at, AyanamsaType.LAHIRI)
                    + Panchang.ayanamsa(at, AyanamsaType.LAHIRI) + shift;
            }
            case "$tropicalSun" -> {
                double shift = (Double) form.getValue();
                yield at -> session.siderealSunLongitude(at, AyanamsaType.LAHIRI)
                    + Panchang.ayanamsa(at, AyanamsaType.LAHIRI) + shift;
            }
            default -> throw new IllegalStateException("no longitude is " + form.getKey());
        };
    }

    /**
     * Options with each value of a JSON object set by the method for it: {@code withAyanamsa} for {@code ayanamsa}. One
     * that has no method is an error, since it would otherwise be dropped in silence.
     *
     * @param known the keys that are in {@code options} already and have no method, or need none
     */
    @SuppressWarnings("unchecked")
    private <T> T with(T options, Object given, String... known) {
        T out = options;
        for (Map.Entry<String, Object> entry : object(given).entrySet()) {
            String key = entry.getKey();
            if (entry.getValue() == null || Arrays.asList(known).contains(key)) {
                continue;
            }
            String name = "with" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
            try {
                Method method = Arrays.stream(options.getClass().getMethods())
                    .filter(m -> m.getName().equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalStateException(options.getClass() + " has no " + name));
                out = (T) method.invoke(out, as(entry.getValue(), method.getGenericParameterTypes()[0]));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Object as(Object value, Type type) {
        if (type instanceof ParameterizedType list) {
            List<Object> items = ((List<Object>) value).stream()
                .map(item -> as(item, list.getActualTypeArguments()[0])).toList();
            return list.getRawType() == Set.class ? new LinkedHashSet<>(items) : items;
        }
        if (type == int.class || type == Integer.class) {
            return whole(value);
        }
        if (type == boolean.class || type == Double.class || type == String.class) {
            return value;
        }
        if (type == GeoLocation.class) {
            return locationOf(value);
        }
        if (type == FestivalRegion.class) {
            return region(value);
        }
        if (type == MuhurtaRule.class) {
            return ruleOf(value);
        }
        if (type == MuhurtaWindowRule.class) {
            return with(MuhurtaWindowRule.defaults(), value);
        }
        if (type == DivisionalChart.class) {
            return resultOf(value);
        }
        if (type instanceof Class<?> c && c.isEnum()) {
            return member(value, (Class) c);
        }
        throw new IllegalStateException("no value of " + type);
    }

    /** The arguments of one call by position. One that is never read is an error: see {@link #finish}. */
    private final class Args {
        private final List<Object> raw;
        private final Set<Integer> read = new HashSet<>();

        Args(List<Object> raw) {
            this.raw = raw;
        }

        void finish() {
            if (IntStream.range(0, raw.size()).anyMatch(i -> !read.contains(i))) {
                throw new IllegalStateException("an argument was never read");
            }
        }

        boolean has(int i) {
            read.add(i);
            return i < raw.size() && raw.get(i) != null;
        }

        Object need(int i) {
            if (!has(i)) {
                throw new IllegalStateException("argument " + i + " is missing");
            }
            return raw.get(i);
        }

        Instant date(int i) {
            return ApiReplay.date(need(i));
        }

        int integer(int i) {
            return ApiReplay.whole(need(i));
        }

        double number(int i) {
            return (Double) need(i);
        }

        GeoLocation location(int i) {
            return locationOf(need(i));
        }

        GeoLocation place(int i) {
            return locationOf(field(need(i), "location"));
        }

        int whole(int i, String key) {
            return ApiReplay.whole(field(need(i), key));
        }

        <E extends Enum<E> & StringEnum> E member(int i, Class<E> type) {
            return ApiReplay.member(need(i), type);
        }

        AyanamsaType ayanamsa(int i) {
            return has(i) ? member(i, AyanamsaType.class) : AyanamsaType.LAHIRI;
        }

        Language language(int i) {
            return has(i) ? member(i, Language.class) : Language.EN;
        }

        <T> T options(int i, T defaults, String... known) {
            return has(i) ? with(defaults, need(i), known) : defaults;
        }

        BirthChartOptions birthOptions(int i) {
            return options(i, BirthChartOptions.defaults());
        }

        YearlyListingOptions listingOptions(int i) {
            return options(i, YearlyListingOptions.of(zone(i)), "timezone");
        }

        MuhurtaScoreOptions scoreOptions(int i) {
            return options(i, MuhurtaScoreOptions.of(zone(i)), "timezone");
        }

        /** The only option of a function that has no record of them, or null when it was left out. */
        Object onlyOption(int i, String key) {
            if (!has(i)) {
                return null;
            }
            if (!object(need(i)).keySet().equals(Set.of(key))) {
                throw new IllegalStateException("an option that is not known: " + need(i));
            }
            return field(need(i), key);
        }

        Timezone zone(int i) {
            return zoneOf(field(need(i), "timezone"));
        }

        Timezone onlyZone(int i) {
            return zoneOf(onlyOption(i, "timezone"));
        }

        Object result(int i) {
            return resultOf(need(i));
        }

        BirthChart chart(int i) {
            return (BirthChart) result(i);
        }

        ToDoubleFunction<Instant> longitude(int i) {
            return longitudeOf(need(i));
        }

        /** {@code {"$name": prefix}}, a function that puts the prefix before its argument. */
        IntFunction<String> indexName(int i) {
            return has(i) ? index -> field(need(i), "$name") + Integer.toString(index) : null;
        }

        Function<ChoghadiyaQuality, String> qualityName(int i) {
            return quality -> field(need(i), "$name") + quality.value();
        }

        MuhurtaRule rule(int i) {
            return ruleOf(need(i));
        }

        NatalMoon natalMoon(int i) {
            Map<String, Object> given = new LinkedHashMap<>(object(need(i)));
            List<Integer> values = Stream.of("rashi", "nakshatra", "lagnaRashi", "navamsaRashi", "nakshatraPada")
                .map(given::remove).map(value -> value == null ? null : ApiReplay.whole(value)).toList();
            if (!given.isEmpty()) {
                throw new IllegalStateException("a natal Moon has no " + given.keySet());
            }
            return new NatalMoon(values.get(0), values.get(1), values.get(2), values.get(3), values.get(4));
        }

        HinduDateCoords hinduDate(int i) {
            Map<String, Object> given = new LinkedHashMap<>(object(need(i)));
            HinduDateCoords out = new HinduDateCoords(
                ApiReplay.whole(given.remove("vikramSamvat")), ApiReplay.whole(given.remove("masaIndex")),
                ApiReplay.member(given.remove("paksha"), Paksha.class), ApiReplay.whole(given.remove("pakshaTithi")),
                Boolean.TRUE.equals(given.remove("adhikaOnly")));
            if (!given.isEmpty()) {
                throw new IllegalStateException("a Hindu date has no " + given.keySet());
            }
            return out;
        }

        /**
         * The golden's own file of the first format has no {@code _meta.region}. TypeScript does not look, but its type
         * demands one, every published file has one, and the library refuses a file without it.
         */
        AnyFestivalsFile festivals() {
            if (object(need(0)).containsKey("$result")) {
                return (AnyFestivalsFile) result(0);
            }
            Map<String, Object> file = new LinkedHashMap<>(object(need(0)));
            Map<String, Object> meta = new LinkedHashMap<>(object(file.get("_meta")));
            if (meta.put("region", "all") != null) {
                throw new IllegalStateException("the file has a region");
            }
            file.put("_meta", meta);
            return AnyFestivalsFile.fromJson(Panchang.toJson(file));
        }

        AnyMoonPhasesFile phases() {
            return object(need(0)).containsKey("$result")
                ? (AnyMoonPhasesFile) result(0) : AnyMoonPhasesFile.fromJson(Panchang.toJson(need(0)));
        }
    }

    /** JSON as maps, lists, strings, {@code Double}, {@code Boolean} and null. The JDK has no parser. */
    private static final class Parser {
        private static final Pattern TOKEN =
            Pattern.compile("\\s*([\\[\\]{}:,]|\"(?:[^\"\\\\]|\\\\.)*+\"|[^\\s\\[\\]{}:,\"]+)");
        private final Matcher matcher;
        private String next;

        Parser(String text) {
            matcher = TOKEN.matcher(text);
            advance();
        }

        Object document() {
            Object value = value();
            if (next != null) {
                throw new IllegalStateException("text after the value: " + next);
            }
            return value;
        }

        private String advance() {
            String token = next;
            next = matcher.lookingAt() ? matcher.group(1) : null;
            matcher.region(next == null ? matcher.regionEnd() : matcher.end(), matcher.regionEnd());
            return token;
        }

        private boolean take(String token) {
            boolean found = token.equals(next);
            if (found) {
                advance();
            }
            return found;
        }

        private void expect(String token) {
            if (!take(token)) {
                throw new IllegalStateException("not " + token + " but " + next);
            }
        }

        private Object value() {
            if (take("{")) {
                Map<String, Object> out = new LinkedHashMap<>();
                while (!take("}")) {
                    if (!out.isEmpty()) {
                        expect(",");
                    }
                    String key = string(advance());
                    expect(":");
                    out.put(key, value());
                }
                return out;
            }
            if (take("[")) {
                List<Object> out = new ArrayList<>();
                while (!take("]")) {
                    if (!out.isEmpty()) {
                        expect(",");
                    }
                    out.add(value());
                }
                return out;
            }
            String token = advance();
            return switch (token) {
                case "null" -> null;
                case "true" -> true;
                case "false" -> false;
                default -> token.startsWith("\"") ? string(token) : (Object) Double.valueOf(token);
            };
        }

        private static String string(String token) {
            String text = token.substring(1, token.length() - 1);
            if (text.contains("\\")) {
                throw new IllegalStateException("an escape, which this golden does not have: " + token);
            }
            return text;
        }
    }
}

package io.github.ishankgupta95.panchang.parity;

import static io.github.ishankgupta95.panchang.internal.astronomy.Sunrise.DEFAULT_LIMIT_DAYS;
import static io.github.ishankgupta95.panchang.internal.utils.Cancel.NEVER;

import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.internal.astronomy.Ayanamsa;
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
import io.github.ishankgupta95.panchang.internal.core.Panchaka;
import io.github.ishankgupta95.panchang.internal.core.Samvat;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.json.JsonWriter;
import io.github.ishankgupta95.panchang.internal.jyotish.Argala;
import io.github.ishankgupta95.panchang.internal.jyotish.Arudha;
import io.github.ishankgupta95.panchang.internal.jyotish.Ashtakavarga;
import io.github.ishankgupta95.panchang.internal.jyotish.Aspects;
import io.github.ishankgupta95.panchang.internal.jyotish.Bhava;
import io.github.ishankgupta95.panchang.internal.jyotish.ChandraBalam;
import io.github.ishankgupta95.panchang.internal.jyotish.Charts;
import io.github.ishankgupta95.panchang.internal.jyotish.Dasha;
import io.github.ishankgupta95.panchang.internal.jyotish.Dignity;
import io.github.ishankgupta95.panchang.internal.jyotish.Divisionals;
import io.github.ishankgupta95.panchang.internal.jyotish.Doshas;
import io.github.ishankgupta95.panchang.internal.jyotish.Karakas;
import io.github.ishankgupta95.panchang.internal.jyotish.KpSubLord;
import io.github.ishankgupta95.panchang.internal.jyotish.Lagna;
import io.github.ishankgupta95.panchang.internal.jyotish.Matching;
import io.github.ishankgupta95.panchang.internal.jyotish.PathuPorutham;
import io.github.ishankgupta95.panchang.internal.jyotish.Planets;
import io.github.ishankgupta95.panchang.internal.jyotish.Prashna;
import io.github.ishankgupta95.panchang.internal.jyotish.SadeSati;
import io.github.ishankgupta95.panchang.internal.jyotish.SahamsTables;
import io.github.ishankgupta95.panchang.internal.jyotish.Shadbala;
import io.github.ishankgupta95.panchang.internal.jyotish.Tarabala;
import io.github.ishankgupta95.panchang.internal.jyotish.TithiPravesha;
import io.github.ishankgupta95.panchang.internal.jyotish.Upagrahas;
import io.github.ishankgupta95.panchang.internal.jyotish.Varshaphala;
import io.github.ishankgupta95.panchang.internal.jyotish.Yogas;
import io.github.ishankgupta95.panchang.internal.muhurta.BuildMuhurtaTable;
import io.github.ishankgupta95.panchang.internal.muhurta.Engine;
import io.github.ishankgupta95.panchang.internal.muhurta.Rules;
import io.github.ishankgupta95.panchang.internal.muhurta.VaraTithiYogas;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Calendar.BuildEclipsesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildMoonPhasesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.ConvertOptions;
import io.github.ishankgupta95.panchang.types.Calendar.HinduCalendarCoords;
import io.github.ishankgupta95.panchang.types.Calendar.HinduDateCoords;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaType;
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
import io.github.ishankgupta95.panchang.types.Jyotish.NodeAspects;
import io.github.ishankgupta95.panchang.types.Jyotish.VimshottariDashaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.YogaType;
import io.github.ishankgupta95.panchang.types.Muhurta.BuildMuhurtaTableOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.Options.InstantPanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.Options.NodeType;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangSection;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.Results.InstantPanchangResult;
import io.github.ishankgupta95.panchang.types.StringEnum;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.LongStream;

/**
 * The Java half of the parity harness: writes the document of {@code parity/dump.src.ts} to stdout, for the stages this
 * port has reached. It is among the tests so that it is not in the library's jar.
 */
public final class Dump {
    /** {@code timezone} is a {@code Double} of minutes or a zone's name. */
    private record Location(String name, double latitude, double longitude, Object timezone) {
        GeoLocation geo() {
            return new GeoLocation(latitude, longitude, null);
        }

        Timezone zone() {
            return timezone instanceof Double minutes
                ? Timezone.offset(minutes.intValue()) : Timezone.name((String) timezone);
        }
    }

    private record Epoch(String name, long startMs, int days, int year) {
    }

    private static final List<Location> LOCATIONS = List.of(
        new Location("Pune", 18.5204, 73.8567, 330.0),
        new Location("Delhi", 28.6139, 77.2090, 330.0),
        new Location("Chennai", 13.0827, 80.2707, 330.0),
        new Location("NewYork", 40.7128, -74.0060, "America/New_York"),
        new Location("London", 51.5074, -0.1278, "Europe/London"),
        new Location("Reykjavik", 64.1466, -21.9426, 0.0));

    /** 1 June 1912, 1 January 2025 and 1 June 2088, at 0:00 UTC. */
    private static final List<Epoch> EPOCHS = List.of(
        new Epoch("1912", -1_817_251_200_000L, 60, 1912),
        new Epoch("2025", 1_735_689_600_000L, 200, 2025),
        new Epoch("2088", 3_736_886_400_000L, 60, 2088));

    private static final List<String> SHAPES =
        List.of("s1-default", "s2-narrow", "s3-hi", "s4-amanta-tn-raman", "s5-janma0");
    private static final List<String> INSTANT_SHAPES = List.of("i1-default", "i2-full");

    private static final Location POLAR = new Location("Longyearbyen", 78.2232, 15.6267, 60.0);

    private record Window(String name, long startMs) {
    }

    /** Twelve days each, from 15 June, 15 December, 15 April and 20 October 2025. */
    private static final List<Window> POLAR_WINDOWS = List.of(
        new Window("midnight-sun", 1_749_945_600_000L),
        new Window("polar-night", 1_765_756_800_000L),
        new Window("shoulder-spring", 1_744_675_200_000L),
        new Window("shoulder-autumn", 1_760_918_400_000L));
    private static final int POLAR_DAYS = 12;

    /** Those of the stage g2: all but the festivals. */
    private static final List<PanchangSection> SECTIONS =
        List.of(PanchangSection.ECLIPSE, PanchangSection.MOON_TIMES, PanchangSection.LUNAR_WINDOWS);

    private static final long DAY_MS = 86_400_000;

    /** 23 August 2026. */
    private static final long PIN_MS = 1_787_443_200_000L;
    private static final String PINNED_GENERATED_AT = "2026-08-23T00:00:00.000Z";

    private record ChartEvent(String name, long ms, GeoLocation loc) {
        ChartEvent(String name, long ms, double latitude, double longitude) {
            this(name, ms, new GeoLocation(latitude, longitude, null));
        }
    }

    private static final List<ChartEvent> CHART_EVENTS = List.of(
        new ChartEvent("e1-1912-pune", -1_816_115_870_000L, 18.5204, 73.8567),
        new ChartEvent("e2-1976-newyork", 215_819_220_000L, 40.7128, -74.0060),
        new ChartEvent("e3-1995-delhi", 808_464_600_000L, 28.6139, 77.2090),
        new ChartEvent("e4-2039-sydney", 2_184_318_671_000L, -33.8688, 151.2093),
        new ChartEvent("e5-2088-reykjavik", 3_738_506_733_000L, 64.1466, -21.9426));

    private static final List<Divisional> DIVISIONALS = List.of(
        Divisional.D2, Divisional.D3, Divisional.D7, Divisional.D10, Divisional.D12, Divisional.D30);

    private final JsonWriter out = JsonWriter.compact();

    private Dump() {
    }

    private void text(String key, String value) {
        out.key(key);
        out.string(value);
    }

    private void number(String key, double value) {
        out.key(key);
        out.number(value);
    }

    private void texts(String key, List<String> values) {
        out.key(key);
        out.beginArray();
        values.forEach(out::string);
        out.endArray();
    }

    private void object(String key) {
        out.key(key);
        out.beginObject();
    }

    private void locationFields(Location l) {
        text("name", l.name);
        number("latitude", l.latitude);
        number("longitude", l.longitude);
        if (l.timezone instanceof Double minutes) {
            number("timezone", minutes);
        } else {
            text("timezone", (String) l.timezone);
        }
    }

    private void writeMeta(String stage) {
        object("_meta");
        text("document", "panchang-ts parity dump (diff-compare half)");
        text("pinnedNow", JsNum.isoString(PIN_MS));
        text("generatedAtStamp", PINNED_GENERATED_AT);

        out.key("locations");
        out.beginArray();
        for (Location location : LOCATIONS) {
            out.beginObject();
            locationFields(location);
            out.endObject();
        }
        out.endArray();

        out.key("epochs");
        out.beginArray();
        for (Epoch epoch : EPOCHS) {
            out.beginObject();
            text("name", epoch.name);
            text("start", JsNum.isoString(epoch.startMs));
            number("days", epoch.days);
            number("year", epoch.year);
            out.endObject();
        }
        out.endArray();

        object("daySplit");
        int total = 0;
        for (Epoch epoch : EPOCHS) {
            number(epoch.name, epoch.days);
            total += epoch.days;
        }
        number("total", total);
        out.key("perLocation");
        out.bool(true);
        out.endObject();

        texts("shapes", SHAPES);
        texts("instantShapes", INSTANT_SHAPES);

        if (stage.equals("full")) {
            value("g2", null);
        } else {
            writeReduced(stage);
        }

        if (stage.equals("g3") || stage.equals("full")) {
            out.key("chartEvents");
            out.beginArray();
            for (ChartEvent event : CHART_EVENTS) {
                out.beginObject();
                text("name", event.name);
                text("iso", JsNum.isoString(event.ms));
                object("loc");
                number("latitude", event.loc.latitude());
                number("longitude", event.loc.longitude());
                out.endObject();
                out.endObject();
            }
            out.endArray();
        }

        object("polar");
        object("location");
        locationFields(POLAR);
        out.endObject();
        texts("windows", POLAR_WINDOWS.stream().map(Window::name).toList());
        out.endObject();

        object("pinnedLeaves");
        text("reason", "dasha.ts's five current* leaves read the wall clock; asOfDate injects it");
        text("leaves", "currentIndex, currentMahaDashaLord, currentYogini, currentRashi");
        text("asOf", PINNED_GENERATED_AT);
        out.endObject();
        out.endObject();
    }

    /** What a stage below full leaves out. */
    private void writeReduced(String stage) {
        object("g2");
        if (stage.equals("meta")) {
            text("mode", "PARITY_STAGE=meta: this header alone");
            text("note", "Nothing else is in the document. It is the first stage of a new port: "
                + "it needs the numbers, the text and the JSON writer, and no astronomy.");
        } else if (stage.equals("g3")) {
            text("mode", "PARITY_STAGE=g3: G2 plus the jyotish chart sections");
            texts("dailySections", SECTIONS.stream().map(PanchangSection::value).toList());
            out.key("instantFestivalsBlanked");
            out.bool(true);
            texts("omittedSections", List.of("yearly", "muhurta", "convert", "constants", "helpers", "tables"));
            text("note", "Adds charts, chartPairs and matching to the G2 document. The festival "
                + "exclusion is unchanged: festivals.ts / dayFestivals.ts are Stage G4 "
                + "in g3 too. `constants` and `helpers` are omitted deliberately rather "
                + "than by oversight: they are pure tables and enum totality, already "
                + "covered leaf-for-leaf by go/internal/**/testdata goldens, so emitting "
                + "them here would add 2 MB of document and no new information.");
        } else {
            text("mode", "PARITY_G2=1: the reduced document Stage G2 can answer");
            texts("dailySections", SECTIONS.stream().map(PanchangSection::value).toList());
            out.key("instantFestivalsBlanked");
            out.bool(true);
            texts("omittedSections", List.of("yearly", "charts", "chartPairs", "matching", "muhurta", "convert",
                "constants", "helpers", "tables"));
            text("note", "festivals.ts / dayFestivals.ts are deferred to Stage G4, so the daily "
                + "shapes are narrowed away from the festivals block and the instant "
                + "results have their festivals array blanked. Everything else in both "
                + "sections, including the eclipse block, is compared in full.");
        }
        out.endObject();
    }

    /** A result, or the error in its place. The text of an error is prose and is not compared. */
    private void put(String key, Supplier<Object> call) {
        Object value;
        try {
            value = call.get();
        } catch (PanchangException e) {
            object(key);
            object("_error");
            text("kind", "PanchangError");
            text("code", e.code().value());
            out.endObject();
            out.endObject();
            return;
        }
        value(key, value);
    }

    private void value(String key, Object value) {
        out.key(key);
        JsonValues.write(out, value);
    }

    private static String isoDay(long ms) {
        return JsNum.isoString(ms).substring(0, 10);
    }

    /** The options of each shape, in the order of {@link #SHAPES}. Only the stage full has every section. */
    private static List<PanchangOptions> shapes(Timezone timezone, boolean full) {
        PanchangOptions plain = PanchangOptions.of(timezone).withSections(full ? null : SECTIONS);
        return List.of(
            plain,
            plain.withSections(List.of()).withComputeEndTimes(false),
            plain.withLanguage(Language.HI),
            plain.withMasaSystem(MasaSystem.AMANTA).withRegion(FestivalRegion.TAMIL_NADU)
                .withAyanamsa(AyanamsaType.RAMAN),
            plain.withJanmaRashi(0).withJanmaNakshatra(0));
    }

    /** The options of each shape of an instant, in the order of {@link #INSTANT_SHAPES}. */
    private static List<InstantPanchangOptions> instantShapes() {
        InstantPanchangOptions plain = InstantPanchangOptions.defaults();
        return List.of(plain, new InstantPanchangOptions(AyanamsaType.RAMAN, Language.HI, plain.computeEndTimes(),
            MasaSystem.AMANTA, 0, 0, FestivalRegion.TAMIL_NADU));
    }

    private record Run(Location location, Epoch epoch) {
        String key(String when, String shape) {
            return location.name + "|" + epoch.name + "|" + when + "|" + shape;
        }
    }

    /** The time zone data and the caches of all threads, and whether the stage is full. */
    private record Shared(Session session, Ephemeris ephemeris, Zones zones, boolean full) {
    }

    private void writeDaily(Shared shared, Run run) {
        List<PanchangOptions> shapes = shapes(run.location.zone(), shared.full);
        for (int day = 0; day < run.epoch.days; day++) {
            long ms = run.epoch.startMs + day * DAY_MS;
            for (int i = 0; i < shapes.size(); i++) {
                PanchangOptions options = shapes.get(i);
                put(run.key(isoDay(ms), SHAPES.get(i)),
                    () -> shared.session.dailyPanchang(Instant.ofEpochMilli(ms), run.location.geo(), options));
            }
        }
    }

    /**
     * {@code getInstantPanchang} has no {@code sections} option, so its festivals are blanked afterwards, but not in
     * the stage full.
     */
    private static InstantPanchangResult instant(
        Shared shared, long ms, Location location, InstantPanchangOptions options) {
        InstantPanchangResult r = shared.session.instantPanchang(Instant.ofEpochMilli(ms), location.geo(), options);
        return r == null || shared.full ? r : new InstantPanchangResult(
            r.timestamp(), r.location(), r.ayanamsa(), r.sun(), r.moon(), r.angas(), r.calendar(),
            r.inauspicious(), r.specialYogas(), r.anandadiYoga(), List.of(), r.chandraBalam(), r.tarabala());
    }

    private void writeInstant(Shared shared, Run run) {
        long start = run.epoch.startMs;
        List<InstantPanchangOptions> shapes = instantShapes();
        LongStream.of(
            start + 17 * 60_000,
            start + 6 * 3_600_000 + 41 * 60_000 + 23_456,
            start + 37 * DAY_MS + 12 * 3_600_000,
            start + 53 * DAY_MS + DAY_MS - 1).forEach(ms -> {
                for (int i = 0; i < shapes.size(); i++) {
                    InstantPanchangOptions options = shapes.get(i);
                    put(run.key(JsNum.isoString(ms), INSTANT_SHAPES.get(i)),
                        () -> instant(shared, ms, run.location, options));
                }
            });
    }

    private static Instant orNull(OptionalLong ms) {
        return ms.isPresent() ? Instant.ofEpochMilli(ms.getAsLong()) : null;
    }

    private void writePolar(Shared shared, Window window) {
        Ephemeris ephemeris = new Ephemeris();
        GeoLocation geo = POLAR.geo();
        PanchangOptions options = shapes(POLAR.zone(), shared.full).get(0);
        for (int day = 0; day < POLAR_DAYS; day++) {
            long ms = window.startMs + day * DAY_MS;
            object(window.name + "|" + isoDay(ms));
            put("daily", () -> shared.session.dailyPanchang(Instant.ofEpochMilli(ms), geo, options));
            put("instant", () -> instant(shared, ms, POLAR, InstantPanchangOptions.defaults()));
            putRiseAndSet(ephemeris, ms, geo);
            if (shared.full) {
                put("convert", () -> Convert.convertGregorianToHindu(
                    ephemeris, shared.zones, ms, geo, ConvertOptions.of(POLAR.zone())));
            }
            out.endObject();
        }
    }

    private void putRiseAndSet(Ephemeris ephemeris, long ms, GeoLocation geo) {
        put("sunrise", () -> Instant.ofEpochMilli(Sunrise.computeSunrise(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
        put("sunset", () -> Instant.ofEpochMilli(Sunrise.computeSunset(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
        put("moonrise", () -> orNull(Moonrise.getMoonrise(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
        put("moonset", () -> orNull(Moonrise.getMoonset(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
    }

    /** What is not in a {@code put} is outside the TypeScript's {@code safe} too: there an error would end the dump. */
    private void writeChart(Ephemeris e, ChartEvent event) {
        long ms = event.ms;
        GeoLocation at = event.loc;
        AyanamsaType lahiri = AyanamsaType.LAHIRI;
        Language en = Language.EN;
        BirthChartOptions defaults = BirthChartOptions.defaults();
        object(event.name);

        IntFunction<String> index = Integer::toString;
        put("positionsMean", () -> Planets.computePlanetaryPositions(e, ms, lahiri, index, index, NodeType.MEAN));
        put("positionsTrue", () -> Planets.computePlanetaryPositions(e, ms, lahiri, index, index, NodeType.TRUE));

        put("lagna", () -> Lagna.computeLagna(e, ms, at, lahiri, en));
        put("lagnaHi", () -> Lagna.computeLagna(e, ms, at, lahiri, Language.HI));
        put("horaLagna", () -> Lagna.computeHoraLagna(e, ms, at, lahiri, en));
        put("ghatiLagna", () -> Lagna.computeGhatiLagna(e, ms, at, lahiri, en));
        put("bhavaLagna", () -> Lagna.computeBhavaLagna(e, ms, at, lahiri, en));
        put("sripatiLagna", () -> Lagna.computeSripatiLagna(e, ms, at, lahiri, en));
        put("sripatiCusps", () -> Lagna.computeSripatiLagnaWithCusps(e, ms, at, lahiri, en));

        object("bhava");
        for (HouseSystem system : List.of(HouseSystem.WHOLE_SIGN, HouseSystem.EQUAL, HouseSystem.PLACIDUS_KP)) {
            put(system.value(), () -> Bhava.computeBhava(e, ms, at, defaults.withHouseSystem(system)));
        }
        out.endObject();

        BirthChart chart = Charts.computeRashiChart(e, ms, at, defaults);
        DivisionalChart navamsa = Charts.computeNavamsa(e, ms, at, defaults);
        value("rashiChart", chart);
        value("navamsa", navamsa);
        object("divisionals");
        for (Divisional divisional : DIVISIONALS) {
            put(divisional.value(), () -> Divisionals.computeDivisionalChart(e, ms, at, divisional, defaults));
        }
        out.endObject();

        put("shadbala", () -> Shadbala.computeShadbala(e, ms, at, defaults));
        put("bhavaBala", () -> Shadbala.computeBhavaBala(e, ms, at, defaults));

        put("ashtakavarga", () -> Ashtakavarga.computeAshtakavarga(chart, new AshtakavargaOptions(false)));
        put("ashtakavargaReduced", () -> Ashtakavarga.computeAshtakavarga(chart, new AshtakavargaOptions(true)));

        ComputeYogasOptions plain = ComputeYogasOptions.defaults();
        put("yogas", () -> Yogas.computeYogas(chart, plain));
        put("yogasWithNavamsa", () -> Yogas.computeYogas(chart, plain.withNavamsa(navamsa)));
        put("yogasRaja", () -> Yogas.computeYogas(chart, plain.withTypes(Set.of(YogaType.RAJA))));

        VimshottariDashaResult vimshottari = Dasha.computeVimshottariDashaFromBirth(e, ms, lahiri, PIN_MS);
        value("vimshottari", vimshottari);
        MahaDasha maha = vimshottari.mahaDashas().get(0);
        AntarDasha antar = maha.antarDashas().get(0);
        value("vimshottariPratyantar", Dasha.computeVimshottariPratyantar(antar));
        value("vimshottariPratyantarIn", Dasha.computeVimshottariPratyantarIn(maha, antar));

        double moon = Moon.getSiderealMoonLongitude(e, ms, lahiri);
        value("ashtottari", Dasha.computeAshtottariDasha(ms, moon, PIN_MS));
        value("yogini", Dasha.computeYoginiDasha(ms, moon, PIN_MS));
        value("chara", Dasha.computeCharaDasha(e, ms, at, lahiri, PIN_MS));
        value("narayanFixed", Dasha.computeNarayanDasha(e, ms, at, lahiri, PIN_MS));
        value("narayanVariable", Dasha.computeNarayanDashaVariable(e, ms, at, lahiri, PIN_MS));

        put("karakas7", () -> Karakas.computeJaiminiKarakas(chart));
        put("karakas8", () -> Karakas.computeJaimini8Karakas(chart));

        put("upagrahas", () -> Upagrahas.computeUpagrahas(e, ms, at, defaults));
        put("arudhas", () -> Arudha.computeArudhas(chart, en));
        put("argala", () -> Argala.computeArgala(chart, new ArgalaOptions(false)));
        put("argalaTrikona", () -> Argala.computeArgala(chart, new ArgalaOptions(true)));
        put("aspects7", () -> Aspects.computeAspects(chart, new AspectsOptions(NodeAspects.SEVEN_ONLY)));
        put("aspects59", () -> Aspects.computeAspects(chart, new AspectsOptions(NodeAspects.FIVE_AND_NINE)));

        put("mangal", () -> Doshas.computeMangalDosha(chart));
        put("kaalSarp", () -> Doshas.computeKaalSarp(chart));
        put("pitru", () -> Doshas.computePitruDosha(chart));
        int moonRashi = chart.byPlanet().get(GrahaName.MOON).rashi().index();
        put("sadeSati", () -> SadeSati.computeSadeSati(e, moonRashi, PIN_MS, lahiri));

        put("varshaphalaAge30", () -> Varshaphala.computeVarshaphala(e, ms, 30, at, defaults));
        put("varshaphalaAge5", () -> Varshaphala.computeVarshaphala(e, ms, 5, at, defaults));
        put("tithiPraveshaAge30", () -> TithiPravesha.computeTithiPravesha(e, ms, 30, at, defaults));
        put("tithiPraveshaAge5", () -> TithiPravesha.computeTithiPravesha(e, ms, 5, at, defaults));

        put("kpCuspalSubLords", () -> KpSubLord.computeKpCuspalSubLords(e, ms, at, defaults));
        put("kpSignificators", () -> KpSubLord.computeKpSignificators(chart));
        put("prashnaChart", () -> Prashna.computePrashnaChart(e, ms, at, defaults));

        number("siderealSun", Sun.getSiderealSunLongitude(e, ms, lahiri));
        number("siderealMoon", moon);
        object("ayanamsa");
        for (AyanamsaType ayanamsa : AyanamsaType.values()) {
            number(ayanamsa.value(), Ayanamsa.computeAyanamsa(ms, ayanamsa));
        }
        out.endObject();
        putRiseAndSet(e, ms, at);
        out.endObject();
    }

    /** Each event with the next one, and the last with the first. */
    private void writeChartPairs(Ephemeris ephemeris) {
        List<BirthChart> charts = CHART_EVENTS.stream()
            .map(event -> Charts.computeRashiChart(ephemeris, event.ms, event.loc, BirthChartOptions.defaults()))
            .toList();
        for (int i = 0; i < charts.size(); i++) {
            BirthChart a = charts.get(i);
            int next = (i + 1) % charts.size();
            BirthChart b = charts.get(next);
            put(CHART_EVENTS.get(i).name + "|" + CHART_EVENTS.get(next).name,
                () -> Doshas.computeMangalCompatibility(a, b));
        }
    }

    private record Pair(String label, NatalMoon boy, NatalMoon girl) {
    }

    /** The pairs of the test data, then two with the optional fields, which none of those has. */
    private static List<Pair> matchingPairs() {
        List<Pair> pairs = new ArrayList<>();
        for (Golden pair : Golden.testData("charts/ashtakoot-pairs.json").get("pairs").items()) {
            pairs.add(new Pair(pair.get("label").str(), natalMoon(pair.get("boy")), natalMoon(pair.get("girl"))));
        }
        pairs.add(new Pair("synthetic-1-full-natal-moon",
            new NatalMoon(0, 0, 0, 0, 1), new NatalMoon(6, 13, 6, 6, 4)));
        pairs.add(new Pair("synthetic-2-shared-lords",
            new NatalMoon(2, 6, 5, 8, 2), new NatalMoon(5, 12, 2, 11, 3)));
        return pairs;
    }

    private static NatalMoon natalMoon(Golden json) {
        return new NatalMoon((int) json.get("rashi").whole(), (int) json.get("nakshatra").whole());
    }

    private void writeMatching() {
        AshtakootOptions plain = AshtakootOptions.defaults();
        for (Pair p : matchingPairs()) {
            object(p.label);
            put("ashtakoot", () -> Matching.computeAshtakoot(p.boy, p.girl, plain));
            put("ashtakootGana", () -> Matching.computeAshtakoot(p.boy, p.girl, plain.withGanaCancellation(true)));
            put("pathuPorutham", () -> PathuPorutham.computePathuPorutham(p.boy, p.girl));
            out.endObject();
        }
    }

    private void writeYearly(Shared shared, Run run) {
        Ephemeris e = shared.ephemeris;
        Zones zones = shared.zones;
        int year = run.epoch.year;
        GeoLocation at = run.location.geo();
        YearlyListingOptions options = YearlyListingOptions.of(run.location.zone());
        object(run.location.name + "|" + year);
        put("festivals", () -> Yearly.computeFestivalsForYear(e, zones, year, at, options, NEVER));
        put("ekadashi", () -> Yearly.computeEkadashiDatesForYear(e, zones, year, at, options, NEVER));
        put("sankrantis", () -> Yearly.computeSankrantisForYear(e, zones, year, at, options, NEVER));
        put("eclipses", () -> Yearly.computeEclipsesForYear(e, zones, year, at, options.timezone(), NEVER));
        put("moonPhases", () -> MoonPhase.computeMoonPhasesForYear(e, year, options.timezone(), zones));
        out.endObject();
    }

    /** From 1 January 2025. */
    private static final int MUHURTA_DAYS = 60;

    private void writeScores(Shared shared, String id) {
        MuhurtaRule rule = Engine.ruleOf(Rules.STOCK_MUHURTA_RULES.get(id));
        MuhurtaScoreOptions options = MuhurtaScoreOptions.of(Timezone.offset(330));
        for (int day = 0; day < MUHURTA_DAYS; day++) {
            long ms = EPOCHS.get(1).startMs + day * DAY_MS;
            put(id + "|" + isoDay(ms), () -> Engine.scoreMuhurta(
                shared.ephemeris, shared.zones, ms, LOCATIONS.get(0).geo(), rule, options));
        }
    }

    private void writeVivahDays(Shared shared, boolean includeFailures) {
        long start = EPOCHS.get(1).startMs;
        put(includeFailures ? "vivahAll" : "vivahPasses", () -> Engine.computeAuspiciousDatesInRange(
            shared.ephemeris, shared.zones, Engine.ruleOf(Rules.VIVAH_RULE), start,
            start + (MUHURTA_DAYS - 1) * DAY_MS, LOCATIONS.get(0).geo(),
            MuhurtaScoreOptions.of(Timezone.offset(330)).withIncludeFailures(includeFailures), NEVER));
    }

    /** Every 15th day in the Hindu calendar, and {@code back} from there: null where there was no way there. */
    private void writeConversions(Shared shared, Run run, boolean back) {
        GeoLocation at = run.location.geo();
        ConvertOptions options = ConvertOptions.of(run.location.zone());
        for (int day = 0; day < run.epoch.days; day += 15) {
            long ms = run.epoch.startMs + day * DAY_MS;
            String key = run.location.name + "|" + isoDay(ms);
            Supplier<HinduCalendarCoords> hindu =
                () -> Convert.convertGregorianToHindu(shared.ephemeris, shared.zones, ms, at, options);
            if (!back) {
                put(key, hindu::get);
                continue;
            }
            HinduCalendarCoords coords;
            try {
                coords = hindu.get();
            } catch (PanchangException e) {
                value(key, null);
                continue;
            }
            put(key, () -> Convert.convertHinduToGregorian(
                shared.ephemeris, shared.zones, HinduDateCoords.from(coords), at, options));
        }
    }

    private void writeNewYears(Shared shared, Run run) {
        Map<String, FestivalRegion> regions = new LinkedHashMap<>();
        for (FestivalRegion region : FestivalRegion.values()) {
            regions.put(region.value(), region);
        }
        // The names the TypeScript still knows for three regions. The ports do not have them.
        regions.put("tamil", FestivalRegion.TAMIL_NADU);
        regions.put("bengal", FestivalRegion.WEST_BENGAL);
        regions.put("north-india", FestivalRegion.ALL);
        regions.forEach((name, region) -> put(run.location.name + "|" + run.epoch.year + "|" + name,
            () -> Convert.getHinduNewYear(shared.ephemeris, shared.zones, run.epoch.year, region,
                run.location.geo(), ConvertOptions.of(run.location.zone()))));
    }

    private void writeSamvat(Ephemeris e, Epoch epoch) {
        for (int[] day : new int[][] {{0, 1}, {2, 15}, {2, 25}, {3, 5}, {11, 31}}) {
            long ms = JsDate.utcMs(epoch.year, day[0], day[1]);
            object(epoch.year + "|" + isoDay(ms));
            put("samvat", () -> Samvat.computeSamvat(e, ms));
            put("kaliYuga", () -> Convert.getKaliYugaYear(e, ms));
            out.endObject();
        }
    }

    /** An object with the names of {@code keys}. */
    private void byName(String key, List<? extends StringEnum> keys, List<?> values) {
        object(key);
        for (int i = 0; i < keys.size(); i++) {
            value(keys.get(i).value(), values.get(i));
        }
        out.endObject();
    }

    private void writeConstants() {
        byName("GRAHA_ABBR", List.of(GrahaName.values()), Planets.GRAHA_ABBR);
        value("ASHTOTTARI_ORDER", Dasha.ASHTOTTARI_ORDER);
        byName("ASHTOTTARI_YEARS", Dasha.ASHTOTTARI_ORDER, Dasha.ASHTOTTARI_YEARS);
        value("YOGINI_ORDER", Dasha.YOGINI_ORDER);
        byName("YOGINI_YEARS", Dasha.YOGINI_ORDER, Dasha.YOGINI_YEARS);
        byName("YOGINI_PLANET", Dasha.YOGINI_ORDER, Dasha.YOGINI_PLANET);
        value("CHARA_RASHI_YEARS", Dasha.CHARA_RASHI_YEARS);
        // Sets in the TypeScript, which JSON shows as objects with nothing in them.
        value("VISHAMA_PADA_RASHIS", Map.of());
        value("SAMA_PADA_RASHIS", Map.of());
        value("ALL_SAHAM_NAMES", SahamsTables.ALL_SAHAM_NAMES);

        object("STOCK_MUHURTA_RULES");
        Rules.STOCK_MUHURTA_RULES.forEach((id, rule) -> {
            object(id);
            valueIfAny("occasion", rule.occasion());
            valueIfAny("name", rule.name());
            valueIfAny("auspiciousTithis", rule.auspiciousTithis());
            valueIfAny("inauspiciousTithis", rule.inauspiciousTithis());
            valueIfAny("auspiciousNakshatras", rule.auspiciousNakshatras());
            valueIfAny("auspiciousVaras", rule.auspiciousVaras());
            valueIfAny("inauspiciousVaras", rule.inauspiciousVaras());
            valueIfAny("excludeAdhikaMasa", rule.excludeAdhikaMasa());
            valueIfAny("excludeEclipse", rule.excludeEclipse());
            valueIfAny("excludeKharmas", rule.excludeKharmas());
            valueIfAny("excludeChaturmas", rule.excludeChaturmas());
            valueIfAny("excludeAmavasya", rule.excludeAmavasya());
            valueIfAny("excludeSolarMonths", rule.excludeSolarMonths());
            valueIfAny("excludeLunarMonths", rule.excludeLunarMonths());
            valueIfAny("excludePitruPaksha", rule.excludePitruPaksha());
            valueIfAny("excludeCombustion", rule.excludeCombustion());
            if (rule.window() != null) {
                writeWindowRule(rule.window());
            }
            out.endObject();
        });
        out.endObject();
    }

    private void writeWindowRule(Rules.StockWindowRule window) {
        object("window");
        valueIfAny("nakshatras", window.nakshatras());
        valueIfAny("tithis", window.tithis());
        valueIfAny("varas", window.varas());
        valueIfAny("excludeYogas", window.excludeYogas());
        valueIfAny("excludeVishti", window.excludeVishti());
        valueIfAny("excludeFixedKaranas", window.excludeFixedKaranas());
        valueIfAny("excludeGandanta", window.excludeGandanta());
        valueIfAny("daylightShare", window.daylightShare());
        valueIfAny("latestStartHours", window.latestStartHours());
        out.endObject();
    }

    private void valueIfAny(String key, Object value) {
        if (value != null) {
            value(key, value);
        }
    }

    private record FormatCase(String iso, int offset) {
    }

    private static final List<FormatCase> FORMAT_CASES = List.of(
        new FormatCase("2025-01-14T01:39:44.172Z", 330),
        new FormatCase("2025-01-14T01:39:44.172Z", 0),
        new FormatCase("2025-01-14T01:39:44.172Z", -300),
        new FormatCase("2025-01-14T01:39:44.172Z", -270),
        new FormatCase("2025-06-30T23:59:59.999Z", 840),
        new FormatCase("2025-06-30T23:59:59.999Z", -720),
        new FormatCase("1912-06-01T00:00:00.000Z", 330),
        new FormatCase("0999-03-04T12:34:56.789Z", 60),
        new FormatCase("0099-12-31T23:00:00.000Z", -60),
        new FormatCase("2088-06-01T00:00:00.000Z", 345));

    private interface OfPair {
        Object of(int janma, int transit, Language language);
    }

    /** For all pairs of numbers below the limit, the second moving first. */
    private void inBothLanguages(String key, int limit, OfPair balam) {
        object(key);
        for (int i = 0; i < limit; i++) {
            for (int j = 0; j < limit; j++) {
                for (Language language : Language.values()) {
                    int janma = i;
                    int transit = j;
                    put(i + "|" + j + "|" + language.value(), () -> balam.of(janma, transit, language));
                }
            }
        }
        out.endObject();
    }

    private void writeHelpers() {
        object("formatInZone");
        for (FormatCase c : FORMAT_CASES) {
            put(c.iso + "|" + c.offset,
                () -> Timezones.formatInZone(Instant.parse(c.iso).toEpochMilli(), c.offset));
        }
        out.endObject();

        object("varaTithiYogas");
        for (int i = 0; i < 7 * 30; i++) {
            int vara = i / 30;
            int tithi = i % 30;
            put(vara + "|" + tithi, () -> VaraTithiYogas.computeVaraTithiYogas(vara, tithi));
        }
        out.endObject();

        // The degrees are added up as the TypeScript does.
        List<Object> subLords = new ArrayList<>();
        for (double x = 0; x < 360; x += 0.37) {
            subLords.add(KpSubLord.computeKpSubLord(x));
        }
        value("kpSubLord", subLords);

        object("panchaka");
        int hundredths = 0;
        for (double x = 0; x < 360; x += 1.13) {
            // `toFixed(2)`: the sums are nowhere near a half of a hundredth.
            int rest = hundredths % 100;
            value(hundredths / 100 + (rest < 10 ? ".0" : ".") + rest, Panchaka.computePanchaka(x));
            hundredths += 113;
        }
        for (int vara = 0; vara < 7; vara++) {
            PanchakaType type = Panchaka.classifyPanchaka(vara);
            object("classify|" + vara);
            value("type", type);
            value("isDosha", Panchaka.isPanchakaDosha(type));
            out.endObject();
        }
        out.endObject();

        object("dignity");
        for (GrahaName graha : GrahaName.values()) {
            for (int i = 0; i < 12; i++) {
                int rashi = i;
                put(graha.value() + "|" + rashi, () -> Dignity.computeDignity(graha, rashi));
            }
        }
        out.endObject();

        inBothLanguages("chandraBalam", 12, ChandraBalam::computeChandraBalam);
        inBothLanguages("tarabala", 27, Tarabala::computeTarabala);
    }

    /** Writes the four files of a year, and their digests into the document. */
    private void writeTables(Shared shared, Path dir, int year) {
        Ephemeris e = shared.ephemeris;
        Zones zones = shared.zones;
        GeoLocation at = LOCATIONS.get(0).geo();
        table(dir, "festivals-" + year + ".json", BuildFestivalsTable.buildFestivalsTable(e, zones,
            BuildFestivalsTableOptions.of(at, 330, year, year)
                .withReferenceLocation("Pune").withGeneratedAt(PINNED_GENERATED_AT), NEVER).toJson());
        table(dir, "eclipses-" + year + ".json", BuildEclipsesTable.buildEclipsesTable(e, zones,
            BuildEclipsesTableOptions.of(at, 330, year, year)
                .withReferenceLocation("Pune").withGeneratedAt(PINNED_GENERATED_AT), NEVER).toJson());
        table(dir, "moonPhases-" + year + ".json", BuildMoonPhasesTable.buildMoonPhasesTable(e, zones,
            BuildMoonPhasesTableOptions.of(330, year, year)
                .withReferenceLocation("Pune").withGeneratedAt(PINNED_GENERATED_AT)).toJson());
        table(dir, "muhurta-" + year + ".json", BuildMuhurtaTable.buildMuhurtaTable(e, zones,
            BuildMuhurtaTableOptions.of(Engine.ruleOf(Rules.VIVAH_RULE), at, 330, year, year)
                .withReferenceLocation("Pune").withGeneratedAt(PINNED_GENERATED_AT), NEVER).toJson());
    }

    private void table(Path dir, String name, String json) {
        try {
            Files.writeString(dir.resolve(name), json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Digest digest = new Digest();
        if (name.startsWith("eclipses")) {
            // A table of eclipses without the digits of its two kinds of fraction.
            digest.pushText(json.replaceAll("(\"(?:obscuration|magnitude)\": )[-0-9.eE+]+", "$1<float>"));
            text(name + "|floats-masked", digest.hex());
        } else {
            digest.pushText(json);
            text(name, digest.hex());
        }
    }

    /** Prints the members of an object, a run of them each job. All threads use one session, as a program would. */
    private static <J> void printMembers(PrintStream to, List<J> jobs, BiConsumer<Dump, J> write) {
        List<byte[]> parts = jobs.parallelStream().map(job -> {
            Dump dump = new Dump();
            dump.out.beginObject();
            write.accept(dump, job);
            dump.out.endObject();
            String text = dump.out.finish();
            return text.substring(1, text.length() - 1).getBytes(StandardCharsets.UTF_8);
        }).toList();
        for (int i = 0; i < parts.size(); i++) {
            print(to, i == 0 ? "" : ",");
            to.write(parts.get(i), 0, parts.get(i).length);
        }
    }

    private static <J> void printObject(PrintStream to, List<J> jobs, BiConsumer<Dump, J> write) {
        print(to, "{");
        printMembers(to, jobs, write);
        print(to, "}");
    }

    /** Not {@code println}: its encoding and its line end are the platform's. */
    private static void print(PrintStream to, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        to.write(bytes, 0, bytes.length);
    }

    /** What only the stage full has after the charts. */
    private static void printFullSections(Shared shared, List<Run> runs) throws IOException {
        print(System.out, ",\"muhurta\":{\"scores\":");
        printObject(System.out, List.copyOf(Rules.STOCK_MUHURTA_RULES.keySet()),
            (part, id) -> part.writeScores(shared, id));
        print(System.out, ",");
        printMembers(System.out, List.of(false, true), (part, failures) -> part.writeVivahDays(shared, failures));

        print(System.out, "},\"convert\":{\"gregorianToHindu\":");
        printObject(System.out, runs, (part, run) -> part.writeConversions(shared, run, false));
        print(System.out, ",\"roundTrip\":");
        printObject(System.out, runs, (part, run) -> part.writeConversions(shared, run, true));
        print(System.out, ",\"hinduNewYear\":");
        List<Location> two = List.of(LOCATIONS.get(0), LOCATIONS.get(2));
        printObject(System.out, runs.stream().filter(run -> two.contains(run.location)).toList(),
            (part, run) -> part.writeNewYears(shared, run));
        print(System.out, ",\"samvat\":");
        printObject(System.out, EPOCHS, (part, epoch) -> part.writeSamvat(shared.ephemeris, epoch));

        print(System.out, "},\"constants\":");
        printObject(System.out, List.of(shared), (part, all) -> part.writeConstants());
        print(System.out, ",\"helpers\":");
        printObject(System.out, List.of(shared), (part, all) -> part.writeHelpers());
        print(System.out, ",\"tables\":");
        Path dir = Path.of(System.getenv("PARITY_OUT"), "tables-" + System.getenv("PARITY_LABEL"));
        Files.createDirectories(dir);
        printObject(System.out, EPOCHS, (part, epoch) -> part.writeTables(shared, dir, epoch.year));
    }

    private static void printCharts(Ephemeris ephemeris) {
        print(System.out, ",\"charts\":");
        printObject(System.out, CHART_EVENTS, (part, event) -> part.writeChart(ephemeris, event));
        print(System.out, ",\"chartPairs\":");
        printObject(System.out, List.of(ephemeris), Dump::writeChartPairs);
        print(System.out, ",\"matching\":");
        printObject(System.out, List.of(ephemeris), (part, all) -> part.writeMatching());
    }

    public static void main(String[] args) throws IOException {
        String stage = System.getenv("PARITY_STAGE");
        if (stage == null || !List.of("meta", "g2", "g3", "full").contains(stage)) {
            System.err.println("dump: PARITY_STAGE must be meta, g2, g3 or full, got \"" + stage + "\"");
            System.exit(1);
        }
        Dump dump = new Dump();
        dump.out.beginObject();
        dump.writeMeta(stage);
        dump.out.endObject();
        String header = dump.out.finish();
        print(System.out, header.substring(0, header.length() - 1));
        if (!stage.equals("meta")) {
            Shared shared = new Shared(new Session(), new Ephemeris(), Zones.system(), stage.equals("full"));
            List<Run> runs = LOCATIONS.stream()
                .flatMap(location -> EPOCHS.stream().map(epoch -> new Run(location, epoch))).toList();
            print(System.out, ",\"daily\":");
            printObject(System.out, runs, (part, run) -> part.writeDaily(shared, run));
            print(System.out, ",\"instant\":");
            printObject(System.out, runs, (part, run) -> part.writeInstant(shared, run));
            if (shared.full) {
                print(System.out, ",\"yearly\":");
                printObject(System.out, runs, (part, run) -> part.writeYearly(shared, run));
            }
            print(System.out, ",\"polar\":");
            printObject(System.out, POLAR_WINDOWS, (part, window) -> part.writePolar(shared, window));
            if (!stage.equals("g2")) {
                printCharts(shared.ephemeris);
            }
            if (shared.full) {
                printFullSections(shared, runs);
            }
        }
        print(System.out, "}\n");
        System.out.flush();
        if (System.out.checkError()) {
            System.err.println("dump: could not write to stdout");
            System.exit(1);
        }
    }
}

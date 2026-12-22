package io.github.ishankgupta95.panchang.parity;

import static io.github.ishankgupta95.panchang.internal.astronomy.Sunrise.DEFAULT_LIMIT_DAYS;

import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moonrise;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.json.JsonWriter;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.InstantPanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangSection;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.Results.InstantPanchangResult;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.BiConsumer;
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

        object("g2");
        if (stage.equals("meta")) {
            text("mode", "PARITY_STAGE=meta: this header alone");
            text("note", "Nothing else is in the document. It is the first stage of a new port: "
                + "it needs the numbers, the text and the JSON writer, and no astronomy.");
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
        out.key(key);
        JsonValues.write(out, value);
    }

    private static String isoDay(long ms) {
        return JsNum.isoString(ms).substring(0, 10);
    }

    /** The options of each shape, in the order of {@link #SHAPES}. */
    private static List<PanchangOptions> shapes(Timezone timezone) {
        PanchangOptions plain = PanchangOptions.of(timezone).withSections(SECTIONS);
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

    private void writeDaily(Session session, Run run) {
        List<PanchangOptions> shapes = shapes(run.location.zone());
        for (int day = 0; day < run.epoch.days; day++) {
            long ms = run.epoch.startMs + day * DAY_MS;
            for (int i = 0; i < shapes.size(); i++) {
                PanchangOptions options = shapes.get(i);
                put(run.key(isoDay(ms), SHAPES.get(i)),
                    () -> session.dailyPanchang(Instant.ofEpochMilli(ms), run.location.geo(), options));
            }
        }
    }

    /** {@code getInstantPanchang} has no {@code sections} option, so its festivals are blanked afterwards. */
    private static InstantPanchangResult instant(
        Session session, long ms, Location location, InstantPanchangOptions options) {
        InstantPanchangResult r = session.instantPanchang(Instant.ofEpochMilli(ms), location.geo(), options);
        return r == null ? null : new InstantPanchangResult(r.timestamp(), r.location(), r.ayanamsa(), r.sun(),
            r.moon(), r.angas(), r.calendar(), r.inauspicious(), r.specialYogas(), r.anandadiYoga(), List.of(),
            r.chandraBalam(), r.tarabala());
    }

    private void writeInstant(Session session, Run run) {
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
                        () -> instant(session, ms, run.location, options));
                }
            });
    }

    private static Instant orNull(OptionalLong ms) {
        return ms.isPresent() ? Instant.ofEpochMilli(ms.getAsLong()) : null;
    }

    private void writePolar(Session session, Window window) {
        Ephemeris ephemeris = new Ephemeris();
        GeoLocation geo = POLAR.geo();
        PanchangOptions options = shapes(POLAR.zone()).get(0);
        for (int day = 0; day < POLAR_DAYS; day++) {
            long ms = window.startMs + day * DAY_MS;
            object(window.name + "|" + isoDay(ms));
            put("daily", () -> session.dailyPanchang(Instant.ofEpochMilli(ms), geo, options));
            put("instant", () -> instant(session, ms, POLAR, InstantPanchangOptions.defaults()));
            put("sunrise",
                () -> Instant.ofEpochMilli(Sunrise.computeSunrise(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
            put("sunset", () -> Instant.ofEpochMilli(Sunrise.computeSunset(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
            put("moonrise", () -> orNull(Moonrise.getMoonrise(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
            put("moonset", () -> orNull(Moonrise.getMoonset(ephemeris, ms, geo, DEFAULT_LIMIT_DAYS)));
            out.endObject();
        }
    }

    /**
     * Prints an object whose members the jobs write, a run of them each. All threads use one session, as a program
     * would.
     */
    private static <J> void printObject(PrintStream to, List<J> jobs, BiConsumer<Dump, J> write) {
        List<byte[]> parts = jobs.parallelStream().map(job -> {
            Dump dump = new Dump();
            dump.out.beginObject();
            write.accept(dump, job);
            dump.out.endObject();
            String text = dump.out.finish();
            return text.substring(1, text.length() - 1).getBytes(StandardCharsets.UTF_8);
        }).toList();
        print(to, "{");
        for (int i = 0; i < parts.size(); i++) {
            print(to, i == 0 ? "" : ",");
            to.write(parts.get(i), 0, parts.get(i).length);
        }
        print(to, "}");
    }

    /** Not {@code println}: its encoding and its line end are the platform's. */
    private static void print(PrintStream to, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        to.write(bytes, 0, bytes.length);
    }

    public static void main(String[] args) {
        String stage = System.getenv("PARITY_STAGE");
        if (!"meta".equals(stage) && !"g2".equals(stage)) {
            System.err.println("dump: PARITY_STAGE must be meta or g2, got \"" + stage + "\"");
            System.exit(1);
        }
        Dump dump = new Dump();
        dump.out.beginObject();
        dump.writeMeta(stage);
        dump.out.endObject();
        String header = dump.out.finish();
        print(System.out, header.substring(0, header.length() - 1));
        if (stage.equals("g2")) {
            Session session = new Session();
            List<Run> runs = LOCATIONS.stream()
                .flatMap(location -> EPOCHS.stream().map(epoch -> new Run(location, epoch))).toList();
            print(System.out, ",\"daily\":");
            printObject(System.out, runs, (part, run) -> part.writeDaily(session, run));
            print(System.out, ",\"instant\":");
            printObject(System.out, runs, (part, run) -> part.writeInstant(session, run));
            print(System.out, ",\"polar\":");
            printObject(System.out, POLAR_WINDOWS, (part, window) -> part.writePolar(session, window));
        }
        print(System.out, "}\n");
        System.out.flush();
        if (System.out.checkError()) {
            System.err.println("dump: could not write to stdout");
            System.exit(1);
        }
    }
}

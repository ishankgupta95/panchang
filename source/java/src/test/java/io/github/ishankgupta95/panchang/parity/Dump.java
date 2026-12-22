package io.github.ishankgupta95.panchang.parity;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.json.JsonWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The Java half of the parity harness: writes the document of {@code parity/dump.src.ts} to stdout, for the stages this
 * port has reached. It is among the tests so that it is not in the library's jar.
 */
public final class Dump {
    /** {@code timezone} is a {@code Double} of minutes or a zone's name. */
    private record Location(String name, double latitude, double longitude, Object timezone) {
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
    private static final List<String> POLAR_WINDOWS =
        List.of("midnight-sun", "polar-night", "shoulder-spring", "shoulder-autumn");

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

    private void writeMeta() {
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
        text("mode", "PARITY_STAGE=meta: this header alone");
        text("note", "Nothing else is in the document. It is the first stage of a new port: "
            + "it needs the numbers, the text and the JSON writer, and no astronomy.");
        out.endObject();

        object("polar");
        object("location");
        locationFields(POLAR);
        out.endObject();
        texts("windows", POLAR_WINDOWS);
        out.endObject();

        object("pinnedLeaves");
        text("reason", "dasha.ts's five current* leaves read the wall clock; asOfDate injects it");
        text("leaves", "currentIndex, currentMahaDashaLord, currentYogini, currentRashi");
        text("asOf", PINNED_GENERATED_AT);
        out.endObject();
        out.endObject();
    }

    public static void main(String[] args) {
        String stage = System.getenv("PARITY_STAGE");
        if (!"meta".equals(stage)) {
            System.err.println("dump: PARITY_STAGE must be meta, got \"" + stage + "\"");
            System.exit(1);
        }
        Dump dump = new Dump();
        dump.out.beginObject();
        dump.writeMeta();
        dump.out.endObject();
        // Not println: its encoding and its line end are the platform's.
        byte[] document = (dump.out.finish() + "\n").getBytes(StandardCharsets.UTF_8);
        System.out.write(document, 0, document.length);
        System.out.flush();
        if (System.out.checkError()) {
            System.err.println("dump: could not write to stdout");
            System.exit(1);
        }
    }
}

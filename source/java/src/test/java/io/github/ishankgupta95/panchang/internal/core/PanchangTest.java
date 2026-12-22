package io.github.ishankgupta95.panchang.internal.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.core.DayFestivals.KalaAnchors;
import io.github.ishankgupta95.panchang.internal.core.Panchang.DayLabels;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.InstantPanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangSection;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.References.ReferenceMode;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import io.github.ishankgupta95.panchang.types.StringEnum;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Whole days and instants against the goldens. */
class PanchangTest {
    private static <T extends StringEnum> T oneOf(T[] all, Golden text) {
        return Stream.of(all).filter(member -> member.value().equals(text.value())).findFirst().orElseThrow();
    }

    private static GeoLocation location(Golden json) {
        Double elevation = json.keys().contains("elevation") ? (Double) json.get("elevation").num() : null;
        return new GeoLocation(json.get("latitude").num(), json.get("longitude").num(), elevation);
    }

    /** The options of a call in a golden: what it leaves out has its default. */
    private static PanchangOptions options(Golden json) {
        PanchangOptions options = PanchangOptions.of(Timezone.offset(0));
        for (String key : json.keys()) {
            Golden value = json.get(key);
            options = switch (key) {
                case "timezone" -> options.withTimezone(value.value() instanceof String name
                    ? Timezone.name(name) : Timezone.offset((int) value.whole()));
                case "ayanamsa" -> options.withAyanamsa(oneOf(AyanamsaType.values(), value));
                case "language" -> options.withLanguage(oneOf(Language.values(), value));
                case "masaSystem" -> options.withMasaSystem(oneOf(MasaSystem.values(), value));
                case "region" -> options.withRegion(oneOf(FestivalRegion.values(), value));
                case "computeEndTimes" -> options.withComputeEndTimes((Boolean) value.value());
                case "janmaRashi" -> options.withJanmaRashi((int) value.whole());
                case "janmaNakshatra" -> options.withJanmaNakshatra((int) value.whole());
                case "sections" -> options.withSections(
                    value.items().stream().map(s -> oneOf(PanchangSection.values(), s)).toList());
                default -> throw new IllegalArgumentException(key);
            };
        }
        return options;
    }

    private static InstantPanchangOptions instantOptions(Golden json) {
        PanchangOptions o = options(json);
        return new InstantPanchangOptions(o.ayanamsa(), o.language(), o.computeEndTimes(), o.masaSystem(),
            o.janmaRashi(), o.janmaNakshatra(), o.region());
    }

    /** A result as a golden has it: an error is its code under {@code _error}. */
    private static Object outcome(Supplier<Object> call) {
        try {
            return call.get();
        } catch (PanchangException e) {
            return Map.of("_error", e.code().value());
        }
    }

    @Test
    void daysAndInstantsAreThoseOfTheApiGolden() {
        Session session = new Session();
        Map<String, Integer> checked = new TreeMap<>();
        for (Golden call : Golden.read("api/api-golden.json").get("calls").items()) {
            if (!call.keys().contains("fn")) {
                continue;
            }
            String name = call.get("fn").str();
            List<Golden> args = call.get("args").items();
            Supplier<Object> run = switch (name) {
                case "getDailyPanchang" -> () -> session.dailyPanchang(
                    Instant.parse(args.get(0).get("$date").str()), location(args.get(1)), options(args.get(2)));
                case "getInstantPanchang" -> () -> session.instantPanchang(
                    Instant.parse(args.get(0).get("$date").str()), location(args.get(1)),
                    args.size() > 2 ? instantOptions(args.get(2)) : InstantPanchangOptions.defaults());
                case "referenceLocation" ->
                    () -> DefaultLocation.referenceLocation(oneOf(ReferenceMode.values(), args.get(0)));
                case "resolveLocation" -> () -> DefaultLocation.resolveLocation(
                    args.get(0).value() == null ? null : location(args.get(0)),
                    oneOf(ReferenceMode.values(), args.get(1)));
                default -> null;
            };
            if (run != null) {
                call.get("result").check(outcome(run), call.get("id").str());
                checked.merge(name, 1, Integer::sum);
            }
        }
        assertEquals("{getDailyPanchang=14, getInstantPanchang=4, referenceLocation=2, resolveLocation=4}",
            checked.toString());
    }

    /**
     * @param festivals What the festival digest is made of
     * @param anchors What the anchor digest is made of
     * @param details What {@code cases} of the golden has for this label
     */
    private record Run(String festivals, String anchors, String outcome, Map<String, Object> details) {
    }

    private static Run runDay(Session session, Golden place, long ms, String region) {
        PanchangOptions options = PanchangOptions.of(Timezone.name(place.get("timezone").str()))
            .withSections(List.of(PanchangSection.FESTIVALS))
            .withRegion(oneOf(FestivalRegion.values(), new Golden(region)));
        String label = place.get("name").str() + "|" + JsNum.isoString(ms).substring(0, 10) + "|" + region;

        DailyPanchangResult r = null;
        String outcome;
        try {
            r = session.dailyPanchang(Instant.ofEpochMilli(ms), location(place), options);
            outcome = r == null ? "null" : "ok";
        } catch (PanchangException e) {
            outcome = "error:" + e.code().value();
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("label", label);
        for (String key : List.of("sunrise", "sunset", "nextSunrise", "anchors", "festivals")) {
            details.put(key, null);
        }
        details.put("outcome", outcome);
        StringBuilder festivals = new StringBuilder(label + " " + outcome + " ");
        StringBuilder anchors = new StringBuilder();
        if (r != null) {
            long rise = r.sun().rise().toEpochMilli();
            long set = r.sun().set().toEpochMilli();
            long next = r.sun().nextRise().toEpochMilli();
            KalaAnchors a = KalaAnchors.of(rise, set, next);
            List<Long> instants = List.of(a.madhyahna(), a.aparahna(), a.pradosha(), a.nishita(), a.arunodaya(),
                a.madhyahnaStart(), a.aparahnaStart(), a.pradoshaStart(), a.nishitaStart());
            anchors.append(label).append(' ').append(rise).append(' ').append(set).append(' ').append(next)
                .append(' ');
            instants.forEach(instant -> anchors.append(instant).append(','));
            List<Object> list = new ArrayList<>();
            for (FestivalInfo f : r.festivals()) {
                String description = f.description();
                festivals.append(f.key()).append('|').append(f.type().value()).append('|')
                    .append(description == null ? "" : description).append(';');
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("key", f.key());
                entry.put("type", f.type().value());
                entry.put("description", description);
                list.add(entry);
            }
            details.put("sunrise", (double) rise);
            details.put("sunset", (double) set);
            details.put("nextSunrise", (double) next);
            details.put("anchors", instants.stream().map(Long::doubleValue).toList());
            details.put("festivals", list);
        }
        return new Run(festivals.toString(), anchors.toString(), outcome, details);
    }

    @Test
    void festivalsOfRealDaysAreThoseOfTheTypescript() {
        Golden golden = Golden.read("core/dayfestivals-golden.json");
        Session session = new Session();
        List<Supplier<Run>> jobs = new ArrayList<>();
        for (Golden place : golden.get("locations").items()) {
            double[] from = place.get("from").nums();
            long base = JsDate.utc((int) from[0], (int) from[1], (int) from[2]) + 6 * 3_600_000;
            long days = place.get("days").whole();
            List<String> regions =
                days <= 40 ? golden.get("regions").items().stream().map(Golden::str).toList() : List.of("all");
            for (long day = 0; day < days; day++) {
                long ms = base + day * 86_400_000;
                for (String region : regions) {
                    jobs.add(() -> runDay(session, place, ms, region));
                }
            }
        }
        assertEquals(golden.get("totalDays").whole(), jobs.size());

        Map<String, Double> outcomes = new HashMap<>();
        Map<String, Run> byLabel = new HashMap<>();
        Digest festivals = new Digest();
        Digest anchors = new Digest();
        for (Run run : jobs.parallelStream().map(Supplier::get).toList()) {
            outcomes.merge(run.outcome(), 1.0, Double::sum);
            festivals.pushText(run.festivals());
            anchors.pushText(run.anchors());
            byLabel.put((String) run.details().get("label"), run);
        }
        for (Golden want : golden.get("cases").items()) {
            String label = want.get("label").str();
            want.check(byLabel.get(label).details(), label);
        }
        assertEquals(golden.get("outcomeCounts").value(), outcomes);
        assertEquals(golden.get("anchorDigest").str(), anchors.hex());
        assertEquals(golden.get("digest").str(), festivals.hex());
    }

    @Test
    void labelsOfEveryDayOfARunAreThoseOfTheTypescript() {
        List<Golden> runs = Golden.read("core/edges-golden.json").get("labels").items();
        assertEquals(11, runs.size());
        Ephemeris ephemeris = new Ephemeris();
        Zones zones = Zones.system();
        runs.parallelStream().forEach(run -> {
            GeoLocation place = location(run.get("location"));
            PanchangOptions options = options(run.get("options"));
            Digest digest = new Digest();
            long none = 0;
            for (long day = 0; day < run.get("days").whole(); day++) {
                long ms = run.get("from").whole() + day * 86_400_000;
                DayLabels labels = Panchang.getDailyLabels(ephemeris, zones, ms, place, options);
                none += labels == null ? 1 : 0;
                digest.push(JsonValues.compact(labels));
            }
            assertEquals(run.get("none").whole(), none, options.toString());
            assertEquals(run.get("digest").str(), digest.hex(), options.toString());
        });
    }

    /** The value of a case, or the same refusal. The TypeScript has no code for some errors. */
    private static void checkOutcome(Golden c, Supplier<Object> call) {
        if (c.keys().contains("refused")) {
            PanchangException error = assertThrows(PanchangException.class, call::get);
            List<Golden> want = c.get("refused").items();
            assertEquals(want.get(0).str().replace("RangeError", "INVALID_INPUT"), error.code().value());
            // This one has its own text: the TypeScript's tells of React Native.
            if (error.code() != PanchangErrorCode.TIMEZONE_RESOLUTION_FAILED) {
                assertEquals(want.get(1).str(), error.getMessage());
            }
        } else {
            c.get("value").check(call.get(), JsonValues.compact(c.get("options").value()));
        }
    }

    @Test
    void theEndsOfTheSupportedYearsAndBadInputAreAsInTheTypescript() {
        Golden golden = Golden.read("core/edges-golden.json");
        Session session = new Session();
        List<Golden> days = golden.get("days").items();
        List<Golden> instants = golden.get("instants").items();
        assertEquals(16, days.size());
        assertEquals(14, instants.size());
        for (Golden c : days) {
            checkOutcome(c, () -> session.dailyPanchang(
                Instant.ofEpochMilli(c.get("at").whole()), location(c.get("location")), options(c.get("options"))));
        }
        for (Golden c : instants) {
            checkOutcome(c, () -> session.instantPanchang(Instant.ofEpochMilli(c.get("at").whole()),
                location(c.get("location")), instantOptions(c.get("options"))));
        }
    }

    @Test
    void anInstantFurtherOutThanALongOfMillisecondsIsRefused() {
        PanchangException error = assertThrows(PanchangException.class, () -> new Session()
            .instantPanchang(Instant.MAX, new GeoLocation(0, 0, null), InstantPanchangOptions.defaults()));
        assertEquals("INVALID_DATE", error.code().value());
    }
}

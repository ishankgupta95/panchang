package io.github.ishankgupta95.panchang;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.testing.TestData;
import io.github.ishankgupta95.panchang.types.Calendar.BuildEclipsesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Muhurta.BuildMuhurtaTableOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaDay;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScore;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** What the TypeScript does not have, and so no golden shows: stopping a call, a null argument, indented JSON. */
class OnlyHereTest {
    private static final int YEAR = 2026;
    private static final GeoLocation PUNE = new GeoLocation(18.5204, 73.8567);
    private static final Timezone ZONE = Timezone.offset(330);

    /** Every call that can take long, by name. */
    private static Map<String, Executable> longCalls(Session s) {
        Instant from = Instant.parse("2026-02-01T00:00:00Z");
        Instant to = Instant.parse("2026-08-30T00:00:00Z");
        YearlyListingOptions listing = YearlyListingOptions.of(ZONE);
        MuhurtaScoreOptions scoring = MuhurtaScoreOptions.of(ZONE);
        MuhurtaRule rule = Panchang.stockMuhurtaRule("vivah");
        Map<String, Executable> out = new LinkedHashMap<>();
        out.put("upcomingEclipses", () -> s.upcomingEclipses(from, PUNE, 10));
        out.put("eclipsesInRange", () -> s.eclipsesInRange(from, to, PUNE));
        out.put("eclipsesForYear", () -> s.eclipsesForYear(YEAR, PUNE, ZONE));
        out.put("ekadashiDatesForYear", () -> s.ekadashiDatesForYear(YEAR, PUNE, listing));
        out.put("sankrantisForYear", () -> s.sankrantisForYear(YEAR, PUNE, listing));
        out.put("festivalsInRange", () -> s.festivalsInRange(from, to, PUNE, listing));
        out.put("festivalsForYear", () -> s.festivalsForYear(YEAR, PUNE, listing));
        out.put("auspiciousDatesInRange", () -> s.auspiciousDatesInRange(rule, from, to, PUNE, scoring));
        out.put("auspiciousDatesForYear", () -> s.auspiciousDatesForYear(YEAR, rule, PUNE, scoring));
        out.put("buildFestivalsTable",
            () -> s.buildFestivalsTable(BuildFestivalsTableOptions.of(PUNE, 330, YEAR, YEAR)));
        out.put("buildEclipsesTable",
            () -> s.buildEclipsesTable(BuildEclipsesTableOptions.of(PUNE, 330, YEAR, YEAR)));
        out.put("buildMuhurtaTable",
            () -> s.buildMuhurtaTable(BuildMuhurtaTableOptions.of(rule, PUNE, 330, YEAR, YEAR)));
        return out;
    }

    @Test
    void everyLongCallCanBeStopped() {
        Session session = new Session();
        AtomicInteger asked = new AtomicInteger();
        // Not at once: a call that asks only at its start would run on.
        Session stoppable = session.stoppingWhen(() -> asked.getAndIncrement() % 3 == 2);
        longCalls(stoppable).forEach((name, call) -> {
            PanchangException error = assertThrows(PanchangException.class, call, name);
            assertEquals(PanchangErrorCode.CANCELLED, error.code(), name);
            assertEquals(3, asked.getAndSet(0), name);
        });
        // The session it came from does not ask, and what was stopped has left nothing wrong behind.
        YearlyListingOptions listing = YearlyListingOptions.of(ZONE);
        assertEquals(
            new Session().festivalsForYear(YEAR, PUNE, listing), session.festivalsForYear(YEAR, PUNE, listing));
        longCalls(session).forEach((name, call) -> assertDoesNotThrow(call, name));
    }

    /** The arguments whose description says that they may be null. */
    private static final Set<String> MAY_BE_NULL = Set.of(
        "Panchang.abhijitMuhurta varaIndex",
        "Panchang.resolveLocation location",
        "Panchang.toJson value",
        "Panchang.toJsonPretty value",
        "Session.eclipseDuringDay longitudes",
        "Session.planetaryPositions nakshatraName",
        "Session.planetaryPositions rashiName");

    /** Arguments of each type. The first null one is what must be named, so what a type has none of is null. */
    private static Object sample(Class<?> type) {
        Map<Class<?>, Object> samples = Map.of(
            int.class, 1,
            double.class, 1.0,
            boolean.class, false,
            Instant.class, Instant.parse("2026-02-01T00:00:00Z"),
            GeoLocation.class, PUNE,
            Timezone.class, ZONE,
            String.class, "2026-02-01",
            MuhurtaRule.class, Panchang.stockMuhurtaRule("vivah"));
        return type.isEnum() ? type.getEnumConstants()[0] : samples.get(type);
    }

    /** The names of the parameters, which are not in the class file, by the method with its types. */
    private static Map<String, List<String>> parameterNames(Class<?> type) throws IOException {
        String source = Files.readString(TestData.repoRoot().resolve(
            "source/java/src/main/java/" + type.getName().replace('.', '/') + ".java"));
        Map<String, List<String>> out = new HashMap<>();
        Pattern.compile("\\n    public [^=;{(]*?(\\w+)\\(([^)]*)\\) \\{").matcher(source).results().forEach(found -> {
            List<String> names = new ArrayList<>();
            StringBuilder key = new StringBuilder(found.group(1));
            for (String parameter : found.group(2).replaceAll("<[^<>]*>", "").split(",")) {
                String[] words = parameter.strip().split("\\s+");
                if (words.length == 2) {
                    names.add(words[1]);
                    key.append(' ').append(words[0]);
                }
            }
            out.put(key.toString(), names);
        });
        return out;
    }

    @Test
    void aNullArgumentIsNamed() throws IllegalAccessException, IOException {
        List<String> wrong = new ArrayList<>();
        Set<String> allowed = new TreeSet<>();
        int checked = 0;
        for (Class<?> type : List.of(Session.class, Panchang.class, Tables.class)) {
            Map<String, List<String>> names = parameterNames(type);
            for (Method method : type.getDeclaredMethods()) {
                if (!Modifier.isPublic(method.getModifiers())) {
                    continue;
                }
                Class<?>[] types = method.getParameterTypes();
                StringBuilder key = new StringBuilder(method.getName());
                Arrays.stream(types).forEach(t -> key.append(' ').append(t.getSimpleName()));
                List<String> parameters = names.get(key.toString());
                assertNotNull(parameters, "not found in the source: " + key);
                for (int i = 0; i < types.length; i++) {
                    String at = type.getSimpleName() + "." + method.getName() + " " + parameters.get(i);
                    if (types[i].isPrimitive()) {
                        continue;
                    }
                    if (MAY_BE_NULL.contains(at)) {
                        allowed.add(at);
                        continue;
                    }
                    Object[] arguments = Arrays.stream(types).map(OnlyHereTest::sample).toArray();
                    arguments[i] = null;
                    // An argument before it that has no sample is null too, and is named first.
                    int first = 0;
                    while (arguments[first] != null || MAY_BE_NULL.contains(
                        type.getSimpleName() + "." + method.getName() + " " + parameters.get(first))) {
                        first++;
                    }
                    String message = null;
                    try {
                        method.invoke(type == Session.class ? new Session() : null, arguments);
                    } catch (InvocationTargetException e) {
                        message = e.getCause().getMessage();
                    }
                    checked++;
                    if (!parameters.get(first).equals(message)) {
                        wrong.add(at + " is null: " + message);
                    }
                }
            }
        }
        assertEquals(List.of(), wrong);
        assertEquals(MAY_BE_NULL, allowed);
        assertTrue(checked > 200, "checked only " + checked);
    }

    /** The constructors from before a rule could have a window. */
    @Test
    void whatHasNoWindowIsMadeAsBefore() {
        Instant date = Instant.parse("2026-02-01T00:00:00Z");
        MuhurtaScore score = new MuhurtaScore(date, 50, true, List.of(), List.of());
        assertEquals(new MuhurtaScore(date, 50, true, List.of(), List.of(), null), score);
        assertFalse(Panchang.toJson(score).contains("windows"));
        assertNull(new MuhurtaDay(date, 50, true, List.of(), List.of(), null).windows());
        MuhurtaRule rule = new MuhurtaRule(
            "x", null, null, null, null, null, null, null, null, null, null, false, false, null, false, false, false,
            false, true);
        assertEquals(MuhurtaRule.of("x"), rule);
        assertNull(rule.window());
    }

    /** A public record of a user's own, which has no generated writer. */
    public record Mine(int first, String second, TableYearRange range) {
    }

    @Test
    void aRecordOfTheUsersHasJsonToo() {
        assertEquals(
            "{\"first\":1,\"second\":null,\"range\":{\"start\":2026,\"end\":2027}}",
            Panchang.toJson(new Mine(1, null, new TableYearRange(2026, 2027))));
    }

    @Test
    void jsonIsOnOneLineOrIndented() {
        TableYearRange range = new TableYearRange(2026, 2027);
        assertEquals("{\"start\":2026,\"end\":2027}", Panchang.toJson(range));
        assertEquals("{\n  \"start\": 2026,\n  \"end\": 2027\n}", Panchang.toJsonPretty(range));
    }
}

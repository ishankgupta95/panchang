package io.github.ishankgupta95.panchang.internal.calendar;

import static io.github.ishankgupta95.panchang.testing.Edges.check;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.MoonPhase;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.muhurta.BuildMuhurtaTable;
import io.github.ishankgupta95.panchang.internal.muhurta.Engine;
import io.github.ishankgupta95.panchang.internal.muhurta.MuhurtaTable;
import io.github.ishankgupta95.panchang.internal.utils.Cancel;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Edges;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Calendar.BuildEclipsesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildMoonPhasesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.ConvertOptions;
import io.github.ishankgupta95.panchang.types.Calendar.HinduDateCoords;
import io.github.ishankgupta95.panchang.types.Calendar.Paksha;
import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipsesFile;
import io.github.ishankgupta95.panchang.types.FestivalTables.AnyFestivalsFile;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.AnyMoonPhasesFile;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhasesFile;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.PackedMoonPhaseEvent;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.PackedMoonPhaseTableDay;
import io.github.ishankgupta95.panchang.types.Muhurta.BhadraMode;
import io.github.ishankgupta95.panchang.types.Muhurta.BuildMuhurtaTableOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScore;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaWindowRule;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFile;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.StringEnum;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The golden {@code calendar/edges}: what no other one has, and the table files that are none. */
class EdgesTest {
    private static final Golden GOLDEN = Golden.read("calendar/edges-golden.json");

    private static List<Golden> cases(String name, int count, int inputs, int calls) {
        return Edges.cases(GOLDEN, name, count, inputs, calls);
    }

    private static int whole(Golden json, String key) {
        return (int) json.get(key).whole();
    }

    private static GeoLocation at(Golden json) {
        return Edges.location(json.get("location"));
    }

    private static boolean has(Golden json, String key) {
        return json.keys().contains(key);
    }

    private static boolean flag(Golden json, String key, boolean without) {
        return has(json, key) ? json.get(key).bool() : without;
    }

    private static <E extends Enum<E> & StringEnum> E choice(
        Golden json, String key, Class<E> type, E without) {
        return has(json, key) ? json.get(key).member(type) : without;
    }

    private static YearlyListingOptions listing(Golden options) {
        return new YearlyListingOptions(
            GoldensTest.timezone(options.get("timezone")),
            options.get("ayanamsa").member(AyanamsaType.class),
            options.get("masaSystem").member(MasaSystem.class),
            options.get("language").member(Language.class),
            options.get("region").member(FestivalRegion.class));
    }

    private static ConvertOptions converting(Golden options) {
        YearlyListingOptions o = listing(options);
        return new ConvertOptions(o.timezone(), o.ayanamsa(), o.masaSystem(), o.language());
    }

    private static MuhurtaScoreOptions scoring(Golden options, boolean includeFailures) {
        YearlyListingOptions o = listing(options);
        return new MuhurtaScoreOptions(
            o.timezone(), o.ayanamsa(), o.language(), o.masaSystem(), includeFailures);
    }

    private static List<Integer> indices(Golden rule, String key) {
        return has(rule, key) ? rule.get(key).items().stream().map(i -> (int) i.whole()).toList() : null;
    }

    private static Double number(Golden json, String key) {
        return has(json, key) ? json.get(key).num() : null;
    }

    private static MuhurtaWindowRule window(Golden json) {
        return new MuhurtaWindowRule(
            indices(json, "nakshatras"), indices(json, "tithis"), indices(json, "varas"),
            indices(json, "excludeYogas"), flag(json, "excludeVishti", false),
            flag(json, "excludeFixedKaranas", false), flag(json, "excludeGandanta", false),
            number(json, "daylightShare"), number(json, "latestStartHours"));
    }

    private static MuhurtaRule rule(Golden json) {
        return MuhurtaRule.of(json.get("occasion").str())
            .withAuspiciousTithis(indices(json, "auspiciousTithis"))
            .withInauspiciousTithis(indices(json, "inauspiciousTithis"))
            .withInauspiciousVaras(indices(json, "inauspiciousVaras"))
            .withAuspiciousYogas(indices(json, "auspiciousYogas"))
            .withBhadra(choice(json, "bhadra", BhadraMode.class, null))
            .withExcludeBhadra(flag(json, "excludeBhadra", false))
            .withExcludeEkadashi(flag(json, "excludeEkadashi", false))
            .withRequirePaksha(choice(json, "requirePaksha", Paksha.class, null))
            .withExcludeAdhikaMasa(flag(json, "excludeAdhikaMasa", false))
            .withExcludeEclipse(flag(json, "excludeEclipse", false))
            .withExcludeGandaMula(flag(json, "excludeGandaMula", false))
            .withExcludePanchaka(flag(json, "excludePanchaka", false))
            .withExcludeKharmas(flag(json, "excludeKharmas", false))
            .withExcludeChaturmas(flag(json, "excludeChaturmas", false))
            .withExcludeAmavasya(flag(json, "excludeAmavasya", false))
            .withExcludeSolarMonths(indices(json, "excludeSolarMonths"))
            .withExcludeLunarMonths(indices(json, "excludeLunarMonths"))
            .withExcludePitruPaksha(flag(json, "excludePitruPaksha", false))
            .withExcludeCombustion(flag(json, "excludeCombustion", false))
            .withWindow(has(json, "window") ? window(json.get("window")) : null)
            .withVaraTithiYogas(flag(json, "varaTithiYogas", true));
    }

    @Test
    void listingsWithOtherOptionsAndInFarYears() {
        cases("listings", 29, 3, 5).parallelStream().forEach(c -> {
            Ephemeris e = new Ephemeris();
            Zones zones = Zones.system();
            GeoLocation at = at(c);
            int year = whole(c, "year");
            YearlyListingOptions o = listing(c.get("options"));
            check(c, "ekadashi", () -> Yearly.computeEkadashiDatesForYear(e, zones, year, at, o, Cancel.NEVER));
            check(c, "sankrantis", () -> Yearly.computeSankrantisForYear(e, zones, year, at, o, Cancel.NEVER));
            check(c, "festivals", () -> Yearly.computeFestivalsForYear(e, zones, year, at, o, Cancel.NEVER));
            check(c, "eclipses",
                () -> Yearly.computeEclipsesForYear(e, zones, year, at, o.timezone(), Cancel.NEVER));
            check(c, "newYear",
                () -> Convert.getHinduNewYear(e, zones, year, o.region(), at, converting(c.get("options"))));
        });
    }

    @Test
    void rangesOverClockChangesAndOutOfOrder() {
        cases("ranges", 17, 4, 5).parallelStream().forEach(c -> {
            Ephemeris e = new Ephemeris();
            Zones zones = Zones.system();
            GeoLocation at = at(c);
            long from = c.get("from").whole();
            long to = c.get("to").whole();
            YearlyListingOptions o = listing(c.get("options"));
            check(c, "festivals", () -> Yearly.computeFestivalsInRange(e, zones, from, to, at, o, Cancel.NEVER));
            check(c, "eclipses", () -> Yearly.computeEclipsesInRange(e, from, to, at, Cancel.NEVER));
            check(c, "moonPhases", () -> MoonPhase.computeMoonPhasesInRange(e, from, to));
            MuhurtaRule any = MuhurtaRule.of("any");
            check(c, "auspicious", () -> Engine.computeAuspiciousDatesInRange(
                e, zones, any, from, to, at, scoring(c.get("options"), false), Cancel.NEVER));
            check(c, "everyDay", () -> Engine.computeAuspiciousDatesInRange(
                e, zones, any, from, to, at, scoring(c.get("options"), true), Cancel.NEVER));
        });
    }

    @Test
    void theNextEclipsesAndConversions() {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        for (Golden c : cases("upcoming", 7, 3, 1)) {
            check(c, "eclipses", () -> Yearly.getUpcomingEclipses(
                e, c.get("from").whole(), at(c), whole(c, "count"), Cancel.NEVER));
        }
        for (Golden c : cases("toHindu", 11, 3, 2)) {
            long ms = c.get("date").whole();
            check(c, "hindu",
                () -> Convert.convertGregorianToHindu(e, zones, ms, at(c), converting(c.get("options"))));
            check(c, "kaliYuga", () -> Convert.getKaliYugaYear(e, ms));
        }
        for (Golden c : cases("toGregorian", 26, 3, 1)) {
            Golden coords = c.get("coords");
            HinduDateCoords asked = new HinduDateCoords(
                whole(coords, "vikramSamvat"), whole(coords, "masaIndex"),
                coords.get("paksha").member(Paksha.class), whole(coords, "pakshaTithi"),
                flag(coords, "adhikaOnly", false));
            check(c, "dates",
                () -> Convert.convertHinduToGregorian(e, zones, asked, at(c), converting(c.get("options"))));
        }
    }

    @Test
    void tablesWithOtherOptions() {
        cases("tables", 20, 1, 4).parallelStream().forEach(c -> {
            Ephemeris e = new Ephemeris();
            Zones zones = Zones.system();
            Golden o = c.get("options");
            GeoLocation at = at(o);
            int offset = whole(o, "timezoneOffsetMinutes");
            int start = whole(o, "startYear");
            int end = whole(o, "endYear");
            List<Language> languages = has(o, "languages")
                ? o.get("languages").items().stream().map(l -> l.member(Language.class)).toList()
                : List.of(Language.values());
            AyanamsaType ayanamsa = choice(o, "ayanamsa", AyanamsaType.class, AyanamsaType.LAHIRI);
            MasaSystem masaSystem = choice(o, "masaSystem", MasaSystem.class, MasaSystem.PURNIMANTA);
            String note = has(o, "note") ? o.get("note").str() : null;

            check(c, "festivals", () -> BuildFestivalsTable.buildFestivalsTable(e, zones,
                BuildFestivalsTableOptions.of(at, offset, start, end).withLanguages(languages)
                    .withAyanamsa(ayanamsa).withMasaSystem(masaSystem).withNote(note)
                    .withRegion(choice(o, "region", FestivalRegion.class, FestivalRegion.ALL)), Cancel.NEVER));
            check(c, "eclipses", () -> BuildEclipsesTable.buildEclipsesTable(e, zones,
                BuildEclipsesTableOptions.of(at, offset, start, end).withLanguages(languages)
                    .withVisibleOnly(flag(o, "visibleOnly", true)).withNote(note), Cancel.NEVER));
            check(c, "moonPhases", () -> BuildMoonPhasesTable.buildMoonPhasesTable(e, zones,
                BuildMoonPhasesTableOptions.of(offset, start, end).withLanguages(languages).withNote(note)));
            MuhurtaRule rule = MuhurtaRule.of("").withName("").withAuspiciousVaras(List.of(1, 3));
            check(c, "muhurta", () -> BuildMuhurtaTable.buildMuhurtaTable(e, zones,
                BuildMuhurtaTableOptions.of(rule, at, offset, start, end)
                    .withAyanamsa(ayanamsa).withMasaSystem(masaSystem).withNote(note), Cancel.NEVER));
        });
    }

    @Test
    void scoresOfRulesNoStockRuleIsLike() {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        for (Golden c : cases("scores", 46, 4, 1)) {
            check(c, "score", () -> Engine.scoreMuhurta(e, zones, c.get("date").whole(), at(c),
                rule(c.get("rule")), scoring(c.get("options"), false)));
        }
        MuhurtaRule rule = MuhurtaRule.of("x").withAuspiciousVaras(List.of(5, 6));
        for (Golden c : cases("years", 8, 3, 1)) {
            check(c, "auspicious", () -> Engine.computeAuspiciousDatesForYear(
                e, zones, whole(c, "year"), rule, at(c), scoring(c.get("options"), false), Cancel.NEVER).stream()
                .map(d -> new MuhurtaScore(d.date(), d.score(), d.passes(), d.reasons(), d.factors(), d.windows()))
                .toList());
        }
    }

    /** What every file is asked. */
    private static final List<Integer> YEARS =
        GOLDEN.get("asked").get("years").items().stream().map(y -> (int) y.whole()).toList();
    private static final List<String> DATES =
        GOLDEN.get("asked").get("dates").items().stream().map(Golden::str).toList();
    private static final List<Instant> INSTANTS =
        GOLDEN.get("asked").get("instants").items().stream().map(i -> Instant.ofEpochMilli(i.whole())).toList();

    private static <T> List<Object> inEach(List<T> asked, BiFunction<T, Language, Object> answer) {
        List<Object> all = new ArrayList<>();
        for (Language language : Language.values()) {
            asked.forEach(one -> all.add(answer.apply(one, language)));
        }
        return all;
    }

    /** The answers of a file with languages: all in English, then all in Hindi. A text and an instant name a day. */
    private static void answers(Golden c, TableYearRange range, BiFunction<Integer, Language, Object> year,
        BiFunction<String, Language, Object> date, BiFunction<Instant, Language, Object> instant) {
        check(c, "range", () -> range);
        check(c, "years", () -> inEach(YEARS, year));
        check(c, "days", () -> {
            List<Object> all = new ArrayList<>();
            for (Language language : Language.values()) {
                DATES.forEach(d -> all.add(date.apply(d, language)));
                INSTANTS.forEach(i -> all.add(instant.apply(i, language)));
            }
            return all;
        });
    }

    /** Reads a file, checks what it answers, and gives its own text back. */
    private static String answers(Golden c, String text) {
        switch (c.get("kind").str()) {
            case "festivals", "festivalsV1" -> {
                AnyFestivalsFile file = AnyFestivalsFile.fromJson(text);
                answers(c, FestivalsTable.readFestivalsYearRange(file),
                    (y, l) -> FestivalsTable.readFestivalsForYear(file, y, l),
                    (d, l) -> FestivalsTable.readFestivalsForDate(file, d, l),
                    (i, l) -> FestivalsTable.readFestivalsForDate(file, i, l));
                return file.toJson();
            }
            case "eclipses" -> {
                EclipsesFile file = EclipsesFile.fromJson(text);
                answers(c, EclipsesTable.readEclipsesYearRange(file),
                    (y, l) -> EclipsesTable.readEclipsesForYear(file, y, l),
                    (d, l) -> EclipsesTable.readEclipsesForDate(file, d, l),
                    (i, l) -> EclipsesTable.readEclipsesForDate(file, i, l));
                return file.toJson();
            }
            case "moonPhases", "moonPhasesV1" -> {
                AnyMoonPhasesFile file = AnyMoonPhasesFile.fromJson(text);
                answers(c, MoonPhasesTable.readMoonPhasesYearRange(file),
                    (y, l) -> MoonPhasesTable.readMoonPhasesForYear(file, y, l),
                    (d, l) -> MoonPhasesTable.readMoonPhasesForDate(file, d, l),
                    (i, l) -> MoonPhasesTable.readMoonPhasesForDate(file, i, l));
                return file.toJson();
            }
            default -> {
                MuhurtaFile file = MuhurtaFile.fromJson(text);
                check(c, "range", () -> MuhurtaTable.readMuhurtaYearRange(file));
                check(c, "years", () -> each(YEARS, y -> MuhurtaTable.readMuhurtaForYear(file, y)));
                check(c, "days", () -> {
                    List<Object> all = each(DATES, d -> MuhurtaTable.readMuhurtaForDate(file, d));
                    all.addAll(each(INSTANTS, i -> MuhurtaTable.readMuhurtaForDate(file, i)));
                    return all;
                });
                check(c, "occasion", () -> MuhurtaTable.readMuhurtaOccasion(file));
                check(c, "best", () -> GOLDEN.get("asked").get("limits").items().stream()
                    .map(limit -> MuhurtaTable.readBestMuhurtaDays(file, (int) limit.whole())).toList());
                return file.toJson();
            }
        }
    }

    private static <T> List<Object> each(List<T> asked, Function<T, Object> answer) {
        List<Object> all = new ArrayList<>();
        asked.forEach(one -> all.add(answer.apply(one)));
        return all;
    }

    /** The text of the error of reading a text as that kind of file. */
    private static String refusal(String kind, String text) {
        PanchangException error = assertThrows(PanchangException.class, () -> {
            switch (kind) {
                case "festivals", "festivalsV1" -> AnyFestivalsFile.fromJson(text);
                case "eclipses" -> EclipsesFile.fromJson(text);
                case "moonPhases", "moonPhasesV1" -> AnyMoonPhasesFile.fromJson(text);
                default -> MuhurtaFile.fromJson(text);
            }
        }, kind + ": " + text);
        assertEquals(PanchangErrorCode.INVALID_INPUT, error.code());
        return error.getMessage();
    }

    /** The text of the golden's file of that kind, with the first {@code from} as {@code to}. */
    private static String changed(Golden c) {
        String text = GOLDEN.get("files").items().stream()
            .filter(file -> file.get("kind").str().equals(c.get("kind").str())).findFirst().orElseThrow()
            .get("text").str();
        String from = c.get("from").str();
        assertTrue(text.contains(from), from);
        return text.replaceFirst(Pattern.quote(from), Matcher.quoteReplacement(c.get("to").str()));
    }

    @Test
    void tableFilesMadeByHand() {
        List<Golden> files = GOLDEN.get("files").items();
        assertEquals(6, files.size());
        for (Golden file : files) {
            assertEquals(file.get("kind").str().equals("muhurta") ? 7 : 5, file.keys().size());
            // No kind has a field that is lost, in a place of its own or in another order.
            String text = file.get("text").str();
            assertEquals(text, answers(file, text));
        }
        List<Golden> loose = GOLDEN.get("loose").items();
        assertEquals(13, loose.size());
        for (Golden c : loose) {
            String written = answers(c, changed(c));
            assertEquals(written, answers(c, written));
        }
    }

    @Test
    void tableFilesThatAreNone() {
        List<Golden> broken = GOLDEN.get("broken").items();
        assertEquals(75, broken.size());
        for (Golden c : broken) {
            assertEquals("Bad table file: " + c.get("says").str(), refusal(c.get("kind").str(), changed(c)));
        }
        for (String kind : List.of("festivals", "eclipses", "moonPhases", "muhurta")) {
            List<Golden> none = GOLDEN.get("noJson").items();
            assertEquals(11, none.size());
            for (Golden text : none) {
                String error = refusal(kind, text.str());
                assertTrue(error.startsWith("Not JSON: "), text.str() + ": " + error);
            }
            none = GOLDEN.get("noTable").items();
            assertEquals(5, none.size());
            for (Golden c : none) {
                assertEquals("Bad table file: " + c.get("says").str(), refusal(kind, c.get("text").str()));
            }
        }
    }

    /** Only a file made in a program can have one: the reader refuses it. */
    @Test
    void aPhaseAtNoDateIsRefused() {
        MoonPhasesFile file =
            (MoonPhasesFile) AnyMoonPhasesFile.fromJson(GOLDEN.get("files").items().get(3).get("text").str());
        PackedMoonPhaseTableDay day =
            new PackedMoonPhaseTableDay("2025-01-14", List.of(new PackedMoonPhaseEvent(0, 8_640_000_000_000_001L)));
        MoonPhasesFile bad = new MoonPhasesFile(file.meta(), file.dict(), Map.of(2025, List.of(day)));
        PanchangException error = assertThrows(PanchangException.class,
            () -> MoonPhasesTable.readMoonPhasesForYear(bad, 2025, Language.EN));
        assertEquals(PanchangErrorCode.INVALID_INPUT, error.code());
        assertEquals("Invalid time value", error.getMessage());
    }

    @Test
    void aFileIsTheSameWithAndWithoutSpaces() {
        AnyFestivalsFile file = AnyFestivalsFile.fromJson(GOLDEN.get("files").items().get(0).get("text").str());
        String compact = JsonValues.compact(file);
        assertEquals(-1, compact.indexOf('\n'));
        assertEquals(file, AnyFestivalsFile.fromJson(compact));
    }
}

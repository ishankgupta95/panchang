package io.github.ishankgupta95.panchang.internal.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.utils.Cancel;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Calendar.BuildEclipsesTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.BuildMoonPhasesTableOptions;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipsesFile;
import io.github.ishankgupta95.panchang.types.FestivalTables.AnyFestivalsFile;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.AnyMoonPhasesFile;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The golden {@code tables}, which has the table files and what is read from them. */
class TablesTest {
    private static final String GENERATED_AT = "2026-08-23T00:00:00.000Z";

    private record Files(AnyFestivalsFile festivals, EclipsesFile eclipses, AnyMoonPhasesFile moonPhases) {
        Map<String, String> texts() {
            Map<String, String> texts = new LinkedHashMap<>();
            texts.put("festivals", festivals.toJson());
            texts.put("eclipses", eclipses.toJson());
            texts.put("moonPhases", moonPhases.toJson());
            return texts;
        }
    }

    private static Files build(Golden row) {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        int tz = (int) row.get("tz").whole();
        int start = (int) row.get("startYear").whole();
        int end = (int) row.get("endYear").whole();
        String name = row.get("key").str();
        List<Language> languages = row.keys().contains("languages")
            ? row.get("languages").items().stream().map(l -> l.member(Language.class)).toList()
            : List.of(Language.values());
        boolean visibleOnly = !row.keys().contains("visibleOnly") || row.get("visibleOnly").bool();
        return new Files(
            BuildFestivalsTable.buildFestivalsTable(e, zones,
                BuildFestivalsTableOptions.of(row.place(), tz, start, end)
                    .withLanguages(languages).withReferenceLocation(name).withGeneratedAt(GENERATED_AT),
                Cancel.NEVER),
            BuildEclipsesTable.buildEclipsesTable(e, zones,
                BuildEclipsesTableOptions.of(row.place(), tz, start, end).withVisibleOnly(visibleOnly)
                    .withLanguages(languages).withReferenceLocation(name).withGeneratedAt(GENERATED_AT),
                Cancel.NEVER),
            BuildMoonPhasesTable.buildMoonPhasesTable(e, zones,
                BuildMoonPhasesTableOptions.of(tz, start, end)
                    .withLanguages(languages).withReferenceLocation(name).withGeneratedAt(GENERATED_AT)));
    }

    private static String sha(String text) {
        Digest digest = new Digest();
        digest.pushText(text);
        return digest.hex();
    }

    /** {@code maskEclipseFloats} of the generator. */
    private static String masked(String file) {
        return file.replaceAll("(\"(?:obscuration|magnitude)\": )-?[0-9.eE+-]+", "$1<float>");
    }

    private static <T> List<T> first(List<T> days, int count) {
        return days.subList(0, Math.min(count, days.size()));
    }

    private static String checkCase(Golden row, Golden want) {
        String key = row.get("key").str();
        assertEquals(want.get("key").str(), key);
        Files files = build(row);
        StringBuilder lines = new StringBuilder();
        Map<String, String> texts = files.texts();
        texts.forEach((name, text) -> {
            String sum = sha(text);
            String masked = sha(masked(text));
            assertEquals(want.get("sha256").get(name).str(), sum, key + " " + name);
            assertEquals(want.get("sha256Masked").get(name).str(), masked, key + " " + name);
            int bytes = text.getBytes(StandardCharsets.UTF_8).length;
            lines.append(String.join(" ", key + "|" + name, sum, Integer.toString(bytes), masked)).append('\n');
        });

        // A file reads back as what it was made from.
        assertEquals(files.festivals, AnyFestivalsFile.fromJson(texts.get("festivals")), key);
        assertEquals(files.eclipses, EclipsesFile.fromJson(texts.get("eclipses")), key);
        assertEquals(files.moonPhases, AnyMoonPhasesFile.fromJson(texts.get("moonPhases")), key);

        int year = (int) row.get("startYear").whole();
        for (Language lang : Language.values()) {
            Map<String, List<?>> read = new LinkedHashMap<>();
            read.put("festivals", first(FestivalsTable.readFestivalsForYear(files.festivals, year, lang), 6));
            read.put("eclipses", EclipsesTable.readEclipsesForYear(files.eclipses, year, lang));
            read.put("moonPhases", first(MoonPhasesTable.readMoonPhasesForYear(files.moonPhases, year, lang), 4));
            lines.append(key).append("|read|").append(lang.value());
            read.forEach((name, days) -> {
                want.get("read").get(name + "-" + lang.value()).check(days, key);
                lines.append(' ').append(JsonValues.compact(days));
            });
            lines.append('\n');
        }

        Instant noon = Instant.ofEpochMilli(JsDate.utcMs(year, 0, 15) + 12 * 3_600_000);
        Language en = Language.EN;
        Map<String, Object> byDate = new LinkedHashMap<>();
        byDate.put("festivals", FestivalsTable.readFestivalsForDate(files.festivals, noon, en));
        byDate.put("eclipses", EclipsesTable.readEclipsesForDate(files.eclipses, noon, en));
        byDate.put("moonPhases", MoonPhasesTable.readMoonPhasesForDate(files.moonPhases, noon, en));
        byDate.put("festivalsOutOfRange", FestivalsTable.readFestivalsForYear(files.festivals, 1800, en) == null);
        byDate.put("eclipsesOutOfRange", EclipsesTable.readEclipsesForYear(files.eclipses, 1800, en) == null);
        byDate.put("moonPhasesOutOfRange",
            MoonPhasesTable.readMoonPhasesForYear(files.moonPhases, 1800, en) == null);
        Map<String, Object> ranges = new LinkedHashMap<>();
        ranges.put("festivals", FestivalsTable.readFestivalsYearRange(files.festivals));
        ranges.put("eclipses", EclipsesTable.readEclipsesYearRange(files.eclipses));
        ranges.put("moonPhases", MoonPhasesTable.readMoonPhasesYearRange(files.moonPhases));
        byDate.put("ranges", ranges);
        want.get("byDate").check(byDate, key);
        return lines + key + "|byDate " + JsonValues.compact(byDate) + "\n";
    }

    @Test
    void everyTableFileIsThatOfTheTypescript() {
        Golden golden = Golden.read("calendar/tables-golden.json");
        List<Golden> cases = golden.get("cases").items();
        List<Golden> tables = golden.get("tables").items();
        assertEquals(12, cases.size());
        assertEquals(12, tables.size());
        List<String> lines = IntStream.range(0, 12).parallel()
            .mapToObj(i -> checkCase(cases.get(i), tables.get(i))).toList();
        Map<String, Object> v1 = readV1();
        golden.get("v1").check(v1, "v1");
        assertEquals(golden.get("digest").str(),
            sha(String.join("", lines) + "v1 " + JsonValues.compact(v1) + "\n"));
    }

    /** What is read from the two tables of the first format, which the golden {@code edges} has. */
    private static Map<String, Object> readV1() {
        Golden files = Golden.read("calendar/edges-golden.json").get("v1");
        AnyFestivalsFile festivals = AnyFestivalsFile.fromJson(files.get("festivals").str());
        AnyMoonPhasesFile moonPhases = AnyMoonPhasesFile.fromJson(files.get("moonPhases").str());
        assertEquals(files.get("festivals").str(), festivals.toJson());
        assertEquals(files.get("moonPhases").str(), moonPhases.toJson());
        Language en = Language.EN;
        Language hi = Language.HI;
        Map<String, Object> got = new LinkedHashMap<>();
        got.put("festivalsEn", FestivalsTable.readFestivalsForYear(festivals, 2025, en));
        got.put("festivalsHi", FestivalsTable.readFestivalsForYear(festivals, 2025, hi));
        got.put("festivalsByDate", FestivalsTable.readFestivalsForDate(festivals, "2025-01-14", en));
        got.put("festivalsOutOfRange", FestivalsTable.readFestivalsForYear(festivals, 2026, en) == null);
        got.put("phasesEn", MoonPhasesTable.readMoonPhasesForYear(moonPhases, 2025, en));
        got.put("phasesHi", MoonPhasesTable.readMoonPhasesForYear(moonPhases, 2025, hi));
        got.put("phasesByDate", MoonPhasesTable.readMoonPhasesForDate(moonPhases, "2025-01-29", hi));
        got.put("range", FestivalsTable.readFestivalsYearRange(festivals));
        return got;
    }
}

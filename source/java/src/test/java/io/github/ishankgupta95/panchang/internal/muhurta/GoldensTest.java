package io.github.ishankgupta95.panchang.internal.muhurta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.json.Json;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.utils.Cancel;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Calendar.Paksha;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Muhurta.BhadraMode;
import io.github.ishankgupta95.panchang.types.Muhurta.BuildMuhurtaTableOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaDay;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScore;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaWindowRule;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFactor;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFile;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaTableDay;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The golden {@code muhurta}: the stock rules, the yogas, the scores and the table files. */
class GoldensTest {
    private static final Golden GOLDEN = Golden.read("muhurta/muhurta-golden.json");
    private static final long DAY_MS = 86_400_000;
    private static final GeoLocation PUNE = new GeoLocation(18.5204, 73.8567);
    private static final MuhurtaScoreOptions IST = MuhurtaScoreOptions.of(Timezone.offset(330));

    private static List<Golden> cases(String name, int count) {
        List<Golden> cases = GOLDEN.get(name).items();
        assertEquals(count, cases.size(), name);
        return cases;
    }

    private static List<String> texts(Golden list) {
        return list.items().stream().map(Golden::str).toList();
    }

    private static MuhurtaRule stock(String id) {
        return Engine.ruleOf(Rules.STOCK_MUHURTA_RULES.get(id));
    }

    private static List<Integer> all(int count) {
        return IntStream.range(0, count).boxed().toList();
    }

    /** {@code MU_SYNTHETIC} of the generator: what no stock rule asks for. */
    private static MuhurtaRule synthetic(String id) {
        MuhurtaRule rule = MuhurtaRule.of(id);
        MuhurtaWindowRule window = MuhurtaWindowRule.defaults();
        List<Integer> nandaAndPurna = List.of(0, 5, 10, 15, 20, 25);
        return switch (id) {
            case "syn-yoga" -> rule.withAuspiciousYogas(all(8))
                .withInauspiciousYogas(IntStream.range(16, 27).boxed().toList());
            case "syn-shukla" -> rule.withRequirePaksha(Paksha.SHUKLA);
            case "syn-krishna" -> rule.withRequirePaksha(Paksha.KRISHNA);
            case "syn-bhadra-exclude" -> rule.withBhadra(BhadraMode.EXCLUDE);
            case "syn-bhadra-ignore" -> rule.withBhadra(BhadraMode.IGNORE);
            case "syn-bhadra-legacy" -> rule.withExcludeBhadra(true);
            case "syn-bhadra-both" -> rule.withBhadra(BhadraMode.PENALIZE).withExcludeBhadra(true);
            case "syn-novty" -> rule.withVaraTithiYogas(false).withAuspiciousTithis(nandaAndPurna);
            case "syn-vty-explicit-true" -> rule.withVaraTithiYogas(true).withAuspiciousTithis(nandaAndPurna);
            case "syn-panchaka" -> rule.withExcludePanchaka(true);
            case "syn-gandamula" -> rule.withExcludeGandaMula(true);
            case "syn-eclipse" -> rule.withExcludeEclipse(true);
            case "syn-adhika" -> rule.withExcludeAdhikaMasa(true);
            case "syn-ekadashi" -> rule.withExcludeEkadashi(true);
            case "syn-kharmas" -> rule.withExcludeKharmas(true);
            case "syn-chaturmas" -> rule.withExcludeChaturmas(true);
            case "syn-amavasya" -> rule.withExcludeAmavasya(true);
            case "syn-solar-months" -> rule.withExcludeSolarMonths(List.of(3, 9));
            case "syn-lunar-months" -> rule.withExcludeLunarMonths(List.of(0, 4, 9));
            case "syn-pitru" -> rule.withExcludePitruPaksha(true);
            case "syn-combustion" -> rule.withExcludeCombustion(true);
            case "syn-window-any" -> rule.withWindow(window);
            case "syn-window-cuts" -> rule.withBhadra(BhadraMode.PENALIZE).withWindow(window
                .withExcludeYogas(List.of(0, 5, 8, 9, 12, 14, 16, 18, 26)).withExcludeVishti(true)
                .withExcludeFixedKaranas(true));
            case "syn-window-gandanta" -> rule.withBhadra(BhadraMode.PENALIZE).withWindow(
                window.withNakshatras(List.of(9, 18, 26)).withExcludeGandanta(true));
            case "syn-window-limits" -> rule.withWindow(window
                .withTithis(List.of(1, 4, 6, 9, 11, 16, 19, 21, 24, 26)).withVaras(List.of(1, 2, 4, 6))
                .withDaylightShare(0.7).withLatestStartHours(5.5));
            case "syn-window-none" -> rule.withWindow(window.withNakshatras(List.of()));
            case "syn-clamp-high" -> rule.withAuspiciousTithis(all(30)).withAuspiciousNakshatras(all(27))
                .withAuspiciousVaras(all(7)).withAuspiciousYogas(all(27));
            case "syn-clamp-low" -> rule.withInauspiciousTithis(all(30)).withInauspiciousNakshatras(all(27))
                .withInauspiciousVaras(all(7)).withInauspiciousYogas(all(27)).withBhadra(BhadraMode.PENALIZE);
            case "syn-unnamed" -> rule;
            default -> throw new IllegalArgumentException("no rule " + id);
        };
    }

    /** What a rule says, without what is the same as saying nothing. No stock rule has an empty list in its window. */
    private static Map<String, Object> said(Map<?, ?> rule) {
        Map<String, Object> out = new LinkedHashMap<>();
        rule.forEach((key, value) -> {
            boolean nothing = value == null || value.equals(false) || value.equals(List.of());
            if (!nothing && !key.equals("varaTithiYogas")) {
                out.put((String) key, value instanceof Map<?, ?> window ? said(window) : value);
            }
        });
        return out;
    }

    @Test
    void theStockRulesAreThoseOfTheTypescript() {
        assertEquals(13, Rules.STOCK_MUHURTA_RULES.size());
        for (Golden row : cases("ruleTable", 13)) {
            String id = row.get("id").str();
            Map<?, ?> want = (Map<?, ?>) row.get("rule").value();
            assertEquals(want, said((Map<?, ?>) Json.parse(JsonValues.compact(stock(id)))), id);
        }
    }

    @Test
    void everyVaraAndTithiFormsTheYogasOfTheTypescript() {
        for (Golden row : cases("vtyGrid", 210)) {
            int vara = (int) row.get("vara").whole();
            int tithi = (int) row.get("tithi").whole();
            row.get("yogas").check(VaraTithiYogas.computeVaraTithiYogas(vara, tithi), vara + " " + tithi);
        }
        for (int[] bad : new int[][] {{-1, 0}, {7, 0}, {0, -1}, {0, 30}}) {
            PanchangException e = assertThrows(
                PanchangException.class, () -> VaraTithiYogas.computeVaraTithiYogas(bad[0], bad[1]));
            assertEquals(PanchangErrorCode.INVALID_INPUT, e.code());
        }
    }

    private record Day(Golden span, long ms) {
    }

    @Test
    void everyScoreIsThatOfTheTypescript() {
        Map<String, MuhurtaRule> rules = new LinkedHashMap<>();
        texts(GOLDEN.get("stockIds")).forEach(id -> rules.put(id, stock(id)));
        texts(GOLDEN.get("syntheticIds")).forEach(id -> rules.put(id, synthetic(id)));
        assertEquals(42, rules.size());
        Map<String, Golden> wanted = new HashMap<>();
        cases("scoreCases", 11655).forEach(c -> wanted.put(c.get("label").str(), c));

        List<Day> days = new ArrayList<>();
        for (Golden span : GOLDEN.get("spans").items()) {
            double[] from = span.get("from").nums();
            long base = JsDate.utcMs((int) from[0], (int) from[1], (int) from[2]) + 6 * 3_600_000;
            for (long i = 0; i < span.get("days").whole(); i++) {
                days.add(new Day(span, base + i * DAY_MS));
            }
        }
        assertEquals(320, days.size());

        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        List<String> all = days.parallelStream().map(day -> {
            MuhurtaScoreOptions options =
                MuhurtaScoreOptions.of(Timezone.offset((int) day.span.get("timezone").whole()));
            String at = day.span.get("name").str() + "|" + JsNum.isoString(day.ms).substring(0, 10) + "|";
            StringBuilder lines = new StringBuilder();
            rules.forEach((id, rule) -> {
                MuhurtaScore r = Engine.scoreMuhurta(e, zones, day.ms, day.span.place(), rule, options);
                List<String> windows = r.windows() == null ? null : r.windows().stream()
                    .map(w -> w.start().toEpochMilli() + "/" + w.end().toEpochMilli()).toList();
                assertEquals(rule.window() == null, windows == null, at + id);
                Golden want = wanted.get(at + id);
                if (want != null) {
                    assertEquals(want.get("score").whole(), r.score(), at + id);
                    want.get("reasons").check(r.reasons(), at + id);
                    assertEquals(
                        want.keys().contains("windows") ? texts(want.get("windows")) : null, windows, at + id);
                }
                lines.append(at).append(id).append(' ').append(r.score()).append(r.passes() ? " 1 " : " 0 ");
                for (MuhurtaFactor f : r.factors()) {
                    lines.append(f.code()).append('/').append(f.axis().value()).append('/')
                        .append(f.index() == null ? "n" : f.index()).append('/').append(f.delta()).append(';');
                }
                if (windows != null) {
                    lines.append("w ").append(String.join(",", windows)).append(' ');
                }
                lines.append("| ").append(String.join(" ~ ", r.reasons())).append('\n');
            });
            return lines.toString();
        }).toList();
        Digest digest = new Digest();
        all.forEach(digest::pushText);
        assertEquals(GOLDEN.get("scoreDigest").str(), digest.hex());
    }

    private static String shortly(MuhurtaTableDay d) {
        return d.date() + "/" + d.score() + "/" + (d.passes() ? 1 : 0);
    }

    @Test
    void everyRangeAndTableIsThatOfTheTypescript() {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        Digest all = new Digest();

        for (Golden c : cases("rangeCases", 6)) {
            String key = c.get("key").str();
            String[] parts = key.split("\\|");
            List<MuhurtaDay> days = Engine.computeAuspiciousDatesInRange(e, zones, stock(parts[0]),
                JsDate.utcMs(2025, 0, 1), JsDate.utcMs(2025, 1, 28), PUNE,
                IST.withIncludeFailures(parts[1].equals("true")), Cancel.NEVER);
            List<String> flat = days.stream()
                .map(d -> d.date().toEpochMilli() + "/" + d.score() + "/" + (d.passes() ? 1 : 0)).toList();
            assertEquals(texts(c.get("days")), flat, key);
            all.push("range " + key + " " + String.join(" ", flat));
        }

        for (Golden want : cases("tables", 4)) {
            String key = want.get("key").str();
            String[] parts = key.split("\\|");
            MuhurtaRule rule = parts[0].equals("vivah") ? stock(parts[0]) : synthetic(parts[0]);
            MuhurtaFile file = BuildMuhurtaTable.buildMuhurtaTable(e, zones,
                BuildMuhurtaTableOptions.of(rule, PUNE, 330, 2025, 2025)
                    .withIncludeFailures(parts[1].equals("true"))
                    .withReferenceLocation("Pune").withGeneratedAt("2026-08-23T00:00:00.000Z"),
                Cancel.NEVER);
            String json = file.toJson();
            Digest digest = new Digest();
            digest.pushText(json);
            String sum = digest.hex();
            assertEquals(want.get("sha256").str(), sum, key);
            assertEquals(file, MuhurtaFile.fromJson(json), key);

            List<String> best =
                MuhurtaTable.readBestMuhurtaDays(file, 5).stream().map(GoldensTest::shortly).toList();
            assertEquals(texts(want.get("best")), best, key);
            want.get("range").check(MuhurtaTable.readMuhurtaYearRange(file), key);
            assertEquals(want.get("occasion").str(), MuhurtaTable.readMuhurtaOccasion(file));
            List<MuhurtaTableDay> year = MuhurtaTable.readMuhurtaForYear(file, 2025);
            assertEquals(want.get("forYearLength").whole(), year.size(), key);
            want.get("forYearFirst").check(
                year.isEmpty() ? null : year.get(0).date() + "/" + year.get(0).score(), key);
            MuhurtaTableDay date = MuhurtaTable.readMuhurtaForDate(file, "2025-02-05");
            want.get("forDate").check(date == null ? null : shortly(date), key);
            assertNull(MuhurtaTable.readMuhurtaForYear(file, 2099));

            List<String> keys = new Golden(Json.parse(JsonValues.compact(file.meta()))).keys();
            assertFalse(keys.isEmpty());
            all.push(String.join(" ", "table", key, sum,
                Integer.toString(json.getBytes(StandardCharsets.UTF_8).length),
                Integer.toString(file.dict().size()), String.join(",", keys)));
            best.forEach(day -> all.push("  best " + day));
        }

        List<MuhurtaDay> year =
            Engine.computeAuspiciousDatesForYear(e, zones, 2025, stock("seemantham"), PUNE, IST, Cancel.NEVER);
        all.push("year seemantham 2025 " + year.size() + " " + String.join(" ",
            year.stream().map(d -> d.date().toEpochMilli() + "/" + d.score()).toList()));
        assertEquals(GOLDEN.get("buildDigest").str(), all.hex());
    }

    @Test
    void aLongSearchCanBeStopped() {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        MuhurtaRule rule = stock("vivah");
        List<Consumer<BooleanSupplier>> calls = List.of(
            stop -> Engine.computeAuspiciousDatesInRange(e, zones, rule, JsDate.utcMs(2025, 0, 1),
                JsDate.utcMs(2025, 1, 28), PUNE, IST, stop),
            stop -> Engine.computeAuspiciousDatesForYear(e, zones, 2025, rule, PUNE, IST, stop),
            stop -> BuildMuhurtaTable.buildMuhurtaTable(
                e, zones, BuildMuhurtaTableOptions.of(rule, PUNE, 330, 2025, 2025), stop));
        for (Consumer<BooleanSupplier> call : calls) {
            AtomicInteger asked = new AtomicInteger();
            PanchangException error = assertThrows(
                PanchangException.class, () -> call.accept(() -> asked.incrementAndGet() == 3));
            assertEquals(PanchangErrorCode.CANCELLED, error.code());
            assertEquals(3, asked.get());
        }
    }
}

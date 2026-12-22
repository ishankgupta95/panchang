package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootResult;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.KaalSarpDoshaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.KootScore;
import io.github.ishankgupta95.panchang.types.Jyotish.NatalMoon;
import io.github.ishankgupta95.panchang.types.Jyotish.PathuPoruthamResult;
import io.github.ishankgupta95.panchang.types.Jyotish.PoruthamScore;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The golden {@code matching}, and the dosha parts of {@code chartrules}. */
class MatchingTest {
    private static final AshtakootOptions PLAIN = AshtakootOptions.defaults();
    private static final AshtakootOptions GANA = PLAIN.withGanaCancellation(true);

    private static NatalMoon moon(Golden json) {
        Integer[] parts = Stream.of("rashi", "nakshatra", "lagnaRashi", "navamsaRashi", "nakshatraPada")
            .map(key -> json.keys().contains(key) ? (Integer) (int) json.get(key).whole() : null)
            .toArray(Integer[]::new);
        return new NatalMoon(parts[0], parts[1], parts[2], parts[3], parts[4]);
    }

    private static List<List<Integer>> rows(int[][] rows) {
        return Stream.of(rows).map(row -> IntStream.of(row).boxed().toList()).toList();
    }

    @Test
    void matchesAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/matching-golden.json");
        Golden tables = golden.get("tables");
        tables.get("nakshatraRajju").check(
            PathuPoruthamTables.NAKSHATRA_RAJJU.stream().map(PathuPoruthamTables.Rajju::value).toList(), "rajju");
        tables.get("vedhaPairs").check(rows(PathuPoruthamTables.VEDHA_PAIRS), "vedhaPairs");
        tables.get("rashiDoshicDistances").check(rows(PathuPoruthamTables.RASHI_DOSHIC_DISTANCES), "doshic");
        List<Integer> vedha = new ArrayList<>();
        for (int i = 0; i < 27; i++) {
            vedha.add(PathuPoruthamTables.vedhaOf(i));
        }
        tables.get("vedhaOf").check(vedha, "vedhaOf");
        tables.get("mahendraAuspiciousDistances").check(
            IntStream.of(PathuPoruthamTables.MAHENDRA_AUSPICIOUS_DISTANCES).boxed().toList(), "mahendra");
        tables.get("dinaAuspiciousRemainders").check(
            IntStream.of(PathuPoruthamTables.DINA_AUSPICIOUS_REMAINDERS).boxed().toList(), "dina");

        List<Golden> cases = golden.get("results").items();
        assertEquals(164, cases.size());
        for (Golden c : cases) {
            String label = c.get("label").str();
            NatalMoon boy = moon(c.get("boy"));
            NatalMoon girl = moon(c.get("girl"));
            c.get("ashtakoot").check(Matching.computeAshtakoot(boy, girl, PLAIN), label);
            c.get("ashtakootGana").check(Matching.computeAshtakoot(boy, girl, GANA), label);
            c.get("pathuPorutham").check(PathuPorutham.computePathuPorutham(boy, girl), label);
        }
    }

    /** Every pair of Moons: 324 by 324. */
    @Test
    void theWholeDomainMatchesAsInTheTypescript() {
        final int digestMod = 1_000_003;
        Golden golden = Golden.read("jyotish/matching-golden.json");
        List<NatalMoon> moons =
            IntStream.range(0, 12 * 27).mapToObj(i -> new NatalMoon(i / 27, i % 27)).toList();
        Digest totals = new Digest();
        Digest koots = new Digest();
        Digest ganaTotals = new Digest();
        Digest passes = new Digest();
        int count = 0;
        for (NatalMoon boy : moons) {
            for (NatalMoon girl : moons) {
                count++;
                AshtakootResult plain = Matching.computeAshtakoot(boy, girl, PLAIN);
                totals.push(plain.totalScore());
                double acc = 0;
                for (KootScore k : plain.koots()) {
                    acc = (acc * 17 + k.score() * 2) % digestMod;
                }
                koots.push(acc);
                ganaTotals.push(Matching.computeAshtakoot(boy, girl, GANA).totalScore());
                PathuPoruthamResult pathu = PathuPorutham.computePathuPorutham(boy, girl);
                acc = pathu.totalPasses() * 2 + (pathu.recommended() ? 1 : 0);
                for (PoruthamScore p : pathu.poruthams()) {
                    acc = (acc * 5 + (p.passes() ? 2 : 0) + (p.veto() != null ? 1 : 0)) % digestMod;
                }
                passes.push(acc);
            }
        }
        assertEquals(golden.get("domainSize").whole(), count);
        Golden want = golden.get("domainDigests");
        assertEquals(want.get("ashtakootTotal").str(), totals.hex());
        assertEquals(want.get("ashtakootKoots").str(), koots.hex());
        assertEquals(want.get("ashtakootGanaTotal").str(), ganaTotals.hex());
        assertEquals(want.get("pathuPasses").str(), passes.hex());
    }

    @Test
    void doshasAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/chartrules-golden.json");
        Ephemeris e = new Ephemeris();
        BirthChartOptions options = BirthChartOptions.defaults();
        List<BirthChart> charts = golden.get("events").items().stream()
            .map(event -> Charts.computeRashiChart(e, event.get("ms").whole(), event.get("loc").place(), options))
            .toList();
        assertEquals(5, charts.size());
        assertEquals(5, golden.get("pairs").items().size());
        for (int i = 0; i < 5; i++) {
            Golden c = golden.get("perEvent").items().get(i);
            BirthChart chart = charts.get(i);
            c.get("mangal").check(Doshas.computeMangalDosha(chart), "mangal " + i);
            c.get("kaalSarp").check(Doshas.computeKaalSarp(chart), "kaalSarp " + i);
            c.get("pitru").check(Doshas.computePitruDosha(chart), "pitru " + i);
            golden.get("pairs").items().get(i).get("compatibility").check(
                Doshas.computeMangalCompatibility(chart, charts.get((i + 1) % 5)), "compatibility " + i);
        }

        GeoLocation pune = new GeoLocation(18.5204, 73.8567);
        Digest digest = new Digest();
        assertEquals(200, golden.get("chartInstants").items().size());
        for (Golden ms : golden.get("chartInstants").items()) {
            BirthChart chart = Charts.computeRashiChart(e, ms.whole(), pune, options);
            KaalSarpDoshaInfo kaalSarp = Doshas.computeKaalSarp(chart);
            digest.push((Doshas.computeMangalDosha(chart).afflicted() ? 4 : 0)
                + (kaalSarp.afflicted() ? 2 : 0)
                + (Doshas.computePitruDosha(chart).afflicted() ? 1 : 0)
                + (kaalSarp.partial() ? 8 : 0)
                + 16 * kaalSarp.rahuHouse()
                + 256 * Doshas.computePitruDosha(chart).reasons().size());
        }
        assertEquals(golden.get("digests").get("doshaFlags").str(), digest.hex());
    }
}

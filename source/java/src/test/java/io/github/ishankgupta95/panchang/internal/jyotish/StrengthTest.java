package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The golden {@code shadbala}, and {@code chartrules} without its doshas. */
class StrengthTest {
    private static final GeoLocation PUNE = new GeoLocation(18.5204, 73.8567);
    private static final BirthChartOptions DEFAULTS = BirthChartOptions.defaults();
    private static final AshtakavargaOptions REDUCED = AshtakavargaOptions.defaults().withReductions(true);

    private static List<Golden> cases(Golden golden, String name, int count) {
        List<Golden> cases = golden.get(name).items();
        assertEquals(count, cases.size(), name);
        return cases;
    }

    private static void checkShadbala(Ephemeris e, Golden c, GeoLocation at) {
        long ms = c.get("ms").whole();
        c.get("shadbala").check(Shadbala.computeShadbala(e, ms, at, DEFAULTS), "shadbala at " + ms);
        c.get("bhavaBala").check(Shadbala.computeBhavaBala(e, ms, at, DEFAULTS), "bhavaBala at " + ms);
    }

    @Test
    void shadbalaIsThatOfTheTypescript() {
        Golden golden = Golden.read("jyotish/shadbala-golden.json");
        golden.get("bhavaDikValues").check(Shadbala.BHAVA_DIK_VALUES, "bhavaDikValues");
        Ephemeris e = new Ephemeris();
        for (int i = 0; i < 5; i++) {
            GeoLocation at = cases(golden, "events", 5).get(i).get("loc").place();
            Golden c = cases(golden, "perEvent", 5).get(i);
            if (c.get("ok").bool()) {
                checkShadbala(e, c, at);
            } else {
                PanchangException error = assertThrows(PanchangException.class,
                    () -> Shadbala.computeShadbala(e, c.get("ms").whole(), at, DEFAULTS));
                assertEquals(c.get("code").str(), error.code().value());
            }
        }
        cases(golden, "sweep", 60).parallelStream().forEach(c -> checkShadbala(new Ephemeris(), c, PUNE));

        for (Golden c : cases(golden, "ojha", 12)) {
            int rashi = (int) c.get("rashi").whole();
            for (String name : c.get("values").keys()) {
                GrahaName graha = Golden.member(GrahaName.class, name);
                assertEquals(c.get("values").get(name).num(), Shadbala.ojhaYugmaBala(graha, rashi, rashi),
                    name + " in " + rashi);
            }
        }
    }

    private static double fold(IntStream values, int radix) {
        return values.reduce(0, (acc, v) -> (acc * radix + v) % 1_000_003);
    }

    @Test
    void chartRulesAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/chartrules-golden.json");
        Ephemeris e = new Ephemeris();
        ArgalaOptions plain = ArgalaOptions.defaults();
        for (int i = 0; i < 5; i++) {
            Golden event = cases(golden, "events", 5).get(i);
            Golden c = cases(golden, "perEvent", 5).get(i);
            String what = event.get("name").str();
            BirthChart chart =
                Charts.computeRashiChart(e, event.get("ms").whole(), event.get("loc").place(), DEFAULTS);
            c.get("ashtakavarga").check(
                Ashtakavarga.computeAshtakavarga(chart, AshtakavargaOptions.defaults()), what);
            c.get("ashtakavargaReduced").check(Ashtakavarga.computeAshtakavarga(chart, REDUCED), what);
            c.get("karakas7").check(Karakas.computeJaiminiKarakas(chart), what);
            c.get("karakas8").check(Karakas.computeJaimini8Karakas(chart), what);
            c.get("argala").check(Argala.computeArgala(chart, plain), what);
            c.get("argalaTrikona").check(Argala.computeArgala(chart, plain.withIncludeTrikonargala(true)), what);
            c.get("arudhasEn").check(Arudha.computeArudhas(chart, Language.EN), what);
            c.get("arudhasHi").check(Arudha.computeArudhas(chart, Language.HI), what);
        }

        Digest sarvashtaka = new Digest();
        Digest sarvashtakaReduced = new Digest();
        Digest arudhaRashis = new Digest();
        Digest argalaCounts = new Digest();
        for (Golden ms : cases(golden, "chartInstants", 200)) {
            BirthChart chart = Charts.computeRashiChart(e, ms.whole(), PUNE, DEFAULTS);
            AshtakavargaResult varga = Ashtakavarga.computeAshtakavarga(chart, REDUCED);
            sarvashtaka.push(fold(varga.sarvashtaka().stream().mapToInt(x -> x), 61));
            sarvashtakaReduced.push(fold(varga.reduced().sarvashtaka().stream().mapToInt(x -> x), 61));
            arudhaRashis.push(fold(Arudha.computeArudhas(chart, Language.EN).stream()
                .mapToInt(a -> a.arudhaRashi()), 13));
            argalaCounts.push(fold(Argala.computeArgala(chart, plain).stream()
                .mapToInt(a -> a.argala().size() * 10 + a.virodhargala().size()), 23));
        }
        Golden digests = golden.get("digests");
        assertEquals(digests.get("sarvashtaka").str(), sarvashtaka.hex());
        assertEquals(digests.get("sarvashtakaReduced").str(), sarvashtakaReduced.hex());
        assertEquals(digests.get("arudhaRashis").str(), arudhaRashis.hex());
        assertEquals(digests.get("argalaCounts").str(), argalaCounts.hex());
    }

    private static List<Integer> cells(int[] grid) {
        return IntStream.of(grid).boxed().toList();
    }

    private static List<List<Integer>> rows(int[][] rows) {
        return Stream.of(rows).map(StrengthTest::cells).toList();
    }

    private static int[] ints(Golden list) {
        return Arrays.stream(list.nums()).mapToInt(x -> (int) x).toArray();
    }

    @Test
    void ashtakavargaGridsAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/chartrules-golden.json");
        Golden tables = golden.get("tables");
        List<GrahaName> receivers = AshtakavargaTables.ASHTAKAVARGA_RECEIVERS;
        List<String> contributors = AshtakavargaTables.ASHTAKAVARGA_CONTRIBUTORS.stream()
            .map(AshtakavargaTables.AshtakavargaContributor::value).toList();
        tables.get("contributors").check(contributors, "contributors");
        tables.get("receivers").check(receivers, "receivers");
        assertEquals(7, tables.get("beneficOffsets").keys().size());
        for (int i = 0; i < 7; i++) {
            String receiver = receivers.get(i).value();
            for (int j = 0; j < 8; j++) {
                tables.get("beneficOffsets").get(receiver).get(contributors.get(j)).check(
                    AshtakavargaTables.BENEFIC_OFFSETS.get(i).get(j), receiver);
            }
            assertEquals(tables.get("bhinnashtakaTotal").get(receiver).whole(),
                AshtakavargaTables.BHINNASHTAKA_TOTAL[i]);
        }
        assertEquals(tables.get("sarvashtakaTotal").whole(), AshtakavargaTables.SARVASHTAKA_TOTAL);
        tables.get("ekadhipatyaPairs").check(rows(AshtakavargaTables.EKADHIPATYA_PAIRS), "pairs");
        tables.get("trikonaTriads").check(rows(AshtakavargaTables.TRIKONA_TRIADS), "triads");

        for (Golden c : cases(golden, "bhinnashtakaSweep", 12)) {
            Integer[] rashis = new Integer[8];
            Arrays.fill(rashis, (int) c.get("rashi").whole());
            for (int i = 0; i < 7; i++) {
                c.get("grids").get(receivers.get(i).value()).check(
                    cells(Ashtakavarga.bhinnashtakaFor(i, rashis)), "all in " + rashis[0]);
            }
        }

        List<Golden> occupancies = cases(golden, "sodhanaOccupancies", 8);
        for (int i = 0; i < 48; i++) {
            int[] grid = ints(cases(golden, "sodhanaGrids", 48).get(i));
            golden.get("trikonaResults").items().get(i).check(
                cells(Ashtakavarga.applyTrikonaSodhana(grid)), "grid " + i);
            for (int j = 0; j < 8; j++) {
                Set<Integer> occupied = Set.copyOf(cells(ints(occupancies.get(j))));
                golden.get("ekadhipatyaResults").items().get(i).items().get(j).check(
                    cells(Ashtakavarga.applyEkadhipatyaSodhana(grid, occupied)), "grid " + i + ", occupancy " + j);
            }
        }
    }
}

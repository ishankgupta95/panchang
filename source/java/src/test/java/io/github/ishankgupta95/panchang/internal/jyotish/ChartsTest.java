package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Gana;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Nadi;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Varna;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Vashya;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.YoniAnimal;
import io.github.ishankgupta95.panchang.testing.Accessors;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.AspectsOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.Divisional;
import io.github.ishankgupta95.panchang.types.Jyotish.DivisionalChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaPosition;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.NodeAspects;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.NodeType;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The goldens {@code charts}, {@code vargas} and {@code foundations}. */
class ChartsTest {
    private static final AyanamsaType LAHIRI = AyanamsaType.LAHIRI;
    private static final Language EN = Language.EN;

    private static List<Golden> cases(Golden golden, String name, int count) {
        List<Golden> cases = golden.get(name).items();
        assertEquals(count, cases.size(), name);
        return cases;
    }

    private static double[] samples(Golden golden, long salt, String count) {
        return Accessors.instants(golden.get("seed").whole() ^ salt, (int) golden.get(count).whole(),
            golden.get("msLo").num(), golden.get("msHi").num());
    }

    @Test
    void nodesAndPositionsAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/charts-golden.json");
        Map<String, String> abbr = new LinkedHashMap<>();
        for (GrahaName graha : GrahaName.values()) {
            abbr.put(graha.value(), Planets.GRAHA_ABBR.get(graha.ordinal()));
        }
        golden.get("grahaAbbr").check(abbr, "grahaAbbr");

        double[] samples = samples(golden, 0x0D0E, "nodeSamples");
        Golden digests = golden.get("nodeDigests");
        assertEquals(3, digests.keys().size());
        Stream.of(NodeType.values()).parallel().forEach(node -> {
            Ephemeris ephemeris = new Ephemeris();
            Digest rahu = new Digest();
            Digest ketu = new Digest();
            for (double ms : samples) {
                double[] lon = Planets.siderealGrahaLongitudes(ephemeris, (long) ms, LAHIRI, node);
                rahu.push(lon[7]);
                ketu.push(lon[8]);
            }
            assertEquals(digests.get("rahuSidereal:" + node.value()).str(), rahu.hex());
            if (node == NodeType.MEAN) {
                assertEquals(digests.get("ketuSidereal:mean").str(), ketu.hex());
            }
        });

        Ephemeris ephemeris = new Ephemeris();
        for (Golden c : cases(golden, "nodeCases", 400)) {
            long ms = c.get("ms").whole();
            for (NodeType node : NodeType.values()) {
                String name = node == NodeType.MEAN ? "Mean" : "True";
                double[] lon = Planets.siderealGrahaLongitudes(ephemeris, ms, LAHIRI, node);
                assertEquals(c.get("rahu" + name).num(), lon[7], "rahu at " + ms);
                assertEquals(c.get("ketu" + name).num(), lon[8], "ketu at " + ms);
            }
        }
        for (Golden c : cases(golden, "positions", 25)) {
            long ms = c.get("ms").whole();
            for (NodeType node : NodeType.values()) {
                c.get(node.value()).check(Planets.computePlanetaryPositions(
                    ephemeris, ms, LAHIRI, Integer::toString, Integer::toString, node), "positions at " + ms);
            }
        }
    }

    @Test
    void lagnasAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/charts-golden.json");
        double[] samples = samples(golden, 0x1A61, "lagnaSamples");
        List<Golden> caseInstants = cases(golden, "caseInstants", 48);
        cases(golden, "locations", 3).parallelStream().forEach(location -> {
            Ephemeris ephemeris = new Ephemeris();
            String name = location.get("name").str();
            GeoLocation at = location.place();
            List<String> keys = List.of("siderealLongitude", "degreeInRashi", "rashiIndex", "nakshatraIndex", "pada");
            List<Digest> sums = Stream.generate(Digest::new).limit(keys.size()).toList();
            for (double ms : samples) {
                LagnaInfo l = Lagna.computeLagna(ephemeris, (long) ms, at, LAHIRI, EN);
                double[] leaves = {
                    l.siderealLongitude(), l.degreeInRashi(), l.rashi().index(), l.nakshatra().index(), l.pada()};
                for (int i = 0; i < leaves.length; i++) {
                    sums.get(i).push(leaves[i]);
                }
            }
            for (int i = 0; i < keys.size(); i++) {
                String want = golden.get("lagnaDigests").get(name).get(keys.get(i)).str();
                assertEquals(want, sums.get(i).hex(), name + " " + keys.get(i));
            }

            List<Golden> cases = cases(golden.get("lagnaCases"), name, 48);
            for (int i = 0; i < cases.size(); i++) {
                long ms = caseInstants.get(i).whole();
                String what = name + " at " + ms;
                Golden c = cases.get(i);
                c.get("en").check(Lagna.computeLagna(ephemeris, ms, at, LAHIRI, EN), what);
                c.get("hi").check(Lagna.computeLagna(ephemeris, ms, at, LAHIRI, Language.HI), what);
                c.get("raman").check(Lagna.computeLagna(ephemeris, ms, at, AyanamsaType.RAMAN, EN), what);
            }
        });
    }

    @Test
    void specialLagnasAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/charts-golden.json");
        assertEquals(List.of("pune", "sydney"), golden.get("special").keys());
        golden.get("special").keys().parallelStream().forEach(name -> {
            Ephemeris ephemeris = new Ephemeris();
            GeoLocation at = golden.get("locations").items().stream()
                .filter(l -> l.get("name").str().equals(name)).findFirst().orElseThrow().place();
            for (Golden c : cases(golden.get("special"), name, 120)) {
                long ms = c.get("ms").whole();
                String what = name + " at " + ms;
                assertEquals(c.get("sunriseBefore").whole(), Lagna.findSunriseBefore(ephemeris, ms, at), what);
                c.get("hora").check(Lagna.computeHoraLagna(ephemeris, ms, at, LAHIRI, EN), what);
                c.get("ghati").check(Lagna.computeGhatiLagna(ephemeris, ms, at, LAHIRI, EN), what);
                c.get("bhava").check(Lagna.computeBhavaLagna(ephemeris, ms, at, LAHIRI, EN), what);
                c.get("sripati").check(Lagna.computeSripatiLagna(ephemeris, ms, at, LAHIRI, EN), what);
                c.get("sripatiCusps").check(
                    Lagna.computeSripatiLagnaWithCusps(ephemeris, ms, at, LAHIRI, EN).cusps(), what);
            }
        });
    }

    private static void checkBasis(NatalBasis basis, Golden want) {
        want.get("ayanamsaType").check(basis.ayanamsaType(), "ayanamsa");
        want.get("lang").check(basis.lang(), "language");
        want.get("nodeType").check(basis.nodeType(), "node");
        want.get("lagna").check(basis.lagna(), "lagna");
        want.get("positions").check(basis.positions(), "positions");
    }

    @Test
    void theNatalBasisIsThatOfTheTypescript() {
        Golden golden = Golden.read("jyotish/charts-golden.json");
        Ephemeris ephemeris = new Ephemeris();
        List<Golden> events = cases(golden, "events", 5);
        List<Golden> cases = cases(golden, "basis", 5);
        for (int i = 0; i < 5; i++) {
            Golden event = events.get(i);
            NatalBasis basis = NatalBasis.computeNatalBasis(
                ephemeris, event.get("ms").whole(), event.get("loc").place(), BirthChartOptions.defaults());
            checkBasis(basis, cases.get(i));
            cases.get(i).get("grahaOrder").check(
                NatalBasis.grahaList(basis).stream().map(GrahaPosition::planet).toList(), "order");
        }
        Golden c = golden.get("basisWithOptions");
        long ms = Instant.parse(c.get("birthDate").str()).toEpochMilli();
        GeoLocation at = c.get("location").place();
        NatalBasis basis = NatalBasis.computeNatalBasis(ephemeris, ms, at, BirthChartOptions.defaults()
            .withAyanamsa(AyanamsaType.RAMAN).withLanguage(Language.HI).withNodeType(NodeType.TRUE));
        assertEquals(ms, basis.birthDate());
        assertEquals(at, basis.location());
        checkBasis(basis, c);
    }

    @Test
    void vargaRulesAreBitIdentical() {
        Golden golden = Golden.read("jyotish/vargas-golden.json");
        double[] longitudes = golden.get("longitudes").nums();
        assertEquals(8783, longitudes.length);
        Map<Divisional, DoubleUnaryOperator> rules = new EnumMap<>(Map.of(
            Divisional.D2, Divisionals::horaLongitude,
            Divisional.D3, Divisionals::drekkanaLongitude,
            Divisional.D7, Divisionals::saptamsaLongitude,
            Divisional.D9, Charts::navamsaLongitude,
            Divisional.D10, Divisionals::dasamsaLongitude,
            Divisional.D12, Divisionals::dwadasamsaLongitude,
            Divisional.D30, Divisionals::trimsamsaLongitude));
        assertEquals(golden.get("caseCount").whole(), 1583);
        for (Divisional varga : Divisional.values()) {
            double[] got = Arrays.stream(longitudes).map(rules.get(varga)).toArray();
            double[] want = golden.get("transformValues").get(varga.value()).nums();
            assertEquals(1583, want.length);
            for (int i = 0; i < want.length; i++) {
                assertEquals(want[i], got[i], varga + " of " + longitudes[i]);
            }
            Digest digest = new Digest();
            for (double lon : got) {
                digest.push(lon);
            }
            assertEquals(golden.get("transformDigests").get(varga.value()).str(), digest.hex(), varga.value());
        }
    }

    @Test
    void chartsAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/vargas-golden.json");
        Ephemeris ephemeris = new Ephemeris();
        BirthChartOptions defaults = BirthChartOptions.defaults();
        List<Golden> events = cases(golden, "events", 5);
        for (int i = 0; i < 5; i++) {
            long ms = events.get(i).get("ms").whole();
            GeoLocation at = events.get(i).get("loc").place();
            for (HouseSystem system : HouseSystem.values()) {
                BirthChartOptions options = defaults.withHouseSystem(system);
                String what = events.get(i).get("name").str() + " " + system;
                cases(golden, "bhava", 5).get(i).get("systems").get(system.value())
                    .checkOutcome(() -> Bhava.computeBhava(ephemeris, ms, at, options), what);
                cases(golden, "rashiCharts", 5).get(i).get("systems").get(system.value())
                    .checkOutcome(() -> Charts.computeRashiChart(ephemeris, ms, at, options), what);
            }
            Golden c = cases(golden, "vargaCharts", 5).get(i);
            assertEquals(7, c.get("charts").keys().size());
            for (Divisional varga : Divisional.values()) {
                c.get("charts").get(varga.value()).check(
                    Divisionals.computeDivisionalChart(ephemeris, ms, at, varga, defaults), varga.value());
            }
            c.get("navamsa").check(Charts.computeNavamsa(ephemeris, ms, at, defaults), "navamsa");
            if (i == 2) {
                BirthChart chart = Charts.computeRashiChart(ephemeris, ms, at, defaults);
                golden.get("indexedSample").check(Charts.indexPlanets(chart.planets()), "indexPlanets");
            }
        }

        GeoLocation pune = new GeoLocation(18.5204, 73.8567, null);
        Digest houses = new Digest();
        Map<Divisional, Digest> rashis = new EnumMap<>(Divisional.class);
        for (Golden instant : cases(golden, "chartInstants", 200)) {
            long ms = instant.whole();
            double acc = 0;
            for (PlanetPlacement p : Charts.computeRashiChart(ephemeris, ms, pune, defaults).planets()) {
                acc = acc * 13 + p.house();
            }
            houses.push(acc);
            for (Divisional varga : Divisional.values()) {
                DivisionalChart chart = Divisionals.computeDivisionalChart(ephemeris, ms, pune, varga, defaults);
                acc = chart.lagnaRashi().index();
                for (PlanetPlacement p : chart.planets()) {
                    acc = acc * 13 + p.rashi().index();
                }
                rashis.computeIfAbsent(varga, key -> new Digest()).push(acc);
            }
        }
        assertEquals(golden.get("houseDigest").str(), houses.hex());
        rashis.forEach((varga, digest) ->
            assertEquals(golden.get("vargaRashiDigests").get(varga.value()).str(), digest.hex(), varga.value()));
        assertEquals(7, rashis.size());
    }

    @Test
    void placidusFailsAtTheLatitudesOfTheTypescript() {
        Golden golden = Golden.read("jyotish/vargas-golden.json");
        Ephemeris ephemeris = new Ephemeris();
        BirthChartOptions options = BirthChartOptions.defaults().withHouseSystem(HouseSystem.PLACIDUS_KP);
        long ms = Instant.parse("2025-01-14T06:00:00Z").toEpochMilli();
        for (Golden c : cases(golden, "placidusLatitudeSweep", 90)) {
            GeoLocation at = new GeoLocation(c.get("latitude").num(), 77.209, null);
            PanchangErrorCode code = null;
            try {
                Bhava.computeBhava(ephemeris, ms, at, options);
            } catch (PanchangException e) {
                code = e.code();
            }
            c.get("code").check(code, at.toString());
        }
    }

    /** A chart that has only what the aspects read. */
    private static BirthChart chartOfHouses(Function<GrahaName, Integer> house) {
        List<PlanetPlacement> planets = Stream.of(GrahaName.values())
            .map(p -> new PlanetPlacement(p, 0, new RashiInfo(0, ""), 0, house.apply(p), false))
            .toList();
        return new BirthChart("D1", null, null, planets, Charts.indexPlanets(planets));
    }

    @Test
    void dignitiesAndAspectsAreThoseOfTheTypescriptForEveryInput() {
        Golden golden = Golden.read("jyotish/foundations-golden.json");
        for (Golden c : cases(golden, "dignity", 108)) {
            GrahaName graha = c.get("graha").member(GrahaName.class);
            int rashi = (int) c.get("rashi").whole();
            c.get("dignity").check(Dignity.computeDignity(graha, rashi), graha + " in " + rashi);
        }
        for (int rashi : new int[] {-1, 12}) {
            assertEquals(PanchangErrorCode.INVALID_INPUT, assertThrows(PanchangException.class,
                () -> Dignity.computeDignity(GrahaName.SUN, rashi)).code());
        }
        for (Golden c : cases(golden, "aspects", 24)) {
            AspectsOptions options = new AspectsOptions(c.get("nodeAspects").member(NodeAspects.class));
            BirthChart chart = chartOfHouses(p -> (int) c.get("houses").get(p.value()).whole());
            c.get("result").check(Aspects.computeAspects(chart, options), options.toString());
        }
        golden.get("aspectsDefault").check(
            Aspects.computeAspects(chartOfHouses(p -> p.ordinal() + 1), AspectsOptions.defaults()), "default");
    }

    private static <T> List<Object> each(List<T> items, Function<T, Object> f) {
        return items.stream().map(f).toList();
    }

    private static List<Object> each(int[] items) {
        return new ArrayList<>(IntStream.of(items).boxed().toList());
    }

    private static List<Object> each(int[][] rows) {
        return Stream.of(rows).<Object>map(ChartsTest::each).toList();
    }

    private static List<Object> each(double[][] rows) {
        return Stream.of(rows).<Object>map(row -> Arrays.stream(row).boxed().toList()).toList();
    }

    @Test
    void matchingTablesAreThoseOfTheTypescript() {
        Map<String, Object> ours = new LinkedHashMap<>();
        ours.put("varnaOrder", each(List.of(Varna.values()), Varna::value));
        ours.put("varnaRank", each(MatchingTables.VARNA_RANK));
        ours.put("rashiVarna", each(MatchingTables.RASHI_VARNA, Varna::value));
        ours.put("vashyaOrder", each(List.of(Vashya.values()), Vashya::value));
        ours.put("vashyaIndex", each(List.of(Vashya.values()), MatchingTables::vashyaIndex));
        ours.put("rashiVashya", each(MatchingTables.RASHI_VASHYA, Vashya::value));
        ours.put("vashyaScore", each(MatchingTables.VASHYA_SCORE));
        ours.put("yoniOrder", each(List.of(YoniAnimal.values()), YoniAnimal::value));
        ours.put("yoniIndex", each(List.of(YoniAnimal.values()), MatchingTables::yoniIndex));
        ours.put("nakshatraYoni", each(MatchingTables.NAKSHATRA_YONI, YoniAnimal::value));
        ours.put("yoniScore", each(MatchingTables.YONI_SCORE));
        ours.put("rashiLord", each(MatchingTables.RASHI_LORD));
        ours.put("naisargikaMaitri", each(MatchingTables.NAISARGIKA_MAITRI));
        ours.put("grahaMaitriScore", each(MatchingTables.GRAHA_MAITRI_SCORE));
        ours.put("maitriIdx", each(List.of(-1, 0, 1), MatchingTables::maitriIdx));
        ours.put("ganaOrder", each(List.of(Gana.values()), Gana::value));
        ours.put("ganaIdx", each(List.of(Gana.values()), MatchingTables::ganaIdx));
        ours.put("nakshatraGana", each(MatchingTables.NAKSHATRA_GANA, Gana::value));
        ours.put("ganaScore", each(MatchingTables.GANA_SCORE));
        ours.put("nadiOrder", each(List.of(Nadi.values()), Nadi::value));
        ours.put("nakshatraNadi", each(MatchingTables.NAKSHATRA_NADI, Nadi::value));
        ours.put("inauspiciousTaraRemainders", each(MatchingTables.INAUSPICIOUS_TARA_REMAINDERS));
        ours.put("bhakootDoshicDistances", each(MatchingTables.BHAKOOT_DOSHIC_DISTANCES));
        Golden.read("jyotish/foundations-golden.json").get("tables").check(ours, "tables");
    }
}

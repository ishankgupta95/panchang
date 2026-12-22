package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.ComputeYogasOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.NodeAspects;
import io.github.ishankgupta95.panchang.types.Jyotish.Yoga;
import io.github.ishankgupta95.panchang.types.Jyotish.YogaName;
import io.github.ishankgupta95.panchang.types.Jyotish.YogaType;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;

/** The goldens {@code yogas}, {@code sadesati} and {@code upagrahas}. */
class YogasTransitsTest {
    private static final BirthChartOptions DEFAULTS = BirthChartOptions.defaults();

    private static List<Golden> cases(Golden golden, String name, int count) {
        List<Golden> cases = golden.get(name).items();
        assertEquals(count, cases.size(), name);
        return cases;
    }

    /** The place of that name in the golden's {@code locations}. */
    private static GeoLocation located(Golden golden, String name) {
        return golden.get("locations").items().stream()
            .filter(l -> l.get("name").str().equals(name)).findFirst().orElseThrow().place();
    }

    @Test
    void yogasAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/yogas-golden.json");
        List<Golden> catalog = cases(golden, "catalog", YogasCatalog.YOGA_CATALOG.size());
        for (int i = 0; i < catalog.size(); i++) {
            assertEquals(catalog.get(i).get("name").str(), YogasCatalog.YOGA_CATALOG.get(i).name().value());
            assertEquals(catalog.get(i).get("type").str(), YogasCatalog.YOGA_CATALOG.get(i).type().value());
        }
        golden.get("types").check(List.of(YogaType.values()), "types");

        Set<YogaName> fired = ConcurrentHashMap.newKeySet();
        cases(golden, "sweep", 400).parallelStream().forEach(c -> {
            Ephemeris e = new Ephemeris();
            long ms = c.get("ms").whole();
            GeoLocation at = located(golden, c.get("loc").str());
            BirthChart chart = Charts.computeRashiChart(e, ms, at, DEFAULTS);
            c.get("yogas").check(Yogas.computeYogas(chart, ComputeYogasOptions.defaults()), "yogas at " + ms);
            List<Yoga> withNavamsa = Yogas.computeYogas(chart,
                ComputeYogasOptions.defaults().withNavamsa(Charts.computeNavamsa(e, ms, at, DEFAULTS)));
            c.get("yogasWithNavamsa").check(withNavamsa, "yogasWithNavamsa at " + ms);
            withNavamsa.forEach(y -> fired.add(y.name()));
        });
        // A rule that never fires is compared with nothing.
        assertEquals(YogaName.values().length, fired.size());

        Ephemeris e = new Ephemeris();
        long ms = golden.get("filterAt").whole();
        GeoLocation at = golden.get("locations").items().get(0).place();
        BirthChart chart = Charts.computeRashiChart(e, ms, at, DEFAULTS);
        ComputeYogasOptions all =
            ComputeYogasOptions.defaults().withNavamsa(Charts.computeNavamsa(e, ms, at, DEFAULTS));
        assertEquals(YogaType.values().length, golden.get("byType").keys().size());
        for (YogaType type : YogaType.values()) {
            golden.get("byType").get(type.value()).check(
                Yogas.computeYogas(chart, all.withTypes(Set.of(type))), type.value());
        }
        golden.get("twoTypes").check(
            Yogas.computeYogas(chart, all.withTypes(Set.of(YogaType.RAJA, YogaType.DHANA))), "twoTypes");
        golden.get("emptyFilter").check(Yogas.computeYogas(chart, all), "emptyFilter");
        golden.get("nodeAspects59").check(
            Yogas.computeYogas(chart, all.withNodeAspects(NodeAspects.FIVE_AND_NINE)), "nodeAspects59");
    }

    @Test
    void sadeSatiIsThatOfTheTypescript() {
        Golden golden = Golden.read("jyotish/sadesati-golden.json");
        Ephemeris e = new Ephemeris();
        for (Golden c : cases(golden, "sweep", 288)) {
            int rashi = (int) c.get("rashi").whole();
            long ms = c.get("ms").whole();
            c.get("result").check(SadeSati.computeSadeSati(e, rashi, ms, AyanamsaType.LAHIRI),
                "rashi " + rashi + " at " + ms);
        }
        int walkRashi = (int) golden.get("walkRashi").whole();
        for (Golden c : cases(golden, "walk", 61)) {
            long ms = c.get("ms").whole();
            c.get("result").check(
                SadeSati.computeSadeSati(e, walkRashi, ms, AyanamsaType.LAHIRI), "walk at " + ms);
        }
        long at = golden.get("ayanamsaAt").whole();
        for (Golden c : cases(golden, "byAyanamsa", 5)) {
            AyanamsaType ayanamsa = c.get("ayanamsa").member(AyanamsaType.class);
            c.get("result").check(SadeSati.computeSadeSati(e, 3, at, ayanamsa), ayanamsa.value());
        }
        golden.get("defaultAyanamsa").check(
            SadeSati.computeSadeSati(e, 3, at, AyanamsaType.LAHIRI), "defaultAyanamsa");
    }

    @Test
    void upagrahasAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/upagrahas-golden.json");
        Ephemeris e = new Ephemeris();
        golden.get("dayGulikaSlot").check(Upagrahas.DAY_GULIKA_SLOT, "dayGulikaSlot");
        golden.get("nightGulikaSlot").check(Upagrahas.NIGHT_GULIKA_SLOT, "nightGulikaSlot");
        assertEquals(golden.get("dhumaOffsetDeg").num(), Upagrahas.DHUMA_OFFSET_DEG);
        assertEquals(golden.get("upaketuOffsetDeg").num(), Upagrahas.UPAKETU_OFFSET_DEG);

        int refused = 0;
        for (Golden c : cases(golden, "sweep", 408)) {
            long ms = c.get("ms").whole();
            GeoLocation at = located(golden, c.get("loc").str());
            if (!c.get("ok").bool()) {
                PanchangException error = assertThrows(PanchangException.class,
                    () -> Upagrahas.computeUpagrahas(e, ms, at, DEFAULTS));
                assertEquals(c.get("code").str(), error.code().value());
                refused++;
                continue;
            }
            c.get("upagrahas").check(Upagrahas.computeUpagrahas(e, ms, at, DEFAULTS), "at " + ms);
            Upagrahas.GulikaSegment segment = Upagrahas.locateGulikaSegment(e, ms, at);
            c.get("segmentStart").check(Instant.ofEpochMilli(segment.start()), "start at " + ms);
            c.get("segmentMidpoint").check(Instant.ofEpochMilli(segment.midpoint()), "midpoint at " + ms);
        }
        assertTrue(refused > 0);

        long ms = golden.get("optAt").whole();
        GeoLocation at = golden.get("locations").items().get(0).place();
        for (Golden c : cases(golden, "byLanguage", 2)) {
            Language language = c.get("language").member(Language.class);
            c.get("result").check(
                Upagrahas.computeUpagrahas(e, ms, at, DEFAULTS.withLanguage(language)), language.value());
        }
        for (Golden c : cases(golden, "byAyanamsa", 5)) {
            AyanamsaType ayanamsa = c.get("ayanamsa").member(AyanamsaType.class);
            c.get("result").check(
                Upagrahas.computeUpagrahas(e, ms, at, DEFAULTS.withAyanamsa(ayanamsa)), ayanamsa.value());
        }
        golden.get("defaults").check(Upagrahas.computeUpagrahas(e, ms, at, DEFAULTS), "defaults");
        golden.get("withPlacidus").check(Upagrahas.computeUpagrahas(
            e, ms, at, DEFAULTS.withHouseSystem(HouseSystem.PLACIDUS_KP)), "withPlacidus");
    }
}

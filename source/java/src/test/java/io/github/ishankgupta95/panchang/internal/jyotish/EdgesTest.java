package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.json.JsonWriter;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AspectsOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.ComputeYogasOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.NatalMoon;
import io.github.ishankgupta95.panchang.types.Jyotish.NodeAspects;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The golden {@code edges}: polar places, the ends of the years, bad input, and charts made by hand. */
class EdgesTest {
    private static final Golden GOLDEN = Golden.read("jyotish/edges-golden.json");
    private static final AyanamsaType LAHIRI = AyanamsaType.LAHIRI;
    private static final Language EN = Language.EN;
    private static final BirthChartOptions DEFAULTS = BirthChartOptions.defaults();

    /**
     * One call of a case: the digest of its JSON, or a refusal with the same code and text. Where the TypeScript
     * crashes, or answers with a hole in the value, the code is {@code INVALID_INPUT}.
     */
    private static void check(Golden c, String call, Supplier<Object> got) {
        String what = call + ": " + c.value();
        if (c.get(call).value() instanceof String digest) {
            JsonWriter json = JsonWriter.compact();
            JsonValues.write(json, got.get());
            assertEquals(digest, sha256(json.finish()), what);
            return;
        }
        List<Golden> refused = c.get(call).get("refused").items();
        String code = refused.get(0).str();
        PanchangException error = assertThrows(PanchangException.class, got::get, what);
        boolean ownText = code.equals("TypeError") || code.equals("hole");
        assertEquals(ownText || code.equals("RangeError") ? "INVALID_INPUT" : code, error.code().value(), what);
        if (!ownText) {
            assertEquals(refused.get(1).str(), error.getMessage(), what);
        }
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    /** The cases of that name. Every key of one that is no input is a call, so none can be missed. */
    private static List<Golden> cases(String name, int count, int inputs, int calls) {
        List<Golden> cases = GOLDEN.get(name).items();
        assertEquals(count, cases.size(), name);
        cases.forEach(c -> assertEquals(inputs + calls, c.keys().size(), name));
        return cases;
    }

    private static double number(Golden json) {
        return json.value() instanceof String text ? Double.parseDouble(text) : json.num();
    }

    private static long instant(Golden json) {
        return json.value() instanceof String ? JsNum.INVALID_DATE : json.whole();
    }

    private static GeoLocation location(Golden json) {
        Double elevation = json.keys().contains("elevation") ? (Double) json.get("elevation").num() : null;
        return new GeoLocation(json.get("latitude").num(), json.get("longitude").num(), elevation);
    }

    @Test
    void birthsAtTheEdgesAreThoseOfTheTypescript() {
        long asOf = GOLDEN.get("asOf").whole();
        cases("births", 16, 2, 17).parallelStream().forEach(c -> {
            Ephemeris e = new Ephemeris();
            GeoLocation at = location(c.get("location"));
            long ms = instant(c.get("at"));
            BirthChartOptions o = DEFAULTS;
            check(c, "rashiChart", () -> Charts.computeRashiChart(e, ms, at, o));
            check(c, "navamsa", () -> Charts.computeNavamsa(e, ms, at, o));
            check(c, "horaLagna", () -> Lagna.computeHoraLagna(e, ms, at, LAHIRI, EN));
            check(c, "ghatiLagna", () -> Lagna.computeGhatiLagna(e, ms, at, LAHIRI, EN));
            check(c, "bhavaLagna", () -> Lagna.computeBhavaLagna(e, ms, at, LAHIRI, EN));
            check(c, "sripatiCusps", () -> Lagna.computeSripatiLagnaWithCusps(e, ms, at, LAHIRI, EN));
            check(c, "placidus", () -> Bhava.computeBhava(e, ms, at, o.withHouseSystem(HouseSystem.PLACIDUS_KP)));
            check(c, "shadbala", () -> Shadbala.computeShadbala(e, ms, at, o));
            check(c, "bhavaBala", () -> Shadbala.computeBhavaBala(e, ms, at, o));
            check(c, "upagrahas", () -> Upagrahas.computeUpagrahas(e, ms, at, o));
            check(c, "vimshottari", () -> Dasha.computeVimshottariDashaFromBirth(e, ms, LAHIRI, asOf));
            check(c, "chara", () -> Dasha.computeCharaDasha(e, ms, at, LAHIRI, asOf));
            check(c, "narayan", () -> Dasha.computeNarayanDashaVariable(e, ms, at, LAHIRI, asOf));
            check(c, "varshaphala", () -> Varshaphala.computeVarshaphala(e, ms, 1, at, o));
            check(c, "tithiPravesha", () -> TithiPravesha.computeTithiPravesha(e, ms, 1, at, o));
            check(c, "kpCuspal", () -> KpSubLord.computeKpCuspalSubLords(e, ms, at, o));
            check(c, "prashna", () -> Prashna.computePrashnaChart(e, ms, at, o));
        });
    }

    /** The chart with one thing changed, in {@code planets} and in {@code byPlanet}. */
    private static BirthChart edited(BirthChart chart, Golden edit) {
        List<String> keys = edit.keys();
        LagnaInfo lagna = chart.lagna();
        if (keys.contains("lagna")) {
            lagna = new LagnaInfo(lagna.siderealLongitude(), at(lagna.rashi(), edit.get("lagna")),
                lagna.degreeInRashi(), lagna.nakshatra(), lagna.pada());
        }
        Set<String> dropped = new HashSet<>();
        if (keys.contains("drop")) {
            edit.get("drop").items().forEach(name -> dropped.add(name.str()));
        }
        List<PlanetPlacement> planets = new ArrayList<>();
        for (PlanetPlacement p : chart.planets()) {
            if (dropped.contains(p.planet().value())) {
                continue;
            }
            if (!keys.contains("planet") || !edit.get("planet").str().equals(p.planet().value())) {
                planets.add(p);
                continue;
            }
            planets.add(new PlanetPlacement(p.planet(),
                keys.contains("longitude") ? number(edit.get("longitude")) : p.longitude(),
                keys.contains("rashi") ? at(p.rashi(), edit.get("rashi")) : p.rashi(),
                p.degreeInRashi(),
                keys.contains("house") ? (int) edit.get("house").whole() : p.house(),
                p.isRetrograde()));
        }
        return new BirthChart(chart.divisional(), lagna, chart.bhava(), planets, Charts.indexPlanets(planets));
    }

    private static RashiInfo at(RashiInfo rashi, Golden index) {
        return new RashiInfo((int) index.whole(), rashi.name());
    }

    @Test
    void chartsMadeByHandAreReadAsTheTypescriptDoes() {
        Golden from = GOLDEN.get("handmadeFrom");
        BirthChart good = Charts.computeRashiChart(
            new Ephemeris(), from.get("at").whole(), location(from.get("location")), DEFAULTS);
        for (Golden c : cases("handmade", 24, 1, 12)) {
            BirthChart chart = edited(good, c.get("edit"));
            check(c, "yogas", () -> Yogas.computeYogas(chart, ComputeYogasOptions.defaults()));
            check(c, "karakas7", () -> Karakas.computeJaiminiKarakas(chart));
            check(c, "karakas8", () -> Karakas.computeJaimini8Karakas(chart));
            check(c, "ashtakavarga", () -> Ashtakavarga.computeAshtakavarga(chart, new AshtakavargaOptions(true)));
            check(c, "argala", () -> Argala.computeArgala(chart, new ArgalaOptions(true)));
            check(c, "arudhas", () -> Arudha.computeArudhas(chart, EN));
            check(c, "aspects", () -> Aspects.computeAspects(chart, new AspectsOptions(NodeAspects.FIVE_AND_NINE)));
            check(c, "mangal", () -> Doshas.computeMangalDosha(chart));
            check(c, "compatibility", () -> Doshas.computeMangalCompatibility(good, chart));
            check(c, "kaalSarp", () -> Doshas.computeKaalSarp(chart));
            check(c, "pitru", () -> Doshas.computePitruDosha(chart));
            check(c, "kpSignificators", () -> KpSubLord.computeKpSignificators(chart));
        }
    }

    private static NatalMoon moon(Golden json) {
        Integer[] index = Stream.of("rashi", "nakshatra", "lagnaRashi", "navamsaRashi", "nakshatraPada")
            .map(key -> json.keys().contains(key) ? (Integer) (int) json.get(key).whole() : null)
            .toArray(Integer[]::new);
        return new NatalMoon(index[0], index[1], index[2], index[3], index[4]);
    }

    @Test
    void agesDashasAndMoonsAtTheEdgesAreThoseOfTheTypescript() {
        Ephemeris e = new Ephemeris();
        long birth = GOLDEN.get("handmadeFrom").get("at").whole();
        GeoLocation at = location(GOLDEN.get("handmadeFrom").get("location"));
        for (Golden c : cases("ages", 9, 1, 2)) {
            int age = (int) c.get("age").whole();
            check(c, "varshaphala", () -> Varshaphala.computeVarshaphala(e, birth, age, at, DEFAULTS));
            check(c, "tithiPravesha", () -> TithiPravesha.computeTithiPravesha(e, birth, age, at, DEFAULTS));
        }
        for (Golden c : cases("dashas", 16, 3, 3)) {
            long ms = instant(c.get("at"));
            long asOf = instant(c.get("asOf"));
            double moon = number(c.get("moon"));
            check(c, "vimshottari", () -> Dasha.computeVimshottariDasha(ms, moon, asOf));
            check(c, "ashtottari", () -> Dasha.computeAshtottariDasha(ms, moon, asOf));
            check(c, "yogini", () -> Dasha.computeYoginiDasha(ms, moon, asOf));
        }
        for (Golden c : cases("sadeSatis", 7, 2, 1)) {
            int rashi = (int) c.get("rashi").whole();
            check(c, "sadeSati", () -> SadeSati.computeSadeSati(e, rashi, instant(c.get("asOf")), LAHIRI));
        }
        for (Golden c : cases("moons", 22, 2, 2)) {
            NatalMoon boy = moon(c.get("boy"));
            NatalMoon girl = moon(c.get("girl"));
            check(c, "ashtakoot", () -> Matching.computeAshtakoot(boy, girl, AshtakootOptions.defaults()));
            check(c, "pathuPorutham", () -> PathuPorutham.computePathuPorutham(boy, girl));
        }
        for (Golden c : cases("subLords", 6, 1, 1)) {
            check(c, "subLord", () -> KpSubLord.computeKpSubLord(number(c.get("longitude"))));
        }
    }
}

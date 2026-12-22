package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.KpSubLordInfo;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The goldens {@code varshaphala} and {@code kp}, which also has tithi-pravesha and prashna. */
class YearlyKpTest {
    private static final GeoLocation PUNE = new GeoLocation(18.5204, 73.8567);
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

    private static long checkSolarReturn(Ephemeris e, Golden c, int age, AyanamsaType ayanamsa) {
        long ms = c.get("ms").whole();
        double natalSun = Sun.getSiderealSunLongitude(e, ms, ayanamsa);
        assertEquals(c.get("natalSun").num(), natalSun);
        long got = Varshaphala.findSolarReturn(e, ms, age, natalSun, ayanamsa);
        assertEquals(c.get("instant").whole(), got, ms + ", age " + age);
        return got;
    }

    @Test
    void varshaphalaIsThatOfTheTypescript() {
        Golden golden = Golden.read("jyotish/varshaphala-golden.json");
        Ephemeris e = new Ephemeris();

        golden.get("sahamNames").check(SahamsTables.ALL_SAHAM_NAMES, "sahamNames");
        List<Golden> formulas = cases(golden, "sahamFormulas", SahamsTables.SAHAM_FORMULAS.size());
        for (int i = 0; i < formulas.size(); i++) {
            SahamsTables.SahamFormula ours = SahamsTables.SAHAM_FORMULAS.get(i);
            assertEquals(formulas.get(i).get("name").str(), ours.name().value());
            assertEquals(formulas.get(i).get("x").str(), ours.x().value());
            assertEquals(formulas.get(i).get("y").str(), ours.y().value());
            assertEquals(formulas.get(i).get("z").str(), ours.z().value());
            assertEquals(formulas.get(i).get("swap").bool(), ours.swap());
        }

        cases(golden, "sweep", 24).parallelStream().forEach(c -> {
            long ms = c.get("ms").whole();
            int age = (int) c.get("age").whole();
            GeoLocation at = located(golden, c.get("loc").str());
            c.get("chart").check(
                Varshaphala.computeVarshaphala(new Ephemeris(), ms, age, at, DEFAULTS), ms + ", age " + age);
        });

        for (Golden c : cases(golden, "solarReturns", 144)) {
            checkSolarReturn(e, c, (int) c.get("age").whole(), AyanamsaType.LAHIRI);
        }
        long lahiriAt30 = 0;
        for (Golden c : cases(golden, "solarReturnsByAyanamsa", 5)) {
            AyanamsaType ayanamsa = c.get("ayanamsa").member(AyanamsaType.class);
            long got = checkSolarReturn(e, c, 30, ayanamsa);
            if (ayanamsa == AyanamsaType.LAHIRI) {
                lahiriAt30 = got;
            }
        }

        for (Golden c : cases(golden, "triraashi", 12)) {
            int rashi = (int) c.get("rashi").whole();
            assertEquals(c.get("day").str(), Varshaphala.triraashiPati(rashi, true).value());
            assertEquals(c.get("night").str(), Varshaphala.triraashiPati(rashi, false).value());
        }

        BirthChart chart = Charts.computeRashiChart(e, lahiriAt30, PUNE, DEFAULTS);
        for (Golden half : cases(golden, "perFormula", 2)) {
            boolean isDay = half.get("isDay").bool();
            Double punya = null;
            int needPunya = 0;
            for (int i = 0; i < 27; i++) {
                SahamsTables.SahamFormula formula = SahamsTables.SAHAM_FORMULAS.get(i);
                double got = Varshaphala.evaluateSaham(formula, isDay, chart, punya);
                assertEquals(half.get("rows").items().get(i).get("longitude").num(), got, formula.name().value());
                if (punya == null) {
                    punya = got;
                }
                try {
                    Varshaphala.evaluateSaham(formula, isDay, chart, null);
                } catch (PanchangException error) {
                    assertEquals(PanchangErrorCode.SAHAM_DEPENDENCY_ERROR, error.code());
                    needPunya++;
                }
            }
            assertTrue(needPunya > 0);
        }

        long birth = golden.get("births").items().get(0).whole();
        for (Golden c : cases(golden, "badAges", 3)) {
            // An int has no 2.5.
            if (c.get("age").num() % 1 != 0) {
                continue;
            }
            int age = (int) c.get("age").whole();
            PanchangException error = assertThrows(PanchangException.class,
                () -> Varshaphala.computeVarshaphala(e, birth, age, PUNE, DEFAULTS));
            assertEquals(c.get("code").str(), error.code().value());
        }
    }

    @Test
    void kpSubLordsAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/kp-golden.json");

        double cum = 0;
        for (int i = 0; i < 9; i++) {
            cum += KpSubLord.subWidth(Dasha.DASHA_ORDER.get(i));
            assertEquals(cases(golden, "subCumulativeWidths", 9).get(i).num(), cum);
        }

        double step = golden.get("sweepStep").num();
        Digest rashi = new Digest();
        Digest nakshatra = new Digest();
        Digest signLord = new Digest();
        Digest starLord = new Digest();
        Digest subLord = new Digest();
        for (int i = 0; i < golden.get("sweepPoints").whole(); i++) {
            KpSubLordInfo info = KpSubLord.computeKpSubLord(i * step);
            rashi.push(info.rashi());
            nakshatra.push(info.nakshatra());
            signLord.push(info.signLord().ordinal());
            starLord.push(info.starLord().ordinal());
            subLord.push(info.subLord().ordinal());
        }
        Golden digests = golden.get("digests");
        assertEquals(digests.get("rashi").str(), rashi.hex());
        assertEquals(digests.get("nakshatra").str(), nakshatra.hex());
        assertEquals(digests.get("signLord").str(), signLord.hex());
        assertEquals(digests.get("starLord").str(), starLord.hex());
        assertEquals(digests.get("subLord").str(), subLord.hex());

        for (Golden c : cases(golden, "explicit", 90)) {
            KpSubLordInfo info = KpSubLord.computeKpSubLord(c.get("lon").num());
            assertEquals(c.get("rashi").whole(), info.rashi());
            assertEquals(c.get("nakshatra").whole(), info.nakshatra());
            assertEquals(c.get("signLord").str(), info.signLord().value());
            assertEquals(c.get("starLord").str(), info.starLord().value());
            assertEquals(c.get("subLord").str(), info.subLord().value());
        }
        for (Golden c : cases(golden, "boundaries", 485)) {
            KpSubLordInfo info = KpSubLord.computeKpSubLord(c.get("lon").num());
            assertEquals(c.get("sub").whole(), info.subLord().ordinal());
            assertEquals(c.get("star").whole(), info.starLord().ordinal());
        }
    }

    @Test
    void kpChartsAndPrashnaAreThoseOfTheTypescript() {
        Golden golden = Golden.read("jyotish/kp-golden.json");
        Ephemeris e = new Ephemeris();
        // Places are named in the golden, and Reykjavik is not in its list.
        List<Golden> events = cases(Golden.read("jyotish/chartrules-golden.json"), "events", 5);
        for (int i = 0; i < 5; i++) {
            Golden c = cases(golden, "kpCharts", 5).get(i);
            long ms = c.get("ms").whole();
            assertEquals(events.get(i).get("ms").whole(), ms);
            GeoLocation at = events.get(i).get("loc").place();
            c.get("cuspal").check(KpSubLord.computeKpCuspalSubLords(e, ms, at, DEFAULTS), "cuspal at " + ms);
            BirthChart chart = Charts.computeRashiChart(e, ms, at, DEFAULTS);
            c.get("significators").check(KpSubLord.computeKpSignificators(chart), "significators at " + ms);
        }

        BirthChartOptions wholeSign = DEFAULTS.withHouseSystem(HouseSystem.WHOLE_SIGN);
        BirthChartOptions lahiri = DEFAULTS.withAyanamsa(AyanamsaType.LAHIRI);
        long first = events.get(0).get("ms").whole();
        GeoLocation firstAt = events.get(0).get("loc").place();
        Golden arms = golden.get("kpOptionArms");
        arms.get("bare").check(KpSubLord.computeKpCuspalSubLords(e, first, firstAt, DEFAULTS), "bare");
        arms.get("wholeSignRequested").check(
            KpSubLord.computeKpCuspalSubLords(e, first, firstAt, wholeSign), "wholeSignRequested");
        arms.get("lahiriRequested").check(
            KpSubLord.computeKpCuspalSubLords(e, first, firstAt, lahiri), "lahiriRequested");

        Golden prashna = golden.get("prashna");
        long asked = prashna.get("at").whole();
        GeoLocation askedAt = prashna.get("loc").place();
        BirthChart bare = Prashna.computePrashnaChart(e, asked, askedAt, DEFAULTS);
        prashna.get("bare").check(bare, "bare");
        prashna.get("equivalent").check(bare, "equivalent");
        prashna.get("wholeSign").check(Prashna.computePrashnaChart(e, asked, askedAt, wholeSign), "wholeSign");
        prashna.get("lahiri").check(Prashna.computePrashnaChart(e, asked, askedAt, lahiri), "lahiri");
    }

    @Test
    void tithiPraveshaIsThatOfTheTypescript() {
        Golden golden = Golden.read("jyotish/kp-golden.json");
        for (Golden c : cases(golden, "tithiIndex", 420)) {
            assertEquals(c.get("idx").whole(),
                TithiPravesha.computeNatalTithiIndex(c.get("sun").num(), c.get("moon").num()));
        }

        cases(golden, "tpSweep", 48).parallelStream().forEach(c -> {
            long ms = c.get("ms").whole();
            int age = (int) c.get("age").whole();
            GeoLocation at = located(golden, c.get("loc").str());
            c.get("chart").check(
                TithiPravesha.computeTithiPravesha(new Ephemeris(), ms, age, at, DEFAULTS), ms + ", age " + age);
        });

        long birth = golden.get("tpBirths").items().get(0).whole();
        for (Golden c : cases(golden, "badTpAges", 2)) {
            int age = (int) c.get("age").whole();
            PanchangException error = assertThrows(PanchangException.class,
                () -> TithiPravesha.computeTithiPravesha(new Ephemeris(), birth, age, PUNE, DEFAULTS));
            assertEquals(c.get("code").str(), error.code().value());
        }
    }
}

package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.AntarDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.MahaDasha;
import io.github.ishankgupta95.panchang.types.Jyotish.VimshottariDashaResult;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.StringEnum;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongFunction;
import java.util.function.LongToIntFunction;
import org.junit.jupiter.api.Test;

/** The golden {@code dasha}. */
class DashaTest {
    private static final AyanamsaType LAHIRI = AyanamsaType.LAHIRI;
    private static final Golden GOLDEN = Golden.read("jyotish/dasha-golden.json");
    private static final long AS_OF = Instant.parse(GOLDEN.get("_meta").get("asOf").str()).toEpochMilli();

    private static List<Golden> cases(String name, int count) {
        List<Golden> cases = GOLDEN.get(name).items();
        assertEquals(count, cases.size(), name);
        return cases;
    }

    private static void checkTable(String name, List<? extends StringEnum> keys, List<?> values) {
        Map<String, Object> want = new LinkedHashMap<>();
        Map<String, Object> got = new LinkedHashMap<>();
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i).value();
            want.put(key, GOLDEN.get(name).get(key).value());
            got.put(key, values.get(i));
        }
        assertEquals(keys.size(), GOLDEN.get(name).keys().size(), name);
        new Golden(want).check(got, name);
    }

    @Test
    void tablesAreThoseOfTheTypescript() {
        checkTable("dashaYears", Dasha.DASHA_ORDER, Dasha.DASHA_YEARS);
        checkTable("ashtottariYears", Dasha.ASHTOTTARI_ORDER, Dasha.ASHTOTTARI_YEARS);
        checkTable("yoginiYears", Dasha.YOGINI_ORDER, Dasha.YOGINI_YEARS);
        checkTable("yoginiPlanet", Dasha.YOGINI_ORDER, Dasha.YOGINI_PLANET);
        GOLDEN.get("dashaOrder").check(Dasha.DASHA_ORDER, "dashaOrder");
        GOLDEN.get("nakshatraLord").check(Dasha.NAKSHATRA_LORD, "nakshatraLord");
        GOLDEN.get("ashtottariOrder").check(Dasha.ASHTOTTARI_ORDER, "ashtottariOrder");
        GOLDEN.get("ashtottariGroups").check(Dasha.ASHTOTTARI_NAKSHATRA_GROUPS, "ashtottariGroups");
        GOLDEN.get("yoginiOrder").check(Dasha.YOGINI_ORDER, "yoginiOrder");
        GOLDEN.get("charaRashiYears").check(Dasha.CHARA_RASHI_YEARS, "charaRashiYears");
        GOLDEN.get("vishamaPadaRashis").check(Dasha.VISHAMA_PADA_RASHIS, "vishamaPadaRashis");
        GOLDEN.get("samaPadaRashis").check(Dasha.SAMA_PADA_RASHIS, "samaPadaRashis");
    }

    /** A result as of the golden's instant, and its current index at each of the golden's offsets from birth. */
    private static <T> void check(Golden c, String name, LongFunction<T> result, LongToIntFunction index) {
        long ms = c.get("ms").whole();
        c.get(name).check(result.apply(AS_OF), name + " of " + ms);
        double[] offsets = GOLDEN.get("pinOffsets").nums();
        double[] want = c.get(name + "AtPins").nums();
        assertEquals(7, offsets.length);
        assertEquals(7, want.length);
        for (int i = 0; i < 7; i++) {
            assertEquals(want[i], index.applyAsInt(ms + (long) offsets[i]), name + " of " + ms + " at " + offsets[i]);
        }
    }

    @Test
    void dashasAreThoseOfTheTypescript() {
        List<Golden> locations = cases("locations", 7);
        cases("sweep", 45).parallelStream().forEach(c -> {
            Ephemeris e = new Ephemeris();
            long ms = c.get("ms").whole();
            GeoLocation at = locations.stream()
                .filter(l -> l.get("name").str().equals(c.get("loc").str())).findFirst().orElseThrow().place();
            double moon = Moon.getSiderealMoonLongitude(e, ms, LAHIRI);
            assertEquals(c.get("moonLon").num(), moon);

            check(c, "vimshottari", t -> Dasha.computeVimshottariDasha(ms, moon, t),
                t -> Dasha.computeVimshottariDasha(ms, moon, t).currentIndex());
            check(c, "ashtottari", t -> Dasha.computeAshtottariDasha(ms, moon, t),
                t -> Dasha.computeAshtottariDasha(ms, moon, t).currentIndex());
            check(c, "yogini", t -> Dasha.computeYoginiDasha(ms, moon, t),
                t -> Dasha.computeYoginiDasha(ms, moon, t).currentIndex());
            check(c, "chara", t -> Dasha.computeCharaDasha(e, ms, at, LAHIRI, t),
                t -> Dasha.computeCharaDasha(e, ms, at, LAHIRI, t).currentIndex());
            check(c, "narayanFixed", t -> Dasha.computeNarayanDasha(e, ms, at, LAHIRI, t),
                t -> Dasha.computeNarayanDasha(e, ms, at, LAHIRI, t).currentIndex());
            check(c, "narayanVariable", t -> Dasha.computeNarayanDashaVariable(e, ms, at, LAHIRI, t),
                t -> Dasha.computeNarayanDashaVariable(e, ms, at, LAHIRI, t).currentIndex());

            List<MahaDasha> mahas = Dasha.computeVimshottariDasha(ms, moon, AS_OF).mahaDashas();
            AntarDasha antardasha = mahas.get(1).antarDashas().get(0);
            c.get("pratyantarOf").check(antardasha, "pratyantarOf");
            c.get("pratyantar").check(Dasha.computeVimshottariPratyantar(antardasha), "pratyantar");
            c.get("pratyantarIn").check(Dasha.computeVimshottariPratyantarIn(
                mahas.get(0), mahas.get(0).antarDashas().get(0)), "pratyantarIn");
        });
    }

    @Test
    void dashasAtTheEdgeOfANakshatraAreThoseOfTheTypescript() {
        long birth = GOLDEN.get("boundaryBirthMs").whole();
        for (Golden c : cases("boundary", 26)) {
            double moon = c.get("moonLon").num();
            String what = "Moon at " + moon;
            assertEquals(c.get("nakIdx").whole(), Constants.nakshatraOf(moon));
            c.get("vimshottari").check(Dasha.computeVimshottariDasha(birth, moon, AS_OF), what);
            c.get("ashtottari").check(Dasha.computeAshtottariDasha(birth, moon, AS_OF), what);
            c.get("yogini").check(Dasha.computeYoginiDasha(birth, moon, AS_OF), what);
        }

        Ephemeris e = new Ephemeris();
        double moon = Moon.getSiderealMoonLongitude(e, birth, LAHIRI);
        assertEquals(GOLDEN.get("boundaryBirthMoonLon").num(), moon);
        VimshottariDashaResult vim = Dasha.computeVimshottariDasha(birth, moon, AS_OF);
        for (Golden c : cases("pratyantarAll", 18)) {
            MahaDasha maha = vim.mahaDashas().get((int) c.get("maha").whole());
            AntarDasha antar = maha.antarDashas().get((int) c.get("antar").whole());
            assertEquals(c.get("lord").str(), antar.lord().value());
            c.get("periods").check(Dasha.computeVimshottariPratyantar(antar), "periods");
            c.get("periodsIn").check(Dasha.computeVimshottariPratyantarIn(maha, antar), "periodsIn");
        }

        for (Golden c : cases("fromBirth", 5)) {
            AyanamsaType ayanamsa = c.get("ayanamsa").member(AyanamsaType.class);
            VimshottariDashaResult got = Dasha.computeVimshottariDashaFromBirth(e, birth, ayanamsa, AS_OF);
            c.get("result").check(got, ayanamsa.value());
            if (ayanamsa == LAHIRI) {
                GOLDEN.get("fromBirthDefault").check(got, "default");
            }
        }

        // The end of a period is the start of the next.
        Golden first = GOLDEN.get("sweep").items().get(0);
        long ms = first.get("ms").whole();
        for (Golden pin : cases("halfOpenPins", 9)) {
            long at = pin.get("pinMs").whole();
            assertEquals(pin.get("index").whole(),
                Dasha.computeVimshottariDasha(ms, first.get("moonLon").num(), at).currentIndex(), "at " + at);
        }
    }

    @Test
    void everyRuleForTwoLordsGivesTheYearsOfTheTypescript() {
        Ephemeris e = new Ephemeris();
        GeoLocation pune = new GeoLocation(18.5204, 73.8567);
        for (List<Golden> part : List.of(cases("rule4", 20), cases("rule4dTie", 12))) {
            for (Golden c : part) {
                c.get("variable").check(Dasha.computeNarayanDashaVariable(
                    e, c.get("ms").whole(), pune, LAHIRI, AS_OF), c.get("label").str());
            }
        }
    }
}

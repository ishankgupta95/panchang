package io.github.ishankgupta95.panchang.internal.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.i18n.PanchangTranslations;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedBhadraInfo;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UnlocalizedInfo;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized.UtcWindow;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.Uniform;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import io.github.ishankgupta95.panchang.types.Elements.KaranaInfo;
import io.github.ishankgupta95.panchang.types.Elements.KaranaType;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaType;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.TithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.YogaInfo;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.LongToDoubleFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The goldens of the elements, the time slots and the rules. */
class GoldensTest {
    private static Language language(Golden golden) {
        return golden.str().equals("hi") ? Language.HI : Language.EN;
    }

    private static List<Golden> cases(Golden golden, String name, int count) {
        List<Golden> cases = golden.get(name).items();
        assertEquals(count, cases.size(), name);
        return cases;
    }

    /** {@code elementLeaves} of {@code parity/goldens.src.ts}. */
    private static double[] elementLeaves(double moon, double sun) {
        TithiInfo t = Tithi.computeTithiFromLongitudes(moon, sun, "", "");
        NakshatraInfo n = Nakshatra.computeNakshatraFromLongitude(moon, "");
        YogaInfo y = Yoga.computeYogaFromLongitudes(moon, sun, "");
        KaranaInfo k = Karana.computeKaranaFromLongitudes(moon, sun, "");
        return new double[] {
            t.index(), t.number(), t.completionPercentage(),
            n.index(), n.pada(), n.degreesInNakshatra(), n.completionPercentage(),
            y.index(), y.completionPercentage(),
            k.index(), k.completionPercentage(), k.type() == KaranaType.FIXED ? 1 : 0,
            Tithi.getTithiIndexFromLons(moon, sun),
            Yoga.getYogaIndex(moon, sun),
            Karana.getKaranaIndex(moon, sun),
        };
    }

    private static void push(Digest digest, double moon, double sun) {
        for (double leaf : elementLeaves(moon, sun)) {
            digest.push(leaf);
        }
    }

    @Test
    void elementsAreBitIdenticalToTypeScript() {
        Golden golden = Golden.read("core/elements-golden.json");
        Uniform draws = new Uniform(golden.get("seed").num(), 180);
        Digest sampled = new Digest();
        for (long i = golden.get("samples").whole(); i > 0; i--) {
            double moon = draws.next() + 180;
            push(sampled, moon, draws.next() + 180);
        }
        assertEquals(golden.get("digest").str(), sampled.hex());

        Digest boundary = new Digest();
        for (Golden pair : cases(golden, "boundaryPairs", 773)) {
            push(boundary, pair.nums()[0], pair.nums()[1]);
        }
        assertEquals(golden.get("boundaryDigest").str(), boundary.hex());
        // Here the TypeScript has an index of -0, which is 0 in JSON and in an int.
        for (Golden c : golden.get("signedZeroPairs").items()) {
            double[] want = c.get("leaves").nums();
            double[] got = elementLeaves(c.get("moon").num(), c.get("sun").num());
            for (int i = 0; i < want.length; i++) {
                assertEquals(want[i], got[i], 0.0, "leaf " + i);
            }
        }

        cases(golden, "cases", 40).forEach(GoldensTest::checkElements);
        cases(golden, "boundaryCases", 24).forEach(GoldensTest::checkElements);
        List<Golden> types = cases(golden.get("resolvers").get("en"), "karanaType", 60);
        for (int i = 0; i < 60; i++) {
            assertEquals(types.get(i).str(), Karana.getKaranaType(i).value());
        }
    }

    private static void checkElements(Golden c) {
        double moon = c.get("moon").num();
        double sun = c.get("sun").num();
        c.get("tithi").check(Tithi.computeTithiFromLongitudes(moon, sun, "", ""), "tithi");
        c.get("nakshatra").check(Nakshatra.computeNakshatraFromLongitude(moon, ""), "nakshatra");
        c.get("yoga").check(Yoga.computeYogaFromLongitudes(moon, sun, ""), "yoga");
        c.get("karana").check(Karana.computeKaranaFromLongitudes(moon, sun, ""), "karana");
    }

    @Test
    void theCalendarIsThatOfTheTypeScript() {
        Golden golden = Golden.read("core/calendar-golden.json");
        for (Golden c : cases(golden, "vara", 48)) {
            for (Language lang : Language.values()) {
                c.get("byLang").get(lang.value()).check(Vara.computeVara(c.get("dateMs").whole(),
                    c.get("sunriseMs").whole(), Resolver.getTranslations(lang).varaNames()), "vara");
            }
        }
        for (Golden c : cases(golden, "byLongitude", 717)) {
            double lon = c.get("lon").num();
            Language en = Language.EN;
            c.get("chandraRashi").check(
                Rashi.computeChandraRashi(lon, i -> Resolver.resolveMasaName(i, en)), "rashi " + lon);
            c.get("suryaNakshatra").check(
                Rashi.computeSuryaNakshatra(lon, i -> Resolver.resolveNakshatraName(i, en)), "nakshatra " + lon);
            c.get("masa").check(Masa.computeMasa(lon, i -> Resolver.resolveMasaName(i, en)), "masa " + lon);
            assertEquals(c.get("chandraRashiHi").str(),
                Rashi.computeChandraRashi(lon, i -> Resolver.resolveMasaName(i, Language.HI)).name());
        }

        Ephemeris ephemeris = new Ephemeris();
        AyanamsaType lahiri = AyanamsaType.LAHIRI;
        LongToDoubleFunction sunAt = ms -> Sun.getSiderealSunLongitude(ephemeris, ms, lahiri);
        cases(golden, "chandraMasa", 344).parallelStream().forEach(c -> {
            long ms = c.get("ms").whole();
            Language lang = language(c.get("lang"));
            MasaSystem system = c.get("system").str().equals("amanta") ? MasaSystem.AMANTA : MasaSystem.PURNIMANTA;
            c.get("result").check(Chandramasa.computeChandraMasa(sunAt.applyAsDouble(ms),
                Moon.getSiderealMoonLongitude(ephemeris, ms, lahiri),
                (index, isAdhika) -> Resolver.resolveChandraMasaName(index, lang, isAdhika),
                system, ms, sunAt, at -> NewMoon.boundingNewMoons(ephemeris, at)), "chandraMasa " + ms);
        });
        for (Golden c : cases(golden, "samvat", 145)) {
            int year = (int) c.get("year").whole();
            assertEquals(c.get("chaitraMs").whole(), Samvat.chaitraNewMoon(ephemeris, year), "Chaitra " + year);
            c.get("result").check(Samvat.computeSamvat(ephemeris, c.get("ms").whole()), "samvat " + year);
        }
    }

    private static int index(Golden c, String key) {
        return (int) c.get(key).whole();
    }

    @Test
    void slotsAreThoseOfTheTypeScript() {
        for (Golden c : cases(Golden.read("core/slots-golden.json"), "cases", 98)) {
            int vara = index(c, "vara");
            Language lang = language(c.get("lang"));
            PanchangTranslations t = Resolver.getTranslations(lang);
            long rise = c.get("sunrise").whole();
            long set = c.get("sunset").whole();
            long next = c.get("nextSunrise").whole();
            Function<ChoghadiyaQuality, String> quality = q -> Resolver.resolveQualityName(q, lang);
            check(c.get("choghadiya"),
                Choghadiya.computeChoghadiya(rise, set, next, vara, t.choghadiyaNames()::get, quality));
            check(c.get("hora"), Hora.computeHora(rise, set, next, vara, t.grahaNames()::get));
            check(c.get("gowri"),
                Gowri.computeGowriPanchangam(rise, set, next, vara, t.gowriNames()::get, quality));
            check(c.get("doGhati"), DoGhati.computeDoGhati(rise, set, next, t.doGhatiNames()::get, quality));
        }
    }

    private static void check(Golden want, UnlocalizedInfo<?> got) {
        want.get("day").check(got.day(), "day");
        want.get("night").check(got.night(), "night");
    }

    /** A window as a golden has it that writes its ends as numbers. */
    private static Map<String, Object> ends(UtcWindow window) {
        return window == null ? null : ends(window.start(), window.end());
    }

    private static Map<String, Object> ends(Instant start, Instant end) {
        Map<String, Object> ends = new LinkedHashMap<>();
        ends.put("start", (double) start.toEpochMilli());
        ends.put("end", (double) end.toEpochMilli());
        return ends;
    }

    private static List<Map<String, Object>> ends(List<UtcWindow> windows) {
        return windows.stream().map(GoldensTest::ends).toList();
    }

    @Test
    void windowsAreThoseOfTheTypeScript() {
        Golden golden = Golden.read("core/windows-golden.json");
        for (Golden c : cases(golden, "inauspicious", 49)) {
            int vara = index(c, "vara");
            long rise = c.get("sunrise").whole();
            long set = c.get("sunset").whole();
            c.get("rahu").check(Inauspicious.computeRahuKalam(rise, set, vara), "rahu");
            c.get("gulika").check(Inauspicious.computeGulikaKalam(rise, set, vara), "gulika");
            c.get("yamaganda").check(Inauspicious.computeYamaganda(rise, set, vara), "yamaganda");
            c.get("durMuhurta").check(
                DurMuhurta.computeDurMuhurta(rise, set, c.get("nextSunrise").whole(), vara), "durMuhurta");
        }
        for (Golden c : cases(golden, "gandaMula", 54)) {
            c.get("info").check(
                GandaMula.computeGandaMula(index(c, "nakshatra"), language(c.get("lang"))), "gandaMula");
        }
        for (Golden c : cases(golden, "anandadi", 378)) {
            c.get("info").check(AnandadiYoga.computeAnandadiYoga(
                index(c, "vara"), index(c, "nakshatra"), language(c.get("lang"))), "anandadi");
        }
        for (Golden c : cases(golden, "panchakaTypes", 7)) {
            PanchakaType type = Panchaka.classifyPanchaka(index(c, "vara"));
            c.get("type").check(type, "type");
            c.get("isDosha").check(Panchaka.isPanchakaDosha(type), "isDosha");
        }
        for (Golden c : cases(golden, "panchakaFlags", 208)) {
            c.get("active").check(Panchaka.computePanchaka(c.get("lon").num()), "active");
        }

        Ephemeris ephemeris = new Ephemeris();
        LongToDoubleFunction moonAt = ms -> Moon.getSiderealMoonLongitude(ephemeris, ms, AyanamsaType.LAHIRI);
        for (Golden c : cases(golden, "rahita", 90)) {
            c.get("windows").check(ends(PanchakaRahita.computePanchakaRahita(
                c.get("sunrise").whole(), c.get("nextSunrise").whole(), moonAt)), "rahita");
        }
        for (Golden c : cases(golden, "onsets", 90)) {
            OptionalLong onset = Panchaka.findPanchakaOnset(c.get("sunrise").whole(), moonAt);
            c.get("onset").check(onset.isPresent() ? (double) onset.getAsLong() : null, "onset");
        }
    }

    @Test
    void moonWindowsAndMuhurtasAreThoseOfTheTypeScript() {
        Golden golden = Golden.read("core/bigwindows-golden.json");
        Ephemeris ephemeris = new Ephemeris();
        LongToDoubleFunction moonAt = ms -> Moon.getSiderealMoonLongitude(ephemeris, ms, AyanamsaType.LAHIRI);
        LongToDoubleFunction sunAt = ms -> Sun.getSiderealSunLongitude(ephemeris, ms, AyanamsaType.LAHIRI);

        cases(golden, "days", 400).parallelStream().forEach(day -> {
            long rise = day.get("sunrise").whole();
            long next = day.get("nextSunrise").whole();
            String what = "day " + index(day, "i");
            day.get("bhadra").check(bhadra(Bhadra.computeBhadraKaal(rise, next, moonAt, sunAt,
                location -> Resolver.resolveBhadraLocationName(location, Language.EN))), what);
            day.get("varjyam").check(ends(Varjyam.computeVarjyamWindows(rise, next, moonAt)), what);
            int nakshatra = Nakshatra.getNakshatraIndexAtTime(rise, moonAt);
            day.get("nakshatraIndex").check(nakshatra, what);
            day.get("varjyamSingle").check(ends(Varjyam.computeVarjyam(nakshatra, rise, next, moonAt)), what);
            day.get("amritKala").check(ends(Muhurta.computeAmritKalaWindows(rise, next, moonAt)), what);
        });

        for (Golden c : cases(golden, "muhurtas", 56)) {
            long rise = c.get("sunrise").whole();
            long set = c.get("sunset").whole();
            long next = c.get("nextSunrise").whole();
            Integer vara = c.get("vara").value() == null ? null : index(c, "vara");
            c.get("abhijit").check(ends(Muhurta.computeAbhijitMuhurta(rise, set, vara)), "abhijit");
            c.get("brahma").check(ends(Muhurta.computeBrahmaMuhurta(rise, set)), "brahma");
            c.get("vijaya").check(ends(Muhurta.computeVijayaMuhurta(rise, set)), "vijaya");
            c.get("godhuli").check(ends(Muhurta.computeGodhuliMuhurta(set)), "godhuli");
            c.get("nishita").check(ends(Muhurta.computeNishitaMuhurta(set, next)), "nishita");
            c.get("madhyahna").check(ends(Muhurta.computeMadhyahna(rise, set)), "madhyahna");
            c.get("pratahSandhya").check(ends(Muhurta.computePratahSandhya(rise, set, next)), "pratahSandhya");
            c.get("sayahnaSandhya").check(ends(Muhurta.computeSayahnaSandhya(set, next)), "sayahnaSandhya");
        }

        golden.get("amritKalaOffsets").check(Muhurta.AMRIT_KALA_OFFSET_GHATIKAS, "amritKalaOffsets");
        golden.get("varjyamOffsets").check(Constants.VARJYAM_OFFSET_GHATIKAS, "varjyamOffsets");
        golden.get("vishti").check(
            IntStream.range(0, 60).mapToObj(Bhadra::isVishtiKarana).toList(), "vishti");
        golden.get("vasaByRashi").check(
            IntStream.range(0, 12).mapToObj(Bhadra::bhadraVasaForRashi).toList(), "vasaByRashi");
    }

    /** A Bhadra window as the golden has it. */
    private static Map<String, Object> bhadra(UnlocalizedBhadraInfo info) {
        if (info == null) {
            return null;
        }
        Map<String, Object> out = ends(info.start(), info.end());
        out.put("location", info.location());
        out.put("locationName", info.locationName());
        out.put("isActive", info.isActive());
        out.put("vasa", info.vasa().stream().map(v -> {
            Map<String, Object> part = ends(v.start(), v.end());
            part.put("location", v.location());
            part.put("locationName", v.locationName());
            return part;
        }).toList());
        return out;
    }

    @Test
    void specialYogasAreThoseOfTheTypeScriptForEveryInput() {
        Golden golden = Golden.read("core/bigwindows-golden.json");
        Digest digest = new Digest();
        long found = 0;
        for (int vara = 0; vara < 7; vara++) {
            for (int tithi = 0; tithi < 30; tithi++) {
                for (int nak = 0; nak < 27; nak++) {
                    for (int sunNak = 0; sunNak < 27; sunNak++) {
                        List<SpecialYogaInfo> yogas = SpecialYogas.computeSpecialYogas(
                            vara, tithi, nak, sunNak, type -> "name:" + type.value());
                        StringBuilder line = new StringBuilder();
                        line.append(vara).append(',').append(tithi).append(',').append(nak).append(',')
                            .append(sunNak).append('|').append(yogas.size()).append('|');
                        for (SpecialYogaInfo yoga : yogas) {
                            line.append(yoga.type().value()).append('=').append(yoga.name()).append(';');
                        }
                        digest.pushText(line.toString());
                        found += yogas.size();
                    }
                }
            }
        }
        assertEquals(golden.get("specialYogaTotal").whole(), found);
        assertEquals(golden.get("specialYogaDigest").str(), digest.hex());
    }
}

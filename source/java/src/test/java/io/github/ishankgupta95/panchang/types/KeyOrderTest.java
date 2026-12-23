package io.github.ishankgupta95.panchang.types;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.json.Json;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.types.Unlocalized;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.Sample;
import io.github.ishankgupta95.panchang.testing.TestData;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.Karaka8Name;
import io.github.ishankgupta95.panchang.types.Jyotish.KarakaName;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class KeyOrderTest {
    private static final Sample FULL = new Sample(false);
    private static final Sample LEAST = new Sample(true);

    private static List<String> keys(Object value) {
        return new Golden(Json.parse(JsonValues.compact(value))).keys();
    }

    /** Put in backwards: the order must come from the enum. */
    private static <K extends Enum<K>> List<String> byMember(Class<K> type, int count) {
        K[] members = type.getEnumConstants();
        Map<K, Integer> map = new EnumMap<>(type);
        for (int i = count - 1; i >= 0; i--) {
            map.put(members[i], 0);
        }
        return keys(map);
    }

    private static Map<Integer, Integer> byHouse() {
        Map<Integer, Integer> map = new TreeMap<>();
        for (int house = 12; house >= 1; house--) {
            map.put(house, 0);
        }
        return map;
    }

    private static Map<String, List<String>> shapes() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        out.put("TithiInfo", keys(FULL.of(Elements.TithiInfo.class)));
        out.put("NakshatraInfo", keys(FULL.of(Elements.NakshatraInfo.class)));
        out.put("YogaInfo", keys(FULL.of(Elements.YogaInfo.class)));
        out.put("KaranaInfo", keys(FULL.of(Elements.KaranaInfo.class)));
        out.put("VaraInfo", keys(FULL.of(Elements.VaraInfo.class)));
        out.put("RashiInfo", keys(FULL.of(Elements.RashiInfo.class)));
        out.put("NakshatraIndexInfo", keys(FULL.of(Elements.NakshatraIndexInfo.class)));
        out.put("MasaInfo", keys(FULL.of(Results.MasaInfo.class)));
        out.put("SamvatInfo", keys(FULL.of(Elements.SamvatInfo.class)));
        out.put("UnlocalizedChoghadiyaSlot", keys(FULL.of(Unlocalized.UnlocalizedChoghadiyaSlot.class)));
        out.put("UnlocalizedHoraSlot", keys(FULL.of(Unlocalized.UnlocalizedHoraSlot.class)));
        out.put("UnlocalizedGowriSlot", keys(FULL.of(Unlocalized.UnlocalizedGowriSlot.class)));
        out.put("UnlocalizedDoGhatiSlot", keys(FULL.of(Unlocalized.UnlocalizedDoGhatiSlot.class)));
        out.put("UtcWindow", keys(FULL.of(Unlocalized.UtcWindow.class)));
        out.put("UnlocalizedDurMuhurtaPeriod", keys(FULL.of(Unlocalized.UnlocalizedDurMuhurtaPeriod.class)));
        out.put("AnandadiYogaInfo", keys(FULL.of(Elements.AnandadiYogaInfo.class)));
        out.put("GandaMulaInfoInactive", keys(FULL.of(Elements.GandaMulaInfo.Inactive.class)));
        out.put("GandaMulaInfoActive", keys(FULL.of(Elements.GandaMulaInfo.Active.class)));
        out.put("ChandraMasaInfo", keys(FULL.of(Elements.ChandraMasaInfo.class)));
        out.put("ChoghadiyaInfo", keys(FULL.of(Elements.ChoghadiyaInfo.class)));
        out.put("ChoghadiyaSlot", keys(FULL.of(Elements.ChoghadiyaSlot.class)));
        out.put("HoraInfo", keys(FULL.of(Elements.HoraInfo.class)));
        out.put("HoraSlot", keys(FULL.of(Elements.HoraSlot.class)));
        out.put("GowriInfo", keys(FULL.of(Elements.GowriInfo.class)));
        out.put("GowriSlot", keys(FULL.of(Elements.GowriSlot.class)));
        out.put("DoGhatiInfo", keys(FULL.of(Elements.DoGhatiInfo.class)));
        out.put("DoGhatiSlot", keys(FULL.of(Elements.DoGhatiSlot.class)));
        out.put("TimePeriod", keys(FULL.of(Elements.TimePeriod.class)));
        out.put("DailyTithiInfo", keys(FULL.of(Elements.DailyTithiInfo.class)));
        out.put("DailyNakshatraInfo", keys(FULL.of(Elements.DailyNakshatraInfo.class)));
        out.put("DailyYogaInfo", keys(FULL.of(Elements.DailyYogaInfo.class)));
        out.put("DailyKaranaInfo", keys(FULL.of(Elements.DailyKaranaInfo.class)));
        out.put("DailyPanchangResult", keys(FULL.of(Results.DailyPanchangResult.class)));
        out.put("DailySun", keys(FULL.of(Results.DailySun.class)));
        out.put("DailyMoon", keys(FULL.of(Results.DailyMoon.class)));
        out.put("DailyAngas", keys(FULL.of(Results.DailyAngas.class)));
        out.put("DailyCalendarLabels", keys(FULL.of(Results.DailyCalendarLabels.class)));
        out.put("MuhurtaWindows", keys(FULL.of(Results.MuhurtaWindows.class)));
        out.put("InauspiciousWindows", keys(FULL.of(Results.InauspiciousWindows.class)));
        out.put("DayPeriods", keys(FULL.of(Results.DayPeriods.class)));
        out.put("ResolvedTimezoneOffset", keys(LEAST.of(Results.ResolvedTimezone.class)));
        out.put("ResolvedTimezoneNamed", keys(FULL.of(Results.ResolvedTimezone.class)));
        out.put("InstantPanchangResult", keys(FULL.of(Results.InstantPanchangResult.class)));
        out.put("SunPosition", keys(FULL.of(Results.SunPosition.class)));
        out.put("MoonPosition", keys(FULL.of(Results.MoonPosition.class)));
        out.put("InstantAngas", keys(FULL.of(Results.InstantAngas.class)));
        out.put("CalendarLabels", keys(FULL.of(Results.CalendarLabels.class)));
        out.put("InstantInauspicious", keys(FULL.of(Results.InstantInauspicious.class)));
        out.put("DurMuhurtaPeriod", keys(FULL.of(Elements.DurMuhurtaPeriod.class)));
        out.put("PanchakaInfoInactive", keys(FULL.of(Elements.PanchakaInfo.Inactive.class)));
        out.put("PanchakaInfoActive", keys(FULL.of(Elements.PanchakaInfo.Active.class)));
        out.put("PlanetaryPositions", keys(FULL.of(Jyotish.PlanetaryPositions.class)));
        out.put("GrahaPosition", keys(FULL.of(Jyotish.GrahaPosition.class)));
        out.put("LagnaInfo", keys(FULL.of(Jyotish.LagnaInfo.class)));
        out.put("LagnaNakshatra", keys(FULL.of(Elements.NakshatraIndexInfo.class)));
        out.put("SripatiLagnaInfo", keys(FULL.of(Jyotish.SripatiLagnaInfo.class)));
        out.put("BhavaChart", keys(FULL.of(Jyotish.BhavaChart.class)));
        out.put("HouseInfo", keys(FULL.of(Jyotish.HouseInfo.class)));
        out.put("BirthChart", keys(FULL.of(Jyotish.BirthChart.class)));
        out.put("PlanetPlacement", keys(FULL.of(Jyotish.PlanetPlacement.class)));
        out.put("DivisionalChart", keys(FULL.of(Jyotish.DivisionalChart.class)));
        out.put("AshtakavargaResult", keys(FULL.of(Jyotish.AshtakavargaResult.class)));
        out.put("AshtakavargaResultWithoutReduced", keys(LEAST.of(Jyotish.AshtakavargaResult.class)));
        out.put("AshtakavargaReduced", keys(FULL.of(Jyotish.AshtakavargaReduced.class)));
        out.put("ArgalaPerBhava", keys(FULL.of(Jyotish.ArgalaPerBhava.class)));
        out.put("ArgalaPerBhavaWithoutTrikona", keys(LEAST.of(Jyotish.ArgalaPerBhava.class)));
        out.put("ArgalaTrikona", keys(FULL.of(Jyotish.ArgalaTrikona.class)));
        out.put("Arudha", keys(FULL.of(Jyotish.Arudha.class)));
        out.put("MangalDoshaInfo", keys(FULL.of(Jyotish.MangalDoshaInfo.class)));
        out.put("MangalReference", keys(FULL.of(Jyotish.MangalReference.class)));
        out.put("MangalCompatibility", keys(FULL.of(Jyotish.MangalCompatibility.class)));
        out.put("KaalSarpDoshaInfo", keys(FULL.of(Jyotish.KaalSarpDoshaInfo.class)));
        out.put("PitruDoshaInfo", keys(FULL.of(Jyotish.PitruDoshaInfo.class)));
        out.put("PlanetShadbala", keys(FULL.of(Jyotish.PlanetShadbala.class)));
        out.put("BhavaBalaResult", keys(FULL.of(Jyotish.BhavaBalaResult.class)));
        out.put("BhavaBalaPerHouse", keys(FULL.of(Jyotish.BhavaBalaPerHouse.class)));
        out.put("Yoga", keys(LEAST.of(Jyotish.Yoga.class)));
        out.put("YogaWithBhanga", keys(FULL.of(Jyotish.Yoga.class)));
        out.put("YogaBhanga", keys(FULL.of(Jyotish.YogaBhanga.class)));
        out.put("VimshottariDashaResult", keys(FULL.of(Jyotish.VimshottariDashaResult.class)));
        out.put("MahaDasha", keys(FULL.of(Jyotish.MahaDasha.class)));
        out.put("AntarDasha", keys(FULL.of(Jyotish.AntarDasha.class)));
        out.put("PratyantarDasha", keys(FULL.of(Jyotish.PratyantarDasha.class)));
        out.put("SadeSatiInfo", keys(FULL.of(Jyotish.SadeSatiInfo.class)));
        out.put("SadeSatiInfoInactive", keys(LEAST.of(Jyotish.SadeSatiInfo.class)));
        out.put("Upagrahas", keys(FULL.of(Jyotish.Upagrahas.class)));
        out.put("UpagrahaPosition", keys(FULL.of(Jyotish.UpagrahaPosition.class)));
        out.put("BhadraInfo", keys(FULL.of(Elements.BhadraInfo.class)));
        out.put("BhadraVasaSegment", keys(FULL.of(Elements.BhadraVasaSegment.class)));
        out.put("EclipseInfo", keys(FULL.of(Elements.EclipseInfo.class)));
        out.put("DailyEclipseInfo", keys(FULL.of(Elements.DailyEclipseInfo.class)));
        out.put("FestivalInfo", keys(FULL.of(Elements.FestivalInfo.class)));
        out.put("FestivalInfoWithoutDescription", keys(LEAST.of(Elements.FestivalInfo.class)));
        out.put("SpecialYogaInfo", keys(FULL.of(Elements.SpecialYogaInfo.class)));
        out.put("ChandraBalamInfo", keys(FULL.of(Jyotish.ChandraBalamInfo.class)));
        out.put("TarabalaInfo", keys(FULL.of(Jyotish.TarabalaInfo.class)));
        out.put("VarshaphalaChart", keys(FULL.of(Jyotish.VarshaphalaChart.class)));
        out.put("MunthaInfo", keys(FULL.of(Jyotish.MunthaInfo.class)));
        out.put("SahamPosition", keys(FULL.of(Jyotish.SahamPosition.class)));
        out.put("KpCuspalSubLords", keys(FULL.of(Jyotish.KpCuspalSubLords.class)));
        out.put("KpSubLordInfo", keys(FULL.of(Jyotish.KpSubLordInfo.class)));
        out.put("KpSignificators", keys(FULL.of(Jyotish.KpSignificators.class)));
        out.put("TithiPraveshaChart", keys(FULL.of(Jyotish.TithiPraveshaChart.class)));
        out.put("KpByPlanet", byMember(GrahaName.class, 9));
        out.put("KpByHouse", keys(byHouse()));
        out.put("Sahams", byMember(Jyotish.SahamName.class, 27));
        out.put("AshtakootResult", keys(FULL.of(Jyotish.AshtakootResult.class)));
        out.put("KootScore", keys(FULL.of(Jyotish.KootScore.class)));
        out.put("PathuPoruthamResult", keys(FULL.of(Jyotish.PathuPoruthamResult.class)));
        out.put("PoruthamScore", keys(LEAST.of(Jyotish.PoruthamScore.class)));
        out.put("PoruthamScoreWithVeto", keys(FULL.of(Jyotish.PoruthamScore.class)));
        out.put("YoginiDashaResult", keys(FULL.of(Jyotish.YoginiDashaResult.class)));
        out.put("YoginiMahaDasha", keys(FULL.of(Jyotish.YoginiMahaDasha.class)));
        out.put("YoginiAntarDasha", keys(FULL.of(Jyotish.YoginiAntarDasha.class)));
        out.put("CharaDashaResult", keys(FULL.of(Jyotish.CharaDashaResult.class)));
        out.put("CharaMahaDasha", keys(FULL.of(Jyotish.CharaMahaDasha.class)));
        out.put("NarayanDashaResult", keys(FULL.of(Jyotish.NarayanDashaResult.class)));
        out.put("NarayanMahaDasha", keys(FULL.of(Jyotish.NarayanMahaDasha.class)));
        out.put("UnlocalizedChoghadiyaInfo", keys(FULL.of(Unlocalized.UnlocalizedInfo.class)));
        out.put("PlanetsByGraha", byMember(GrahaName.class, 9));
        out.put("BhinnashtakaByGraha", byMember(GrahaName.class, 7));
        out.put("JaiminiKarakas", byMember(KarakaName.class, 7));
        out.put("Jaimini8Karakas", byMember(Karaka8Name.class, 8));
        out.put("ShadbalaResult", byMember(GrahaName.class, 7));
        return out;
    }

    @Test
    void keysComeInTheOrderOfTheTypeScript() {
        Golden golden = Golden.read("core/keyorder-golden.json");
        Map<String, List<String>> wanted = new LinkedHashMap<>();
        for (String part : List.of("unlocalized", "published")) {
            for (String name : golden.get(part).keys()) {
                wanted.put(name, golden.get(part).get(name).items().stream().map(Golden::str).toList());
            }
        }
        Map<String, List<String>> shapes = shapes();
        assertEquals(wanted.size(), shapes.size());
        shapes.forEach((name, keys) -> assertEquals(wanted.get(name), keys, name));
    }

    /** {@code export type Name = 'a' | 'b';}: the members, in order. */
    private static List<String> union(String source, String name) {
        Matcher declared = Pattern.compile("export type " + name + " =([^;]*);").matcher(source);
        assertTrue(declared.find(), "no " + name);
        List<String> out = new ArrayList<>();
        Matcher member = Pattern.compile("'([^']*)'").matcher(declared.group(1));
        while (member.find()) {
            out.add(member.group(1));
        }
        return out;
    }

    private static void check(String file, List<Class<? extends StringEnum>> types) throws IOException {
        String source = Files.readString(TestData.repoRoot().resolve("source/ts/src/types").resolve(file));
        for (Class<? extends StringEnum> type : types) {
            List<String> got = Arrays.stream(type.getEnumConstants()).map(StringEnum::value).toList();
            assertEquals(union(source, type.getSimpleName()), got, type.getSimpleName());
        }
    }

    @Test
    void enumsHaveTheMembersOfTheTypeScript() throws IOException {
        check("elements.ts", List.of(
            Elements.ChoghadiyaQuality.class, Elements.EclipseSubtype.class, Elements.PanchakaType.class));
        // The ports have one code more: what a caller who stops a long calculation gets.
        List<String> codes = new ArrayList<>(union(
            Files.readString(TestData.repoRoot().resolve("source/ts/src/types/errors.ts")), "PanchangErrorCode"));
        codes.add("CANCELLED");
        assertEquals(codes,
            Arrays.stream(PanchangException.PanchangErrorCode.values()).map(StringEnum::value).toList());
        check("jyotish.ts", List.of(
            GrahaName.class, Jyotish.DashaLord.class, Jyotish.Divisional.class, Jyotish.MangalDoshaSeverity.class,
            Jyotish.KaalSarpSubtype.class, Jyotish.YogaType.class, Jyotish.YogaName.class, KarakaName.class,
            Jyotish.SpecialLagnaKind.class));
        check("options.ts", List.of(
            Options.AyanamsaType.class, Options.Language.class, Options.MasaSystem.class, Options.HouseSystem.class,
            Options.FestivalRegion.class, Options.PanchangSection.class));
    }

    @Test
    void aMissingValueIsNullOrNoKeyAsTheTypeSays() {
        Results.DailyMoon moon =
            new Results.DailyMoon(null, Instant.EPOCH, null, "x", 1.5, new Elements.RashiInfo(0, "Mesha"));
        Elements.FestivalInfo festival =
            new Elements.FestivalInfo("k", "n", Elements.FestivalType.SMARTA_EKADASHI, null);
        assertEquals("[{\"rise\":null,\"set\":\"1970-01-01T00:00:00.000Z\",\"riseLocal\":null,\"setLocal\":\"x\","
            + "\"siderealLongitude\":1.5,\"rashi\":{\"index\":0,\"name\":\"Mesha\"}},"
            + "[{\"key\":\"k\",\"name\":\"n\",\"type\":\"smarta_ekadashi\"}],"
            + "{\"latitude\":0,\"longitude\":1e-7}]",
            JsonValues.compact(List.of(moon, List.of(festival), new GeoLocation(-0.0, 1e-7))));
    }
}

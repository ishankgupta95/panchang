package io.github.ishankgupta95.panchang.internal.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.core.Festivals.FestivalComputeContext;
import io.github.ishankgupta95.panchang.internal.core.Festivals.FestivalDateRule;
import io.github.ishankgupta95.panchang.internal.core.Festivals.JanmashtamiNishita;
import io.github.ishankgupta95.panchang.internal.core.Festivals.KalaSamples;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.Elements.UtcWindow;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.StringEnum;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The festival rules against their golden: every case is a context rebuilt from its label, as
 * {@code parity/goldens.src.ts} builds it.
 */
class FestivalsTest {
    private static <T extends StringEnum> T oneOf(T[] all, String text) {
        return Stream.of(all).filter(member -> member.value().equals(text)).findFirst().orElseThrow();
    }

    /** A number, or {@code x} for none. */
    private static Integer maybe(String text) {
        return text.equals("x") ? null : Integer.valueOf(text);
    }

    private static Map<FestivalDateRule, Integer> byRule(FestivalDateRule rule, Integer value) {
        return value == null ? Map.of() : Map.of(rule, value);
    }

    private static Map<FestivalDateRule, Integer> aparahna(String value) {
        return byRule(FestivalDateRule.APARAHNA, maybe(value));
    }

    private static Map<FestivalDateRule, Integer> chandrodaya(String value) {
        return byRule(FestivalDateRule.CHANDRODAYA, maybe(value));
    }

    private static FestivalComputeContext contextOf(String label) {
        String[] p = label.split("\\|", -1);
        // The day no rule of the grids matches: each kind sets what it is about.
        FestivalComputeContext c = new FestivalComputeContext();
        c.tithiIndex = 9;
        c.nakshatraIndex = 26;
        c.varaIndex = 3;
        c.solarMasaIndex = 11;
        c.chandraMasaIndex = 8;

        switch (p[0]) {
            case "N", "A" -> {
                c.isAdhika = p[0].equals("A");
                int a = Integer.parseInt(p[2]);
                int b = Integer.parseInt(p[3]);
                if (p[1].equals("sn")) {
                    c.solarMasaIndex = a;
                } else {
                    c.chandraMasaIndex = a;
                }
                switch (p[1]) {
                    case "mt" -> c.tithiIndex = b;
                    case "mv" -> c.varaIndex = b;
                    case "mn", "sn" -> c.nakshatraIndex = b;
                    default -> throw new IllegalArgumentException(label);
                }
            }
            case "range" -> {
                c.chandraMasaIndex = 4;
                c.varaIndex = 5;
                c.tithiIndex = Integer.parseInt(p[1]);
            }
            case "kala" -> {
                FestivalDateRule rule = oneOf(FestivalDateRule.values(), p[1]);
                c.chandraMasaIndex = 6;
                c.tithiIndex = Integer.parseInt(p[2]);
                c.tithiByRule = byRule(rule, maybe(p[2]));
                c.tithiByRuleStart = byRule(rule, maybe(p[3]));
                c.priorDayTithiByRule = byRule(rule, maybe(p[4]));
            }
            case "cf" -> {
                c.chandraMasaIndex = 6;
                c.tithiIndex = Integer.parseInt(p[1]);
                c.tithiByRule = chandrodaya(p[2]);
                c.priorDayTithiByRule = chandrodaya(p[3]);
            }
            case "af" -> {
                String[] d = p[1].split("-");
                c.chandraMasaIndex = 6;
                c.tithiByRuleStart = aparahna(d[0]);
                c.tithiByRule = aparahna(d[1]);
                c.priorDayTithiByRuleStart = aparahna(d[2]);
                c.priorDayTithiByRule = aparahna(d[3]);
            }
            case "jn" -> {
                int bits = Integer.parseInt(p[2]);
                c.chandraMasaIndex = 5;
                c.tithiIndex = p[1].equals("u") ? 22 : 21;
                c.janmashtamiNishita = new JanmashtamiNishita(
                    (bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, false);
            }
            case "ek" -> {
                c.tithiIndex = Integer.parseInt(p[1]);
                c.chandraMasaIndex = Integer.parseInt(p[2]);
                c.isAdhika = p[3].equals("A");
                switch (p[4]) {
                    case "none" -> {
                    }
                    case "ekadashiDashamiViddha" -> c.ekadashiDashamiViddha = true;
                    case "vaishnavaDwadashiToday" -> c.vaishnavaDwadashiToday = true;
                    case "ekadashiKshayaToday" -> c.ekadashiKshayaToday = true;
                    case "ekadashiGaunaToday" -> c.ekadashiGaunaToday = true;
                    case "ekadashiVriddhaDwadashiToday" -> c.ekadashiVriddhaDwadashiToday = true;
                    case "ekadashiVriddhaDwadashiTomorrow" -> c.ekadashiVriddhaDwadashiTomorrow = true;
                    case "ekadashiTrisprishaToday" -> c.ekadashiTrisprishaToday = true;
                    case "ekadashiTrisprishaYesterday" -> c.ekadashiTrisprishaYesterday = true;
                    case "ekadashiVriddhaFirstDay" -> c.ekadashiVriddhaFirstDay = true;
                    case "ekadashiVriddhaTrisprisha" -> c.ekadashiVriddhaTrisprisha = true;
                    default -> throw new IllegalArgumentException(label);
                }
            }
            case "sk" -> {
                c.region = oneOf(FestivalRegion.values(), p[1]);
                c.sankrantiRashi = maybe(p[2]);
                c.sunsetSankrantiRashi = c.sankrantiRashi;
            }
            case "skn" -> {
                c.region = oneOf(FestivalRegion.values(), p[1]);
                c.nextDaySankrantiRashi = maybe(p[2]);
            }
            case "rj" -> {
                c.region = oneOf(FestivalRegion.values(), p[1]);
                c.rajaParbaDay = p[2];
            }
            case "ny" -> {
                c.region = oneOf(FestivalRegion.values(), p[1]);
                c.vaisakhiToday = p[2].equals("vaisakhiToday");
                c.vishuToday = p[2].equals("vishuToday");
                c.pohelaBoishakhToday = p[2].equals("pohelaBoishakhToday");
            }
            case "kl" -> {
                c.chandraMasaIndex = 1;
                c.tithiIndex = 28;
                c.tithiByRuleStart = aparahna(p[1]);
                c.tithiByRule = aparahna(p[2]);
                c.priorDayTithiByRule = aparahna(p[3]);
                if (!p[4].equals("x")) {
                    c.nextDayTithiByRule = () -> new KalaSamples(Map.of(), aparahna(p[4]));
                }
            }
            case "nku" -> {
                c.chandraMasaIndex = Integer.parseInt(p[1]);
                c.tithiIndex = Integer.parseInt(p[2]);
                c.nakshatraIndex = Integer.parseInt(p[3]);
                c.priorDayNakshatraIndex = maybe(p[4]);
                if (!p[5].equals("x")) {
                    c.remainingPakshaSunriseNakshatras = () -> p[5].equals("has") ? Set.of(21, 0) : Set.of(0);
                }
            }
            case "mvs" -> {
                c.chandraMasaIndex = Integer.parseInt(p[1]);
                c.varaMasaIndex = maybe(p[2]);
                c.varaIndex = Integer.parseInt(p[3]);
            }
            case "sno" -> {
                c.solarMasaIndex = 4;
                c.nakshatraIndex = Integer.parseInt(p[1]);
                c.priorDayNakshatraIndex = maybe(p[2]);
                c.priorDaySolarMasaIndex = maybe(p[3]);
                c.nextDayNakshatraIndex = maybe(p[4]);
                if (!p[5].equals("x")) {
                    c.nakshatraLaterInSolarMonth = nakshatra -> p[5].equals("1");
                }
            }
            case "kt" -> {
                c.region = oneOf(FestivalRegion.values(), p[3]);
                c.nakshatraIndex = Integer.parseInt(p[4]);
                c.masikKarthigaiToday = p[1].equals("x") ? null : (Boolean) p[1].equals("1");
                if (!p[2].equals("x")) {
                    c.karthigaiDeepamToday = () -> p[2].equals("1");
                }
            }
            case "nkk" -> {
                c.chandraMasaIndex = Integer.parseInt(p[1]);
                c.tithiIndex = Integer.parseInt(p[2]);
                c.nakshatraByRuleStart = aparahna(p[3]);
                c.nakshatraByRule = aparahna(p[4]);
                if (!p[5].equals("x")) {
                    c.nextDayNakshatraByRule = () -> new KalaSamples(Map.of(), aparahna(p[5]));
                }
            }
            case "ks", "ksa" -> {
                c.isAdhika = p[0].equals("ksa");
                c.tithiIndex = c.isAdhika ? 29 : 20;
                c.chandraMasaIndex = Integer.parseInt(p[1]);
                c.kshayaTithiIndices = p[2].equals("x") ? Set.of()
                    : Arrays.stream(p[2].split("-")).map(Integer::valueOf).collect(Collectors.toSet());
                c.nextDayMasaIndex = maybe(p[3]);
                c.nextDayIsAdhika = p[3].equals("x") ? null : (Boolean) p[4].equals("A");
            }
            case "extra" -> extra(c, p[1]);
            default -> throw new IllegalArgumentException(label);
        }
        return c;
    }

    private static void extra(FestivalComputeContext c, String name) {
        switch (name) {
            case "krittika-in-day" -> {
                c.nakshatraIndex = 5;
                c.masikKarthigaiToday = true;
            }
            case "purnimanta-naming" -> {
                c.tithiIndex = 14;
                c.chandraMasaIndex = 7;
                c.amantaMasaName = "Kartika";
                c.purnimantaMasaName = "Margashirsha";
            }
            case "bhadra-notice" -> {
                Instant day = Instant.ofEpochMilli(JsDate.utc(2026, 7, 28));
                c.tithiIndex = 14;
                c.chandraMasaIndex = 4;
                c.tithiByRule = aparahna("14");
                c.bhadra = new UtcWindow(day.plusSeconds(3 * 3600), day.plusSeconds(9 * 3600 + 30 * 60));
                c.formatClock = instant -> instant.toString().substring(11, 16);
            }
            default -> throw new IllegalArgumentException(name);
        }
    }

    @Test
    void festivalRulesAreThoseOfTheTypescript() {
        Golden golden = Golden.read("core/festivals-golden.json");
        List<Golden> cases = golden.get("cases").items();
        assertEquals(golden.get("_meta").get("cases").whole(), cases.size());
        Set<String> keys = new HashSet<>();
        for (Golden c : cases) {
            String label = c.get("label").str();
            List<FestivalInfo> got = Festivals.computeFestivals(contextOf(label), key -> key, index -> "R" + index);
            List<Golden> want = c.get("festivals").items();
            assertEquals(want.size(), got.size(), label + ": " + got);
            for (int i = 0; i < got.size(); i++) {
                FestivalInfo f = got.get(i);
                assertEquals(want.get(i).get("key").str(), f.key(), label);
                assertEquals(want.get(i).get("type").str(), f.type().value(), label);
                assertEquals(want.get(i).get("description").value(), f.description(), label);
                keys.add(f.key());
            }
        }
        assertEquals(golden.get("_meta").get("distinctKeysEmitted").whole(), keys.size());
    }
}

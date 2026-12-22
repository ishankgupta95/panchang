package io.github.ishankgupta95.panchang.internal.jyotish;

import static io.github.ishankgupta95.panchang.types.Jyotish.GrahaName.JUPITER;
import static io.github.ishankgupta95.panchang.types.Jyotish.GrahaName.MARS;
import static io.github.ishankgupta95.panchang.types.Jyotish.GrahaName.MERCURY;
import static io.github.ishankgupta95.panchang.types.Jyotish.GrahaName.MOON;
import static io.github.ishankgupta95.panchang.types.Jyotish.GrahaName.SATURN;
import static io.github.ishankgupta95.panchang.types.Jyotish.GrahaName.SUN;
import static io.github.ishankgupta95.panchang.types.Jyotish.GrahaName.VENUS;

import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.Dignity;
import io.github.ishankgupta95.panchang.types.Jyotish.DivisionalChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Jyotish.YogaBhanga;
import io.github.ishankgupta95.panchang.types.Jyotish.YogaName;
import io.github.ishankgupta95.panchang.types.Jyotish.YogaType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Sources per rule group: Mahapurusha: BPHS Ch. 36, Phaladeepika Ch. 6; Lunar / Solar: BPHS Ch. 38, B.V. Raman <i>300
 * Important Combinations</i> §§4-7; Raja: BPHS Ch. 39, Sanjay Rath <i>Crux of Vedic Astrology</i> Ch. 9; Vipareeta
 * Raja: BPHS Ch. 41 (Harsha / Sarala / Vimala as one trio rule); Lakshmi / Dhana / Vasumati: BPHS Ch. 40, Raman
 * §§19-21; Vargottama: BPHS Ch. 14; Yogakaraka: BPHS Ch. 34; Neecha Bhanga: BPHS Ch. 36; Daridra: BPHS Ch. 41.
 */
final class YogasCatalog {
    private YogasCatalog() {
    }

    private static final Set<Integer> KENDRA_HOUSES = Set.of(1, 4, 7, 10);
    private static final Set<Integer> DUSTHANA_HOUSES = Set.of(6, 8, 12);

    private static final List<GrahaName> RASHI_LORDS = List.of(
        MARS, VENUS, MERCURY, MOON, SUN, MERCURY,
        VENUS, MARS, JUPITER, SATURN, SATURN, JUPITER);

    /**
     * 0-based, for Sun to Saturn; mirrors {@code Dignity.java}, duplicated to keep the catalog self-contained.
     */
    private static final int[] EXALTATION_RASHI = {0, 1, 9, 5, 3, 11, 6};

    /** BPHS Ch. 34: only these six lagnas have one planet lording both a kendra and a trikona. */
    private static final Map<Integer, GrahaName> YOGAKARAKA_BY_LAGNA = Map.of(
        1, SATURN,
        3, MARS,
        4, MARS,
        6, SATURN,
        9, VENUS,
        10, VENUS);

    private static final List<GrahaName> NATURAL_BENEFICS = List.of(JUPITER, VENUS, MERCURY, MOON);

    private static final List<GrahaName> VISIBLE_GRAHAS =
        List.of(SUN, MOON, MARS, MERCURY, JUPITER, VENUS, SATURN);

    /**
     * Every rashi index of the chart is in 0..11, and the maps have all nine grahas.
     *
     * @param navamsa Null when the caller gave none.
     */
    record YogaContext(
        BirthChart chart,
        Map<GrahaName, Dignity> dignity,
        Map<GrahaName, List<Integer>> aspects,
        DivisionalChart navamsa,
        Map<GrahaName, PlanetPlacement> planets,
        int lagnaRashi) {
        private PlanetPlacement planet(GrahaName graha) {
            return planets.get(graha);
        }

        private int rashi(GrahaName graha) {
            return planet(graha).rashi().index();
        }

        private int house(GrahaName graha) {
            return planet(graha).house();
        }

        private boolean aspects(GrahaName graha, int house) {
            return aspects.get(graha).contains(house);
        }

        /** {@code house} is 1-indexed; house 1 = lagna. */
        private GrahaName houseLord(int house) {
            return RASHI_LORDS.get((lagnaRashi + house - 1) % 12);
        }
    }

    /** @param bhanga Null for a rule without one. */
    record YogaMatch(List<String> reasons, YogaBhanga bhanga) {
    }

    /** @param evaluate Null when the yoga is not there. */
    record YogaRule(YogaName name, YogaType type, Function<YogaContext, YogaMatch> evaluate) {
    }

    /** Null without a reason. */
    private static YogaMatch found(List<String> reasons) {
        return reasons.isEmpty() ? null : new YogaMatch(List.copyOf(reasons), null);
    }

    private static YogaMatch because(String reason) {
        return new YogaMatch(List.of(reason), null);
    }

    /** {@code applies: false} means evaluated, did not fire. */
    private static YogaBhanga bhanga(List<String> reasons) {
        return new YogaBhanga(!reasons.isEmpty(), List.copyOf(reasons));
    }

    private static boolean isOwnOrExalted(Dignity d) {
        return d == Dignity.OWN || d == Dignity.MOOLATRIKONA || d == Dignity.EXALTED;
    }

    private static final List<String> HOUSE_ORDINAL = List.of(
        "", "1st", "2nd", "3rd", "4th", "5th", "6th",
        "7th", "8th", "9th", "10th", "11th", "12th");

    private static YogaRule mahapurushaRule(YogaName name, GrahaName planet) {
        return new YogaRule(name, YogaType.MAHAPURUSHA, ctx -> {
            PlanetPlacement p = ctx.planet(planet);
            Dignity dignity = ctx.dignity().get(planet);
            if (!isOwnOrExalted(dignity)) {
                return null;
            }
            if (!KENDRA_HOUSES.contains(p.house())) {
                return null;
            }
            return new YogaMatch(
                List.of(planet.value() + " " + dignity.value() + " in " + p.rashi().name()
                    + ", in kendra (house " + p.house() + ")"),
                mahapurushaBhanga(ctx, planet));
        });
    }

    /** Sun or Moon in the yoga-causing planet's rashi cancels it. */
    private static YogaBhanga mahapurushaBhanga(YogaContext ctx, GrahaName planet) {
        List<String> reasons = new ArrayList<>();
        for (GrahaName luminary : List.of(SUN, MOON)) {
            if (ctx.rashi(luminary) == ctx.rashi(planet)) {
                reasons.add(planet.value() + " conjunct " + luminary.value() + " in "
                    + ctx.planet(planet).rashi().name());
            }
        }
        return bhanga(reasons);
    }

    /** BPHS / Phaladeepika split between 10° and 12°; 10° matches {@code Shadbala.java}. */
    private static final int JUPITER_COMBUSTION_ARC_DEG = 10;

    private static YogaMatch gajakesari(YogaContext ctx) {
        PlanetPlacement jup = ctx.planet(JUPITER);
        int offset = Charts.houseFrom(ctx.rashi(MOON), ctx.rashi(JUPITER));
        if (!KENDRA_HOUSES.contains(offset)) {
            return null;
        }
        String desc = offset == 1 ? "1st (conjunct)" : HOUSE_ORDINAL.get(offset);

        List<String> bhangaReasons = new ArrayList<>();
        double angularDistance = Math.abs((jup.longitude() - ctx.planet(SUN).longitude() + 540) % 360 - 180);
        if (angularDistance <= JUPITER_COMBUSTION_ARC_DEG) {
            bhangaReasons.add("Jupiter combust (within " + JUPITER_COMBUSTION_ARC_DEG + "° of Sun)");
        }
        if (ctx.dignity().get(JUPITER) == Dignity.DEBILITATED) {
            bhangaReasons.add("Jupiter debilitated in " + jup.rashi().name());
        }

        return new YogaMatch(List.of("Jupiter in " + desc + " from Moon (kendra)"), bhanga(bhangaReasons));
    }

    /** The names of the visible grahas besides the Sun and Moon in that house from a graha. Empty for none. */
    private static String planetsAtOffsetFrom(YogaContext ctx, GrahaName from, int offset) {
        int fromRashi = ctx.rashi(from);
        List<String> out = new ArrayList<>();
        for (PlanetPlacement p : ctx.chart().planets()) {
            switch (p.planet()) {
                case SUN, MOON, RAHU, KETU -> { }
                default -> {
                    if (Charts.houseFrom(fromRashi, p.rashi().index()) == offset) {
                        out.add(p.planet().value());
                    }
                }
            }
        }
        return String.join(", ", out);
    }

    /** Sunapha and Anapha from the Moon, Veshi and Vasi from the Sun. */
    private static YogaRule besideRule(YogaName name, YogaType type, GrahaName from, int offset) {
        return new YogaRule(name, type, ctx -> {
            String planets = planetsAtOffsetFrom(ctx, from, offset);
            return planets.isEmpty() ? null
                : because(planets + " in " + HOUSE_ORDINAL.get(offset) + " from " + from.value());
        });
    }

    /** Durudhura from the Moon, Ubhayachari from the Sun. */
    private static YogaRule bothSidesRule(YogaName name, YogaType type, GrahaName from) {
        return new YogaRule(name, type, ctx -> {
            String second = planetsAtOffsetFrom(ctx, from, 2);
            String twelfth = planetsAtOffsetFrom(ctx, from, 12);
            if (second.isEmpty() || twelfth.isEmpty()) {
                return null;
            }
            return because(second + " in 2nd from " + from.value() + "; "
                + twelfth + " in 12th from " + from.value());
        });
    }

    private static YogaMatch kemadruma(YogaContext ctx) {
        boolean sunAdjacent = false;
        for (PlanetPlacement p : ctx.chart().planets()) {
            if (p.planet() == MOON || p.planet() == GrahaName.RAHU || p.planet() == GrahaName.KETU) {
                continue;
            }
            int off = Charts.houseFrom(ctx.rashi(MOON), p.rashi().index());
            if (off != 1 && off != 2 && off != 12) {
                continue;
            }
            if (p.planet() != SUN) {
                return null;
            }
            sunAdjacent = true;
        }
        return because(sunAdjacent
            ? "No planet but the Sun in 2nd, 12th, or conjunct with Moon (the Sun does not break Kemadruma)"
            : "No planet in 2nd, 12th, or conjunct with Moon (Moon isolated from visible grahas)");
    }

    private static YogaMatch budhaAditya(YogaContext ctx) {
        if (ctx.rashi(SUN) != ctx.rashi(MERCURY)) {
            return null;
        }
        return because("Sun and Mercury conjunct in " + ctx.planet(SUN).rashi().name());
    }

    /** The lords of the houses, each once, in the order of the houses. */
    private static List<GrahaName> distinctLords(YogaContext ctx, int... houses) {
        return IntStream.of(houses).mapToObj(ctx::houseLord).distinct().toList();
    }

    private static boolean inMutualAspect(YogaContext ctx, GrahaName a, GrahaName b) {
        return ctx.aspects(a, ctx.house(b)) && ctx.aspects(b, ctx.house(a));
    }

    private static YogaMatch rajaYoga(YogaContext ctx) {
        List<GrahaName> kendraLords = distinctLords(ctx, 1, 4, 7, 10);
        List<GrahaName> trikonaLords = distinctLords(ctx, 1, 5, 9);

        List<String> reasons = new ArrayList<>();
        Set<Set<GrahaName>> seenPairs = new HashSet<>();
        for (GrahaName k : kendraLords) {
            for (GrahaName t : trikonaLords) {
                if (k == t || !seenPairs.add(Set.of(k, t))) {
                    continue;
                }

                if (ctx.rashi(k) == ctx.rashi(t)) {
                    reasons.add("Kendra-lord " + k.value() + " conjunct trikona-lord " + t.value()
                        + " in " + ctx.planet(k).rashi().name());
                    continue;
                }
                if (inMutualAspect(ctx, k, t)) {
                    reasons.add(
                        "Kendra-lord " + k.value() + " and trikona-lord " + t.value() + " in mutual aspect");
                }
            }
        }
        return found(reasons);
    }

    private static YogaMatch dharmaKarmadhipati(YogaContext ctx) {
        GrahaName lord9 = ctx.houseLord(9);
        GrahaName lord10 = ctx.houseLord(10);
        if (lord9 == lord10) {
            return null;
        }
        if (ctx.rashi(lord9) == ctx.rashi(lord10)) {
            return because("9th lord " + lord9.value() + " conjunct 10th lord " + lord10.value()
                + " in " + ctx.planet(lord9).rashi().name());
        }
        if (inMutualAspect(ctx, lord9, lord10)) {
            return because(
                "9th lord " + lord9.value() + " and 10th lord " + lord10.value() + " in mutual aspect");
        }
        return null;
    }

    private static YogaMatch vipareetaRaja(YogaContext ctx) {
        List<GrahaName> distinct = distinctLords(ctx, 6, 8, 12);

        GrahaName first = distinct.get(0);
        if (!distinct.stream().allMatch(l -> ctx.rashi(l) == ctx.rashi(first))) {
            return null;
        }

        int housePos = ctx.house(first);
        if (!DUSTHANA_HOUSES.contains(housePos)) {
            return null;
        }

        String lords = distinct.stream().map(GrahaName::value).collect(Collectors.joining(", "));
        return because("6th/8th/12th lords (" + lords + ") conjunct in "
            + ctx.planet(first).rashi().name() + " (house " + housePos + ")");
    }

    private static YogaMatch lakshmiYoga(YogaContext ctx) {
        GrahaName lord9 = ctx.houseLord(9);
        Dignity dig9 = ctx.dignity().get(lord9);
        Dignity digV = ctx.dignity().get(VENUS);
        if (!isOwnOrExalted(dig9) || !isOwnOrExalted(digV)) {
            return null;
        }
        return because("9th lord " + lord9.value() + " " + dig9.value() + "; Venus " + digV.value());
    }

    private static YogaRule lordsConjunctRule(YogaName name, YogaType type, int h1, int h2) {
        return new YogaRule(name, type, ctx -> {
            GrahaName a = ctx.houseLord(h1);
            GrahaName b = ctx.houseLord(h2);
            if (a == b || ctx.rashi(a) != ctx.rashi(b)) {
                return null;
            }
            return because(HOUSE_ORDINAL.get(h1) + " lord " + a.value() + " conjunct "
                + HOUSE_ORDINAL.get(h2) + " lord " + b.value() + " in " + ctx.planet(a).rashi().name());
        });
    }

    /** 10, not 12: the 12th is a vyaya house (B.V. Raman, <i>300 Important Combinations</i> §21). */
    private static final Set<Integer> UPACHAYA_HOUSES = Set.of(3, 6, 10, 11);

    private static YogaMatch vasumatiYoga(YogaContext ctx) {
        List<String> placed = new ArrayList<>();
        for (GrahaName g : NATURAL_BENEFICS) {
            int house = ctx.house(g);
            if (!UPACHAYA_HOUSES.contains(house)) {
                return null;
            }
            placed.add(g.value() + " (house " + house + ")");
        }
        return because("All natural benefics in upachayas from lagna: " + String.join(", ", placed));
    }

    private static YogaMatch vargottama(YogaContext ctx) {
        if (ctx.navamsa() == null) {
            return null;
        }
        List<String> reasons = new ArrayList<>();
        for (PlanetPlacement p : ctx.chart().planets()) {
            for (PlanetPlacement d9 : ctx.navamsa().planets()) {
                if (d9.planet() != p.planet()) {
                    continue;
                }
                if (d9.rashi().index() == p.rashi().index()) {
                    reasons.add(p.planet().value() + " in " + p.rashi().name() + " in both D1 and D9");
                }
                break;
            }
        }
        return found(reasons);
    }

    private static YogaMatch yogakaraka(YogaContext ctx) {
        GrahaName planet = YOGAKARAKA_BY_LAGNA.get(ctx.lagnaRashi());
        if (planet == null) {
            return null;
        }
        PlanetPlacement p = ctx.planet(planet);
        return because(planet.value() + " is Yogakaraka for " + ctx.chart().lagna().rashi().name()
            + " lagna (in " + p.rashi().name() + ", house " + p.house() + ")");
    }

    /** Where the planet stands if that is a kendra, from the lagna or else from the Moon; null otherwise. */
    private static String kendraFromLagnaOrMoon(YogaContext ctx, GrahaName planet) {
        int house = ctx.house(planet);
        if (KENDRA_HOUSES.contains(house)) {
            return "in kendra from Lagna (house " + house + ")";
        }
        int moonHouse = Charts.houseFrom(ctx.rashi(MOON), ctx.rashi(planet));
        return KENDRA_HOUSES.contains(moonHouse)
            ? "in kendra from Moon (" + HOUSE_ORDINAL.get(moonHouse) + " from Moon)"
            : null;
    }

    private static YogaMatch neechaBhanga(YogaContext ctx) {
        List<String> reasons = new ArrayList<>();

        for (GrahaName g : VISIBLE_GRAHAS) {
            if (ctx.dignity().get(g) != Dignity.DEBILITATED) {
                continue;
            }
            PlanetPlacement p = ctx.planet(g);
            String start = g.value() + " debilitated in " + p.rashi().name() + "; ";

            GrahaName dispositor = RASHI_LORDS.get(p.rashi().index());
            if (dispositor != g) {
                String place = kendraFromLagnaOrMoon(ctx, dispositor);
                if (place != null) {
                    reasons.add(start + "dispositor " + dispositor.value() + " " + place);
                }
            }

            GrahaName exLord = RASHI_LORDS.get(EXALTATION_RASHI[g.ordinal()]);
            if (exLord != g) {
                String place = kendraFromLagnaOrMoon(ctx, exLord);
                if (place != null) {
                    reasons.add(start + "lord of exaltation rashi " + exLord.value() + " " + place);
                }
            }

            for (GrahaName other : VISIBLE_GRAHAS) {
                if (other == g || ctx.dignity().get(other) != Dignity.EXALTED) {
                    continue;
                }
                int off = Charts.houseFrom(p.house(), ctx.house(other));
                if (KENDRA_HOUSES.contains(off)) {
                    reasons.add(start + "exalted " + other.value() + " in " + HOUSE_ORDINAL.get(off)
                        + " from " + g.value() + " (kendra)");
                }
            }

            if (dispositor != g && ctx.aspects(dispositor, p.house())) {
                reasons.add(start + "dispositor " + dispositor.value() + " aspects " + g.value());
            }
        }

        return found(reasons);
    }

    private static YogaMatch daridraYoga(YogaContext ctx) {
        List<String> reasons = new ArrayList<>();
        GrahaName lord11 = ctx.houseLord(11);
        if (ctx.house(lord11) == 12) {
            reasons.add("11th lord " + lord11.value() + " in 12th house");
        }
        GrahaName lord2 = ctx.houseLord(2);
        int house2 = ctx.house(lord2);
        if (DUSTHANA_HOUSES.contains(house2)) {
            reasons.add("2nd lord " + lord2.value() + " in dusthana (house " + house2 + ")");
        }
        return found(reasons);
    }

    /** Catalog order is the order of the yogas returned by {@code computeYogas}. */
    static final List<YogaRule> YOGA_CATALOG = List.of(
        mahapurushaRule(YogaName.RUCHAKA, MARS),
        mahapurushaRule(YogaName.BHADRA, MERCURY),
        mahapurushaRule(YogaName.HAMSA, JUPITER),
        mahapurushaRule(YogaName.MALAVYA, VENUS),
        mahapurushaRule(YogaName.SASHA, SATURN),
        new YogaRule(YogaName.GAJAKESARI, YogaType.LUNAR, YogasCatalog::gajakesari),
        besideRule(YogaName.SUNAPHA, YogaType.LUNAR, MOON, 2),
        besideRule(YogaName.ANAPHA, YogaType.LUNAR, MOON, 12),
        bothSidesRule(YogaName.DURUDHURA, YogaType.LUNAR, MOON),
        new YogaRule(YogaName.KEMADRUMA, YogaType.LUNAR, YogasCatalog::kemadruma),
        new YogaRule(YogaName.BUDHA_ADITYA, YogaType.SOLAR, YogasCatalog::budhaAditya),
        besideRule(YogaName.VESHI, YogaType.SOLAR, SUN, 2),
        besideRule(YogaName.VASI, YogaType.SOLAR, SUN, 12),
        bothSidesRule(YogaName.UBHAYACHARI, YogaType.SOLAR, SUN),
        new YogaRule(YogaName.RAJA_YOGA, YogaType.RAJA, YogasCatalog::rajaYoga),
        new YogaRule(YogaName.DHARMA_KARMADHIPATI, YogaType.RAJA, YogasCatalog::dharmaKarmadhipati),
        new YogaRule(YogaName.VIPAREETA_RAJA_YOGA, YogaType.RAJA, YogasCatalog::vipareetaRaja),
        new YogaRule(YogaName.LAKSHMI_YOGA, YogaType.RAJA, YogasCatalog::lakshmiYoga),
        lordsConjunctRule(YogaName.DHANA_YOGA_2_TO_11, YogaType.DHANA, 2, 11),
        lordsConjunctRule(YogaName.DHANA_YOGA_5_TO_9, YogaType.DHANA, 5, 9),
        new YogaRule(YogaName.VASUMATI_YOGA, YogaType.DHANA, YogasCatalog::vasumatiYoga),
        new YogaRule(YogaName.VARGOTTAMA, YogaType.SPECIAL, YogasCatalog::vargottama),
        new YogaRule(YogaName.YOGAKARAKA, YogaType.SPECIAL, YogasCatalog::yogakaraka),
        new YogaRule(YogaName.NEECHA_BHANGA, YogaType.CANCELLATION, YogasCatalog::neechaBhanga),
        new YogaRule(YogaName.DARIDRA_YOGA, YogaType.NEGATIVE, YogasCatalog::daridraYoga));
}

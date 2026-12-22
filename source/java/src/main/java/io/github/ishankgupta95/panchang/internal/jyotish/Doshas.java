package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.KaalSarpDoshaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.KaalSarpSubtype;
import io.github.ishankgupta95.panchang.types.Jyotish.MangalCompatibility;
import io.github.ishankgupta95.panchang.types.Jyotish.MangalDoshaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.MangalDoshaSeverity;
import io.github.ishankgupta95.panchang.types.Jyotish.MangalReference;
import io.github.ishankgupta95.panchang.types.Jyotish.PitruDoshaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayList;
import java.util.List;

public final class Doshas {
    private Doshas() {
    }

    private static final List<GrahaName> GRAHAS = List.of(GrahaName.values());

    private static MangalReference mangalReference(int refRashi, int marsRashi) {
        int house = Charts.houseFrom(refRashi, marsRashi);
        boolean afflicted = switch (house) {
            case 1, 2, 4, 7, 8, 12 -> true;
            default -> false;
        };
        return new MangalReference(afflicted, house);
    }

    /**
     * Mangal Dosha (Manglik) status: Mars in house 1, 2, 4, 7, 8 or 12 from the lagna, the Moon or Venus, less the
     * classical cancellations. {@code INVALID_INPUT} when the chart lacks one of the grahas it reads.
     */
    public static MangalDoshaInfo computeMangalDosha(BirthChart chart) {
        PlanetPlacement mars = Charts.placed(chart, GrahaName.MARS);
        PlanetPlacement moon = Charts.placed(chart, GrahaName.MOON);
        PlanetPlacement venus = Charts.placed(chart, GrahaName.VENUS);
        PlanetPlacement jupiter = Charts.placed(chart, GrahaName.JUPITER);

        int marsRashi = mars.rashi().index();
        MangalReference fromLagna = mangalReference(chart.lagna().rashi().index(), marsRashi);
        MangalReference fromMoon = mangalReference(moon.rashi().index(), marsRashi);
        MangalReference fromVenus = mangalReference(venus.rashi().index(), marsRashi);

        int flaggedCount =
            (fromLagna.afflicted() ? 1 : 0) + (fromMoon.afflicted() ? 1 : 0) + (fromVenus.afflicted() ? 1 : 0);
        MangalDoshaSeverity severity = switch (flaggedCount) {
            case 0 -> MangalDoshaSeverity.NONE;
            case 3 -> MangalDoshaSeverity.PURNA;
            default -> MangalDoshaSeverity.ANSHIK;
        };

        List<String> cancellations = new ArrayList<>();
        if (flaggedCount > 0) {
            switch (marsRashi) {
                case 0 -> cancellations.add("Mars in own sign Aries");
                case 7 -> cancellations.add("Mars in own sign Scorpio");
                case 9 -> cancellations.add("Mars exalted in Capricorn");
                default -> { }
            }

            for (PlanetPlacement other : List.of(jupiter, moon, venus)) {
                if (mars.house() == other.house()) {
                    cancellations.add("Mars conjunct " + other.planet().value() + " in house " + mars.house());
                }
            }

            int marsFromJupiter = Charts.houseFrom(jupiter.rashi().index(), marsRashi);
            if (marsFromJupiter == 5 || marsFromJupiter == 7 || marsFromJupiter == 9) {
                cancellations.add("Mars aspected by Jupiter (" + marsFromJupiter + "th aspect)");
            }
        }

        // One cancellation is enough.
        boolean afflicted = flaggedCount > 0 && cancellations.isEmpty();
        return new MangalDoshaInfo(
            afflicted, severity, fromLagna, fromMoon, fromVenus, List.copyOf(cancellations));
    }

    /**
     * Mangal Dosha for a couple: two Manglik natives cancel each other, so only a Manglik matched with a non-Manglik
     * carries the dosha. {@code INVALID_INPUT} as in {@link #computeMangalDosha}.
     */
    public static MangalCompatibility computeMangalCompatibility(BirthChart boyChart, BirthChart girlChart) {
        MangalDoshaInfo boy = computeMangalDosha(boyChart);
        MangalDoshaInfo girl = computeMangalDosha(girlChart);

        if (boy.afflicted() && girl.afflicted()) {
            return new MangalCompatibility(boy, girl, false, List.of("both natives Manglik, mutual cancellation"),
                "both natives Manglik (" + boy.severity().value() + " / " + girl.severity().value()
                    + "), mutually cancelled");
        }
        if (boy.afflicted() || girl.afflicted()) {
            String which = boy.afflicted() ? "boy" : "girl";
            MangalDoshaSeverity severity = boy.afflicted() ? boy.severity() : girl.severity();
            return new MangalCompatibility(boy, girl, true, List.of(),
                "only the " + which + " is Manglik (" + severity.value() + "), dosha stands");
        }
        return new MangalCompatibility(boy, girl, false, List.of(), "neither native is Manglik");
    }

    /** In the order of Rahu's house. */
    private static final List<KaalSarpSubtype> KAAL_SARP_BY_RAHU_HOUSE = List.of(KaalSarpSubtype.values());

    /**
     * Kaal Sarp Dosha: all seven visible grahas inside one 180 deg arc bounded by Rahu and Ketu, either direction;
     * {@code partial} (exactly one graha outside) is informational and sets neither {@code afflicted} nor
     * {@code subtype}. {@code INVALID_INPUT} when the chart lacks a node, or Rahu's house has no subtype.
     */
    public static KaalSarpDoshaInfo computeKaalSarp(BirthChart chart) {
        PlanetPlacement rahu = Charts.placed(chart, GrahaName.RAHU);
        PlanetPlacement ketu = Charts.placed(chart, GrahaName.KETU);

        int total = 0;
        int inForward = 0;
        int inBackward = 0;
        for (PlanetPlacement p : chart.planets()) {
            if (p.planet() == GrahaName.RAHU || p.planet() == GrahaName.KETU) {
                continue;
            }
            total++;
            double d = ((p.longitude() - rahu.longitude()) % 360 + 360) % 360;
            if (d > 0 && d < 180) {
                inForward++;
            } else if (d > 180 && d < 360) {
                inBackward++;
            }
        }

        boolean afflicted = inForward == total || inBackward == total;
        boolean partial = !afflicted && (inForward == total - 1 || inBackward == total - 1);

        int house = rahu.house();
        if (afflicted && (house < 1 || house > 12)) {
            throw new PanchangException(
                "Rahu's house must be in [1, 12], got " + house, PanchangErrorCode.INVALID_INPUT);
        }
        return new KaalSarpDoshaInfo(
            afflicted, afflicted ? KAAL_SARP_BY_RAHU_HOUSE.get(house - 1) : null, partial, house, ketu.house());
    }

    /** The lord of a rashi as a graha. {@code RASHI_LORD} counts them in the order of {@link GrahaName}. */
    static GrahaName rashiLordName(int rashi) {
        if (rashi < 0 || rashi >= 12) {
            throw new PanchangException(
                "rashi index must be integer in [0, 11], got " + rashi, PanchangErrorCode.INVALID_INPUT);
        }
        return GRAHAS.get(MatchingTables.RASHI_LORD[rashi]);
    }

    /**
     * Pitru Dosha, on the pandit-consensus subset of triggers. {@code INVALID_INPUT} when the chart lacks a graha it
     * reads or the 9th house.
     */
    public static PitruDoshaInfo computePitruDosha(BirthChart chart) {
        PlanetPlacement sun = Charts.placed(chart, GrahaName.SUN);
        PlanetPlacement rahu = Charts.placed(chart, GrahaName.RAHU);
        PlanetPlacement saturn = Charts.placed(chart, GrahaName.SATURN);

        if (chart.bhava().houses().size() < 9) {
            throw new PanchangException("the chart has no 9th house", PanchangErrorCode.INVALID_INPUT);
        }
        GrahaName ninthLordName = rashiLordName(chart.bhava().houses().get(8).rashi().index());
        PlanetPlacement ninthLord = Charts.placed(chart, ninthLordName);

        List<String> reasons = new ArrayList<>();

        if (sun.house() == rahu.house()) {
            reasons.add("Sun + Rahu conjunction in house " + sun.house());
        }
        if (sun.house() == saturn.house()) {
            reasons.add("Sun + Saturn conjunction in house " + sun.house());
        }
        if (rahu.house() == 9) {
            reasons.add("Rahu in the 9th house");
        }
        if (ninthLordName != GrahaName.SUN && ninthLord.house() == rahu.house()) {
            reasons.add("9th-lord " + ninthLordName.value() + " conjunct Rahu in house " + ninthLord.house());
        }

        return new PitruDoshaInfo(!reasons.isEmpty(), List.copyOf(reasons));
    }
}

package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BhavaBalaPerHouse;
import io.github.ishankgupta95.panchang.types.Jyotish.BhavaBalaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.Divisional;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetShadbala;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Shadbala {
    private Shadbala() {
    }

    /** The seven visible grahas are the first of {@link GrahaName}, and the tables below are in that order. */
    private static final List<GrahaName> VISIBLE = List.of(GrahaName.values()).subList(0, 7);

    /**
     * Shadbala: six-fold strength of the seven visible grahas, in Virupas (60 V = 1 Rupa), per BPHS Ch. 27.
     * {@code NO_SUNRISE} or {@code NO_SUNSET} where the Sun does not rise or set.
     */
    public static Map<GrahaName, PlanetShadbala> computeShadbala(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        NatalBasis basis = NatalBasis.computeNatalBasis(ephemeris, birthDate, location, options);
        return shadbalaForChart(ephemeris, Charts.rashiChartFromBasis(ephemeris, basis, options), basis);
    }

    private static boolean isNode(GrahaName graha) {
        return graha == GrahaName.RAHU || graha == GrahaName.KETU;
    }

    /** {@code chart} is the rashi chart of {@code basis}. */
    static Map<GrahaName, PlanetShadbala> shadbalaForChart(
        Ephemeris ephemeris, BirthChart chart, NatalBasis basis) {
        long birthDate = basis.birthDate();
        GeoLocation location = basis.location();
        long sunrise = Lagna.findSunriseBefore(ephemeris, birthDate, location);
        long sunset = Sunrise.computeSunset(ephemeris, sunrise, location, Sunrise.DEFAULT_LIMIT_DAYS);
        // Keeps NO_SUNRISE for a night that does not end.
        Sunrise.computeSunrise(ephemeris, sunset, location, Sunrise.DEFAULT_LIMIT_DAYS);

        double sunLon = chart.byPlanet().get(GrahaName.SUN).longitude();
        double moonLon = chart.byPlanet().get(GrahaName.MOON).longitude();

        Map<GrahaName, PlanetShadbala> out = new EnumMap<>(GrahaName.class);
        for (GrahaName g : VISIBLE) {
            PlanetPlacement placement = chart.byPlanet().get(g);
            double sthana = sthanaBala(g, placement);
            double dig = digBala(g, placement.longitude(), chart.lagna().siderealLongitude());
            double kala = nathonathaBala(g, birthDate, sunrise, sunset) + pakshaBala(g, sunLon, moonLon);
            double chesta = chestaBala(g, placement, sunLon);
            double naisargika = NAISARGIKA[g.ordinal()];
            double drik = drikBala(g, chart);
            double total = sthana + dig + kala + chesta + naisargika + Math.max(0, drik);
            out.put(g, new PlanetShadbala(sthana, dig, kala, chesta, naisargika, drik, total));
        }
        return Collections.unmodifiableMap(out);
    }

    /** Exact exaltation longitudes (deg from 0° Aries) per BPHS Ch. 3. */
    private static final double[] UCHCHA_DEG = {10, 33, 298, 165, 95, 357, 200};

    private static double sthanaBala(GrahaName graha, PlanetPlacement placement) {
        double uchcha = uchchaBala(graha, placement.longitude());
        double saptavargaja = saptavargajaBala(graha, placement);
        int d9Rashi = Divisionals.vargaRashi(Divisional.D9, placement.longitude());
        double ojhaYugma = ojhaYugmaBala(graha, placement.rashi().index(), d9Rashi);
        double drekkana = drekkanaBala(graha, placement.degreeInRashi());
        return uchcha + saptavargaja + ojhaYugma + drekkana;
    }

    /** 60 V at a longitude, falling to 0 opposite it. */
    private static double nearness(double lon, double to) {
        double arc = Math.abs((lon - to + 540) % 360 - 180);
        return ((180 - arc) / 180) * 60;
    }

    private static double uchchaBala(GrahaName graha, double siderealLon) {
        return nearness(siderealLon, UCHCHA_DEG[graha.ordinal()]);
    }

    /**
     * Dignity → Virupas, BPHS Ch. 27 v17; {@code computeDignity} collapses great-friend and great-enemy into friend and
     * enemy, so those take the lower bound.
     */
    private static double saptVirupas(GrahaName graha, int rashi) {
        return switch (Dignity.computeDignity(graha, rashi)) {
            case EXALTED, MOOLATRIKONA -> 45;
            case OWN -> 30;
            case FRIEND -> 15;
            case NEUTRAL -> 7.5;
            case ENEMY -> 3.75;
            case DEBILITATED -> 1.875;
        };
    }

    /** The vargas besides D1. */
    private static final List<Divisional> SAPT_VARGAS = List.of(
        Divisional.D2, Divisional.D3, Divisional.D7, Divisional.D9, Divisional.D12, Divisional.D30);

    private static double saptavargajaBala(GrahaName graha, PlanetPlacement placement) {
        double total = saptVirupas(graha, placement.rashi().index());
        for (Divisional varga : SAPT_VARGAS) {
            total += saptVirupas(graha, Divisionals.vargaRashi(varga, placement.longitude()));
        }
        return total;
    }

    /** NOT the Drekkana gender triple: only Moon and Venus gain in even signs (BPHS Ch. 27 v18-19). */
    static double ojhaYugmaBala(GrahaName graha, int d1Rashi, int d9Rashi) {
        boolean gainsInOdd = graha != GrahaName.MOON && graha != GrahaName.VENUS;
        boolean d1Odd = d1Rashi % 2 == 0; // Aries (0) is the 1st sign
        boolean d9Odd = d9Rashi % 2 == 0;
        return (d1Odd == gainsInOdd ? 15 : 0) + (d9Odd == gainsInOdd ? 15 : 0);
    }

    /** BPHS Ch. 27 v20: Male → 1st decanate, Eunuch → 2nd, Female → 3rd. */
    private static double drekkanaBala(GrahaName graha, double degreeInRashi) {
        int group = switch (graha) {
            case MERCURY, SATURN -> 1;
            case MOON, VENUS -> 2;
            default -> 0;
        };
        double decanate = Math.floor(degreeInRashi / 10);
        return decanate == group ? 15 : 0;
    }

    /** Strong directional house per graha, BPHS Ch. 27: 1 = east, 4 = north, 7 = west, 10 = south. */
    private static final int[] DIG_HOUSE = {10, 4, 10, 1, 1, 4, 7};

    private static double digBala(GrahaName graha, double planetLon, double lagnaLon) {
        int lagnaRashi = (int) Math.floor(lagnaLon / 30);
        int dirRashi = (lagnaRashi + DIG_HOUSE[graha.ordinal()] - 1) % 12;
        return nearness(planetLon, dirRashi * 30);
    }

    private static boolean isBenefic(GrahaName graha) {
        return switch (graha) {
            case MOON, MERCURY, JUPITER, VENUS -> true;
            default -> false;
        };
    }

    private static final double HOUR_MS = 3_600_000;

    /**
     * BPHS Ch. 27 v8-9: Divabala = 2 x Unnata, 5 V per hour from 0 at apparent midnight to 60 at apparent noon, taken
     * by the day-strong grahas; the night-strong take 60 minus it. Apparent noon is the midpoint of sunrise and sunset,
     * half a millisecond included, and apparent midnight 12 h after it, so the curve is continuous at sunset and steps
     * by a few hundredths of a V at sunrise, where the frame moves to the next day's noon.
     */
    private static double nathonathaBala(GrahaName graha, long birthDate, long sunrise, long sunset) {
        if (graha == GrahaName.MERCURY) {
            return 60;
        }
        double t = birthDate;
        double noon = (double) (sunrise + sunset) / 2;
        double divabala = birthDate >= sunrise && birthDate < sunset
            ? 60 - (Math.abs(t - noon) / HOUR_MS) * 5
            : (Math.abs(t - (noon + 12 * HOUR_MS)) / HOUR_MS) * 5;
        double clamped = Math.min(60, Math.max(0, divabala));
        return switch (graha) {
            case SUN, JUPITER, VENUS -> clamped;
            default -> 60 - clamped;
        };
    }

    /** The classical doubling of the Moon's own Paksha is dropped, to keep the 60 V scale. */
    private static double pakshaBala(GrahaName graha, double sunLon, double moonLon) {
        double sepFromSun = Angle.normalize360(moonLon - sunLon);
        double arc = sepFromSun > 180 ? 360 - sepFromSun : sepFromSun;
        double beneficBala = (arc / 180) * 60;
        return isBenefic(graha) ? beneficBala : 60 - beneficBala;
    }

    /**
     * The classical 8-fold vakra split reduced to three buckets; Sun's and Moon's Chesta is tied to Ayana and Paksha,
     * so they take fixed values.
     */
    private static double chestaBala(GrahaName graha, PlanetPlacement placement, double sunLon) {
        if (graha == GrahaName.SUN || graha == GrahaName.MOON) {
            return 30;
        }
        if (placement.isRetrograde()) {
            return 60;
        }
        double angularDistance = Math.abs((placement.longitude() - sunLon + 540) % 360 - 180);
        return angularDistance <= 10 ? 15 : 30;
    }

    /**
     * BPHS natural strengths in Virupas: 60·k/7 for k = 7..1 down the rank order Sun, Moon, Venus, Jupiter, Mercury,
     * Mars, Saturn.
     */
    private static final double[] NAISARGIKA = {60.00, 51.43, 17.14, 25.71, 34.29, 42.86, 8.57};

    /** The part of a full drishti that a graha has on the {@code house}th from it, both ends counted. */
    private static double drishtiWeight(GrahaName aspector, int house) {
        if (isNode(aspector)) {
            return 0;
        }
        if (house == 7) {
            return 1;
        }
        return switch (aspector) {
            case MARS -> house == 4 || house == 8 ? 0.5 : 0;
            case JUPITER -> house == 5 || house == 9 ? 0.75 : 0;
            case SATURN -> house == 3 || house == 10 ? 0.25 : 0;
            default -> 0;
        };
    }

    /**
     * The drishti of all grahas on a house, in Virupas: a benefic adds, a malefic takes away. One in the house itself
     * has none on it, nor have Rahu and Ketu.
     */
    private static double netDrishti(BirthChart chart, int house) {
        double net = 0;
        for (PlanetPlacement aspector : chart.planets()) {
            double weight = drishtiWeight(aspector.planet(), Charts.houseFrom(aspector.house(), house));
            int sign = isBenefic(aspector.planet()) ? 1 : -1;
            net += sign * weight * 60;
        }
        return net;
    }

    private static double drikBala(GrahaName graha, BirthChart chart) {
        return netDrishti(chart, chart.byPlanet().get(graha).house());
    }

    /**
     * Not the canonical BPHS Ch. 27 table: cardinal bhavas 1/4/7/10 anchor at 60/0/15/30 V and the rest interpolate,
     * per Sanjay Rath, <i>Crux of Vedic Astrology</i> Ch. 6.
     */
    static final List<Double> BHAVA_DIK_VALUES =
        List.of(60.0, 40.0, 20.0, 0.0, 5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0);

    /**
     * Bhava Bala, the per-house strength in Virupas, BPHS Ch. 27: Bhavadhipati + Bhava Dik + Bhava Drik + Bhavasthana.
     * Errors as in {@link #computeShadbala}.
     */
    public static BhavaBalaResult computeBhavaBala(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        NatalBasis basis = NatalBasis.computeNatalBasis(ephemeris, birthDate, location, options);
        BirthChart chart = Charts.rashiChartFromBasis(ephemeris, basis, options);
        Map<GrahaName, PlanetShadbala> shadbala = shadbalaForChart(ephemeris, chart, basis);

        List<BhavaBalaPerHouse> houses = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            int bhavaNumber = i + 1;
            GrahaName lord = Doshas.rashiLordName(chart.bhava().houses().get(i).rashi().index());
            double bhavadhipati = shadbala.get(lord).total();

            double dik = BHAVA_DIK_VALUES.get(i);

            double drik = Math.max(0, netDrishti(chart, bhavaNumber));

            double sthana = 0;
            for (PlanetPlacement p : chart.planets()) {
                if (isNode(p.planet()) || p.house() != bhavaNumber) {
                    continue;
                }
                int sign = isBenefic(p.planet()) ? 1 : -1;
                sthana += sign * NAISARGIKA[p.planet().ordinal()];
            }

            double total = bhavadhipati + dik + drik + sthana;
            houses.add(new BhavaBalaPerHouse(bhavadhipati, dik, drik, sthana, total));
        }

        return new BhavaBalaResult(List.copyOf(houses));
    }
}

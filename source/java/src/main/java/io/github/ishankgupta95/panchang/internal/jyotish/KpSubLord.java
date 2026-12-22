package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BhavaChart;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.DashaLord;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.KpCuspalSubLords;
import io.github.ishankgupta95.panchang.types.Jyotish.KpSignificators;
import io.github.ishankgupta95.panchang.types.Jyotish.KpSubLordInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class KpSubLord {
    private KpSubLord() {
    }

    private static GrahaName dashaLordToGraha(DashaLord lord) {
        return switch (lord) {
            case KETU -> GrahaName.KETU;
            case VENUS -> GrahaName.VENUS;
            case SUN -> GrahaName.SUN;
            case MOON -> GrahaName.MOON;
            case MARS -> GrahaName.MARS;
            case RAHU -> GrahaName.RAHU;
            case JUPITER -> GrahaName.JUPITER;
            case SATURN -> GrahaName.SATURN;
            case MERCURY -> GrahaName.MERCURY;
        };
    }

    static double subWidth(DashaLord lord) {
        return (Dasha.DASHA_YEARS.get(lord.ordinal()) / 120) * Constants.NAKSHATRA_SPAN;
    }

    private static DashaLord subLordAtOffset(double degInNak, DashaLord starLord) {
        int starLordIdx = starLord.ordinal();
        double cum = 0;
        for (int i = 0; i < 9; i++) {
            DashaLord lord = Dasha.DASHA_ORDER.get((starLordIdx + i) % 9);
            cum += subWidth(lord);
            if (degInNak < cum) {
                return lord;
            }
        }
        return Dasha.DASHA_ORDER.get((starLordIdx + 8) % 9);
    }

    /**
     * KP-Paddhati sub-lord of a sidereal longitude: the nakshatra split into 9 sub-portions proportional to the
     * Vimshottari dasha years, starting from the nakshatra's own lord. A non-finite longitude has no KP reading and
     * gives {@code INVALID_INPUT}, where the TypeScript gives a result without lords.
     */
    public static KpSubLordInfo computeKpSubLord(double siderealLongitude) {
        if (!Double.isFinite(siderealLongitude)) {
            throw new PanchangException("siderealLongitude must be finite", PanchangErrorCode.INVALID_INPUT);
        }
        double lon = Angle.normalize360(siderealLongitude);
        int rashi = (int) Math.floor(lon / 30);
        int nakIdx = Constants.nakshatraOf(lon);
        double degInNak = lon - nakIdx * Constants.NAKSHATRA_SPAN;

        DashaLord starLord = Dasha.NAKSHATRA_LORD.get(nakIdx);
        DashaLord subLord = subLordAtOffset(degInNak, starLord);
        return new KpSubLordInfo(lon, rashi, nakIdx, Doshas.rashiLordName(rashi), starLord, subLord);
    }

    /**
     * KP cuspal sub-lords for the 12 Placidus-KP cusps; the house system is forced to {@code PLACIDUS_KP} over any
     * caller value, and the ayanamsa defaults to {@code KRISHNAMURTI}.
     */
    public static KpCuspalSubLords computeKpCuspalSubLords(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);

        BirthChartOptions kpOptions = options
            .withAyanamsa(options.ayanamsa() == null ? AyanamsaType.KRISHNAMURTI : options.ayanamsa())
            .withHouseSystem(HouseSystem.PLACIDUS_KP);
        BhavaChart bhava = Bhava.computeBhava(ephemeris, birthDate, location, kpOptions);

        return new KpCuspalSubLords(
            bhava.houses().stream().map(h -> computeKpSubLord(h.cuspLongitude())).toList());
    }

    /**
     * The 4-fold KP significators, keyed both by planet and by house. A planet longitude outside [0, 360) is wrapped
     * into it; a non-finite one gives that planet no star lord. {@code INVALID_INPUT} for a chart with a house that is
     * not one of the 12.
     */
    public static KpSignificators computeKpSignificators(BirthChart chart) {
        Map<GrahaName, Integer> planetHouse = new EnumMap<>(GrahaName.class);
        Map<GrahaName, GrahaName> planetStarLord = new EnumMap<>(GrahaName.class);
        for (PlanetPlacement p : chart.planets()) {
            planetHouse.put(p.planet(), p.house());
            if (Double.isFinite(p.longitude())) {
                int nakIdx = Constants.nakshatraOf(Angle.normalize360(p.longitude()));
                planetStarLord.put(p.planet(), dashaLordToGraha(Dasha.NAKSHATRA_LORD.get(nakIdx)));
            } else {
                planetStarLord.remove(p.planet());
            }
        }

        // Rahu and Ketu own none.
        Map<GrahaName, List<Integer>> planetOwnedHouses = new EnumMap<>(GrahaName.class);
        for (int r = 0; r < 12; r++) {
            planetOwnedHouses.computeIfAbsent(Doshas.rashiLordName(r), owner -> new ArrayList<>())
                .add(Charts.houseFrom(chart.lagna().rashi().index(), r));
        }

        Map<GrahaName, List<Integer>> byPlanet = new EnumMap<>(GrahaName.class);
        // From the smallest key up, as JavaScript gives keys that are whole numbers.
        Map<Integer, List<GrahaName>> byHouse = new TreeMap<>();
        for (int h = 1; h <= 12; h++) {
            byHouse.put(h, new ArrayList<>());
        }
        for (GrahaName planet : GrahaName.values()) {
            Set<Integer> houses = new TreeSet<>();
            addHouses(houses, planet, planetHouse, planetOwnedHouses);
            GrahaName starLord = planetStarLord.get(planet);
            if (starLord != null) {
                addHouses(houses, starLord, planetHouse, planetOwnedHouses);
            }

            for (int h : houses) {
                if (h < 1 || h > 12) {
                    throw new PanchangException(
                        "a house must be integer in [1, 12], got " + h, PanchangErrorCode.INVALID_INPUT);
                }
                byHouse.get(h).add(planet);
            }
            byPlanet.put(planet, List.copyOf(houses));
        }
        byHouse.replaceAll((h, planets) -> List.copyOf(planets));

        return new KpSignificators(Collections.unmodifiableMap(byPlanet), Collections.unmodifiableMap(byHouse));
    }

    /** The house a graha is in and those it owns. */
    private static void addHouses(Set<Integer> houses, GrahaName graha,
        Map<GrahaName, Integer> planetHouse, Map<GrahaName, List<Integer>> planetOwnedHouses) {
        Integer house = planetHouse.get(graha);
        if (house != null) {
            houses.add(house);
        }
        houses.addAll(planetOwnedHouses.getOrDefault(graha, List.of()));
    }
}

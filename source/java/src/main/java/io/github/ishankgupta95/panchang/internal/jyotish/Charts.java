package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BhavaChart;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.Divisional;
import io.github.ishankgupta95.panchang.types.Jyotish.DivisionalChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.HouseInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

public final class Charts {
    private Charts() {
    }

    /** Natal D1 (Rashi) chart: sidereal lagna, bhava cusps, 9 grahas. Whole-sign houses by default. */
    public static BirthChart computeRashiChart(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        return rashiChartFromBasis(
            ephemeris, NatalBasis.computeNatalBasis(ephemeris, birthDate, location, options), options);
    }

    public static BirthChart rashiChartFromBasis(Ephemeris ephemeris, NatalBasis basis, BirthChartOptions options) {
        BhavaChart bhava = Bhava.bhavaFromBasis(ephemeris, basis.birthDate(), basis.location(), basis.ayanamsaType(),
            basis.lang(), basis.lagna(),
            options.houseSystem() == null ? HouseSystem.WHOLE_SIGN : options.houseSystem());
        double[] cusps = bhava.houses().stream().mapToDouble(HouseInfo::cuspLongitude).toArray();

        List<PlanetPlacement> planets = NatalBasis.grahaList(basis).stream()
            .map(pos -> new PlanetPlacement(
                pos.planet(),
                pos.siderealLongitude(),
                pos.rashi(),
                pos.degreeInRashi(),
                houseOfLongitude(pos.siderealLongitude(), cusps),
                pos.isRetrograde()))
            .toList();

        return new BirthChart("D1", basis.lagna(), bhava, planets, indexPlanets(planets));
    }

    public static Map<GrahaName, PlanetPlacement> indexPlanets(List<PlanetPlacement> planets) {
        Map<GrahaName, PlanetPlacement> byPlanet = new EnumMap<>(GrahaName.class);
        for (PlanetPlacement p : planets) {
            byPlanet.put(p.planet(), p);
        }
        return Collections.unmodifiableMap(byPlanet);
    }

    /** The placement of a graha, which a chart made by hand can lack. The TypeScript ends with a TypeError. */
    static PlanetPlacement placed(BirthChart chart, GrahaName planet) {
        PlanetPlacement found = chart.byPlanet().get(planet);
        if (found == null) {
            throw new PanchangException("the chart has no " + planet.value(), PanchangErrorCode.INVALID_INPUT);
        }
        return found;
    }

    /**
     * Which house {@code rashi} is when {@code from} is the first. Worked out wide, as a chart made by hand can have
     * any index.
     */
    static int houseFrom(int from, int rashi) {
        return (int) (((long) rashi - from + 12) % 12 + 1);
    }

    /** D9 (Navamsa) chart: nine 3°20' arcs per rashi, whole-sign houses from the navamsa lagna. */
    public static DivisionalChart computeNavamsa(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        return navamsaFromBasis(NatalBasis.computeNatalBasis(ephemeris, birthDate, location, options));
    }

    public static DivisionalChart navamsaFromBasis(NatalBasis basis) {
        return vargaChart(basis, Divisional.D9, Charts::navamsaLongitude);
    }

    /**
     * The varga whose rule is {@code transform}. The TypeScript writes this out in {@code navamsaFromBasis} and again
     * in {@code divisionalChartFromBasis}.
     */
    static DivisionalChart vargaChart(NatalBasis basis, Divisional divisional, DoubleUnaryOperator transform) {
        Language lang = basis.lang();
        double lagnaLon = transform.applyAsDouble(basis.lagna().siderealLongitude());
        int lagnaRashi = (int) Math.floor(lagnaLon / 30);

        List<PlanetPlacement> planets = NatalBasis.grahaList(basis).stream().map(pos -> {
            double lon = transform.applyAsDouble(pos.siderealLongitude());
            int rashi = (int) Math.floor(lon / 30);
            return new PlanetPlacement(
                pos.planet(),
                lon,
                new RashiInfo(rashi, Resolver.resolveMasaName(rashi, lang)),
                lon - rashi * 30,
                ((rashi - lagnaRashi + 12) % 12) + 1,
                pos.isRetrograde());
        }).toList();

        return new DivisionalChart(
            divisional, new RashiInfo(lagnaRashi, Resolver.resolveMasaName(lagnaRashi, lang)), planets);
    }

    private static final double NAV_SPAN = 30.0 / 9;

    static double navamsaLongitude(double siderealLon) {
        int rashi = (int) Math.floor(siderealLon / 30);
        double degInRashi = siderealLon - rashi * 30;
        int navIdxInRashi = Math.min(8, (int) Math.floor(degInRashi / NAV_SPAN));
        int startOffset = rashi % 3 == 0 ? 0 : rashi % 3 == 1 ? 8 : 4;
        int navRashi = (rashi + startOffset + navIdxInRashi) % 12;
        double degInNavRashi = ((degInRashi % NAV_SPAN) * 30) / NAV_SPAN;
        return Angle.normalize360(navRashi * 30 + degInNavRashi);
    }

    private static int houseOfLongitude(double lambda, double[] cusps) {
        for (int i = 0; i < 12; i++) {
            double start = cusps[i];
            double end = cusps[(i + 1) % 12];
            if (start <= end) {
                if (lambda >= start && lambda < end) {
                    return i + 1;
                }
            } else {
                if (lambda >= start || lambda < end) {
                    return i + 1;
                }
            }
        }
        return 1;
    }
}

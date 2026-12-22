package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ayanamsa;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.core.Nakshatra;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaPosition;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetaryPositions;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.NodeType;
import java.util.List;
import java.util.function.IntFunction;

public final class Planets {
    private Planets() {
    }

    /** Two-letter abbreviations for the 9 grahas, in the order of {@link GrahaName}. */
    public static final List<String> GRAHA_ABBR = List.of("Su", "Mo", "Ma", "Me", "Ju", "Ve", "Sa", "Ra", "Ke");

    private static boolean isRetrograde(Ephemeris ephemeris, PlanetBody body, long ms) {
        long dt = 3_600_000;
        double lon0 = Planet.getTropicalPlanetLongitude(ephemeris, body, ms - dt);
        double lon1 = Planet.getTropicalPlanetLongitude(ephemeris, body, ms + dt);
        double delta = lon1 - lon0;
        if (delta > 180) {
            delta -= 360;
        }
        if (delta < -180) {
            delta += 360;
        }
        return delta < 0;
    }

    /**
     * Meeus <i>Astronomical Algorithms</i> 2nd ed. eq. 47.7; the mean node is classical Vedic practice for Rahu/Ketu.
     */
    private static double getMeanRahuLongitudeTropical(long ms) {
        double t = (Ayanamsa.dateToJulianDay(ms) - 2451545.0) / 36525.0;
        return Angle.normalize360(
            125.0445479
                - 1934.1362891 * t
                + 0.0020754 * t * t
                + (t * t * t) / 467441
                - (t * t * t * t) / 60616000);
    }

    /** Only the dominant Meeus Ch. 47 term; the next (−0.1500°·sin M) and smaller are neglected. */
    private static double getTrueRahuLongitudeTropical(long ms) {
        double t = (Ayanamsa.dateToJulianDay(ms) - 2451545.0) / 36525.0;
        double meanNode =
            125.0445479
                - 1934.1362891 * t
                + 0.0020754 * t * t
                + (t * t * t) / 467441
                - (t * t * t * t) / 60616000;

        double d =
            297.8501921
                + 445267.1114034 * t
                - 0.0018819 * t * t
                + (t * t * t) / 545868
                - (t * t * t * t) / 113065000;
        double f =
            93.2720950
                + 483202.0175233 * t
                - 0.0036539 * t * t
                - (t * t * t) / 3526000
                + (t * t * t * t) / 863310000;

        double argRad = ((2 * d - 2 * f) * Math.PI) / 180;
        double correction = -1.4979 * OwnMath.sin(argRad);
        return Angle.normalize360(meanNode + correction);
    }

    private static GrahaPosition buildGrahaPosition(GrahaName planet, double siderealLon, boolean isRetro,
        IntFunction<String> nakshatraNameFn, IntFunction<String> rashiNameFn) {
        int rashiIndex = (int) Math.floor(siderealLon / 30);
        double degreeInRashi = siderealLon - rashiIndex * 30;
        int nakIdx = Constants.nakshatraOf(siderealLon);
        return new GrahaPosition(
            planet,
            siderealLon,
            new RashiInfo(rashiIndex, rashiNameFn.apply(rashiIndex)),
            degreeInRashi,
            Nakshatra.computeNakshatraFromLongitude(siderealLon, nakshatraNameFn.apply(nakIdx)),
            isRetro);
    }

    /**
     * The nine sidereal longitudes {@link #computePlanetaryPositions} places, by the same expressions and in the same
     * order, without its retrograde probes. In the order of {@link GrahaName}.
     */
    public static double[] siderealGrahaLongitudes(
        Ephemeris ephemeris, long ms, AyanamsaType ayanamsaType, NodeType nodeType) {
        double ayanamsa = Ayanamsa.computeAyanamsa(ms, ayanamsaType);

        double sunSid = Sun.getSiderealSunLongitude(ephemeris, ms, ayanamsaType);
        double moonSid = Moon.getSiderealMoonLongitude(ephemeris, ms, ayanamsaType);

        double marsTrop = Planet.getTropicalPlanetLongitude(ephemeris, PlanetBody.MARS, ms);
        double mercTrop = Planet.getTropicalPlanetLongitude(ephemeris, PlanetBody.MERCURY, ms);
        double jupTrop = Planet.getTropicalPlanetLongitude(ephemeris, PlanetBody.JUPITER, ms);
        double venTrop = Planet.getTropicalPlanetLongitude(ephemeris, PlanetBody.VENUS, ms);
        double satTrop = Planet.getTropicalPlanetLongitude(ephemeris, PlanetBody.SATURN, ms);

        double rahuTrop = switch (nodeType) {
            case TRUE -> getTrueRahuLongitudeTropical(ms);
            case MEAN -> getMeanRahuLongitudeTropical(ms);
        };
        double ketuTrop = Angle.normalize360(rahuTrop + 180);

        return new double[] {
            sunSid,
            moonSid,
            Angle.normalize360(marsTrop - ayanamsa),
            Angle.normalize360(mercTrop - ayanamsa),
            Angle.normalize360(jupTrop - ayanamsa),
            Angle.normalize360(venTrop - ayanamsa),
            Angle.normalize360(satTrop - ayanamsa),
            Angle.normalize360(rahuTrop - ayanamsa),
            Angle.normalize360(ketuTrop - ayanamsa),
        };
    }

    /**
     * Geocentric sidereal positions for all 9 grahas. {@code INVALID_DATE} past the range of JavaScript's {@code Date}.
     */
    public static PlanetaryPositions computePlanetaryPositions(Ephemeris ephemeris, long ms, AyanamsaType ayanamsaType,
        IntFunction<String> nakshatraName, IntFunction<String> rashiName, NodeType nodeType) {
        double[] lon = siderealGrahaLongitudes(ephemeris, ms, ayanamsaType, nodeType);

        GrahaPosition[] g = new GrahaPosition[9];
        for (GrahaName planet : GrahaName.values()) {
            boolean retro = switch (planet) {
                case SUN, MOON -> false;
                case MARS -> isRetrograde(ephemeris, PlanetBody.MARS, ms);
                case MERCURY -> isRetrograde(ephemeris, PlanetBody.MERCURY, ms);
                case JUPITER -> isRetrograde(ephemeris, PlanetBody.JUPITER, ms);
                case VENUS -> isRetrograde(ephemeris, PlanetBody.VENUS, ms);
                case SATURN -> isRetrograde(ephemeris, PlanetBody.SATURN, ms);
                case RAHU, KETU -> true;
            };
            int i = planet.ordinal();
            g[i] = buildGrahaPosition(planet, lon[i], retro, nakshatraName, rashiName);
        }
        return new PlanetaryPositions(g[0], g[1], g[2], g[3], g[4], g[5], g[6], g[7], g[8]);
    }
}

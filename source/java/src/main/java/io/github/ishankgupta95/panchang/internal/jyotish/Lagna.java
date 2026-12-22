package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ayanamsa;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.astronomy.Topocentric;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraIndexInfo;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.SripatiLagnaInfo;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.List;

public final class Lagna {
    private Lagna() {
    }

    /**
     * Lagna (ascendant): the sidereal ecliptic longitude rising on the eastern horizon. Meeus, <i>Astronomical
     * Algorithms</i> 2nd ed. eq. 13.6, less ayanamsa.
     */
    public static LagnaInfo computeLagna(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsaType, Language lang) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);

        double lstDeg = Angle.normalize360(
            Topocentric.greenwichApparentSiderealDegrees(ephemeris, birthDate) + location.longitude());
        double theta = Angle.degToRad(lstDeg);

        double epsilon = Topocentric.trueObliquityRadians(ephemeris, birthDate);
        double phi = Angle.degToRad(location.latitude());

        double numerator = OwnMath.cos(theta);
        double denominator = -OwnMath.sin(epsilon) * OwnMath.tan(phi) - OwnMath.cos(epsilon) * OwnMath.sin(theta);
        double tropicalLagna = Angle.normalize360((OwnMath.atan2(numerator, denominator) * 180) / Math.PI);

        double ayanamsa = Ayanamsa.computeAyanamsa(birthDate, ayanamsaType);
        // Already in [0, 360), so buildLagnaInfo keeps it as it is.
        return buildLagnaInfo(Angle.normalize360(tropicalLagna - ayanamsa), lang);
    }

    public static long findSunriseBefore(Ephemeris ephemeris, long ms, GeoLocation location) {
        long back30h = ms - 30 * 3_600_000L;
        long candidate = Sunrise.computeSunrise(ephemeris, back30h, location, Sunrise.DEFAULT_LIMIT_DAYS);
        for (int i = 0; i < 4; i++) {
            long lookAhead = candidate + 22 * 3_600_000L;
            long next = Sunrise.computeSunrise(ephemeris, lookAhead, location, Sunrise.DEFAULT_LIMIT_DAYS);
            if (next > ms) {
                return candidate;
            }
            candidate = next;
        }
        return candidate;
    }

    private static LagnaInfo buildLagnaInfo(double siderealLongitude, Language lang) {
        double sid = Angle.normalize360(siderealLongitude);
        int rashiIndex = (int) Math.floor(sid / 30);
        double degreeInRashi = sid - rashiIndex * 30;
        int nakIdx = Constants.nakshatraOf(sid);
        double degreesInNakshatra = Math.max(sid - nakIdx * Constants.NAKSHATRA_SPAN, 0);
        int pada = Math.min(4, (int) Math.floor(degreesInNakshatra / Constants.NAKSHATRA_PADA_SPAN) + 1);
        return new LagnaInfo(
            sid,
            new RashiInfo(rashiIndex, Resolver.resolveMasaName(rashiIndex, lang)),
            degreeInRashi,
            new NakshatraIndexInfo(nakIdx, Resolver.resolveNakshatraName(nakIdx, lang)),
            pada);
    }

    /** Hora Lagna: 30 deg/hour (one rashi per hour) from sunrise, BPHS Ch. 4. */
    public static LagnaInfo computeHoraLagna(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsaType, Language lang) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);
        long sunrise = findSunriseBefore(ephemeris, birthDate, location);
        double sunSidAtSunrise = Sun.getSiderealSunLongitude(ephemeris, sunrise, ayanamsaType);
        double hoursSinceSunrise = (birthDate - sunrise) / 3_600_000.0;
        double horaLon = sunSidAtSunrise + hoursSinceSunrise * 30;
        return buildLagnaInfo(horaLon, lang);
    }

    /** Ghati Lagna: one rashi per ghatika (24 min) from sunrise, 75 deg/hour. */
    public static LagnaInfo computeGhatiLagna(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsaType, Language lang) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);
        long sunrise = findSunriseBefore(ephemeris, birthDate, location);
        double sunSidAtSunrise = Sun.getSiderealSunLongitude(ephemeris, sunrise, ayanamsaType);
        double ghatikasSinceSunrise = (birthDate - sunrise) / (24 * 60 * 1000.0);
        double ghatiLon = sunSidAtSunrise + ghatikasSinceSunrise * 30;
        return buildLagnaInfo(ghatiLon, lang);
    }

    /** Bhava Lagna: one rashi per 5 ghatikas (2 h) from sunrise, 15 deg/hour. */
    public static LagnaInfo computeBhavaLagna(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsaType, Language lang) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);
        long sunrise = findSunriseBefore(ephemeris, birthDate, location);
        double sunSidAtSunrise = Sun.getSiderealSunLongitude(ephemeris, sunrise, ayanamsaType);
        double hoursSinceSunrise = (birthDate - sunrise) / 3_600_000.0;
        double bhavaLon = sunSidAtSunrise + hoursSinceSunrise * 15;
        return buildLagnaInfo(bhavaLon, lang);
    }

    /**
     * Sripati Lagna: cusp 1 of the Sripati Paddhati, which trisects each of the four ASC/IC/DSC/MC quadrants into the
     * 12 bhava madhyas (BPHS Ch. 5). The lagna itself: {@link #computeSripatiLagnaWithCusps} is what the TypeScript
     * does for {@code { includeCusps: true }}.
     */
    public static LagnaInfo computeSripatiLagna(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsaType, Language lang) {
        return computeLagna(ephemeris, birthDate, location, ayanamsaType, lang);
    }

    /** {@link #computeSripatiLagna} and the 12 bhava madhyas. */
    public static SripatiLagnaInfo computeSripatiLagnaWithCusps(
        Ephemeris ephemeris, long birthDate, GeoLocation location, AyanamsaType ayanamsaType, Language lang) {
        LagnaInfo lagna = computeLagna(ephemeris, birthDate, location, ayanamsaType, lang);

        double lstDeg = Angle.normalize360(
            Topocentric.greenwichApparentSiderealDegrees(ephemeris, birthDate) + location.longitude());
        double theta = Angle.degToRad(lstDeg);
        double epsilon = Topocentric.trueObliquityRadians(ephemeris, birthDate);
        double mcTropical = Angle.normalize360(
            (OwnMath.atan2(OwnMath.sin(theta), OwnMath.cos(theta) * OwnMath.cos(epsilon)) * 180) / Math.PI);
        double ayanamsa = Ayanamsa.computeAyanamsa(birthDate, ayanamsaType);
        double mcSidereal = Angle.normalize360(mcTropical - ayanamsa);

        return new SripatiLagnaInfo(lagna.siderealLongitude(), lagna.rashi(), lagna.degreeInRashi(), lagna.nakshatra(),
            lagna.pada(), sripatiCusps(lagna.siderealLongitude(), mcSidereal));
    }

    private static List<Double> sripatiCusps(double ascSidereal, double mcSidereal) {
        double asc = Angle.normalize360(ascSidereal);
        double mc = Angle.normalize360(mcSidereal);
        double ic = Angle.normalize360(mc + 180);
        double dsc = Angle.normalize360(asc + 180);

        double arcQ1 = Angle.normalize360(ic - asc);
        double arcQ2 = Angle.normalize360(dsc - ic);
        double arcQ3 = Angle.normalize360(mc - dsc);
        double arcQ4 = Angle.normalize360(asc + 360 - mc);

        return List.of(
            asc,
            Angle.normalize360(asc + arcQ1 / 3),
            Angle.normalize360(asc + 2 * arcQ1 / 3),
            ic,
            Angle.normalize360(ic + arcQ2 / 3),
            Angle.normalize360(ic + 2 * arcQ2 / 3),
            dsc,
            Angle.normalize360(dsc + arcQ3 / 3),
            Angle.normalize360(dsc + 2 * arcQ3 / 3),
            mc,
            Angle.normalize360(mc + arcQ4 / 3),
            Angle.normalize360(mc + 2 * arcQ4 / 3));
    }
}

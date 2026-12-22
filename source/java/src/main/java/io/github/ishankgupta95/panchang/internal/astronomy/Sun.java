package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Vsop87.VsopBody;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;

public final class Sun {
    private static final double RAD_TO_DEG = 180 / Math.PI;
    private static final double DEG_TO_RAD = Math.PI / 180;

    private Sun() {
    }

    /** Apparent geocentric Sun, true ecliptic and equinox of date; degrees and AU. */
    public record SunPosition(double longitude, double latitude, double distance) {
    }

    /**
     * Degrees. VSOP87D is already published of-date, so there is no precession rotation; light-time enters as a
     * retardation of the Earth's epoch, standing in for aberration, so do not add a separate term.
     */
    public static double getTropicalSunLongitude(Ephemeris ephemeris, long ms) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);
        double retarded = ttDays - (Vsop87.earthRadiusCoarse(ttDays) * Frame.AU_KM) / Frame.KM_PER_LIGHT_DAY;
        double lon = Vsop87.heliocentricLongitude(VsopBody.EARTH, retarded) * RAD_TO_DEG + 180;
        double dpsi = Frame.nutation(ephemeris, ttDays / 36525).dpsi();
        return Angle.normalize360(lon + (dpsi + Frame.VSOP_TO_FK5_ARCSEC) / 3600);
    }

    public static SunPosition getSunPosition(Ephemeris ephemeris, long ms) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);
        double retarded = ttDays - (Vsop87.earthRadiusCoarse(ttDays) * Frame.AU_KM) / Frame.KM_PER_LIGHT_DAY;
        double lon = Vsop87.heliocentricLongitude(VsopBody.EARTH, retarded) * RAD_TO_DEG + 180;
        double lat = -Vsop87.heliocentricLatitude(VsopBody.EARTH, retarded) * RAD_TO_DEG;
        double dpsi = Frame.nutation(ephemeris, ttDays / 36525).dpsi();
        return new SunPosition(
            Angle.normalize360(lon + (dpsi + Frame.VSOP_TO_FK5_ARCSEC) / 3600),
            lat + (Frame.VSOP_TO_FK5_LAT_ARCSEC / 3600)
                * (OwnMath.cos(lon * DEG_TO_RAD) - OwnMath.sin(lon * DEG_TO_RAD)),
            Vsop87.heliocentricRadius(VsopBody.EARTH, retarded));
    }

    /**
     * Sidereal longitude of the Sun at a UTC instant, degrees in [0, 360). {@code INVALID_DATE} past the range of
     * JavaScript's {@code Date}.
     */
    public static double getSiderealSunLongitude(Ephemeris ephemeris, long ms, AyanamsaType ayanamsa) {
        double offset = Ayanamsa.computeAyanamsa(ms, ayanamsa);
        return Angle.normalize360(getTropicalSunLongitude(ephemeris, ms) - offset);
    }
}

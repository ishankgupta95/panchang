package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import java.util.function.DoubleUnaryOperator;

public final class Moon {
    private static final double RAD_TO_DEG = 180 / Math.PI;

    private Moon() {
    }

    /**
     * True ecliptic and equinox of date, degrees. Light-time is applied; stellar aberration deliberately is not,
     * cancelling for a geocentric body.
     *
     * @param distance kilometres
     */
    public record MoonPosition(double longitude, double latitude, double distance) {
    }

    private static double retardedCenturies(double ttDays) {
        return (ttDays - Elp.moonElpDistanceCoarse(ttDays / 36525) / Frame.KM_PER_LIGHT_DAY) / 36525;
    }

    /**
     * Degrees. Distance and latitude use the coarse series deliberately: they enter only via light-time and the frame
     * rotation.
     */
    public static double getTropicalMoonLongitude(Ephemeris ephemeris, long ms) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);
        double t = retardedCenturies(ttDays);
        double[] rotated = Frame.elpToEclipticOfDate(Elp.moonElpLongitude(t), Elp.moonElpLatitudeCoarse(t), 1, t);
        double lon = OwnMath.atan2(rotated[1], rotated[0]) * RAD_TO_DEG;
        return Angle.normalize360(lon + Frame.nutation(ephemeris, ttDays / 36525).dpsi() / 3600);
    }

    public static MoonPosition getMoonPosition(Ephemeris ephemeris, long ms) {
        return moonPositionWith(ephemeris, ms, Elp::moonElpLatitude, Elp::moonElpDistance);
    }

    /**
     * Full latitude, reduced distance: latitude error divides by an altitude rate that vanishes at a grazing horizon
     * crossing, distance only by a parallax ratio.
     */
    public static MoonPosition getMoonPositionForTrack(Ephemeris ephemeris, long ms) {
        return moonPositionWith(ephemeris, ms, Elp::moonElpLatitude, Elp::moonElpDistanceTrack);
    }

    private static MoonPosition moonPositionWith(
        Ephemeris ephemeris, long ms, DoubleUnaryOperator latitudeAt, DoubleUnaryOperator distanceAt) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);
        double t = retardedCenturies(ttDays);
        double distance = distanceAt.applyAsDouble(t);
        double[] rotated =
            Frame.elpToEclipticOfDate(Elp.moonElpLongitude(t), latitudeAt.applyAsDouble(t), distance, t);
        double dpsi = Frame.nutation(ephemeris, ttDays / 36525).dpsi();
        return new MoonPosition(
            Angle.normalize360(OwnMath.atan2(rotated[1], rotated[0]) * RAD_TO_DEG + dpsi / 3600),
            OwnMath.asin(rotated[2] / distance) * RAD_TO_DEG,
            distance);
    }

    /**
     * Sidereal longitude of the Moon at a UTC instant, degrees in [0, 360). {@code INVALID_DATE} past the range of
     * JavaScript's {@code Date}.
     */
    public static double getSiderealMoonLongitude(Ephemeris ephemeris, long ms, AyanamsaType ayanamsa) {
        double offset = Ayanamsa.computeAyanamsa(ms, ayanamsa);
        return Angle.normalize360(getTropicalMoonLongitude(ephemeris, ms) - offset);
    }
}

package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris.PlanetKey;
import io.github.ishankgupta95.panchang.internal.astronomy.Vsop87.VsopBody;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;

/**
 * Light-time is iterated with the Earth held at {@code t}; the final evaluation must then re-read the Earth at the
 * retarded epoch, since that is what supplies annual aberration, and no explicit aberration term appears below.
 */
public final class Planet {
    private static final double RAD_TO_DEG = 180 / Math.PI;

    private Planet() {
    }

    public enum PlanetBody {
        MERCURY(VsopBody.MERCURY),
        VENUS(VsopBody.VENUS),
        MARS(VsopBody.MARS),
        JUPITER(VsopBody.JUPITER),
        SATURN(VsopBody.SATURN);

        private final VsopBody series;

        PlanetBody(VsopBody series) {
            this.series = series;
        }
    }

    /** Apparent geocentric position, true ecliptic and equinox of date; degrees and AU. */
    public record PlanetPosition(double longitude, double latitude, double distance) {
    }

    public static PlanetPosition getPlanetPosition(Ephemeris ephemeris, PlanetBody body, long ms) {
        return ephemeris.planets.get(new PlanetKey(body, ms), () -> planetPosition(ephemeris, body, ms));
    }

    private static PlanetPosition planetPosition(Ephemeris ephemeris, PlanetBody body, long ms) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);

        double[] earth = Vsop87.earthRect(ephemeris, ttDays);

        double lightDays = 0;
        for (int pass = 0; pass < 2; pass++) {
            double[] planet = Vsop87.heliocentricRect(body.series, ttDays - lightDays);
            double dx = planet[0] - earth[0];
            double dy = planet[1] - earth[1];
            double dz = planet[2] - earth[2];
            lightDays = (Math.sqrt(dx * dx + dy * dy + dz * dz) * Frame.AU_KM) / Frame.KM_PER_LIGHT_DAY;
        }

        double retarded = ttDays - lightDays;
        earth = Vsop87.earthRect(ephemeris, retarded);
        double[] planet = Vsop87.heliocentricRect(body.series, retarded);
        double x = planet[0] - earth[0];
        double y = planet[1] - earth[1];
        double z = planet[2] - earth[2];
        double distance = Math.sqrt(x * x + y * y + z * z);

        double dpsi = Frame.nutation(ephemeris, ttDays / 36525).dpsi();
        return new PlanetPosition(
            Angle.normalize360(OwnMath.atan2(y, x) * RAD_TO_DEG + (dpsi + Frame.VSOP_TO_FK5_ARCSEC) / 3600),
            OwnMath.asin(z / distance) * RAD_TO_DEG,
            distance);
    }

    public static double getTropicalPlanetLongitude(Ephemeris ephemeris, PlanetBody body, long ms) {
        return getPlanetPosition(ephemeris, body, ms).longitude();
    }
}

package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Moon.MoonPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun.SunPosition;
import io.github.ishankgupta95.panchang.types.GeoLocation;

public final class Horizon {
    private Horizon() {
    }

    public enum HorizonBody {
        SUN,
        MOON
    }

    /**
     * Refracted and topocentric: parallax is 9″ for the Sun but 57′ for the Moon, where it decides moonrise.
     */
    public static double bodyAltitudeDegrees(Ephemeris ephemeris, long ms, GeoLocation location, HorizonBody body) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);
        double t = ttDays / 36525;

        double[] place;
        if (body == HorizonBody.SUN) {
            SunPosition sun = Sun.getSunPosition(ephemeris, ms);
            place = Topocentric.eclipticToEquatorial(ephemeris, sun.longitude(), sun.latitude(), sun.distance(), t);
        } else {
            MoonPosition moon = Moon.getMoonPosition(ephemeris, ms);
            place = Topocentric.eclipticToEquatorial(
                ephemeris, moon.longitude(), moon.latitude(), moon.distance() / Frame.AU_KM, t);
        }

        double gast = Topocentric.gastDegrees(ephemeris, ttDays, Topocentric.utDays(ms));
        double elevation = location.elevation() == null ? 0 : location.elevation();
        double[] observer =
            Topocentric.observerVector(location.latitude(), location.longitude(), elevation, gast);
        double[] topocentric = {place[0] - observer[0], place[1] - observer[1], place[2] - observer[2]};

        double geometric =
            Topocentric.altitudeDegrees(topocentric, location.latitude(), location.longitude(), gast);
        return geometric + Topocentric.refractionDegrees(geometric);
    }

    public static double sunAltitudeDegrees(Ephemeris ephemeris, long ms, GeoLocation location) {
        return bodyAltitudeDegrees(ephemeris, ms, location, HorizonBody.SUN);
    }

    public static boolean isSunAboveHorizon(Ephemeris ephemeris, long ms, GeoLocation location) {
        return sunAltitudeDegrees(ephemeris, ms, location) > 0;
    }
}

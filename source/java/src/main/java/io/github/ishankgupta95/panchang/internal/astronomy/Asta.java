package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun.SunPosition;
import io.github.ishankgupta95.panchang.types.GeoLocation;

public final class Asta {
    private static final long HOUR_MS = 3_600_000;
    private static final long DAY_MS = 86_400_000;
    /** At one astronomical unit. */
    private static final double SUN_RADIUS_DEG = 0.26656;

    /** Days the almanacs add on each side: Vriddhatva (old age) before the asta, Shishutva (childhood) after it. */
    private static final int DAYS_EACH_SIDE = 3;

    private Asta() {
    }

    /** The two whose asta ("setting", combustion) bars weddings and other samskaras. */
    public enum AstaBody {
        VENUS(PlanetBody.VENUS),
        JUPITER(PlanetBody.JUPITER);

        private final PlanetBody planet;

        AstaBody(PlanetBody planet) {
            this.planet = planet;
        }
    }

    /**
     * True altitude: no refraction. {@code parallax} is for the planet; the arcs below take the Sun's centre as seen
     * from the Earth's.
     */
    private static double trueAltitude(Ephemeris ephemeris, double longitude, double latitude, double distance, long ms,
        GeoLocation location, boolean parallax) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);
        double gast = Topocentric.gastDegrees(ephemeris, ttDays, Topocentric.utDays(ms));
        double[] body = Topocentric.eclipticToEquatorial(ephemeris, longitude, latitude, distance, ttDays / 36525);
        if (parallax) {
            double[] observer = Topocentric.observerVector(location.latitude(), location.longitude(), 0, gast);
            for (int i = 0; i < 3; i++) {
                body[i] -= observer[i];
            }
        }
        return Topocentric.altitudeDegrees(body, location.latitude(), location.longitude(), gast);
    }

    /**
     * How far the Sun's lower edge must be below the horizon for the planet to be seen on it, degrees: Schoch's arcus
     * visionis. Venus needs less in the evening before its inferior conjunction, when it is near and bright.
     */
    private static double arcOfVision(AstaBody body, boolean evening, double distanceAu) {
        if (body == AstaBody.JUPITER) {
            return evening ? 7.4 : 9.3;
        }
        return evening && distanceAu < 1 ? 5.2 : 6;
    }

    /**
     * The planet's true altitude when the Sun reaches its arc of vision. Where the Sun never gets so low, its lowest
     * point within the search is used.
     */
    private static double altitudeInTwilight(Ephemeris ephemeris, AstaBody body, boolean evening, double distanceAu,
        long riseOrSetMs, GeoLocation location) {
        double sunDistance = Sun.getSunPosition(ephemeris, riseOrSetMs).distance();
        double sunAltitude = SUN_RADIUS_DEG / sunDistance - arcOfVision(body, evening, distanceAu);
        long light = evening ? riseOrSetMs - HOUR_MS : riseOrSetMs + HOUR_MS;
        long dark = evening ? riseOrSetMs + 9_000_000 : riseOrSetMs - 9_000_000;
        for (int i = 0; i < 16; i++) {
            long mid = Math.floorDiv(light + dark, 2L);
            SunPosition sun = Sun.getSunPosition(ephemeris, mid);
            double altitude =
                trueAltitude(ephemeris, sun.longitude(), sun.latitude(), sun.distance(), mid, location, false);
            if (altitude > sunAltitude) {
                light = mid;
            } else {
                dark = mid;
            }
        }
        PlanetPosition planet = Planet.getPlanetPosition(ephemeris, body.planet, dark);
        return trueAltitude(
            ephemeris, planet.longitude(), planet.latitude(), planet.distance(), dark, location, true);
    }

    /**
     * The best altitude the Hindu day gives: at dusk when the planet is east of the Sun, else at the dawn that ends the
     * day. Seen when not negative; 90 when it is too far from the Sun to ask. Near its inferior conjunction Venus can
     * stand far enough north of the Sun to be seen on the other side, so both are asked.
     */
    private static double bestAltitude(
        Ephemeris ephemeris, AstaBody body, long sunsetMs, long sunriseMs, GeoLocation location) {
        PlanetPosition planet = Planet.getPlanetPosition(ephemeris, body.planet, sunsetMs);
        double sunLongitude = Sun.getSunPosition(ephemeris, sunsetMs).longitude();
        double elongation = ((planet.longitude() - sunLongitude + 540) % 360) - 180;
        if (Math.abs(elongation) > 40) {
            return 90;
        }

        boolean evening = elongation > 0;
        double altitude = altitudeInTwilight(
            ephemeris, body, evening, planet.distance(), evening ? sunsetMs : sunriseMs, location);
        if (altitude >= 0 || body != AstaBody.VENUS || planet.distance() > 1) {
            return altitude;
        }
        return Math.max(altitude, altitudeInTwilight(
            ephemeris, body, !evening, planet.distance(), evening ? sunriseMs : sunsetMs, location));
    }

    /**
     * Whether the planet's asta, or the three days on either side of it, touches the Hindu day from this sunset's
     * sunrise to the next one. The asta runs from the planet's last sight before conjunction to its first after, so it
     * touches the day when the planet is unseen on it or on a neighbour; hence a reach of one day more.
     */
    public static boolean isAstaDay(
        Ephemeris ephemeris, AstaBody body, long sunsetMs, long nextSunriseMs, GeoLocation location) {
        double today = bestAltitude(ephemeris, body, sunsetMs, nextSunriseMs, location);
        if (today < 0) {
            return true;
        }
        // No planet comes this much closer to the horizon in the days that count.
        if (today > 15) {
            return false;
        }
        for (int day = 1; day <= DAYS_EACH_SIDE + 1; day++) {
            long shift = day * DAY_MS;
            if (bestAltitude(ephemeris, body, sunsetMs - shift, nextSunriseMs - shift, location) < 0
                || bestAltitude(ephemeris, body, sunsetMs + shift, nextSunriseMs + shift, location) < 0) {
                return true;
            }
        }
        return false;
    }
}

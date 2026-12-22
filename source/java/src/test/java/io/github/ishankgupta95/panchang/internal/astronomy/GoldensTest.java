package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCache;
import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCacheMode;
import io.github.ishankgupta95.panchang.internal.astronomy.Horizon.HorizonBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon.MoonPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun.SunPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Vsop87.VsopBody;
import io.github.ishankgupta95.panchang.testing.Accessors;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.Uniform;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.List;
import java.util.Locale;
import java.util.stream.DoubleStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** The goldens that cover several files. */
class GoldensTest {
    private static final List<String> AXES = List.of("0", "1", "2");

    /** The instants of a golden, from its seed and span. */
    private static double[] instants(Golden golden) {
        return Accessors.instants(golden.get("seed").num(), (int) golden.get("samples").whole(),
            golden.get("msLo").num(), golden.get("msHi").num());
    }

    /** {@code ephemerisAccessors} of {@code parity/goldens.src.ts}: elp, vsop87 and frame. */
    @Test
    void seriesAreBitIdenticalToTypeScript() {
        Accessors all = new Accessors();
        all.add("moonElpLongitude", (e, t) -> Elp.moonElpLongitude(t));
        all.add("moonElpLatitude", (e, t) -> Elp.moonElpLatitude(t));
        all.add("moonElpLatitudeCoarse", (e, t) -> Elp.moonElpLatitudeCoarse(t));
        all.add("moonElpDistance", (e, t) -> Elp.moonElpDistance(t));
        all.add("moonElpDistanceTrack", (e, t) -> Elp.moonElpDistanceTrack(t));
        all.add("moonElpDistanceCoarse", (e, t) -> Elp.moonElpDistanceCoarse(t));
        all.add("millennia", (e, t) -> Vsop87.millennia(t * 36525));
        all.add("earthRadiusCoarse", (e, t) -> Vsop87.earthRadiusCoarse(t * 36525));
        for (VsopBody body : VsopBody.values()) {
            String name = body.name().toLowerCase(Locale.ROOT);
            all.add("heliocentricLongitude:" + name, (e, t) -> Vsop87.heliocentricLongitude(body, t * 36525));
            all.add("heliocentricLatitude:" + name, (e, t) -> Vsop87.heliocentricLatitude(body, t * 36525));
            all.add("heliocentricRadius:" + name, (e, t) -> Vsop87.heliocentricRadius(body, t * 36525));
            all.addVector("heliocentricRect:" + name, AXES, (e, t) -> Vsop87.heliocentricRect(body, t * 36525));
        }
        all.addVector("earthRect", AXES, (e, t) -> Vsop87.earthRect(e, t * 36525));
        all.add("meanObliquityArcsec", (e, t) -> Frame.meanObliquityArcsec(t));
        all.add("nutationDpsi", (e, t) -> Frame.nutation(e, t).dpsi());
        all.add("nutationDeps", (e, t) -> Frame.nutation(e, t).deps());
        all.addVector("elpToEclipticOfDate", AXES, (e, t) -> Frame.elpToEclipticOfDate(
            Elp.moonElpLongitude(t), Elp.moonElpLatitudeCoarse(t), Elp.moonElpDistanceCoarse(t), t));
        // Every power from 0 to 5.
        double[] synthetic = {
            2.5, 0.25, 1.5, 0, -1.25, 1.1, -0.7, 1, 0.5, 2.2, 3.3, 2,
            -0.125, 0.9, -1.9, 3, 0.0625, 1.4, 0.6, 4, -0.03125, 2.1, -0.2, 5
        };
        all.add("evaluateVsop:synthetic", (e, t) -> Vsop87.evaluateVsop(synthetic, t / 10));

        Golden golden = Golden.read("astronomy/ephemeris-golden.json");
        Uniform uniform = new Uniform(golden.get("seed").num(), golden.get("tMaxCenturies").num());
        double[] epochs = DoubleStream.generate(uniform::next).limit(golden.get("samples").whole()).toArray();
        Golden cases = golden.get("cases");
        all.check(golden, epochs, cases, cases.get("_t").nums());
    }

    /**
     * {@code positionAccessors} of {@code parity/goldens.src.ts}: sun, moon, planet, ayanamsa, topocentric and horizon.
     */
    @Test
    void positionsAreBitIdenticalToTypeScript() {
        List<String> fields = List.of("longitude", "latitude", "distance");
        AyanamsaType lahiri = AyanamsaType.LAHIRI;
        Accessors all = new Accessors();
        all.add("getTropicalSunLongitude", (e, ms) -> Sun.getTropicalSunLongitude(e, (long) ms));
        all.add("getTropicalMoonLongitude", (e, ms) -> Moon.getTropicalMoonLongitude(e, (long) ms));
        all.add("dateToJulianDay", (e, ms) -> Ayanamsa.dateToJulianDay((long) ms));
        all.add("getSiderealSunLongitude:lahiri", (e, ms) -> Sun.getSiderealSunLongitude(e, (long) ms, lahiri));
        all.add("getSiderealMoonLongitude:lahiri", (e, ms) -> Moon.getSiderealMoonLongitude(e, (long) ms, lahiri));
        all.addVector("getSunPosition", fields, (e, ms) -> {
            SunPosition p = Sun.getSunPosition(e, (long) ms);
            return new double[] {p.longitude(), p.latitude(), p.distance()};
        });
        all.addVector("getMoonPosition", fields, (e, ms) -> {
            MoonPosition p = Moon.getMoonPosition(e, (long) ms);
            return new double[] {p.longitude(), p.latitude(), p.distance()};
        });
        all.addVector("getMoonPositionForTrack", fields, (e, ms) -> {
            MoonPosition p = Moon.getMoonPositionForTrack(e, (long) ms);
            return new double[] {p.longitude(), p.latitude(), p.distance()};
        });
        for (PlanetBody body : PlanetBody.values()) {
            all.addVector("getPlanetPosition:" + body.name().toLowerCase(Locale.ROOT), fields, (e, ms) -> {
                PlanetPosition p = Planet.getPlanetPosition(e, body, (long) ms);
                double longitude = Planet.getTropicalPlanetLongitude(e, body, (long) ms);
                return new double[] {longitude, p.latitude(), p.distance()};
            });
        }
        for (AyanamsaType type : AyanamsaType.values()) {
            all.add("computeAyanamsa:" + type.value(), (e, ms) -> Ayanamsa.computeAyanamsa((long) ms, type));
        }
        Accessors.Function gast = (e, ms) -> Topocentric.gastDegrees(
            e, DeltaT.ttDaysSinceJ2000((long) ms), Topocentric.utDays((long) ms));
        all.add("gastDegrees", gast);
        all.add("greenwichApparentSiderealDegrees",
            (e, ms) -> Topocentric.greenwichApparentSiderealDegrees(e, (long) ms));
        GeoLocation pune = new GeoLocation(18.5204, 73.8567, 560.0);
        // No elevation is 0.
        GeoLocation polar = new GeoLocation(78.2232, 15.6267);
        for (GeoLocation place : List.of(pune, polar)) {
            String name = place == pune ? "pune" : "polar";
            double elevation = place == pune ? 560 : 0;
            all.addVector("observerVector:" + name, AXES, (e, ms) -> Topocentric.observerVector(
                place.latitude(), place.longitude(), elevation, gast.at(e, ms)));
            all.add("sunAltitudeDegrees:" + name,
                (e, ms) -> Horizon.bodyAltitudeDegrees(e, (long) ms, place, HorizonBody.SUN));
            all.add("moonAltitudeDegrees:" + name,
                (e, ms) -> Horizon.bodyAltitudeDegrees(e, (long) ms, place, HorizonBody.MOON));
            all.add("isSunAboveHorizon:" + name,
                (e, ms) -> Horizon.isSunAboveHorizon(e, (long) ms, place) ? 1 : 0);
        }
        all.addVector("eclipticToEquatorial", AXES, (e, ms) -> {
            MoonPosition p = Moon.getMoonPosition(e, (long) ms);
            double t = DeltaT.julianCenturiesTt((long) ms);
            return Topocentric.eclipticToEquatorial(e, p.longitude(), p.latitude(), p.distance(), t);
        });
        double[] synthetic = {0.3, -0.7, 0.5};
        all.add("altitudeDegrees:synthetic", (e, ms) -> Topocentric.altitudeDegrees(
            synthetic, pune.latitude(), pune.longitude(), gast.at(e, ms)));

        Golden golden = Golden.read("astronomy/positions-golden.json");
        all.check(golden, instants(golden), golden.get("cases"), golden.get("caseInstants").nums());

        double[] altitudes = golden.get("refractionAltitudes").nums();
        double[] values = golden.get("refractionValues").nums();
        assertTrue(altitudes.length > 700 && altitudes.length == values.length);
        for (int i = 0; i < altitudes.length; i++) {
            assertEquals(values[i], Topocentric.refractionDegrees(altitudes[i]), "refraction at " + altitudes[i]);
        }
    }

    @Test
    void longitudeCacheIsBitIdenticalToTypeScript() {
        Accessors all = new Accessors();
        for (LongitudeCacheMode mode : LongitudeCacheMode.values()) {
            String name = "longitudeCache:" + mode.name().toLowerCase(Locale.ROOT) + ":";
            all.add(name + "moon", (e, ms) -> cache(e, mode).getMoon((long) ms));
            all.add(name + "sun", (e, ms) -> cache(e, mode).getSun((long) ms));
            all.add(name + "tropicalMoon", (e, ms) -> cache(e, mode).getTropicalMoon((long) ms));
            all.add(name + "tropicalSun", (e, ms) -> cache(e, mode).getTropicalSun((long) ms));
        }
        Golden golden = Golden.read("astronomy/cache-golden.json");
        all.check(golden, instants(golden), golden.get("cases"), golden.get("caseInstants").nums());
    }

    private static LongitudeCache cache(Ephemeris ephemeris, LongitudeCacheMode mode) {
        return new LongitudeCache(ephemeris, AyanamsaType.LAHIRI, mode);
    }

    @Test
    void longitudeCacheKeepsExactInstantsAndSharesItsBlocks() {
        Ephemeris ephemeris = new Ephemeris();
        long ms = 1_736_856_000_000L;
        LongitudeCache exact = new LongitudeCache(ephemeris, AyanamsaType.RAMAN, LongitudeCacheMode.EXACT);
        double first = exact.getMoon(ms);
        assertEquals(first, exact.getMoon(ms));
        assertNotEquals(first, exact.getMoon(ms + 1));
        // Four quantities at one instant are four entries.
        exact.getSun(ms);
        exact.getTropicalSun(ms);
        exact.getTropicalMoon(ms);
        assertEquals(List.of(1, 5, 5), List.of(exact.hits(), exact.misses(), exact.size()));

        LongitudeCache one = cache(ephemeris, LongitudeCacheMode.INTERPOLATED);
        LongitudeCache two = new LongitudeCache(ephemeris, AyanamsaType.RAMAN, LongitudeCacheMode.INTERPOLATED);
        one.getMoon(ms);
        two.getMoon(ms + 1);
        two.getTropicalMoon(ms);
        two.getTropicalSun(ms);
        assertEquals(List.of(0, 1), List.of(one.hits(), one.misses()));
        assertEquals(List.of(2, 1, 2), List.of(two.hits(), two.misses(), two.size()));
    }

    @Test
    void aDatePastTheRangeOfJavaScriptIsRefused() {
        Ephemeris e = new Ephemeris();
        long last = 8_640_000_000_000_000L;
        AyanamsaType lahiri = AyanamsaType.LAHIRI;
        for (long ms : new long[] {last + 1, -last - 1, Long.MAX_VALUE, Long.MIN_VALUE}) {
            for (Executable call : List.<Executable>of(
                () -> Ayanamsa.computeAyanamsa(ms, lahiri),
                () -> Sun.getSiderealSunLongitude(e, ms, lahiri),
                () -> Moon.getSiderealMoonLongitude(e, ms, lahiri))) {
                assertEquals(PanchangErrorCode.INVALID_DATE,
                    assertThrows(PanchangException.class, call).code());
            }
        }
        Ayanamsa.computeAyanamsa(last, lahiri);
    }
}

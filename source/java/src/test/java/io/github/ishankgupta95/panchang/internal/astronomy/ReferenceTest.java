package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LocalSolarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LunarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.SolarView;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon.MoonPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun.SunPosition;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.testing.Errors;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.LongToDoubleFunction;
import org.junit.jupiter.api.Test;

/**
 * Against {@code testdata/reference/}: JPL Horizons, the US Naval Observatory and NASA's eclipse canon, which do not
 * come from the TypeScript. The bounds are the TypeScript's own.
 */
class ReferenceTest {
    private static final long DAY = 86_400_000;
    private static final double J2000_JD = 2_451_545;

    private final Ephemeris e = new Ephemeris();

    private static long utcOfTt(double jdTt) {
        double ttDays = jdTt - J2000_JD;
        double ms = DeltaT.J2000_MS + ttDays * DAY;
        for (int i = 0; i < 3; i++) {
            ms += (ttDays - DeltaT.ttDaysSinceJ2000((long) ms)) * DAY;
        }
        return (long) ms;
    }

    /** Seconds from a Julian date of TT to {@code ms}. */
    private static double secondsAfterTt(long ms, double jdTt) {
        return (DeltaT.ttDaysSinceJ2000(ms) + J2000_JD - jdTt) * 86400;
    }

    /** A civil date and a time such as {@code 06:23}, at an offset from UTC. */
    private static long local(String date, String time, double offsetHours) {
        long midnight = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        String[] parts = time.split(":");
        long minutes = Long.parseLong(parts[0]) * 60 + Long.parseLong(parts[1]);
        return midnight + minutes * 60_000 - (long) (offsetHours * 3_600_000);
    }

    private static GeoLocation at(double latitude, double longitude) {
        return new GeoLocation(latitude, longitude, null);
    }

    private static GeoLocation place(Golden of) {
        return at(of.get("latitude").num(), of.get("longitude").num());
    }

    private static double num(Golden row, String key) {
        return row.get(key).num();
    }

    private static String str(Golden row, String key) {
        return row.get(key).str();
    }

    @Test
    void deltaTAgainstHorizons() {
        Golden horizons = Golden.reference("horizons-deltat");
        double[] jd = horizons.get("jd").nums();
        double[] years = horizons.get("year").nums();
        double[] seconds = horizons.get("deltaTSeconds").nums();
        Errors errors = new Errors();
        for (int i = 0; i < jd.length; i++) {
            // Later leap seconds are not known, and Horizons holds the last.
            if (years[i] <= 2010) {
                errors.add("ΔT, s", DeltaT.deltaTSeconds((long) ((jd[i] - 2_440_587.5) * DAY)) - seconds[i]);
            }
        }
        errors.check("ΔT, s", 1);
        assertEquals(12, errors.count("ΔT, s"));
    }

    private static void checkPositions(
        Golden horizons, String body, String part, double bound, LongToDoubleFunction f) {
        double[] epochs = horizons.get("jdTt").nums();
        List<Golden> rows = horizons.get("positions").get(body).items();
        assertEquals(250, epochs.length);
        assertEquals(epochs.length, rows.size());
        Errors errors = new Errors();
        String name = body + " " + part + ", arcsec";
        for (int i = 0; i < epochs.length; i++) {
            double d = (f.applyAsDouble(utcOfTt(epochs[i])) - num(rows.get(i), part)) % 360;
            errors.add(name, (d > 180 ? d - 360 : d <= -180 ? d + 360 : d) * 3600);
        }
        errors.check(name, bound);
    }

    @Test
    void positionsAgainstHorizons() {
        Golden horizons = Golden.reference("horizons-positions");
        assertEquals("TT", str(horizons, "timeScale"));
        checkPositions(horizons, "Sun", "elon", 0.5, ms -> Sun.getTropicalSunLongitude(e, ms));
        checkPositions(horizons, "Moon", "elon", 1.6, ms -> Moon.getTropicalMoonLongitude(e, ms));
        checkPositions(horizons, "Sun", "elat", 1.5, ms -> Sun.getSunPosition(e, ms).latitude());
        checkPositions(horizons, "Moon", "elat", 2.0, ms -> Moon.getMoonPosition(e, ms).latitude());
        Map.of("Mercury", 0.7, "Venus", 1.5, "Mars", 2.0, "Jupiter", 1.2, "Saturn", 1.2).forEach((name, bound) -> {
            PlanetBody body = PlanetBody.valueOf(name.toUpperCase());
            checkPositions(horizons, name, "elon", bound, ms -> Planet.getTropicalPlanetLongitude(e, body, ms));
        });
    }

    private OptionalLong riseOrSet(String event, long start, GeoLocation place) {
        OptionalLong found;
        try {
            found = switch (event) {
                case "sunrise" -> OptionalLong.of(Sunrise.computeSunrise(e, start, place, 2));
                case "sunset" -> OptionalLong.of(Sunrise.computeSunset(e, start, place, 2));
                case "moonrise" -> Moonrise.getMoonrise(e, start, place, 2);
                default -> Moonrise.getMoonset(e, start, place, 2);
            };
        } catch (PanchangException error) {
            assertTrue(error.code() == PanchangErrorCode.NO_SUNRISE || error.code() == PanchangErrorCode.NO_SUNSET);
            return OptionalLong.empty();
        }
        boolean today = found.isPresent() && found.getAsLong() >= start && found.getAsLong() < start + DAY;
        return today ? found : OptionalLong.empty();
    }

    @Test
    void riseAndSetAgainstTheNavalObservatory() {
        List<Golden> rows = Golden.reference("usno-riseset").get("rows").items();
        assertEquals(72, rows.size());
        assertTrue(rows.stream().anyMatch(row -> Math.abs(num(row, "latitude")) >= 80));
        Errors errors = new Errors();
        rows.parallelStream().forEach(row -> {
            String date = str(row, "date");
            double offset = num(row, "tz");
            for (String event : List.of("sunrise", "sunset", "moonrise", "moonset")) {
                OptionalLong got = riseOrSet(event, local(date, "00:00", offset), place(row));
                String published = str(row, event);
                assertEquals(published != null, got.isPresent(), event + " of " + row);
                if (published != null) {
                    double seconds = (got.getAsLong() - local(date, published, offset)) / 1000.0;
                    errors.add(event.startsWith("sun") ? "Sun, s" : "Moon, s", seconds);
                }
            }
        });
        for (String body : List.of("Sun, s", "Moon, s")) {
            errors.check(body, 60);
            assertTrue(Math.abs(errors.mean(body)) < 10);
        }
        assertEquals(236, errors.count("Sun, s") + errors.count("Moon, s"));
    }

    private static void addDuration(Errors errors, String name, OptionalLong begin, OptionalLong end, double want) {
        if (want > 0 && begin.isPresent() && end.isPresent()) {
            errors.add(name, (end.getAsLong() - begin.getAsLong()) / 60_000.0 - want);
        }
    }

    private void compareLunar(Golden row, Errors errors) {
        double jd = num(row, "jdGreatestTt");
        long greatest = utcOfTt(jd);
        String kind = switch (str(row, "kind")) {
            case "T" -> "total";
            case "P" -> "partial";
            default -> "penumbral";
        };
        long opposition = Lunation.searchMoonPhase(e, 180, greatest - 3 * DAY, 8).getAsLong();
        LunarEclipse eclipse = EclipseGeometry.findLunarEclipse(e, opposition).orElseThrow();
        assertEquals(kind, eclipse.kind().value(), row.toString());
        double umbral = num(row, "umbralMagnitude");
        errors.add("peak, s", secondsAfterTt(eclipse.peak(), jd));
        errors.add("penumbral magnitude", eclipse.penumbralMagnitude() - num(row, "penumbralMagnitude"));
        errors.add("umbral magnitude", eclipse.umbralMagnitude() - umbral);
        addDuration(errors, "penumbral, min", OptionalLong.of(eclipse.penumbralBegin()),
            OptionalLong.of(eclipse.penumbralEnd()), num(row, "penumbralDurationMin"));
        addDuration(errors, "partial, min", eclipse.partialBegin(), eclipse.partialEnd(),
            num(row, "partialDurationMin"));
        addDuration(errors, "total, min", eclipse.totalBegin(), eclipse.totalEnd(), num(row, "totalDurationMin"));

        EclipseInfo info =
            Eclipse.getUpcomingLunarEclipse(e, greatest - 3 * DAY, at(28.6139, 77.2090), 6, Language.EN);
        assertNotNull(info, row.toString());
        assertTrue(Math.abs(info.peak().toEpochMilli() - greatest) < DAY);
        double magnitude = info.magnitude();
        double obscuration = info.obscuration();
        errors.add("published magnitude", magnitude - umbral);
        assertTrue(obscuration >= 0 && obscuration <= 1);
        if (magnitude < 0) {
            errors.add("negative", 0);
        }
        if (magnitude > 1) {
            errors.add("above one", 0);
        }
        // So near to touching that the two sources can disagree on the kind.
        if (Math.abs(umbral) < 0.002 || Math.abs(umbral - 1) < 0.002) {
            errors.add("boundary", 0);
        } else {
            assertEquals(kind, magnitude >= 1 ? "total" : magnitude > 0 ? "partial" : "penumbral", row.toString());
        }
        if (kind.equals("penumbral")) {
            assertEquals(0, obscuration);
        }
        if (kind.equals("partial") && umbral > 0.05 && umbral < 0.95) {
            // An area, not a diameter.
            assertNotEquals(magnitude, obscuration);
            errors.add(obscuration < magnitude ? "less area" : "more area", 0);
        }
    }

    @Test
    void lunarEclipsesAgainstTheCanon() {
        List<Golden> rows = Golden.reference("nasa-eclipses").get("lunar").items();
        assertEquals(457, rows.size());
        Errors errors = new Errors();
        rows.parallelStream().forEach(row -> compareLunar(row, errors));
        errors.check("peak, s", 4.5);
        errors.check("penumbral magnitude", 0.0004);
        errors.check("umbral magnitude", 0.0007);
        errors.check("penumbral, min", 1.2);
        errors.check("partial, min", 0.5);
        errors.check("total, min", 1.1);
        errors.check("published magnitude", 0.0007);
        assertEquals(169, errors.count("negative"));
        assertEquals(166, errors.count("above one"));
        assertTrue(errors.count("boundary") < 10);
        assertTrue(errors.count("less area") > 0 && errors.count("more area") > 0);
    }

    /** How far the Moon's shadow axis passes from the Earth's centre, in Earth radii. */
    private double shadowAxisDistance(long ms) {
        double t = DeltaT.ttDaysSinceJ2000(ms) / 36525;
        SunPosition sun = Sun.getSunPosition(e, ms);
        MoonPosition moon = Moon.getMoonPosition(e, ms);
        double[] s = Topocentric.eclipticToEquatorial(e, sun.longitude(), sun.latitude(), sun.distance(), t);
        double[] m = Topocentric.eclipticToEquatorial(
            e, moon.longitude(), moon.latitude(), moon.distance() / Frame.AU_KM, t);
        double[] u = {m[0] - s[0], m[1] - s[1], m[2] - s[2]};
        double length = OwnMath.hypot(u[0], u[1], u[2]);
        double along = (m[0] * u[0] + m[1] * u[1] + m[2] * u[2]) / length;
        double[] p = new double[3];
        for (int i = 0; i < 3; i++) {
            p[i] = m[i] - along * u[i] / length;
        }
        return OwnMath.hypot(p[0], p[1], p[2]) * Frame.AU_KM / Topocentric.EARTH_EQUATORIAL_RADIUS_KM;
    }

    /** Where {@code f} is least within {@code reach} of {@code centre}, to a tenth of a second. */
    private static long least(LongToDoubleFunction f, long centre, long reach) {
        long best = centre;
        double value = f.applyAsDouble(centre);
        long span = reach;
        for (long step : new long[] {60_000, 2_000, 100}) {
            long middle = best;
            for (long ms = middle - span; ms <= middle + span; ms += step) {
                double candidate = f.applyAsDouble(ms);
                if (candidate < value) {
                    value = candidate;
                    best = ms;
                }
            }
            span = step;
        }
        return best;
    }

    private void compareSolar(Golden row, Errors errors) {
        double jd = num(row, "jdGreatestTt");
        long greatest = utcOfTt(jd);
        long peak = least(this::shadowAxisDistance, greatest, 1_800_000);
        errors.add("gamma", shadowAxisDistance(peak) - Math.abs(num(row, "gamma")));
        errors.add("peak, s", secondsAfterTt(peak, jd));

        GeoLocation place = at(num(row, "greatestLatitude"), num(row, "greatestLongitude"));
        long conjunction = Lunation.searchMoonPhase(e, 0, greatest - 2 * DAY, 5).getAsLong();
        LocalSolarEclipse eclipse = EclipseGeometry.findLocalSolarEclipse(e, conjunction, place).orElseThrow();
        double altitude = num(row, "greatestSunAltitude");
        double magnitude = num(row, "magnitude");
        errors.add("altitude, deg", eclipse.peakAltitude() - altitude);
        if (Math.abs(magnitude - 1) < 0.025) {
            // The place is rounded to a degree, which can decide between total and annular.
            errors.add("nearly central", 0);
            return;
        }
        List<String> kinds = switch (str(row, "kind")) {
            case "T" -> List.of("total");
            case "A" -> List.of("annular");
            case "H" -> List.of("total", "annular");
            default -> List.of("partial");
        };
        assertTrue(kinds.contains(eclipse.kind().value()), row.toString());
        boolean partial = str(row, "kind").equals("P");
        if (!partial && altitude < 5) {
            errors.add("central and grazing", 0);
            return;
        }
        // The canon gives a central eclipse the ratio of the diameters.
        SolarView view = EclipseGeometry.solarViewAt(e, eclipse.peak(), place);
        double ours = partial ? eclipse.magnitude() : view.moonSemidiameter() / view.sunSemidiameter();
        errors.add("magnitude", ours - magnitude);
    }

    @Test
    void solarEclipsesAgainstTheCanon() {
        List<Golden> rows = Golden.reference("nasa-eclipses").get("solar").items();
        assertEquals(452, rows.size());
        Errors errors = new Errors();
        rows.parallelStream().forEach(row -> compareSolar(row, errors));
        errors.check("gamma", 0.0002);
        errors.check("peak, s", 3);
        errors.check("altitude, deg", 1.2);
        errors.check("magnitude", 0.002);
        assertEquals(376, errors.count("magnitude"));
        assertEquals(72, errors.count("nearly central"));
        assertEquals(4, errors.count("central and grazing"));
    }

    /** An eclipse as listed for a city. */
    private record Listed(Golden site, Golden row) {
        long time(String key) {
            return local(str(row, "date"), str(row, key), num(site, "utcOffsetHours"));
        }

        long noon() {
            return local(str(row, "date"), "12:00", num(site, "utcOffsetHours"));
        }

        /** A flag says the time is of sunrise or sunset, not of the contact. */
        boolean atHorizon(String key) {
            return !str(row, key + "Flag").isEmpty();
        }
    }

    private static List<Listed> listed(Golden cities) {
        List<Golden> sites = cities.get("sites").items();
        assertEquals(10, sites.size());
        List<Listed> all = sites.stream()
            .flatMap(site -> site.get("eclipses").items().stream().map(row -> new Listed(site, row)))
            .toList();
        assertEquals(788, all.size());
        return all;
    }

    private Optional<LocalSolarEclipse> localEclipse(Listed of) {
        OptionalLong conjunction = Lunation.searchMoonPhase(e, 0, of.noon() - 2 * DAY, 5);
        return EclipseGeometry.findLocalSolarEclipse(e, conjunction.getAsLong(), place(of.site));
    }

    private static void addTime(Errors errors, String name, Listed of, String key, long ms) {
        if (of.atHorizon(key)) {
            errors.add("clipped", 0);
        } else {
            errors.add(name, (ms - of.time(key)) / 1000.0);
        }
    }

    @Test
    void localSolarEclipsesAgainstTheCatalogue() {
        Errors errors = new Errors();
        listed(Golden.reference("nasa-eclipse-local")).parallelStream().forEach(of -> {
            LocalSolarEclipse eclipse = localEclipse(of).orElseThrow();
            addTime(errors, "first contact, s", of, "begins", eclipse.partialBegin());
            addTime(errors, "last contact, s", of, "ends", eclipse.partialEnd());
            addTime(errors, "maximum, s", of, "maximum", eclipse.peak());
            if (of.atHorizon("maximum")) {
                return;
            }
            boolean known = str(of.row, "date").compareTo("2003") < 0;
            errors.add(known ? "until 2002, s" : "from 2003, s", (eclipse.peak() - of.time("maximum")) / 1000.0);
            errors.add("altitude, deg", eclipse.peakAltitude() - num(of.row, "sunAltitudeDeg"));
            errors.add("azimuth, deg", eclipse.peakAzimuth() - num(of.row, "sunAzimuthDeg"));
            errors.add("magnitude", eclipse.magnitude() - num(of.row, "magnitude"));
            errors.add("obscuration", eclipse.obscuration() - num(of.row, "obscuration"));
        });
        errors.check("first contact, s", 80);
        errors.check("maximum, s", 80);
        errors.check("last contact, s", 80);
        errors.check("altitude, deg", 0.8);
        errors.check("azimuth, deg", 0.8);
        errors.check("magnitude", 0.004);
        errors.check("obscuration", 0.004);
        errors.check("until 2002, s", 50);
        assertTrue(Math.abs(errors.mean("until 2002, s")) < 2);
        // The catalogue guessed a larger ΔT for years that were still to come.
        assertTrue(errors.mean("from 2003, s") > 5 && errors.mean("from 2003, s") < 30);
        assertEquals(370, errors.count("clipped"));
    }

    @Test
    void publishedSolarEclipsesAgainstTheCatalogue() {
        List<Listed> all = listed(Golden.reference("nasa-eclipse-local"));
        Golden firstSite = all.get(0).site;
        Errors errors = new Errors();
        all.parallelStream().forEach(of -> {
            EclipseInfo info =
                Eclipse.getUpcomingSolarEclipse(e, of.noon() - 2 * DAY, place(of.site), 4, Language.EN);
            assertNotNull(info, of.toString());
            String kind = switch (str(of.row, "localType").toLowerCase()) {
                case "p" -> "partial";
                case "a" -> "annular";
                default -> "total";
            };
            assertEquals(kind, info.subtype().value(), of.toString());
            assertFalse(info.description().contains("not visible"));
            double obscuration = num(of.row, "obscuration");
            if (of.atHorizon("maximum")) {
                // Described as seen at sunrise or sunset, which is what the catalogue has then.
                String before = info.description().substring(0, info.description().indexOf('%'));
                double percent = Double.parseDouble(before.substring(before.lastIndexOf(' ') + 1));
                errors.add("as seen, percent", percent - obscuration * 100);
            } else if (of.site == firstSite) {
                assertTrue(Math.abs(info.peak().toEpochMilli() - of.time("maximum")) < 6 * 3_600_000);
                errors.add("magnitude", info.magnitude() - num(of.row, "magnitude"));
                errors.add("obscuration", info.obscuration() - obscuration);
            }
        });
        errors.check("magnitude", 0.004);
        errors.check("obscuration", 0.004);
        errors.check("as seen, percent", 6);
        assertEquals(66, errors.count("magnitude"));
        assertEquals(126, errors.count("as seen, percent"));
    }

    @Test
    void anEclipseTheCatalogueDoesNotListIsNotSeen() {
        List<Listed> all = listed(Golden.reference("nasa-eclipse-local"));
        Listed sydney = all.stream()
            .filter(of -> str(of.site, "name").equals("Sydney, Australia") && str(of.row, "date").equals("2028-07-22"))
            .findFirst().orElseThrow();
        assertEquals("t", str(sydney.row, "localType"));
        assertEquals("total", localEclipse(sydney).orElseThrow().kind().value());

        List<Listed> london = all.stream().filter(of -> str(of.site, "name").equals("London, England")).toList();
        List<String> dates = london.stream().map(of -> str(of.row, "date")).toList();
        // As far as the TypeScript goes. The catalogue leaves out 1956-12-02, which ends with the Sun a quarter of a
        // degree up.
        List<Golden> unlisted = Golden.reference("nasa-eclipses").get("solar").items().stream()
            .filter(row -> str(row, "date").compareTo("1901") >= 0 && str(row, "date").compareTo("2000") < 0)
            .filter(row -> !dates.contains(str(row, "date")))
            .limit(60)
            .toList();
        assertEquals(60, unlisted.size());
        for (Golden row : unlisted) {
            long greatest = utcOfTt(num(row, "jdGreatestTt"));
            long conjunction = Lunation.searchMoonPhase(e, 0, greatest - 2 * DAY, 5).getAsLong();
            EclipseGeometry.findLocalSolarEclipse(e, conjunction, place(london.get(0).site)).ifPresent(found ->
                assertFalse(found.beginAltitude() > 0 || found.endAltitude() > 0, row + " " + Instant.ofEpochMilli(
                    found.peak())));
        }
    }
}

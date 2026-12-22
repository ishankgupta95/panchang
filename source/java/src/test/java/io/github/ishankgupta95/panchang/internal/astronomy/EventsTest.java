package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.Lunation.MoonQuarter;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon.NewMoonBounds;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon.NewMoonCache;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.Direction;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.RiseSetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.RiseSetKey;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSetCache.EventKey;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseEvent;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/** {@code riseset-golden.json} and {@code lunation-golden.json}. */
class EventsTest {
    private static final Golden RISESET = Golden.read("astronomy/riseset-golden.json");
    private static final Golden LUNATION = Golden.read("astronomy/lunation-golden.json");

    private final Ephemeris ephemeris = new Ephemeris();

    private static RiseSetBody body(Golden of) {
        return switch (of.get("body").str()) {
            case "sun" -> RiseSetBody.SUN;
            case "moon" -> RiseSetBody.MOON;
            default -> throw new IllegalArgumentException(of.toString());
        };
    }

    private static Direction direction(Golden of) {
        return switch ((int) of.get("direction").whole()) {
            case 1 -> Direction.RISE;
            case -1 -> Direction.SET;
            default -> throw new IllegalArgumentException(of.toString());
        };
    }

    private static GeoLocation location(Golden of) {
        return new GeoLocation(of.get("latitude").num(), of.get("longitude").num(), of.get("elevation").num());
    }

    private static GeoLocation place(Golden of) {
        String name = of.get("location").str();
        return RISESET.get("locations").items().stream()
            .filter(l -> l.get("name").str().equals(name)).map(EventsTest::location).findFirst().orElseThrow();
    }

    private static OptionalLong wholeOrNull(Golden of) {
        return of.value() == null ? OptionalLong.empty() : OptionalLong.of(of.whole());
    }

    @Test
    void daysOfRiseAndSetMatchTypeScript() {
        List<Golden> days = RISESET.get("dayCases").items();
        List<Golden> canonical = RISESET.get("canonicalCases").items();
        assertEquals(560, days.size());
        assertEquals(28, canonical.size());
        for (Golden c : days) {
            assertArrayEquals(c.get("events").nums(), RiseSet.dayEvents(
                ephemeris, body(c), direction(c), location(c), c.get("dayIndex").whole()), c.toString());
        }
        for (Golden c : canonical) {
            assertArrayEquals(c.get("events").nums(), RiseSetCache.canonicalDayEvents(
                ephemeris, body(c), direction(c), place(c), c.get("dayIndex").whole()), c.toString());
        }
    }

    /** Two of these ports' keys are equal exactly when the TypeScript's two strings are. */
    @Test
    void riseAndSetKeysAreEqualWhenTypeScriptsAre() {
        List<Golden> cases = RISESET.get("keyCases").items();
        assertEquals(6, cases.size());
        for (Golden a : cases) {
            for (Golden b : cases) {
                assertEquals(a.get("scanKey").equals(b.get("scanKey")), key(a).place().equals(key(b).place()));
                assertEquals(a.get("eventKey").equals(b.get("eventKey")), key(a).equals(key(b)));
            }
        }
        RiseSetKey zero = RiseSetKey.of(RiseSetBody.SUN, new GeoLocation(0, 0), 1);
        assertEquals(zero, RiseSetKey.of(RiseSetBody.SUN, new GeoLocation(-0.0, 0, -0.0), 1));
        assertNotEquals(zero, RiseSetKey.of(RiseSetBody.SUN, new GeoLocation(Double.MIN_NORMAL, 0), 1));
    }

    private static EventKey key(Golden of) {
        Golden inputs = of.get("inputs");
        return new EventKey(
            RiseSetKey.of(body(inputs), location(inputs), inputs.get("dayIndex").whole()), direction(inputs));
    }

    @Test
    void riseAndSetSearchesMatchTypeScript() {
        List<Golden> resolve = RISESET.get("resolveCases").items();
        int empty = 0;
        for (Golden c : resolve) {
            OptionalLong got = RiseSetCache.resolveEvent(
                ephemeris, body(c), direction(c), c.get("fromMs").whole(), place(c), c.get("limitDays").num());
            assertEquals(wholeOrNull(c.get("result")), got, c.toString());
            empty += got.isEmpty() ? 1 : 0;
        }
        assertTrue(empty > 0 && empty < resolve.size() && resolve.size() == 672);

        List<Golden> wrappers = RISESET.get("wrapperCases").items();
        assertEquals(140, wrappers.size());
        int refused = 0;
        empty = 0;
        for (Golden c : wrappers) {
            if (c.get("error").value() != null) {
                PanchangException error = assertThrows(PanchangException.class, () -> wrapper(c), c.toString());
                assertEquals(c.get("error").str(), error.code().name());
                refused++;
            } else {
                OptionalLong got = wrapper(c);
                assertEquals(wholeOrNull(c.get("result")), got, c.toString());
                empty += got.isEmpty() ? 1 : 0;
            }
        }
        assertTrue(refused > 0 && empty > 0 && refused + empty < wrappers.size());
    }

    private OptionalLong wrapper(Golden of) {
        long from = of.get("fromMs").whole();
        double limit = of.get("limitDays").num();
        GeoLocation place = place(of);
        return switch (of.get("fn").str()) {
            case "computeSunrise" -> OptionalLong.of(Sunrise.computeSunrise(ephemeris, from, place, limit));
            case "computeSunset" -> OptionalLong.of(Sunrise.computeSunset(ephemeris, from, place, limit));
            case "getMoonrise" -> Moonrise.getMoonrise(ephemeris, from, place, limit);
            case "getMoonset" -> Moonrise.getMoonset(ephemeris, from, place, limit);
            default -> throw new IllegalArgumentException(of.toString());
        };
    }

    @Test
    void aSearchStopsAtTheRangeOfTheSolver() {
        long day = 86_400_000;
        long last = (1L << 52) / day - 1;
        GeoLocation pune = new GeoLocation(18.52, 73.86);
        RiseSetCache.resolveEvent(ephemeris, RiseSetBody.SUN, Direction.RISE, (last - 1) * day, pune, 0);
        for (long from : new long[] {(last + 1) * day - 1, -(last + 2) * day, Long.MAX_VALUE, Long.MIN_VALUE}) {
            PanchangException error = assertThrows(PanchangException.class, () -> RiseSetCache.resolveEvent(
                ephemeris, RiseSetBody.SUN, Direction.RISE, from, pune, 0));
            assertEquals(PanchangErrorCode.INVALID_DATE, error.code());
        }
    }

    @Test
    void moonPhasesMatchTypeScript() {
        long[] instants = LUNATION.get("instants").items().stream().mapToLong(Golden::whole).toArray();
        assertEquals(421, instants.length);
        assertArrayEquals(LUNATION.get("elongation").nums(),
            Arrays.stream(instants).mapToDouble(ms -> Lunation.moonSunElongation(ephemeris, ms)).toArray());

        Golden searches = LUNATION.get("searches");
        assertEquals(List.of("t0", "t90", "t180", "t270", "t137.5", "t0_narrow"), searches.keys());
        List<Golden> quarters = each("quarters", instants);
        List<Golden> bounds = each("bounds", instants);
        List<Golden> cached = each("cached", instants);
        NewMoonCache cache = new NewMoonCache();
        for (int i = 0; i < instants.length; i++) {
            long ms = instants[i];
            for (String name : searches.keys()) {
                boolean narrow = name.equals("t0_narrow");
                double target = narrow ? 0 : Double.parseDouble(name.substring(1));
                assertEquals(wholeOrNull(searches.get(name).items().get(i)),
                    Lunation.searchMoonPhase(ephemeris, target, ms, narrow ? 0.5 : 45), name + " from " + ms);
            }
            Golden quarter = quarters.get(i);
            MoonQuarter first = Lunation.searchMoonQuarter(ephemeris, ms);
            assertEquals(new MoonQuarter((int) quarter.get("quarter").whole(), quarter.get("time").whole()), first);
            assertEquals(new MoonQuarter((int) quarter.get("nextQuarter").whole(), quarter.get("nextTime").whole()),
                Lunation.nextMoonQuarter(ephemeris, first));
            assertEquals(bounds(bounds.get(i)), NewMoon.boundingNewMoons(ephemeris, ms));
            assertEquals(bounds(cached.get(i)), cache.bounding(ephemeris, ms));
        }
        assertTrue(cache.hits() > 0);
        assertEquals(instants.length, cache.hits() + cache.misses());
    }

    private static List<Golden> each(String key, long[] instants) {
        List<Golden> list = LUNATION.get(key).items();
        assertEquals(instants.length, list.size());
        return list;
    }

    private static NewMoonBounds bounds(Golden of) {
        return new NewMoonBounds(of.get("prev").whole(), of.get("next").whole());
    }

    @Test
    void listsOfMoonPhasesMatchTypeScript() {
        List<Golden> ranges = LUNATION.get("phasesInRange").items();
        assertEquals(5, ranges.size());
        for (Golden c : ranges) {
            int year = (int) c.get("year").whole();
            check(c, MoonPhase.computeMoonPhasesInRange(
                ephemeris, Timezones.utcDateMs(year, 0, 1), Timezones.utcDateMs(year + 1, 0, 1) - 1));
        }
        List<Golden> years = LUNATION.get("phasesForYear").items();
        assertEquals(4, years.size());
        Zones zones = Zones.system();
        for (Golden c : years) {
            Timezone timezone = c.get("timezone").value() instanceof Double minutes
                ? new Timezone.Offset(minutes.intValue())
                : new Timezone.Name(c.get("timezone").str());
            check(c, MoonPhase.computeMoonPhasesForYear(ephemeris, (int) c.get("year").whole(), timezone, zones));
        }
        assertEquals(PanchangErrorCode.INVALID_INPUT, assertThrows(PanchangException.class,
            () -> MoonPhase.computeMoonPhasesInRange(ephemeris, 1, 0)).code());
    }

    private static void check(Golden of, List<MoonPhaseEvent> got) {
        List<Golden> want = of.get("events").items();
        assertTrue(want.size() > 40);
        assertEquals(want.stream().map(e -> e.get("phase").str() + " " + e.get("time").whole()).toList(),
            got.stream().map(e -> e.phase().value() + " " + e.time().toEpochMilli()).toList());
    }
}

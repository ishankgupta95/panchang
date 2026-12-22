package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCache;
import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCacheMode;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris.Store;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon.MoonPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun.SunPosition;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.LongSupplier;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What a session has answered before, and to which thread, does not change an answer. */
class SharingTest {
    private static final long HOUR = 3_600_000;
    private static final long DAY = 24 * HOUR;
    private static final int KINDS = 6;
    private static final int QUESTIONS = KINDS * 90;
    private static final int THREADS = 16;

    private static final List<GeoLocation> PLACES = List.of(
        new GeoLocation(18.5204, 73.8567, 560.0),
        new GeoLocation(18.5204, 73.8567, null),
        new GeoLocation(0, -0.0, null),
        new GeoLocation(51.5074, -0.1278, null),
        new GeoLocation(-33.8688, 151.2093, null),
        new GeoLocation(78.2232, 15.6267, null));

    private static long[] bits(double... values) {
        return DoubleStream.of(values).mapToLong(Double::doubleToRawLongBits).toArray();
    }

    private static long orNone(LongSupplier search) {
        try {
            return search.getAsLong();
        } catch (PanchangException error) {
            return Long.MIN_VALUE;
        }
    }

    private static long[] describe(EclipseInfo info) {
        return info == null ? new long[] {Long.MIN_VALUE} : new long[] {
            info.start().toEpochMilli(),
            info.peak().toEpochMilli(),
            Double.doubleToRawLongBits(info.magnitude()),
            Double.doubleToRawLongBits(info.obscuration())};
    }

    /**
     * The bits of the answer to one question. Every second one asks for an instant a millisecond after the one before
     * it of its kind.
     */
    private static long[] answer(Ephemeris e, int question) {
        int n = question / KINDS;
        long ms = 1_735_689_600_000L + n / 2 * (9 * DAY + 5 * HOUR) + n % 2;
        GeoLocation place = PLACES.get(n / 2 % PLACES.size());
        switch (question % KINDS) {
            case 0:
                return Stream.of(PlanetBody.values()).flatMapToLong(body -> {
                    PlanetPosition p = Planet.getPlanetPosition(e, body, ms);
                    return Arrays.stream(bits(p.longitude(), p.latitude(), p.distance()));
                }).toArray();
            case 1:
                SunPosition sun = Sun.getSunPosition(e, ms);
                MoonPosition moon = Moon.getMoonPosition(e, ms);
                return bits(sun.longitude(), sun.distance(), moon.longitude(), moon.latitude(), moon.distance(),
                    Topocentric.greenwichApparentSiderealDegrees(e, ms));
            case 2:
                LongitudeCache longitudes =
                    new LongitudeCache(e, AyanamsaType.LAHIRI, LongitudeCacheMode.INTERPOLATED);
                return bits(longitudes.getMoon(ms), longitudes.getSun(ms));
            case 3:
                return new long[] {
                    orNone(() -> Sunrise.computeSunrise(e, ms, place, 2)),
                    orNone(() -> Sunrise.computeSunset(e, ms, place, 2)),
                    Moonrise.getMoonrise(e, ms, place, 2).orElse(-1),
                    Moonrise.getMoonset(e, ms, place, 2).orElse(-1)};
            case 4:
                return IntStream.of(0, 90, 180, 270)
                    .mapToLong(target -> Lunation.searchMoonPhase(e, target, ms, 40).orElse(-1))
                    .toArray();
            default:
                // Far apart, so that there are more syzygies than a session keeps.
                long from = ms + n * 160 * DAY;
                long[] lunar = describe(Eclipse.getUpcomingLunarEclipse(e, from, place, 200, Language.EN));
                long[] solar = describe(Eclipse.getUpcomingSolarEclipse(e, from, place, 400, Language.EN));
                return LongStream.concat(
                    Arrays.stream(lunar), Arrays.stream(solar)).toArray();
        }
    }

    /** What a session that has answered nothing says to each question. */
    private static List<long[]> answersOfNewSessions() {
        return IntStream.range(0, QUESTIONS).parallel().mapToObj(i -> answer(new Ephemeris(), i)).toList();
    }

    private static void isWithinLimits(Ephemeris e, int threads) {
        Map<String, Store<?, ?>> stores = Map.ofEntries(
            Map.entry("moonBlocks", e.moonBlocks),
            Map.entry("sunBlocks", e.sunBlocks),
            Map.entry("planets", e.planets),
            Map.entry("tracks", e.tracks),
            Map.entry("frames", e.frames),
            Map.entry("scans", e.scans),
            Map.entry("events", e.events),
            Map.entry("phases", e.phases),
            Map.entry("latitudes", e.latitudes),
            Map.entry("lunar", e.lunar),
            Map.entry("localSolar", e.localSolar));
        stores.forEach((name, store) -> {
            int most = store.limit() + threads - 1;
            assertTrue(0 < store.size() && store.size() <= most, name + ": " + store.size() + " of " + most);
        });
    }

    @Test
    void whatASessionAnsweredBeforeChangesNothing() {
        List<long[]> want = answersOfNewSessions();
        for (int most : new int[] {Integer.MAX_VALUE, 3}) {
            Ephemeris e = new Ephemeris(most);
            // Twice, and back.
            for (int i = 0; i < 3 * QUESTIONS; i++) {
                int question = i < 2 * QUESTIONS ? i % QUESTIONS : 3 * QUESTIONS - 1 - i;
                assertArrayEquals(want.get(question), answer(e, question), "question " + question);
            }
            isWithinLimits(e, 1);
        }
    }

    @Test
    void threadsCanShareASession() throws Exception {
        List<long[]> want = answersOfNewSessions();
        for (int most : new int[] {Integer.MAX_VALUE, 3}) {
            Ephemeris e = new Ephemeris(most);
            ExecutorService pool = Executors.newFixedThreadPool(THREADS);
            List<Future<?>> threads = new ArrayList<>();
            for (int thread = 0; thread < THREADS; thread++) {
                // Threads in pairs, which ask the same at the same time.
                int first = thread / 2 * 67;
                threads.add(pool.submit(() -> {
                    for (int i = 0; i < QUESTIONS; i++) {
                        int question = (i + first) % QUESTIONS;
                        assertArrayEquals(want.get(question), answer(e, question), "question " + question);
                    }
                }));
            }
            pool.shutdown();
            for (Future<?> thread : threads) {
                thread.get();
            }
            isWithinLimits(e, THREADS);
        }
    }
}

package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Cache.ChebyshevLongitude;
import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse.SolarKey;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LocalSolarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LunarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.Frame.Nutation;
import io.github.ishankgupta95.panchang.internal.astronomy.Lunation.PhaseKey;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Planet.PlanetPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.DayEventPair;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.DayFrame;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.PositionTrack;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.RiseSetKey;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.TrackKey;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSetCache.EventKey;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;

/**
 * What the TypeScript keeps in module-level caches, for a session to own. No TypeScript counterpart.
 *
 * <p>Every value here is a function of its key and of nothing else, and a key is the exact input, never a rounded one.
 * So a hit gives the bits a calculation would, whatever ran before, and several threads can share one
 * {@code Ephemeris}: two may calculate the same value at once, and get the same.
 */
public final class Ephemeris {
    /**
     * By Julian centuries of TT. More than one entry is required: {@code RiseSet} reads a Moon and a Sun track at the
     * <i>same</i> instants.
     */
    final Memo<Nutation> nutation = new Memo<>(16);

    /** The Earth's place, by days of TT. A chart interleaves five planets over three distinct Earth epochs. */
    final Memo<double[]> earth = new Memo<>(4);

    /** Interpolants of the <i>tropical</i> longitude, by block number, so that every ayanamsa shares them. */
    final Store<Long, ChebyshevLongitude> moonBlocks;
    final Store<Long, ChebyshevLongitude> sunBlocks;

    /**
     * Every chart entry point rebuilds the natal positions, so a rashi chart, its vargas and its Shadbala each evaluate
     * the same fifteen: five planets at birth and at the two retrograde probes.
     */
    final Store<PlanetKey, PlanetPosition> planets;

    final Store<TrackKey, PositionTrack> tracks;
    /** By day. */
    final Store<Long, DayFrame> frames;
    final Store<RiseSetKey, DayEventPair> scans;
    final Store<EventKey, double[]> events;
    final Store<PhaseKey, OptionalLong> phases;

    /** The Moon's at a syzygy. */
    final Store<Long, Double> latitudes;
    /**
     * By syzygy, and for a solar one the place too. A walk searched again from a later cursor mostly lands on the same
     * millisecond.
     */
    final Store<Long, Optional<LunarEclipse>> lunar;
    final Store<SolarKey, Optional<LocalSolarEclipse>> localSolar;
    /** The Chaitra new moon of {@code core/Samvat.java}, by Gregorian year. */
    private final Store<Integer, Long> chaitra;

    public Ephemeris() {
        this(Integer.MAX_VALUE);
    }

    /** No store holds more than {@code most}, so that a test can empty them all the time. */
    Ephemeris(int most) {
        moonBlocks = new Store<>(Math.min(1024, most));
        sunBlocks = new Store<>(Math.min(1024, most));
        planets = new Store<>(Math.min(256, most));
        tracks = new Store<>(Math.min(1024, most));
        frames = new Store<>(Math.min(8192, most));
        scans = new Store<>(Math.min(20_000, most));
        events = new Store<>(Math.min(20_000, most));
        phases = new Store<>(Math.min(2048, most));
        latitudes = new Store<>(Math.min(256, most));
        lunar = new Store<>(Math.min(64, most));
        localSolar = new Store<>(Math.min(64, most));
        chaitra = new Store<>(Math.min(512, most));
    }

    public long chaitraNewMoon(int gregYear, Supplier<Long> calculate) {
        return chaitra.get(gregYear, calculate);
    }

    record PlanetKey(PlanetBody body, long ms) {
    }

    /** The last few values, by a double that must be equal, not merely close. A value is never changed. */
    static final class Memo<V> {
        private record Entry<V>(double key, V value) {
        }

        private final AtomicReferenceArray<Entry<V>> entries;
        private final AtomicInteger next = new AtomicInteger();

        Memo(int size) {
            entries = new AtomicReferenceArray<>(size);
        }

        V get(double key, DoubleFunction<V> calculate) {
            for (int i = 0; i < entries.length(); i++) {
                Entry<V> entry = entries.get(i);
                if (entry != null && entry.key == key) {
                    return entry.value;
                }
            }
            V value = calculate.apply(key);
            entries.set(Math.floorMod(next.getAndIncrement(), entries.length()), new Entry<>(key, value));
            return value;
        }
    }

    /**
     * Values by their exact input. Emptied when full. Several threads can pass the limit by a few: it is a bound on
     * memory, not a count.
     */
    static final class Store<K, V> {
        private final int limit;
        private final Map<K, V> entries = new ConcurrentHashMap<>();

        Store(int limit) {
            this.limit = limit;
        }

        V get(K key, Supplier<V> calculate) {
            V value = entries.get(key);
            if (value == null) {
                value = calculate.get();
                if (entries.size() >= limit) {
                    entries.clear();
                }
                entries.put(key, value);
            }
            return value;
        }

        int size() {
            return entries.size();
        }

        int limit() {
            return limit;
        }
    }
}

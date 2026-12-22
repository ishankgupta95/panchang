package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris.Store;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongToDoubleFunction;

public final class Cache {
    private Cache() {
    }

    /**
     * Both modes must stay pure functions of the instant: a key coarser than {@code floor(t / BLOCK)}, or a mode chosen
     * adaptively mid-call, makes output depend on call order and leaves {@code findTransitionTime} bisecting a
     * staircase. Blocks are keyed on UTC, so a fit spanning a leap second can be off by that second.
     */
    public enum LongitudeCacheMode {
        EXACT,
        INTERPOLATED
    }

    private static final long DAY_MS = 86_400_000L;

    private static final long MOON_BLOCK_MS = 4 * DAY_MS;
    private static final long SUN_BLOCK_MS = 8 * DAY_MS;

    /**
     * {@code cos(πk / (n-1))}, frozen to V8's values rather than computed: a platform cosine disagrees in the last
     * digit at k = 2 of the Moon's grid, and this grid feeds every interpolated longitude.
     */
    private static final double[] MOON_NODES = {
        1, 0.9396926207859084, 0.766044443118978, 0.5000000000000001, 0.17364817766693041,
        -0.1736481776669303, -0.4999999999999998, -0.7660444431189779, -0.9396926207859083, -1
    };
    private static final double[] SUN_NODES = {
        1, 0.9009688679024191, 0.6234898018587336, 0.22252093395631445, -0.22252093395631434,
        -0.6234898018587335, -0.900968867902419, -1
    };

    /**
     * Nodes hold <i>tropical</i> longitude, unwrapped against their predecessor so the fit stays continuous across the
     * 360° seam; the ayanamsa is applied per read afterwards.
     */
    static final class ChebyshevLongitude {
        private final double[] nodeX;
        private final double[] nodeY;
        private final double midMs;
        private final double halfMs;

        private ChebyshevLongitude(LongToDoubleFunction tropicalAt, double t0Ms, double t1Ms, double[] nodeX) {
            this.midMs = (t0Ms + t1Ms) / 2;
            this.halfMs = (t1Ms - t0Ms) / 2;
            this.nodeX = nodeX;
            this.nodeY = new double[nodeX.length];

            double previous = 0;
            for (int k = 0; k < nodeX.length; k++) {
                double y = tropicalAt.applyAsDouble((long) (midMs + halfMs * nodeX[k]));
                if (k > 0) {
                    while (y - previous > 180) {
                        y -= 360;
                    }
                    while (y - previous < -180) {
                        y += 360;
                    }
                }
                nodeY[k] = y;
                previous = y;
            }
        }

        private double at(double ms) {
            double x = (ms - midMs) / halfMs;
            double numerator = 0;
            double denominator = 0;
            for (int k = 0; k < nodeX.length; k++) {
                double y = nodeY[k];
                double dx = x - nodeX[k];
                if (dx == 0) {
                    return y;
                }
                double end = k == 0 || k == nodeX.length - 1 ? 0.5 : 1;
                double q = (k % 2 == 1 ? -end : end) / dx;
                numerator += q * y;
                denominator += q;
            }
            return numerator / denominator;
        }
    }

    /**
     * The Sun's and the Moon's longitudes for one calculation. Not to be shared between threads, unlike the
     * {@link Ephemeris} it keeps its interpolants in.
     */
    public static final class LongitudeCache {
        private final Ephemeris ephemeris;
        private final AyanamsaType ayanamsa;
        private final LongitudeCacheMode mode;

        private final Map<Long, Double> moon = new HashMap<>();
        private final Map<Long, Double> sun = new HashMap<>();
        /**
         * Memoized separately rather than derived by re-adding the ayanamsa to a sidereal hit: normalizing twice around
         * the 360° seam is not the identity in floating point.
         */
        private final Map<Long, Double> tropicalMoon = new HashMap<>();
        private final Map<Long, Double> tropicalSun = new HashMap<>();

        private int hits;
        private int misses;

        public LongitudeCache(Ephemeris ephemeris, AyanamsaType ayanamsa, LongitudeCacheMode mode) {
            this.ephemeris = ephemeris;
            this.ayanamsa = ayanamsa;
            this.mode = mode;
        }

        public double getMoon(long ms) {
            if (mode == LongitudeCacheMode.EXACT) {
                return exact(moon, ms, t -> Moon.getSiderealMoonLongitude(ephemeris, t, ayanamsa));
            }
            return Angle.normalize360(moonBlock(ms) - Ayanamsa.computeAyanamsa(ms, ayanamsa));
        }

        public double getSun(long ms) {
            if (mode == LongitudeCacheMode.EXACT) {
                return exact(sun, ms, t -> Sun.getSiderealSunLongitude(ephemeris, t, ayanamsa));
            }
            return Angle.normalize360(sunBlock(ms) - Ayanamsa.computeAyanamsa(ms, ayanamsa));
        }

        /** For consumers whose quantity is a Moon−Sun difference, where the ayanamsa cancels. */
        public double getTropicalMoon(long ms) {
            if (mode == LongitudeCacheMode.EXACT) {
                return exact(tropicalMoon, ms, t -> Moon.getTropicalMoonLongitude(ephemeris, t));
            }
            return Angle.normalize360(moonBlock(ms));
        }

        public double getTropicalSun(long ms) {
            if (mode == LongitudeCacheMode.EXACT) {
                return exact(tropicalSun, ms, t -> Sun.getTropicalSunLongitude(ephemeris, t));
            }
            return Angle.normalize360(sunBlock(ms));
        }

        public int hits() {
            return hits;
        }

        public int misses() {
            return misses;
        }

        public int size() {
            return moon.size() + sun.size() + tropicalMoon.size() + tropicalSun.size()
                + ephemeris.moonBlocks.size() + ephemeris.sunBlocks.size();
        }

        private double exact(Map<Long, Double> kept, long ms, LongToDoubleFunction calculate) {
            Double cached = kept.get(ms);
            if (cached != null) {
                hits++;
                return cached;
            }
            misses++;
            double longitude = calculate.applyAsDouble(ms);
            kept.put(ms, longitude);
            return longitude;
        }

        private double moonBlock(long ms) {
            return block(ephemeris.moonBlocks, ms, MOON_BLOCK_MS, MOON_NODES,
                t -> Moon.getTropicalMoonLongitude(ephemeris, t));
        }

        private double sunBlock(long ms) {
            return block(ephemeris.sunBlocks, ms, SUN_BLOCK_MS, SUN_NODES,
                t -> Sun.getTropicalSunLongitude(ephemeris, t));
        }

        /** The interpolated tropical longitude, not yet brought into one turn. */
        private double block(Store<Long, ChebyshevLongitude> store, long ms, long spanMs, double[] nodes,
            LongToDoubleFunction tropicalAt) {
            long index = Math.floorDiv(ms, spanMs);
            hits++;
            ChebyshevLongitude interpolant = store.get(index, () -> {
                hits--;
                misses++;
                double span = spanMs;
                return new ChebyshevLongitude(tropicalAt, index * span, (index + 1) * span, nodes);
            });
            return interpolant.at(ms);
        }
    }
}

package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Frame.Nutation;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon.MoonPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun.SunPosition;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import java.util.stream.DoubleStream;

/**
 * Position is fitted in <b>rectangular</b> coordinates, never RA: a fit across the 24 h seam is wrong for days at a
 * time.
 */
public final class RiseSet {
    private static final double DAY_MS = 86_400_000;
    private static final double DEG_TO_RAD = Math.PI / 180;
    private static final double RAD_TO_DEG = 180 / Math.PI;
    private static final double MOON_RADIUS_AU = Topocentric.MOON_RADIUS_KM / Frame.AU_KM;

    /**
     * Do not widen: ELP carries argument families near a 5-day period, and 8 days is a cliff more nodes do not rescue.
     */
    private static final int TRACK_BLOCK_DAYS = 4;
    private static final int TRACK_NODES = 11;

    /** Narrow events are caught by the slope bound, not by this step. */
    private static final double SCAN_STEP_DAYS = 12.0 / (60 * 24);

    /** Bound on |d(altitude)/dt|: Earth's 360°/day plus ~13° for the fastest body. */
    private static final double MAX_ALTITUDE_SLOPE_DEG_PER_DAY = 380;

    private static final double ROOT_TOLERANCE_DAYS = 1e-8;

    private RiseSet() {
    }

    public enum RiseSetBody {
        SUN,
        MOON
    }

    /** {@code +1} and {@code -1} in the TypeScript. */
    public enum Direction {
        RISE,
        SET
    }

    static final class PositionTrack {
        private final double[] nodeX = new double[TRACK_NODES];
        private final double[] weight = new double[TRACK_NODES];
        /** Equatorial-of-date x, y, z (AU) at each node. */
        private final double[] px = new double[TRACK_NODES];
        private final double[] py = new double[TRACK_NODES];
        private final double[] pz = new double[TRACK_NODES];
        private final double midMs;
        private final double halfMs;
        private final double radiusAu;

        private PositionTrack(Ephemeris ephemeris, RiseSetBody body, long blockIndex) {
            double startMs = blockIndex * TRACK_BLOCK_DAYS * DAY_MS;
            double endMs = startMs + TRACK_BLOCK_DAYS * DAY_MS;
            midMs = (startMs + endMs) / 2;
            halfMs = (endMs - startMs) / 2;
            radiusAu = body == RiseSetBody.SUN ? Topocentric.SUN_RADIUS_AU : MOON_RADIUS_AU;

            for (int k = 0; k < TRACK_NODES; k++) {
                double x = OwnMath.cos((Math.PI * k) / (TRACK_NODES - 1));
                nodeX[k] = x;
                weight[k] = (k == 0 || k == TRACK_NODES - 1 ? 0.5 : 1) * (k % 2 == 1 ? -1 : 1);

                long ms = (long) (midMs + halfMs * x);
                double t = DeltaT.ttDaysSinceJ2000(ms) / 36525;
                double eps =
                    (Frame.meanObliquityArcsec(t) + Frame.nutation(ephemeris, t).deps()) * Frame.ARCSEC_TO_RAD;

                double lon;
                double lat;
                double distAu;
                if (body == RiseSetBody.SUN) {
                    SunPosition p = Sun.getSunPosition(ephemeris, ms);
                    lon = p.longitude() * DEG_TO_RAD;
                    lat = p.latitude() * DEG_TO_RAD;
                    distAu = p.distance();
                } else {
                    MoonPosition p = Moon.getMoonPositionForTrack(ephemeris, ms);
                    lon = p.longitude() * DEG_TO_RAD;
                    lat = p.latitude() * DEG_TO_RAD;
                    distAu = p.distance() / Frame.AU_KM;
                }
                double cosLat = distAu * OwnMath.cos(lat);
                double ex = cosLat * OwnMath.cos(lon);
                double ey = cosLat * OwnMath.sin(lon);
                double ez = distAu * OwnMath.sin(lat);
                px[k] = ex;
                py[k] = OwnMath.cos(eps) * ey - OwnMath.sin(eps) * ez;
                pz[k] = OwnMath.sin(eps) * ey + OwnMath.cos(eps) * ez;
            }
        }

        private void position(double ms, double[] out) {
            double x = (ms - midMs) / halfMs;
            double nx = 0;
            double ny = 0;
            double nz = 0;
            double den = 0;
            for (int k = 0; k < TRACK_NODES; k++) {
                double dx = x - nodeX[k];
                if (dx == 0) {
                    out[0] = px[k];
                    out[1] = py[k];
                    out[2] = pz[k];
                    return;
                }
                double q = weight[k] / dx;
                nx += q * px[k];
                ny += q * py[k];
                nz += q * pz[k];
                den += q;
            }
            out[0] = nx / den;
            out[1] = ny / den;
            out[2] = nz / den;
        }
    }

    /** Per-day, not per-block, so the two days meeting at a midnight agree exactly there. */
    static final class DayFrame {
        /** Arcseconds, at the day's two endpoints. */
        private final double eqeq0;
        private final double eqeq1;
        /** ΔT in days. Per day, not shared: that makes sidereal time build-order dependent. */
        private final double deltaTDays;
        private final double dayStartMs;

        private DayFrame(Ephemeris ephemeris, long dayIndex) {
            dayStartMs = dayIndex * DAY_MS;
            double dayEndMs = dayStartMs + DAY_MS;
            double midMs = (dayStartMs + dayEndMs) / 2;
            eqeq0 = equationOfEquinoxes(ephemeris, dayStartMs);
            eqeq1 = equationOfEquinoxes(ephemeris, dayEndMs);
            deltaTDays = DeltaT.ttDaysSinceJ2000((long) midMs) - (midMs - DeltaT.J2000_MS) / DAY_MS;
        }

        /** Greenwich Apparent Sidereal Time, degrees. */
        private double gast(double ms) {
            double utDays = (ms - DeltaT.J2000_MS) / DAY_MS;
            double theta = 360 * (((0.7790572732640 + 0.00273781191135448 * utDays) % 1 + (utDays % 1)) % 1);
            double frac = (ms - dayStartMs) / DAY_MS;
            double eqeq = eqeq0 + (eqeq1 - eqeq0) * frac;
            double t = (utDays + deltaTDays) / 36525;
            double precession = 0.014506
                + (4612.156534 + (1.3915817 + (-0.00000044 + (-0.000029956 + -0.0000000368 * t) * t) * t) * t) * t;
            double gast = (theta + (eqeq + precession) / 3600) % 360;
            return gast < 0 ? gast + 360 : gast;
        }
    }

    private static double equationOfEquinoxes(Ephemeris ephemeris, double ms) {
        double t = DeltaT.ttDaysSinceJ2000((long) ms) / 36525;
        Nutation nutation = Frame.nutation(ephemeris, t);
        return nutation.dpsi()
            * OwnMath.cos((Frame.meanObliquityArcsec(t) + nutation.deps()) * Frame.ARCSEC_TO_RAD);
    }

    record TrackKey(RiseSetBody body, long blockIndex) {
    }

    private static PositionTrack trackFor(Ephemeris ephemeris, RiseSetBody body, long dayIndex) {
        long blockIndex = Math.floorDiv(dayIndex, TRACK_BLOCK_DAYS);
        return ephemeris.tracks.get(
            new TrackKey(body, blockIndex), () -> new PositionTrack(ephemeris, body, blockIndex));
    }

    private static DayFrame frameFor(Ephemeris ephemeris, long dayIndex) {
        return ephemeris.frames.get(dayIndex, () -> new DayFrame(ephemeris, dayIndex));
    }

    private static final class ObserverGeometry {
        private final double sinPhi;
        private final double cosPhi;
        /** Distance from the Earth's axis, and from its equatorial plane, in AU. */
        private final double equatorialAu;
        private final double polarAu;
        private final double longitude;

        private ObserverGeometry(GeoLocation location) {
            double phi = location.latitude() * DEG_TO_RAD;
            sinPhi = OwnMath.sin(phi);
            cosPhi = OwnMath.cos(phi);
            double flattened = Topocentric.EARTH_FLATTENING_SQUARED * sinPhi * sinPhi;
            double c = 1 / Math.sqrt(cosPhi * cosPhi + flattened);
            double s = Topocentric.EARTH_FLATTENING_SQUARED * c;
            double heightKm = elevationOf(location) / 1000;
            equatorialAu = (Topocentric.EARTH_EQUATORIAL_RADIUS_KM * c + heightKm) / Frame.AU_KM * cosPhi;
            polarAu = (Topocentric.EARTH_EQUATORIAL_RADIUS_KM * s + heightKm) / Frame.AU_KM * sinPhi;
            longitude = location.longitude();
        }
    }

    private static double elevationOf(GeoLocation location) {
        return location.elevation() == null ? 0 : location.elevation();
    }

    /** One day at one place, and the events found in it so far. */
    private static final class DayScan {
        private final PositionTrack track;
        private final DayFrame frame;
        private final ObserverGeometry geometry;
        private final double[] body = new double[3];
        private final DoubleStream.Builder rise = DoubleStream.builder();
        private final DoubleStream.Builder set = DoubleStream.builder();

        private DayScan(PositionTrack track, DayFrame frame, ObserverGeometry geometry) {
            this.track = track;
            this.frame = frame;
            this.geometry = geometry;
        }

        /**
         * The <b>upper limb</b> above the refracted horizon. Parallax is not a separate term: it falls out of
         * subtracting the observer's position.
         */
        private double altitudeExcess(double ms) {
            track.position(ms, body);
            double local = (frame.gast(ms) + geometry.longitude) * DEG_TO_RAD;
            double cosLocal = Trig.cos(local);
            double sinLocal = Trig.sin(local);

            double x = body[0] - geometry.equatorialAu * cosLocal;
            double y = body[1] - geometry.equatorialAu * sinLocal;
            double z = body[2] - geometry.polarAu;
            double distance = Math.sqrt(x * x + y * y + z * z);

            double dot = (x * geometry.cosPhi * cosLocal
                + y * geometry.cosPhi * sinLocal
                + z * geometry.sinPhi) / distance;
            double centre = OwnMath.asin(dot < -1 ? -1 : dot > 1 ? 1 : dot) * RAD_TO_DEG;
            return centre + (track.radiusAu / distance) * RAD_TO_DEG + Topocentric.REFRACTION_NEAR_HORIZON_DEG;
        }

        private double refine(double loMs, double hiMs, double fLoIn, Direction direction) {
            double tolMs = ROOT_TOLERANCE_DAYS * DAY_MS;
            double lo = loMs;
            double hi = hiMs;
            double fLo = fLoIn;
            while (hi - lo > tolMs) {
                double mid = (lo + hi) / 2;
                double fMid = altitudeExcess(mid);
                if (below(fLo, direction) == below(fMid, direction)) {
                    lo = mid;
                    fLo = fMid;
                } else {
                    hi = mid;
                }
            }
            return (lo + hi) / 2;
        }

        private static boolean below(double v, Direction direction) {
            return direction == Direction.RISE ? v < 0 : v >= 0;
        }

        /**
         * At high latitude the Moon can rise and set again inside minutes, so a cell is <i>proved</i> empty by the
         * slope bound, never assumed.
         */
        private void scan(double loMs, double hiMs, double fLo, double fHi, int depth) {
            if (fLo < 0 && fHi >= 0) {
                rise.add(refine(loMs, hiMs, fLo, Direction.RISE));
                return;
            }
            if (fLo >= 0 && fHi < 0) {
                set.add(refine(loMs, hiMs, fLo, Direction.SET));
                return;
            }
            if (depth >= 12) {
                return;
            }

            double span = MAX_ALTITUDE_SLOPE_DEG_PER_DAY * ((hiMs - loMs) / DAY_MS);
            double highest = (fLo + fHi + span) / 2;
            double lowest = (fLo + fHi - span) / 2;
            if (fLo < 0 ? highest < 0 : lowest >= 0) {
                return;
            }

            double midMs = (loMs + hiMs) / 2;
            double fMid = altitudeExcess(midMs);
            scan(loMs, midMs, fLo, fMid, depth + 1);
            scan(midMs, hiMs, fMid, fHi, depth + 1);
        }
    }

    record DayEventPair(double[] rise, double[] set) {
    }

    private static DayEventPair scanDay(
        Ephemeris ephemeris, RiseSetBody body, GeoLocation location, long dayIndex) {
        double dayStart = dayIndex * DAY_MS;
        double dayEnd = dayStart + DAY_MS;
        DayScan day = new DayScan(
            trackFor(ephemeris, body, dayIndex), frameFor(ephemeris, dayIndex), new ObserverGeometry(location));

        double stepMs = SCAN_STEP_DAYS * DAY_MS;
        double prevMs = dayStart;
        double prevF = day.altitudeExcess(prevMs);
        for (double ms = dayStart + stepMs;; ms += stepMs) {
            double capped = Math.min(ms, dayEnd);
            double value = day.altitudeExcess(capped);
            day.scan(prevMs, capped, prevF, value, 0);
            prevMs = capped;
            prevF = value;
            if (capped >= dayEnd) {
                break;
            }
        }
        return new DayEventPair(inside(day.rise, dayStart, dayEnd), inside(day.set, dayStart, dayEnd));
    }

    private static double[] inside(DoubleStream.Builder events, double dayStart, double dayEnd) {
        return events.build().filter(e -> e >= dayStart && e < dayEnd).sorted().toArray();
    }

    /**
     * A body, a place and a day. Two places are one exactly when the TypeScript writes their numbers alike, so -0 is
     * 0.
     */
    record RiseSetKey(RiseSetBody body, double latitude, double longitude, double elevation, long dayIndex) {
        static RiseSetKey of(RiseSetBody body, GeoLocation location, long dayIndex) {
            return new RiseSetKey(
                body, location.latitude() + 0.0, location.longitude() + 0.0, elevationOf(location) + 0.0, dayIndex);
        }
    }

    /**
     * Every rise or set of {@code body} inside UTC day {@code dayIndex}, ascending, in milliseconds with a fraction.
     * The array is shared: never write to it.
     */
    public static double[] dayEvents(
        Ephemeris ephemeris, RiseSetBody body, Direction direction, GeoLocation location, long dayIndex) {
        DayEventPair pair = ephemeris.scans.get(
            RiseSetKey.of(body, location, dayIndex), () -> scanDay(ephemeris, body, location, dayIndex));
        return direction == Direction.RISE ? pair.rise : pair.set;
    }
}

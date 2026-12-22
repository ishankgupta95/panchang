package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Moon.MoonPosition;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun.SunPosition;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.types.Elements.EclipseSubtype;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;

public final class EclipseGeometry {
    private static final double RAD_TO_DEG = 180 / Math.PI;
    private static final double SUN_RADIUS_KM = Topocentric.SUN_RADIUS_AU * Frame.AU_KM;

    /** Danjon's enlargement of the Earth's <i>radius</i>, as Espenak's canon states it. */
    private static final double DANJON_ENLARGEMENT = 1 + 1.0 / 85 - 1.0 / 594;

    private static final double CONTACT_TOLERANCE_MS = 1;

    private EclipseGeometry() {
    }

    /** {@code atan2(|a×b|, a·b)}: at sub-degree separations {@code acos} of the dot loses half its digits. */
    private static double separationDegrees(double lon1Deg, double lat1Deg, double lon2Deg, double lat2Deg) {
        return angleBetween(unitVector(lon1Deg, lat1Deg), unitVector(lon2Deg, lat2Deg));
    }

    private static double[] unitVector(double lonDeg, double latDeg) {
        double l = lonDeg / RAD_TO_DEG;
        double b = latDeg / RAD_TO_DEG;
        double c = OwnMath.cos(b);
        return new double[] {c * OwnMath.cos(l), c * OwnMath.sin(l), OwnMath.sin(b)};
    }

    private static double angleBetween(double[] a, double[] b) {
        double cx = a[1] * b[2] - a[2] * b[1];
        double cy = a[2] * b[0] - a[0] * b[2];
        double cz = a[0] * b[1] - a[1] * b[0];
        double dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        return OwnMath.atan2(OwnMath.hypot(cx, cy, cz), dot) * RAD_TO_DEG;
    }

    /** Circular-overlap area: <i>obscuration</i>, not magnitude. */
    public static double discObscuration(double separation, double discRadius, double coverRadius) {
        if (discRadius <= 0 || separation >= discRadius + coverRadius) {
            return 0;
        }
        if (separation <= Math.abs(discRadius - coverRadius)) {
            return Math.min(1, (coverRadius * coverRadius) / (discRadius * discRadius));
        }
        double d = separation;
        double r = discRadius;
        double s = coverRadius;
        double a1 = r * r * OwnMath.acos(Math.max(-1, Math.min(1, (d * d + r * r - s * s) / (2 * d * r))));
        double a2 = s * s * OwnMath.acos(Math.max(-1, Math.min(1, (d * d + s * s - r * r) / (2 * d * s))));
        double a3 = 0.5 * Math.sqrt(Math.max(0, (-d + r + s) * (d + r - s) * (d - r + s) * (d + r + s)));
        return Math.min(1, (a1 + a2 - a3) / (Math.PI * r * r));
    }

    /** {@code f} must be {@code separation²}: raw separation has a near-kink at a central solar minimum. */
    private static double refineMinimum(DoubleUnaryOperator f, double seedMs, double... halfWidthsMs) {
        double t = seedMs;
        for (double h : halfWidthsMs) {
            double y1 = f.applyAsDouble(t - h);
            double y2 = f.applyAsDouble(t);
            double y3 = f.applyAsDouble(t + h);
            double denominator = y1 - 2 * y2 + y3;
            if (denominator <= 0) {
                if (y1 < y2) {
                    t = y1 < y3 ? t - h : t + h;
                } else if (y3 < y2) {
                    t += h;
                }
                continue;
            }
            double shift = (h * (y1 - y3)) / (2 * denominator);
            t += Math.max(-h, Math.min(h, shift));
        }
        return t;
    }

    private static final int BEFORE = -1;
    private static final int AFTER = 1;

    /**
     * Illinois false position: {@code f} is convex here, where plain false position stalls on a fixed endpoint.
     *
     * @param direction {@link #BEFORE} the peak or {@link #AFTER} it
     */
    private static OptionalLong solveCrossing(
        DoubleUnaryOperator f, double peakMs, int direction, double seedMs, double limitMs) {
        double fPeak = f.applyAsDouble(peakMs);
        if (!(fPeak < 0)) {
            return OptionalLong.empty();
        }

        double lo = peakMs;
        double fLo = fPeak;
        double hi = 0;
        double fHi = 0;
        double span = Math.max(seedMs, 60_000);
        boolean bracketed = false;
        for (int i = 0; i < 12 && span <= limitMs; i++) {
            hi = peakMs + direction * span;
            fHi = f.applyAsDouble(hi);
            if (fHi >= 0) {
                bracketed = true;
                break;
            }
            lo = hi;
            fLo = fHi;
            span *= 1.6;
        }
        if (!bracketed) {
            hi = peakMs + direction * limitMs;
            fHi = f.applyAsDouble(hi);
            if (fHi < 0) {
                return OptionalLong.empty();
            }
        }

        int side = 0;
        for (int i = 0; i < 60; i++) {
            double t = (lo * fHi - hi * fLo) / (fHi - fLo);
            double ft = f.applyAsDouble(t);
            if (Math.abs(hi - lo) <= CONTACT_TOLERANCE_MS || ft == 0) {
                return instant(t);
            }
            if (ft < 0) {
                lo = t;
                fLo = ft;
                if (side == -1) {
                    fHi /= 2;
                }
                side = -1;
            } else {
                hi = t;
                fHi = ft;
                if (side == 1) {
                    fLo /= 2;
                }
                side = 1;
            }
        }
        return instant((lo + hi) / 2);
    }

    /** {@code new Date(Math.round(t))}, or nothing past the range of JavaScript's {@code Date}. */
    private static OptionalLong instant(double t) {
        long ms = JsNum.timeClip(JsNum.round(t));
        return ms == JsNum.INVALID_DATE ? OptionalLong.empty() : OptionalLong.of(ms);
    }

    /**
     * Degrees, at one instant.
     *
     * @param separation Moon to the antisolar point
     */
    public record LunarShadow(double separation, double umbra, double penumbra, double moonSemidiameter) {
        private static final LunarShadow NONE = new LunarShadow(Double.NaN, Double.NaN, Double.NaN, Double.NaN);
    }

    /** Meeus ch. 54: Danjon's enlargement lands on both parallaxes, neither solar term. */
    public static LunarShadow lunarShadowAt(Ephemeris ephemeris, long ms) {
        SunPosition sun = Sun.getSunPosition(ephemeris, ms);
        MoonPosition moon = Moon.getMoonPosition(ephemeris, ms);
        double sunKm = sun.distance() * Frame.AU_KM;

        double parallaxMoon = OwnMath.asin(Topocentric.EARTH_EQUATORIAL_RADIUS_KM / moon.distance()) * RAD_TO_DEG;
        double parallaxSun = OwnMath.asin(Topocentric.EARTH_EQUATORIAL_RADIUS_KM / sunKm) * RAD_TO_DEG;
        double semidiameterSun = OwnMath.asin(SUN_RADIUS_KM / sunKm) * RAD_TO_DEG;

        double shadowAxis = DANJON_ENLARGEMENT * (parallaxMoon + parallaxSun);
        return new LunarShadow(
            separationDegrees(moon.longitude(), moon.latitude(), sun.longitude() + 180, -sun.latitude()),
            shadowAxis - semidiameterSun,
            shadowAxis + semidiameterSun,
            OwnMath.asin(Topocentric.MOON_RADIUS_KM / moon.distance()) * RAD_TO_DEG);
    }

    /** At {@code new Date(t)}: NaN for an invalid date. */
    private static LunarShadow shadowAt(Ephemeris ephemeris, double t) {
        long ms = JsNum.timeClip(t);
        return ms == JsNum.INVALID_DATE ? LunarShadow.NONE : lunarShadowAt(ephemeris, ms);
    }

    /**
     * Nothing, rather than a contact, where the eclipse has no such phase.
     *
     * @param kind penumbral, partial or total
     * @param penumbralMagnitude like {@code umbralMagnitude} a <i>diameter</i> fraction, at greatest eclipse
     * @param umbralObscuration disc <i>area</i> inside the umbra, not a magnitude
     */
    public record LunarEclipse(
        EclipseSubtype kind,
        long peak,
        long penumbralBegin,
        long penumbralEnd,
        OptionalLong partialBegin,
        OptionalLong partialEnd,
        OptionalLong totalBegin,
        OptionalLong totalEnd,
        double penumbralMagnitude,
        double umbralMagnitude,
        double umbralObscuration) {
    }

    /** Moon 0.5490°/hr less the antisolar point's 0.0410°/hr; seeds a bracket only. */
    private static final double LUNAR_SEPARATION_RATE_DEG_PER_MS = 0.5080 / 3_600_000;

    /** A penumbral phase runs under 6 h. */
    private static final double LUNAR_CONTACT_LIMIT_MS = 5 * 3_600_000;

    private static double chord(double leastSeparation, double threshold) {
        return Math.sqrt(Math.max(0, threshold * threshold - leastSeparation * leastSeparation));
    }

    /** {@code oppositionMs} must be a full moon; nothing if that opposition carries no eclipse. */
    public static Optional<LunarEclipse> findLunarEclipse(Ephemeris ephemeris, long oppositionMs) {
        double peakMs = refineMinimum(t -> {
            double s = shadowAt(ephemeris, t).separation;
            return s * s;
        }, oppositionMs, 3_600_000, 600_000, 60_000, 5_000);
        LunarShadow peak = shadowAt(ephemeris, peakMs);
        double least = peak.separation;
        double umbra = peak.umbra;
        double penumbra = peak.penumbra;
        double moonSemidiameter = peak.moonSemidiameter;

        double penumbralMagnitude = (penumbra + moonSemidiameter - least) / (2 * moonSemidiameter);
        if (penumbralMagnitude <= 0) {
            return Optional.empty();
        }
        double umbralMagnitude = (umbra + moonSemidiameter - least) / (2 * moonSemidiameter);

        LunarContacts contacts = new LunarContacts(ephemeris, peak, peakMs);
        ToDoubleFunction<LunarShadow> penumbral = s -> s.penumbra + s.moonSemidiameter;
        ToDoubleFunction<LunarShadow> umbral = s -> s.umbra + s.moonSemidiameter;
        ToDoubleFunction<LunarShadow> totality = s -> s.umbra - s.moonSemidiameter;

        OptionalLong penumbralBegin = contacts.at(penumbral, BEFORE);
        OptionalLong penumbralEnd = contacts.at(penumbral, AFTER);
        OptionalLong roundedPeak = instant(peakMs);
        if (penumbralBegin.isEmpty() || penumbralEnd.isEmpty() || roundedPeak.isEmpty()) {
            return Optional.empty();
        }

        boolean hasUmbra = umbralMagnitude > 0;
        boolean hasTotality = umbralMagnitude >= 1;
        OptionalLong none = OptionalLong.empty();

        return Optional.of(new LunarEclipse(
            hasTotality ? EclipseSubtype.TOTAL : hasUmbra ? EclipseSubtype.PARTIAL : EclipseSubtype.PENUMBRAL,
            roundedPeak.getAsLong(),
            penumbralBegin.getAsLong(),
            penumbralEnd.getAsLong(),
            hasUmbra ? contacts.at(umbral, BEFORE) : none,
            hasUmbra ? contacts.at(umbral, AFTER) : none,
            hasTotality ? contacts.at(totality, BEFORE) : none,
            hasTotality ? contacts.at(totality, AFTER) : none,
            penumbralMagnitude,
            umbralMagnitude,
            discObscuration(least, moonSemidiameter, umbra)));
    }

    private record LunarContacts(Ephemeris ephemeris, LunarShadow peak, double peakMs) {
        /** {@code radius} is the shadow's at one instant, less or plus the Moon's. */
        private OptionalLong at(ToDoubleFunction<LunarShadow> radius, int direction) {
            return solveCrossing(t -> {
                LunarShadow s = shadowAt(ephemeris, t);
                return s.separation - radius.applyAsDouble(s);
            }, peakMs, direction,
                chord(peak.separation, radius.applyAsDouble(peak)) / LUNAR_SEPARATION_RATE_DEG_PER_MS,
                LUNAR_CONTACT_LIMIT_MS);
        }
    }

    /**
     * All angles degrees, topocentric.
     *
     * @param sunAltitude refracted, of the Sun's centre
     * @param sunAzimuth east of north
     */
    public record SolarView(
        double separation, double sunSemidiameter, double moonSemidiameter, double sunAltitude, double sunAzimuth) {
        private static final SolarView NONE =
            new SolarView(Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN);
    }

    /** The Moon's 57′ parallax decides who sees totality. */
    public static SolarView solarViewAt(Ephemeris ephemeris, long ms, GeoLocation location) {
        double ttDays = DeltaT.ttDaysSinceJ2000(ms);
        double t = ttDays / 36525;

        SunPosition sunPlace = Sun.getSunPosition(ephemeris, ms);
        MoonPosition moonPlace = Moon.getMoonPosition(ephemeris, ms);
        double[] sun = Topocentric.eclipticToEquatorial(
            ephemeris, sunPlace.longitude(), sunPlace.latitude(), sunPlace.distance(), t);
        double[] moon = Topocentric.eclipticToEquatorial(
            ephemeris, moonPlace.longitude(), moonPlace.latitude(), moonPlace.distance() / Frame.AU_KM, t);

        double gast = Topocentric.gastDegrees(ephemeris, ttDays, Topocentric.utDays(ms));
        double latitude = location.latitude();
        double longitude = location.longitude();
        double elevation = location.elevation() == null ? 0 : location.elevation();
        double[] observer = Topocentric.observerVector(latitude, longitude, elevation, gast);
        for (int i = 0; i < 3; i++) {
            sun[i] -= observer[i];
            moon[i] -= observer[i];
        }

        double sunDistance = OwnMath.hypot(sun[0], sun[1], sun[2]);
        double moonDistance = OwnMath.hypot(moon[0], moon[1], moon[2]);

        double geometricAltitude = Topocentric.altitudeDegrees(sun, latitude, longitude, gast);
        return new SolarView(
            angleBetween(sun, moon),
            OwnMath.asin(Topocentric.SUN_RADIUS_AU / sunDistance) * RAD_TO_DEG,
            OwnMath.asin(Topocentric.MOON_RADIUS_KM / (moonDistance * Frame.AU_KM)) * RAD_TO_DEG,
            geometricAltitude + Topocentric.refractionDegrees(geometricAltitude),
            azimuthDegrees(sun, latitude, longitude, gast));
    }

    /** At {@code new Date(t)}: NaN for an invalid date. */
    private static SolarView viewAt(Ephemeris ephemeris, double t, GeoLocation location) {
        long ms = JsNum.timeClip(t);
        return ms == JsNum.INVALID_DATE ? SolarView.NONE : solarViewAt(ephemeris, ms, location);
    }

    private static double azimuthDegrees(double[] vec, double latitudeDeg, double longitudeDeg, double gastDeg) {
        double phi = latitudeDeg / RAD_TO_DEG;
        double local = (gastDeg + longitudeDeg) / RAD_TO_DEG;
        double sinPhi = OwnMath.sin(phi);
        double cosPhi = OwnMath.cos(phi);
        double x = vec[0];
        double y = vec[1];
        double z = vec[2];
        double cosL = OwnMath.cos(local);
        double sinL = OwnMath.sin(local);
        double east = -x * sinL + y * cosL;
        double north = -x * sinPhi * cosL - y * sinPhi * sinL + z * cosPhi;
        double azimuth = OwnMath.atan2(east, north) * RAD_TO_DEG;
        return azimuth < 0 ? azimuth + 360 : azimuth;
    }

    /**
     * Altitudes are refracted, in degrees.
     *
     * @param kind partial, annular or total
     * @param centralBegin nothing unless total or annular here
     * @param obscuration disc <i>area</i> covered at maximum; {@code magnitude} is the <i>diameter</i> fraction
     * @param peakAzimuth east of north
     */
    public record LocalSolarEclipse(
        EclipseSubtype kind,
        long peak,
        long partialBegin,
        long partialEnd,
        OptionalLong centralBegin,
        OptionalLong centralEnd,
        double obscuration,
        double magnitude,
        double peakAltitude,
        double beginAltitude,
        double endAltitude,
        double peakAzimuth) {
    }

    /** What a total or annular phase needs the separation to be under, by which it also is one or the other. */
    static EclipseSubtype phase(double separation, double sun, double moon) {
        if (separation < Math.abs(moon - sun)) {
            return moon >= sun ? EclipseSubtype.TOTAL : EclipseSubtype.ANNULAR;
        }
        return EclipseSubtype.PARTIAL;
    }

    /** A solar contact is never more than ~3 h from local maximum. */
    private static final double SOLAR_CONTACT_LIMIT_MS = 3 * 3_600_000;

    /** Parallax moves the observer's own maximum up to about an hour off conjunction. */
    private static final double SOLAR_SEARCH_HALF_WIDTH_MS = 3 * 3_600_000;
    private static final int SOLAR_SCAN_STEPS = 12;

    /** Nothing if the observer is outside the penumbra throughout: the common case. */
    public static Optional<LocalSolarEclipse> findLocalSolarEclipse(
        Ephemeris ephemeris, long conjunctionMs, GeoLocation location) {
        DoubleUnaryOperator separationSquared = t -> {
            double s = viewAt(ephemeris, t, location).separation;
            return s * s;
        };

        double centre = conjunctionMs;
        double bestMs = centre;
        double bestValue = Double.POSITIVE_INFINITY;
        for (int i = 0; i <= SOLAR_SCAN_STEPS; i++) {
            double ms = centre - SOLAR_SEARCH_HALF_WIDTH_MS
                + (2 * SOLAR_SEARCH_HALF_WIDTH_MS * i) / SOLAR_SCAN_STEPS;
            double value = separationSquared.applyAsDouble(ms);
            if (value < bestValue) {
                bestValue = value;
                bestMs = ms;
            }
        }
        double step = (2 * SOLAR_SEARCH_HALF_WIDTH_MS) / SOLAR_SCAN_STEPS;
        double peakMs = refineMinimum(separationSquared, bestMs, step, step / 6, 60_000, 5_000);

        SolarView peak = viewAt(ephemeris, peakMs, location);
        double least = peak.separation;
        double sun = peak.sunSemidiameter;
        double moon = peak.moonSemidiameter;

        if (least >= sun + moon) {
            return Optional.empty();
        }

        double magnitude = (sun + moon - least) / (2 * sun);
        EclipseSubtype kind = phase(least, sun, moon);

        double probe = 600_000;
        double rate = Math.max(1e-12,
            Math.abs(viewAt(ephemeris, peakMs + probe, location).separation - least) / probe);

        SolarContacts contacts = new SolarContacts(ephemeris, location, peak, peakMs, rate);
        ToDoubleFunction<SolarView> outer = v -> v.sunSemidiameter + v.moonSemidiameter;
        ToDoubleFunction<SolarView> inner = v -> Math.abs(v.moonSemidiameter - v.sunSemidiameter);

        OptionalLong partialBegin = contacts.at(outer, BEFORE);
        OptionalLong partialEnd = contacts.at(outer, AFTER);
        OptionalLong roundedPeak = instant(peakMs);
        if (partialBegin.isEmpty() || partialEnd.isEmpty() || roundedPeak.isEmpty()) {
            return Optional.empty();
        }
        long begin = partialBegin.getAsLong();
        long end = partialEnd.getAsLong();

        boolean central = kind != EclipseSubtype.PARTIAL;
        OptionalLong none = OptionalLong.empty();

        return Optional.of(new LocalSolarEclipse(
            kind,
            roundedPeak.getAsLong(),
            begin,
            end,
            central ? contacts.at(inner, BEFORE) : none,
            central ? contacts.at(inner, AFTER) : none,
            discObscuration(least, sun, moon),
            magnitude,
            peak.sunAltitude,
            solarViewAt(ephemeris, begin, location).sunAltitude,
            solarViewAt(ephemeris, end, location).sunAltitude,
            peak.sunAzimuth));
    }

    private record SolarContacts(
        Ephemeris ephemeris, GeoLocation location, SolarView peak, double peakMs, double rate) {
        /** {@code threshold} is the separation at which the discs touch, from outside or inside. */
        private OptionalLong at(ToDoubleFunction<SolarView> threshold, int direction) {
            return solveCrossing(t -> {
                SolarView v = viewAt(ephemeris, t, location);
                return v.separation - threshold.applyAsDouble(v);
            }, peakMs, direction,
                chord(peak.separation, threshold.applyAsDouble(peak)) / rate,
                SOLAR_CONTACT_LIMIT_MS);
        }
    }
}

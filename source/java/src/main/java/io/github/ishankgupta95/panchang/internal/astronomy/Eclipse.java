package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LocalSolarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LunarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.SolarView;
import io.github.ishankgupta95.panchang.internal.astronomy.Horizon.HorizonBody;
import io.github.ishankgupta95.panchang.internal.i18n.PanchangTranslations.EclipseTranslations;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.EclipseKind;
import io.github.ishankgupta95.panchang.types.Elements.EclipseSubtype;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.LongFunction;
import java.util.function.LongToDoubleFunction;

/**
 * A solar eclipse can only happen at conjunction and a lunar one only at opposition, definitionally, so the search
 * walks syzygies rather than time.
 */
public final class Eclipse {
    private static final long HOUR_MS = 3_600_000;
    private static final long SOLAR_SUTAK_MS = 12 * HOUR_MS;
    private static final long LUNAR_SUTAK_MS = 9 * HOUR_MS;

    private static final double DAY_MS = 86_400_000;

    /**
     * The largest geocentric lunar latitude still producing a solar eclipse anywhere on Earth is ~1.58°, ~1.50° for a
     * lunar one; 1.8° covers both.
     */
    private static final double ECLIPSE_LATITUDE_LIMIT_DEG = 1.8;

    /**
     * Syzygies of a kind are never closer than ~29.2 days, so ten cannot skip one nor resolve back onto the one just
     * examined.
     */
    private static final long SYZYGY_ADVANCE_MS = 10 * 86_400_000L;

    private Eclipse() {
    }

    /**
     * Topocentric, with refraction, matching the rise/set solver so the two cannot disagree about a body on the
     * horizon.
     */
    public static boolean isBodyAboveHorizon(
        Ephemeris ephemeris, long ms, GeoLocation location, HorizonBody body) {
        return Horizon.bodyAltitudeDegrees(ephemeris, ms, location, body) > 0;
    }

    /**
     * Whether an eclipse is observable from {@code location} during <i>any</i> phase, not only at peak as
     * {@link EclipseInfo#visibleFromLocation} reports.
     */
    public static boolean isEclipseVisibleAnyPhase(Ephemeris ephemeris, EclipseInfo eclipse, GeoLocation location) {
        HorizonBody body = eclipse.kind() == EclipseKind.SOLAR ? HorizonBody.SUN : HorizonBody.MOON;
        double startMs = eclipse.start().toEpochMilli();
        double endMs = eclipse.end().toEpochMilli();
        final int samples = 12;
        for (int i = 0; i <= samples; i++) {
            long t = (long) (startMs + ((endMs - startMs) * i) / samples);
            if (isBodyAboveHorizon(ephemeris, t, location, body)) {
                return true;
            }
        }
        return false;
    }

    /** The Moon's ecliptic latitude at a syzygy, the test every new and full moon walked is put to. */
    private static double syzygyLatitude(Ephemeris ephemeris, long ms) {
        return ephemeris.latitudes.get(ms, () -> Moon.getMoonPosition(ephemeris, ms).latitude());
    }

    /** A record compares doubles by their bits, so -0 and 0 are two places. */
    record SolarKey(long conjunctionMs, double latitude, double longitude, double elevation) {
    }

    private static Optional<LocalSolarEclipse> localSolarEclipseAt(
        Ephemeris ephemeris, long conjunctionMs, GeoLocation location) {
        double elevation = location.elevation() == null ? 0 : location.elevation();
        return ephemeris.localSolar.get(
            new SolarKey(conjunctionMs, location.latitude(), location.longitude(), elevation),
            () -> EclipseGeometry.findLocalSolarEclipse(ephemeris, conjunctionMs, location));
    }

    /**
     * {@code syzygyLimitMs} bounds the syzygies, not the eclipse found: solar and lunar bound the eclipse on different
     * contacts, so the caller checks that itself.
     */
    private static <T> Optional<T> searchFromSyzygies(
        Ephemeris ephemeris, long fromMs, double targetElongationDeg, double syzygyLimitMs,
        LongFunction<Optional<T>> attempt) {
        long cursor = fromMs;
        double maxIterations = Math.ceil((syzygyLimitMs - fromMs) / (29.5 * DAY_MS)) + 2;
        for (int i = 0; i < maxIterations; i++) {
            OptionalLong found = Lunation.searchMoonPhase(ephemeris, targetElongationDeg, cursor, 45);
            if (found.isEmpty() || found.getAsLong() > syzygyLimitMs) {
                return Optional.empty();
            }
            long syzygy = found.getAsLong();
            if (Math.abs(syzygyLatitude(ephemeris, syzygy)) < ECLIPSE_LATITUDE_LIMIT_DEG) {
                Optional<T> hit = attempt.apply(syzygy);
                if (hit.isPresent()) {
                    return hit;
                }
            }
            cursor = syzygy + SYZYGY_ADVANCE_MS;
            if (JsNum.timeClip(cursor) == JsNum.INVALID_DATE) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    /**
     * Next lunar eclipse whose penumbral phase begins within {@code withinDays} days after {@code fromMs}, or null.
     *
     * @param location only sets {@code visibleFromLocation}; never filters the result
     */
    public static EclipseInfo getUpcomingLunarEclipse(
        Ephemeris ephemeris, long fromMs, GeoLocation location, double withinDays, Language lang) {
        Validation.validateDate(fromMs, Years.ANY);
        double windowEndMs = fromMs + withinDays * DAY_MS;
        LunarEclipse eclipse = Eclipse.<LunarEclipse>searchFromSyzygies(
            ephemeris, fromMs, 180, windowEndMs + DAY_MS,
            opposition -> ephemeris.lunar
                .get(opposition, () -> EclipseGeometry.findLunarEclipse(ephemeris, opposition))
                .filter(found -> found.penumbralEnd() > fromMs)).orElse(null);
        if (eclipse == null || eclipse.penumbralBegin() > windowEndMs) {
            return null;
        }

        boolean hasUmbra = eclipse.partialBegin().isPresent() && eclipse.partialEnd().isPresent();
        boolean visibleFromLocation =
            isBodyAboveHorizon(ephemeris, eclipse.peak(), location, HorizonBody.MOON);
        return new EclipseInfo(
            EclipseKind.LUNAR,
            eclipse.kind(),
            Instant.ofEpochMilli(eclipse.penumbralBegin()),
            Instant.ofEpochMilli(eclipse.peak()),
            Instant.ofEpochMilli(eclipse.penumbralEnd()),
            visibleFromLocation,
            eclipse.umbralObscuration(),
            eclipse.umbralMagnitude(),
            hasUmbra ? Instant.ofEpochMilli(eclipse.partialBegin().getAsLong() - LUNAR_SUTAK_MS) : null,
            hasUmbra ? Instant.ofEpochMilli(eclipse.partialEnd().getAsLong()) : null,
            describeEclipse(
                EclipseKind.LUNAR, eclipse.kind(), eclipse.umbralObscuration(), visibleFromLocation, lang));
    }

    /**
     * Next solar eclipse whose local partial phase begins within {@code withinDays} days after {@code fromMs} with the
     * Sun above the horizon at first or last contact from {@code location}, or null; one entirely below the horizon is
     * skipped, not flagged.
     */
    public static EclipseInfo getUpcomingSolarEclipse(
        Ephemeris ephemeris, long fromMs, GeoLocation location, double withinDays, Language lang) {
        Validation.validateDate(fromMs, Years.ANY);
        double windowEndMs = fromMs + withinDays * DAY_MS;
        LocalSolarEclipse eclipse = Eclipse.<LocalSolarEclipse>searchFromSyzygies(
            ephemeris, fromMs, 0, windowEndMs + DAY_MS,
            conjunction -> localSolarEclipseAt(ephemeris, conjunction, location)
                .filter(local -> local.partialEnd() > fromMs
                    && (local.beginAltitude() > 0 || local.endAltitude() > 0))).orElse(null);
        if (eclipse == null || eclipse.partialBegin() > windowEndMs) {
            return null;
        }

        PhaseSeen seen = deepestPhaseSeen(ephemeris, eclipse, location);
        return new EclipseInfo(
            EclipseKind.SOLAR,
            seen.kind,
            Instant.ofEpochMilli(eclipse.partialBegin()),
            Instant.ofEpochMilli(eclipse.peak()),
            Instant.ofEpochMilli(eclipse.partialEnd()),
            eclipse.peakAltitude() > 0,
            eclipse.obscuration(),
            eclipse.magnitude(),
            Instant.ofEpochMilli(eclipse.partialBegin() - SOLAR_SUTAK_MS),
            Instant.ofEpochMilli(eclipse.partialEnd()),
            describeEclipse(EclipseKind.SOLAR, seen.kind, seen.obscuration, true, lang));
    }

    /**
     * Bisection step for the sunrise or sunset inside an eclipse: far finer than the percent the description prints.
     */
    private static final long HORIZON_CROSSING_MS = 1000;

    /**
     * The first instant with the Sun's refracted centre above the horizon, between {@code belowMs} (down) and
     * {@code aboveMs} (up).
     */
    private static long horizonCrossingMs(Ephemeris ephemeris, long belowMs, long aboveMs, GeoLocation location) {
        long down = belowMs;
        long up = aboveMs;
        while (Math.abs(up - down) > HORIZON_CROSSING_MS) {
            long mid = Math.floorDiv(down + up, 2);
            if (EclipseGeometry.solarViewAt(ephemeris, mid, location).sunAltitude() > 0) {
                up = mid;
            } else {
                down = mid;
            }
        }
        return up;
    }

    private record PhaseSeen(EclipseSubtype kind, double obscuration) {
    }

    /**
     * The deepest phase of a local solar eclipse seen with the Sun up: the peak when it is above the horizon, otherwise
     * the sunrise or sunset inside the eclipse nearest to it in depth. The search only returns eclipses with the Sun up
     * at a contact, so one such crossing exists.
     */
    private static PhaseSeen deepestPhaseSeen(Ephemeris ephemeris, LocalSolarEclipse eclipse, GeoLocation location) {
        PhaseSeen seen = new PhaseSeen(eclipse.kind(), eclipse.obscuration());
        if (eclipse.peakAltitude() > 0) {
            return seen;
        }
        double[] altitudes = {eclipse.beginAltitude(), eclipse.endAltitude()};
        long[] contacts = {eclipse.partialBegin(), eclipse.partialEnd()};
        double least = Double.POSITIVE_INFINITY;
        for (int i = 0; i < contacts.length; i++) {
            if (altitudes[i] > 0) {
                long ms = horizonCrossingMs(ephemeris, eclipse.peak(), contacts[i], location);
                SolarView view = EclipseGeometry.solarViewAt(ephemeris, ms, location);
                if (view.separation() < least) {
                    least = view.separation();
                    double sun = view.sunSemidiameter();
                    double moon = view.moonSemidiameter();
                    seen = new PhaseSeen(EclipseGeometry.phase(least, sun, moon),
                        EclipseGeometry.discObscuration(least, sun, moon));
                }
            }
        }
        return seen;
    }

    /** Lets a daily panchang answer the guard from the interpolant it has already built. */
    public record SyzygyLongitudes(LongToDoubleFunction tropicalMoon, LongToDoubleFunction tropicalSun) {
    }

    /** Ayanamsa cancels in the difference, so no ayanamsa system is threaded in. NaN for an invalid date. */
    private static double elongationAt(long ms, SyzygyLongitudes longitudes) {
        return JsNum.timeClip(ms) == JsNum.INVALID_DATE
            ? Double.NaN
            : Angle.normalize360(longitudes.tropicalMoon.applyAsDouble(ms) - longitudes.tropicalSun.applyAsDouble(ms));
    }

    /**
     * Elongation advances monotonically, so a syzygy falls inside {@code [fromMs, toMs]} exactly when elongation
     * relative to {@code targetDeg} wraps past zero across it.
     */
    private static boolean syzygyBetween(long fromMs, long toMs, double targetDeg, SyzygyLongitudes longitudes) {
        double from = Angle.normalize360(elongationAt(fromMs, longitudes) - targetDeg);
        double to = Angle.normalize360(elongationAt(toMs, longitudes) - targetDeg);
        return from == 0 || to < from;
    }

    /**
     * Absorbs, with wide margin, the ~1 h parallax offset between local peak obscuration and exact geocentric syzygy.
     */
    private static final long SYZYGY_GUARD_MARGIN_MS = 12 * HOUR_MS;

    /**
     * Covers the interpolated longitudes' error, so a syzygy just before sunrise is never searched for from sunrise.
     */
    private static final long SYZYGY_SEARCH_SLACK_MS = 60_000;

    /**
     * The instant a solar eclipse is first seen: its peak when the Sun is up then, else first contact when it is, else
     * last contact, where the search guarantees it is.
     */
    private static long solarSightingMs(Ephemeris ephemeris, EclipseInfo eclipse, GeoLocation location) {
        if (eclipse.visibleFromLocation()) {
            return eclipse.peak().toEpochMilli();
        }
        long start = eclipse.start().toEpochMilli();
        if (EclipseGeometry.solarViewAt(ephemeris, start, location).sunAltitude() > 0) {
            return start;
        }
        return eclipse.end().toEpochMilli();
    }

    /** With the longitudes calculated directly. */
    public static EclipseInfo getEclipseDuringDay(
        Ephemeris ephemeris, long sunriseMs, long nextSunriseMs, GeoLocation location, Language lang) {
        return getEclipseDuringDay(ephemeris, sunriseMs, nextSunriseMs, location, lang, new SyzygyLongitudes(
            ms -> Moon.getTropicalMoonLongitude(ephemeris, ms), ms -> Sun.getTropicalSunLongitude(ephemeris, ms)));
    }

    /**
     * The eclipse of the Hindu day {@code [sunriseMs, nextSunriseMs)}, or null: a lunar eclipse whose peak falls in the
     * day, or a solar eclipse first seen in it (at its peak, else at first contact, else at last contact, whichever
     * first has the Sun up), so one in progress at sunrise belongs to that sunrise's day. A syzygy shortly before
     * sunrise is searched from 12 h earlier, since its eclipse can still peak, or first be seen, after sunrise.
     */
    public static EclipseInfo getEclipseDuringDay(
        Ephemeris ephemeris, long sunriseMs, long nextSunriseMs, GeoLocation location, Language lang,
        SyzygyLongitudes longitudes) {
        Validation.validateDate(sunriseMs, Years.ANY);
        Validation.validateDate(nextSunriseMs, Years.ANY);
        double windowDays = Math.ceil((nextSunriseMs - sunriseMs) / DAY_MS) + 1;

        long guardFrom = sunriseMs - SYZYGY_GUARD_MARGIN_MS;
        long guardTo = nextSunriseMs + SYZYGY_GUARD_MARGIN_MS;
        long slack = sunriseMs + SYZYGY_SEARCH_SLACK_MS;

        if (syzygyBetween(guardFrom, guardTo, 0, longitudes)) {
            long from = syzygyBetween(guardFrom, slack, 0, longitudes) ? guardFrom : sunriseMs;
            EclipseInfo solar = getUpcomingSolarEclipse(ephemeris, from, location, windowDays, lang);
            if (solar != null) {
                long seen = solarSightingMs(ephemeris, solar, location);
                if (seen >= sunriseMs && seen < nextSunriseMs) {
                    return solar;
                }
            }
        }

        if (syzygyBetween(guardFrom, guardTo, 180, longitudes)) {
            long from = syzygyBetween(guardFrom, slack, 180, longitudes) ? guardFrom : sunriseMs;
            EclipseInfo lunar = getUpcomingLunarEclipse(ephemeris, from, location, windowDays, lang);
            if (lunar != null) {
                long peak = lunar.peak().toEpochMilli();
                if (peak >= sunriseMs && peak < nextSunriseMs) {
                    return lunar;
                }
            }
        }

        return null;
    }

    private static String describeEclipse(
        EclipseKind kind, EclipseSubtype subtype, double obscuration, boolean visible, Language lang) {
        EclipseTranslations e = Resolver.getTranslations(lang).eclipse();
        return e.template()
            .replace("{subtype}", switch (subtype) {
                case PARTIAL -> e.subtype().partial();
                case TOTAL -> e.subtype().total();
                case ANNULAR -> e.subtype().annular();
                case PENUMBRAL -> e.subtype().penumbral();
            })
            .replace("{kind}", kind == EclipseKind.SOLAR ? e.kind().solar() : e.kind().lunar())
            .replace("{percent}", JsNum.toText(JsNum.round(obscuration * 100)))
            .replace("{visibility}", visible ? e.visibility().visible() : e.visibility().notVisible());
    }
}

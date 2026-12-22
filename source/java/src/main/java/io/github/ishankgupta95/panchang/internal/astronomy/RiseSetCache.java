package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.Direction;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.RiseSetBody;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.RiseSetKey;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.OptionalLong;

public final class RiseSetCache {
    private static final long DAY_MS = 86_400_000;

    /**
     * Past 2^52 ms from 1970 a double cannot split a millisecond, so the root refinement could never reach its
     * tolerance.
     */
    private static final long MAX_SOLVABLE_MS = 1L << 52;

    private RiseSetCache() {
    }

    record EventKey(RiseSetKey place, Direction direction) {
    }

    /**
     * Kept per UTC day, always searched from that day's 00:00 UTC. The caller's search start is deliberately <i>not</i>
     * in the key: a solver refines to its own tolerance, so keying on it would give one event several timestamps
     * depending on who asked. The array is shared: never write to it.
     */
    public static double[] canonicalDayEvents(
        Ephemeris ephemeris, RiseSetBody body, Direction direction, GeoLocation location, long dayIndex) {
        return ephemeris.events.get(new EventKey(RiseSetKey.of(body, location, dayIndex), direction),
            () -> RiseSet.dayEvents(ephemeris, body, direction, location, dayIndex));
    }

    /**
     * The first event from {@code searchFromMs} on, if it comes within {@code limitDays}, which can have a fraction.
     * {@code INVALID_DATE} past the range of JavaScript's {@code Date}, or before scanning a day that reaches 2^52 ms
     * from 1970.
     */
    public static OptionalLong resolveEvent(
        Ephemeris ephemeris, RiseSetBody body, Direction direction, long searchFromMs, GeoLocation location,
        double limitDays) {
        Validation.validateDate(searchFromMs, Years.ANY);
        double limitMs = searchFromMs + limitDays * DAY_MS;
        long startDay = Math.floorDiv(searchFromMs, DAY_MS);

        for (int i = 0; i <= limitDays + 1; i++) {
            long day = startDay + i;
            if (day * DAY_MS < -MAX_SOLVABLE_MS || (day + 1) * DAY_MS > MAX_SOLVABLE_MS) {
                throw new PanchangException(
                    "Date must be within 2^52 ms of 1970 for the rise and set solver, got "
                        + JsNum.isoString(searchFromMs),
                    PanchangErrorCode.INVALID_DATE);
            }
            for (double event : canonicalDayEvents(ephemeris, body, direction, location, day)) {
                if (event >= searchFromMs) {
                    return event <= limitMs ? OptionalLong.of((long) event) : OptionalLong.empty();
                }
            }
        }
        return OptionalLong.empty();
    }
}

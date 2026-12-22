package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.Direction;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.RiseSetBody;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import java.util.OptionalLong;

public final class Moonrise {
    private Moonrise() {
    }

    /**
     * Next moonrise on or after the given UTC instant, or nothing, since some days have none. The TypeScript looks 2
     * days ahead when {@code limitDays} is not given. A search that would reach 2^52 ms from 1970 gives
     * {@code INVALID_DATE}.
     */
    public static OptionalLong getMoonrise(
        Ephemeris ephemeris, long searchFromMs, GeoLocation location, double limitDays) {
        Validation.validateLocation(location);
        return RiseSetCache.resolveEvent(
            ephemeris, RiseSetBody.MOON, Direction.RISE, searchFromMs, location, limitDays);
    }

    /**
     * Next moonset on or after the given UTC instant, or nothing if none comes within {@code limitDays}. The TypeScript
     * looks 2 days ahead when that is not given. A search that would reach 2^52 ms from 1970 gives
     * {@code INVALID_DATE}.
     */
    public static OptionalLong getMoonset(
        Ephemeris ephemeris, long searchFromMs, GeoLocation location, double limitDays) {
        Validation.validateLocation(location);
        return RiseSetCache.resolveEvent(
            ephemeris, RiseSetBody.MOON, Direction.SET, searchFromMs, location, limitDays);
    }
}

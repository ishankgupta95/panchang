package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.Direction;
import io.github.ishankgupta95.panchang.internal.astronomy.RiseSet.RiseSetBody;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;

public final class Sunrise {
    private Sunrise() {
    }

    /**
     * First sunrise at or after the given UTC search start; {@code NO_SUNRISE} under midnight sun or polar night. The
     * TypeScript looks 2 days ahead when {@code limitDays} is not given. A search that would reach 2^52 ms from 1970,
     * where the solver cannot resolve a millisecond, gives {@code INVALID_DATE}.
     */
    public static long computeSunrise(
        Ephemeris ephemeris, long searchFromMs, GeoLocation location, double limitDays) {
        Validation.validateLocation(location);
        return RiseSetCache
            .resolveEvent(ephemeris, RiseSetBody.SUN, Direction.RISE, searchFromMs, location, limitDays)
            .orElseThrow(() -> new PanchangException(
                notFound("sunrise", searchFromMs, location, limitDays)
                    + " This location may be experiencing midnight sun or polar night.",
                PanchangErrorCode.NO_SUNRISE));
    }

    /**
     * First sunset at or after the given UTC search start; {@code NO_SUNSET} under midnight sun or polar night. The
     * TypeScript looks 2 days ahead when {@code limitDays} is not given. A search that would reach 2^52 ms from 1970
     * gives {@code INVALID_DATE}.
     */
    public static long computeSunset(
        Ephemeris ephemeris, long searchFromMs, GeoLocation location, double limitDays) {
        Validation.validateLocation(location);
        return RiseSetCache
            .resolveEvent(ephemeris, RiseSetBody.SUN, Direction.SET, searchFromMs, location, limitDays)
            .orElseThrow(() -> new PanchangException(
                notFound("sunset", searchFromMs, location, limitDays), PanchangErrorCode.NO_SUNSET));
    }

    private static String notFound(String event, long fromMs, GeoLocation location, double limitDays) {
        return "No " + event + " found within " + JsNum.toText(limitDays) + " days for ("
            + JsNum.toText(location.latitude()) + "°, " + JsNum.toText(location.longitude()) + "°) near "
            + JsNum.isoString(fromMs) + ".";
    }
}

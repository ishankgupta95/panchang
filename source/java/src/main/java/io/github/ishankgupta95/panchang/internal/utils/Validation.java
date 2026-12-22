package io.github.ishankgupta95.panchang.internal.utils;

import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;

public final class Validation {
    private Validation() {
    }

    public static void validateLocation(GeoLocation location) {
        double latitude = location.latitude();
        double longitude = location.longitude();
        Double elevation = location.elevation();
        // NaN passes neither comparison.
        if (!(latitude >= -90 && latitude <= 90)) {
            throw new PanchangException("Latitude must be a finite number between -90 and 90, got "
                + JsNum.toText(latitude), PanchangErrorCode.INVALID_LATITUDE);
        }
        if (!(longitude >= -180 && longitude <= 180)) {
            throw new PanchangException("Longitude must be a finite number between -180 and 180, got "
                + JsNum.toText(longitude), PanchangErrorCode.INVALID_LONGITUDE);
        }
        if (elevation != null && (!Double.isFinite(elevation) || elevation < -500)) {
            throw new PanchangException("Elevation must be >= -500 meters, got " + JsNum.toText(elevation),
                PanchangErrorCode.INVALID_ELEVATION);
        }
    }

    /** Which years {@link #validateDate} lets through. */
    public enum Years {
        /** 1900 to 2100 in UTC. */
        SUPPORTED,
        /** For the helpers that only do date arithmetic, so no year they accepted before is refused. */
        ANY
    }

    /**
     * {@code INVALID_DATE} for an instant JavaScript's {@code Date} cannot hold, and for a UTC year outside 1900 to
     * 2100 unless {@code years} is {@code ANY}.
     */
    public static void validateDate(long ms, Years years) {
        if (JsNum.timeClip(ms) == JsNum.INVALID_DATE) {
            throw new PanchangException("Invalid Date: Invalid Date", PanchangErrorCode.INVALID_DATE);
        }
        if (years == Years.ANY || ms >= Timezones.SUPPORTED_START_MS && ms <= Timezones.SUPPORTED_END_MS) {
            return;
        }
        throw new PanchangException("Date must be between 1900 and 2100 for astronomical accuracy, got year "
            + JsDate.utcFullYear(ms), PanchangErrorCode.INVALID_DATE);
    }

    /**
     * A calendar year from 1900 to 2100 is supported whole, even where its local boundaries fall up to 14 hours outside
     * that span in UTC; any other window fails on whichever boundary lies outside it.
     */
    public static void validateLocalYearWindow(int year, long startMs, long endMs) {
        final long slack = 14 * 3_600_000L;
        if (year >= 1900 && year <= 2100
            && startMs >= Timezones.SUPPORTED_START_MS - slack && startMs <= Timezones.SUPPORTED_END_MS + slack
            && endMs >= Timezones.SUPPORTED_START_MS - slack && endMs <= Timezones.SUPPORTED_END_MS + slack) {
            return;
        }
        validateDate(startMs, Years.SUPPORTED);
        validateDate(endMs, Years.SUPPORTED);
    }

    /** {@code INVALID_INPUT} where the TypeScript throws a {@code RangeError}. */
    private static void assertCyclicIndex(int value, int modulus, String name) {
        if (value < 0 || value >= modulus) {
            throw new PanchangException(name + " must be integer in [0, " + (modulus - 1) + "], got " + value,
                PanchangErrorCode.INVALID_INPUT);
        }
    }

    /** {@code name} is what the error calls the value; elsewhere it is "nakshatra index". */
    public static void assertNakshatraIndex(int value, String name) {
        assertCyclicIndex(value, Constants.TOTAL_NAKSHATRAS, name);
    }

    public static void assertVaraIndex(int value, String name) {
        assertCyclicIndex(value, 7, name);
    }

    public static void assertTithiIndex(int value, String name) {
        assertCyclicIndex(value, Constants.TOTAL_TITHIS, name);
    }
}

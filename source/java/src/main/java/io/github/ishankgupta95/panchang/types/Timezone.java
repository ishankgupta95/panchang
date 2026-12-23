package io.github.ishankgupta95.panchang.types;

/**
 * The time zone an option takes: minutes east of UTC, or an IANA name. In TypeScript this is {@code number | string}.
 */
public sealed interface Timezone {
    /**
     * Such as 330 for India. Checked where it is used: it must lie from -720 to 840.
     *
     * @param minutes east of UTC, 330 for IST
     */
    record Offset(int minutes) implements Timezone {
    }

    /**
     * Such as {@code America/New_York}, in any letter case, or an offset such as {@code +05:30}. It is looked up where
     * it is used, so it follows daylight saving, and one that cannot be found gives {@code TIMEZONE_RESOLUTION_FAILED}.
     *
     * @param name such as "Asia/Kolkata"
     */
    record Name(String name) implements Timezone {
        /** Checks what is given. */
        public Name {
            if (name == null) {
                throw new PanchangException("a time zone name is required",
                    PanchangException.PanchangErrorCode.INVALID_TIMEZONE);
            }
        }
    }

    /**
     * A fixed offset.
     *
     * @param minutes minutes east of UTC, 330 for IST
     * @return the time zone
     */
    static Timezone offset(int minutes) {
        return new Offset(minutes);
    }

    /**
     * A zone of the time zone database, with its daylight saving time.
     *
     * @param name such as {@code Asia/Kolkata}, or an offset such as {@code +05:30}
     * @return the time zone
     */
    static Timezone name(String name) {
        return new Name(name);
    }
}

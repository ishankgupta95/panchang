package io.github.ishankgupta95.panchang.types;

/**
 * The time zone an option takes: minutes east of UTC, or an IANA name. In TypeScript this is {@code number | string}.
 */
public sealed interface Timezone {
    /** Such as 330 for India. Checked where it is used: it must lie from -720 to 840. */
    record Offset(int minutes) implements Timezone {
    }

    /**
     * Such as {@code America/New_York}, in any letter case, or an offset such as {@code +05:30}. It is looked up where
     * it is used, so it follows daylight saving, and one that cannot be found gives {@code TIMEZONE_RESOLUTION_FAILED}.
     */
    record Name(String name) implements Timezone {
        public Name {
            if (name == null) {
                throw new PanchangException("a time zone name is required",
                    PanchangException.PanchangErrorCode.INVALID_TIMEZONE);
            }
        }
    }

    static Timezone offset(int minutes) {
        return new Offset(minutes);
    }

    static Timezone name(String name) {
        return new Name(name);
    }
}

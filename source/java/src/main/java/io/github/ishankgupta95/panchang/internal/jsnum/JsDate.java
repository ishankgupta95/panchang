package io.github.ishankgupta95.panchang.internal.jsnum;

/**
 * JavaScript's {@code Date} over whole milliseconds since 1970 in UTC, index bases included. No TypeScript counterpart:
 * there it is the language. The text of an instant is {@link JsNum#isoString}.
 */
public final class JsDate {
    private static final long DAY_MS = 86_400_000L;

    private JsDate() {
    }

    /**
     * What the UTC accessors give.
     *
     * @param month 0 = January
     * @param date 1 to 31
     * @param day 0 = Sunday
     */
    public record Fields(
        long fullYear, int month, int date, int hours, int minutes, int seconds, int milliseconds, int day) {
    }

    public static Fields fields(long ms) {
        long days = Math.floorDiv(ms, DAY_MS);
        int time = (int) Math.floorMod(ms, DAY_MS);
        // Civil date from a day count, in years that begin in March, so that a leap day comes last.
        long shifted = days + 719_468;
        long era = Math.floorDiv(shifted, 146_097L);
        long dayOfEra = Math.floorMod(shifted, 146_097L);
        long yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365;
        long dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100);
        long fromMarch = (5 * dayOfYear + 2) / 153;
        int month = (int) ((fromMarch + 2) % 12);
        return new Fields(
            yearOfEra + era * 400 + (month < 2 ? 1 : 0),
            month,
            (int) (dayOfYear - (153 * fromMarch + 2) / 5 + 1),
            time / 3_600_000,
            time / 60_000 % 60,
            time / 1000 % 60,
            time % 1000,
            // 1970 began on a Thursday.
            (int) Math.floorMod(days + 4, 7L));
    }

    public static int utcFullYear(long ms) {
        return (int) fields(ms).fullYear();
    }

    /** Weekday, 0 = Sunday. */
    public static int utcDay(long ms) {
        return fields(ms).day();
    }

    /**
     * {@code Date.UTC(year, month, day)}: {@code month} is 0-based, a year from 0 to 99 means 1900 to 1999, and a month
     * or a day out of range runs over into its neighbours.
     */
    public static long utc(int year, int month, int day) {
        return utcMs(0 <= year && year <= 99 ? year + 1900 : year, month, day);
    }

    /** {@link #utc} without its reading of the years 0 to 99. */
    public static long utcMs(int year, int month, int day) {
        int inYear = Math.floorMod(month, 12);
        // The inverse of fields(), in the same years that begin in March.
        long fromMarch = (inYear + 10) % 12;
        long marchYear = (long) year + Math.floorDiv(month, 12) - (inYear < 2 ? 1 : 0);
        long era = Math.floorDiv(marchYear, 400L);
        long yearOfEra = Math.floorMod(marchYear, 400L);
        long dayOfEra = 365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100 + (153 * fromMarch + 2) / 5;
        long days = era * 146_097 + dayOfEra - 719_468 + day - 1;
        // Far past what a `Date` holds, and far enough from the end of a `long` to add to.
        return Math.max(-50_000_000_000L, Math.min(days, 50_000_000_000L)) * DAY_MS;
    }
}

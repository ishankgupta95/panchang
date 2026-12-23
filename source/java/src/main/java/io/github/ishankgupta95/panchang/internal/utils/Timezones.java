package io.github.ishankgupta95.panchang.internal.utils;

import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.nio.charset.StandardCharsets;
import java.util.function.LongSupplier;
import java.util.function.LongToIntFunction;

/** Not called {@code Timezone}, which is the public type these functions take. */
public final class Timezones {
    private static final long MINUTE_MS = 60_000L;
    /** A year has up to 7 characters, and the hours of an offset, which is any int here, up to 8. */
    private static final int MAX_TEXT = 40;
    private static final long DAY_MS = 86_400_000L;

    private Timezones() {
    }

    public static int resolveUtcOffset(Timezone timezone, long referenceMs, Zones zones) {
        if (timezone instanceof Timezone.Offset offset) {
            validateOffset(offset.minutes());
            return offset.minutes();
        }
        String name = ((Timezone.Name) timezone).name();
        LongToIntFunction zone = zones.get(name);
        // `Intl` refuses an invalid date, and the TypeScript blames the zone.
        if (zone == null || !JsNum.isDate(referenceMs)) {
            throw new PanchangException("Cannot resolve timezone \"" + name + "\". Pass an IANA name, or a UTC offset "
                + "in minutes (e.g. 330 for IST +05:30, -300 for EST -05:00).",
                PanchangErrorCode.TIMEZONE_RESOLUTION_FAILED);
        }
        return zone.applyAsInt(referenceMs);
    }

    /** Reads the date from UTC fields: nothing here looks at the host's time zone. */
    public static long getLocalMidnightUtc(long ms, int offsetMinutes) {
        JsDate.Fields local = JsDate.fields(ms + offsetMinutes * MINUTE_MS);
        // `Date.UTC` in the TypeScript, so a year from 0 to 99 is moved to 1900.
        return JsDate.utc((int) local.fullYear(), local.month(), local.date()) - offsetMinutes * MINUTE_MS;
    }

    public static long utcToLocalDisplay(long ms, int offsetMinutes) {
        return ms + offsetMinutes * MINUTE_MS;
    }

    /** The first and last instants {@code validateDate} accepts: the years 1900 to 2100. */
    public static final long SUPPORTED_START_MS = -2_208_988_800_000L;
    public static final long SUPPORTED_END_MS = 4_133_980_799_999L;

    public static long clampToSupported(long ms) {
        return Math.min(Math.max(ms, SUPPORTED_START_MS), SUPPORTED_END_MS);
    }

    /** {@code Date.UTC(year, month, day)} without its reading of years 0 to 99 as 1900 to 1999. */
    public static long utcDateMs(int year, int month, int day) {
        return JsDate.utcMs(year, month, day);
    }

    /** An instant, and the offset in force then. */
    public record InstantAndOffset(long ms, int offset) {
    }

    /**
     * The instant {@code timezone} shows wall-clock time {@code wallMs} (local time written as epoch ms), with the
     * offset in force then. A time a DST change skips moves forward across the gap; a repeated one takes its first
     * occurrence.
     *
     * @param hint an offset likely in force, which is tried first, or null
     */
    public static InstantAndOffset wallClockToUtc(long wallMs, Timezone timezone, Integer hint, Zones zones) {
        if (timezone instanceof Timezone.Offset) {
            int offset = resolveUtcOffset(timezone, wallMs, zones);
            return new InstantAndOffset(wallMs - offset * MINUTE_MS, offset);
        }
        if (hint != null) {
            long utc = wallMs - hint * MINUTE_MS;
            if (resolveUtcOffset(timezone, utc, zones) == hint) {
                return new InstantAndOffset(utc, hint);
            }
        }
        int before = resolveUtcOffset(timezone, wallMs - DAY_MS, zones);
        int after = resolveUtcOffset(timezone, wallMs + DAY_MS, zones);
        long early = wallMs - before * MINUTE_MS;
        int earlyOffset = resolveUtcOffset(timezone, early, zones);
        if (before == after) {
            return new InstantAndOffset(early, earlyOffset);
        }
        long late = wallMs - after * MINUTE_MS;
        boolean earlyValid = earlyOffset == before;
        boolean lateValid = resolveUtcOffset(timezone, late, zones) == after;
        if (earlyValid && lateValid) {
            return early < late ? new InstantAndOffset(early, before) : new InstantAndOffset(late, after);
        }
        if (lateValid) {
            return new InstantAndOffset(late, after);
        }
        return new InstantAndOffset(early, earlyOffset);
    }

    /** Two instants, the second included. */
    public record Window(long startMs, long endMs) {
    }

    /**
     * UTC midnight two days before {@code startYear} to the end of the second day after {@code endYear}, which holds
     * every local date of those years at any offset; cut to the supported span when both years lie within it, as
     * nothing lands in the part cut away.
     */
    public static Window paddedYearWindow(int startYear, int endYear) {
        long start = utcDateMs(startYear, 0, 1) - 2 * DAY_MS;
        long end = openingOf((long) endYear + 1) - 1 + 2 * DAY_MS;
        if (startYear < 1900 || endYear > 2100) {
            return new Window(start, end);
        }
        return new Window(Math.max(start, SUPPORTED_START_MS), Math.min(end, SUPPORTED_END_MS));
    }

    /** The largest {@code int} has no next year. */
    private static long openingOf(long year) {
        return utcDateMs((int) Math.min(year, Integer.MAX_VALUE), 0, 1);
    }

    /** Local midnight opening calendar year {@code year} in {@code timezone}, and the instant before the next one. */
    public static Window localYearWindow(int year, Timezone timezone, Zones zones) {
        long start = wallClockToUtc(utcDateMs(year, 0, 1), timezone, null, zones).ms;
        long next = wallClockToUtc(openingOf((long) year + 1), timezone, null, zones).ms;
        return new Window(start, next - 1);
    }

    /**
     * {@code startMs}, then the same local time of day on each following date at that date's own offset. A time of day
     * a DST change skips moves forward (to the date's midnight if it would leave the date) and a date the zone skips is
     * passed over, so each step gives a later instant. A fixed offset steps exactly 24 hours.
     */
    public static LongSupplier civilDayStepper(long startMs, Timezone timezone, Zones zones) {
        if (timezone instanceof Timezone.Offset) {
            // The offset is not looked at, and not checked, as in the TypeScript.
            return new LongSupplier() {
                private long next = startMs;

                @Override
                public long getAsLong() {
                    long ms = next;
                    next += DAY_MS;
                    return ms;
                }
            };
        }
        return new ZoneStepper(startMs, timezone, zones);
    }

    private static final class ZoneStepper implements LongSupplier {
        private final Timezone timezone;
        private final Zones zones;
        private final long timeOfDay;
        private final long startMs;
        private int offset;
        private long day;
        private long previous;
        private boolean started;

        ZoneStepper(long startMs, Timezone timezone, Zones zones) {
            this.startMs = startMs;
            this.timezone = timezone;
            this.zones = zones;
            offset = resolveUtcOffset(timezone, startMs, zones);
            long startWall = startMs + offset * MINUTE_MS;
            day = Math.floorDiv(startWall, DAY_MS);
            timeOfDay = Math.floorMod(startWall, DAY_MS);
        }

        @Override
        public long getAsLong() {
            if (!started) {
                started = true;
                previous = startMs;
                return startMs;
            }
            while (true) {
                day++;
                InstantAndOffset at = onDay(day * DAY_MS + timeOfDay);
                if (at == null) {
                    at = onDay(day * DAY_MS);
                }
                if (at != null && at.ms > previous) {
                    offset = at.offset;
                    previous = at.ms;
                    return at.ms;
                }
            }
        }

        /** The instant of a wall-clock time, or null if it is no longer on the date. */
        private InstantAndOffset onDay(long wallMs) {
            InstantAndOffset at = wallClockToUtc(wallMs, timezone, offset, zones);
            return Math.floorDiv(at.ms + at.offset * MINUTE_MS, DAY_MS) == day ? at : null;
        }
    }

    /**
     * An instant on the civil date whose UTC midnight is {@code dayMs}, in {@code timezone}: {@code dayMs} itself where
     * it already falls on that date (every offset at or east of UTC), else the date's local midnight; null for a date
     * the zone skips.
     */
    public static Long instantInCivilDay(long dayMs, Timezone timezone, Zones zones) {
        int offset = resolveUtcOffset(timezone, dayMs, zones);
        if (offset >= 0) {
            return dayMs;
        }
        InstantAndOffset at = wallClockToUtc(dayMs, timezone, offset, zones);
        return Math.floorDiv(at.ms + at.offset * MINUTE_MS, DAY_MS) * DAY_MS == dayMs ? (Long) at.ms : null;
    }

    /**
     * The value a day-valued listing returns for the civil date whose UTC midnight is {@code dayMs}: the UTC midnight
     * that falls within that local day, so reading it in {@code timezone} gives the date back. That is {@code dayMs}
     * itself at every offset at or east of UTC, and the next UTC midnight west of it.
     */
    public static long civilDayValue(long dayMs, Timezone timezone, Zones zones) {
        return resolveUtcOffset(timezone, dayMs, zones) < 0 ? dayMs + DAY_MS : dayMs;
    }

    /**
     * An instant as an offset-carrying ISO 8601 string, {@code "2025-01-14T07:09:44.172+05:30"}. An offset of 100 hours
     * or more gets as many hour digits as it needs. Not the text of {@code isoString}: a year past 9999 has no sign,
     * and a negative one is only padded.
     */
    public static String formatInZone(long ms, int offsetMinutes) {
        Validation.validateDate(ms, Validation.Years.ANY);
        JsDate.Fields t = JsDate.fields(ms + offsetMinutes * MINUTE_MS);
        long offset = Math.abs((long) offsetMinutes);
        // A day has about 200 of these. Long.toString and repeat made them half the time of a day already calculated,
        // and a StringBuilder that gets one character at a time still 40%.
        byte[] out = new byte[MAX_TEXT];
        int at = 0;
        if (t.fullYear() >= 0) {
            at = putPadded(out, at, t.fullYear(), 1000);
        } else {
            String year = Long.toString(t.fullYear());
            for (int i = year.length(); i < 4; i++) {
                out[at++] = '0';
            }
            for (int i = 0; i < year.length(); i++) {
                out[at++] = (byte) year.charAt(i);
            }
        }
        out[at++] = '-';
        at = putPadded(out, at, t.month() + 1, 10);
        out[at++] = '-';
        at = putPadded(out, at, t.date(), 10);
        out[at++] = 'T';
        at = putPadded(out, at, t.hours(), 10);
        out[at++] = ':';
        at = putPadded(out, at, t.minutes(), 10);
        out[at++] = ':';
        at = putPadded(out, at, t.seconds(), 10);
        out[at++] = '.';
        at = putPadded(out, at, t.milliseconds(), 100);
        out[at++] = (byte) (offsetMinutes < 0 ? '-' : '+');
        at = putPadded(out, at, offset / 60, 10);
        out[at++] = ':';
        at = putPadded(out, at, offset % 60, 10);
        return new String(out, 0, at, StandardCharsets.ISO_8859_1);
    }

    /** Puts the digits of {@code value}, with zeros before it down from the place of {@code unit}; returns the end. */
    private static int putPadded(byte[] out, int from, long value, long unit) {
        int at = from;
        long place = unit;
        while (value / place >= 10) {
            place *= 10;
        }
        for (; place > 0; place /= 10) {
            out[at++] = (byte) ('0' + value / place % 10);
        }
        return at;
    }

    private static void validateOffset(int offset) {
        if (offset < -720 || offset > 840) {
            throw new PanchangException("UTC offset must be an integer between -720 and 840, got " + offset,
                PanchangErrorCode.INVALID_TIMEZONE);
        }
    }
}

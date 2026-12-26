package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.core.DayFestivals;
import io.github.ishankgupta95.panchang.internal.core.Panchang;
import io.github.ishankgupta95.panchang.internal.core.Panchang.DayLabels;
import io.github.ishankgupta95.panchang.internal.core.Tithi;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Cancel;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Timezones.InstantAndOffset;
import io.github.ishankgupta95.panchang.internal.utils.Timezones.Window;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Calendar.FestivalDay;
import io.github.ishankgupta95.panchang.types.Calendar.SankrantiEvent;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangSection;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.LongToIntFunction;

public final class Yearly {
    private static final long MINUTE_MS = 60_000L;
    private static final long HOUR_MS = 3_600_000L;
    private static final long DAY_MS = 86_400_000L;
    private static final int MAKARA = 9;

    private Yearly() {
    }

    /** A day near the poles without a sunrise or a sunset, which the listings pass over. */
    static boolean isNoEvent(PanchangException error) {
        return error.code() == PanchangErrorCode.NO_SUNRISE || error.code() == PanchangErrorCode.NO_SUNSET;
    }

    static long sunrise(Ephemeris ephemeris, long fromMs, GeoLocation location) {
        return Sunrise.computeSunrise(ephemeris, fromMs, location, Sunrise.DEFAULT_LIMIT_DAYS);
    }

    static long sunset(Ephemeris ephemeris, long fromMs, GeoLocation location) {
        return Sunrise.computeSunset(ephemeris, fromMs, location, Sunrise.DEFAULT_LIMIT_DAYS);
    }

    private record EkadashiDay(long day, int tithi) {
    }

    /**
     * Smarta Ekadashi fast dates in a Gregorian year (the local calendar year in {@code options.timezone}); no
     * arunodaya (Dashami-viddha) deferral. Each is the UTC midnight that falls within the local day of the fast, so
     * read it in that zone: the UTC midnight of the fast's own date at every offset at or east of UTC, and the next UTC
     * midnight west of it.
     */
    public static List<Instant> computeEkadashiDatesForYear(Ephemeris ephemeris, Zones zones, int year,
        GeoLocation location, YearlyListingOptions options, BooleanSupplier shouldStop) {
        Validation.validateLocation(location);
        List<Instant> out = new ArrayList<>();
        long first = Timezones.utcDateMs(year, 0, 1);
        long last = Timezones.utcDateMs(year, 11, 31);
        // The TypeScript loops up to NaN here, which is not at all.
        if (!JsNum.isDate(first) || !JsNum.isDate(last)) {
            return out;
        }
        AyanamsaType ayanamsa = options.ayanamsa();

        List<EkadashiDay> days = new ArrayList<>();
        Integer offset = null;
        for (long d = first - DAY_MS; d <= last + 2 * DAY_MS; d += DAY_MS) {
            Cancel.checkStop(shouldStop);
            InstantAndOffset midnight = Timezones.wallClockToUtc(d, options.timezone(), offset, zones);
            offset = midnight.offset();
            if (Math.floorDiv(midnight.ms() + offset * MINUTE_MS, DAY_MS) * DAY_MS != d) {
                continue;
            }
            long sunrise;
            try {
                sunrise = sunrise(ephemeris, midnight.ms(), location);
                sunrise(ephemeris, sunset(ephemeris, sunrise, location), location);
            } catch (PanchangException e) {
                if (isNoEvent(e)) {
                    continue;
                }
                throw e;
            }
            days.add(new EkadashiDay(d, Tithi.getTithiIndexFromLons(
                Moon.getSiderealMoonLongitude(ephemeris, sunrise, ayanamsa),
                Sun.getSiderealSunLongitude(ephemeris, sunrise, ayanamsa))));
        }

        for (int i = 0; i < days.size(); i++) {
            long d = days.get(i).day;
            int tithi = days.get(i).tithi;
            // -1 when the next day has no sunrise.
            int next = i + 1 < days.size() && days.get(i + 1).day - d == DAY_MS ? days.get(i + 1).tithi : -1;
            Long fast = null;
            if ((tithi == 10 || tithi == 25) && next != tithi) {
                fast = d;
                if ((next == 12 || next == 27) && i > 0 && d - days.get(i - 1).day == DAY_MS) {
                    fast = days.get(i - 1).day;
                }
            } else if (tithi == 9 && next == 11 || tithi == 24 && next == 26) {
                fast = d;
            }
            if (fast != null && fast >= first && fast <= last) {
                out.add(Instant.ofEpochMilli(Timezones.civilDayValue(fast, options.timezone(), zones)));
            }
        }
        return out;
    }

    /** Narrows the Sun's passage out of {@code rashi}, between two instants, to a second, and gives its end. */
    static long bisectTransit(long from, long to, int rashi, LongToIntFunction rashiAt) {
        long lo = from;
        long hi = to;
        while (hi - lo > 1000) {
            // As a number of JavaScript: past 2^53 the sum is rounded to an even one.
            long mid = (long) Math.floor((double) (lo + hi) / 2);
            if (rashiAt.applyAsInt(mid) == rashi) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return hi;
    }

    /** The last sunrise at or before a transit, or the first one the search finds after it. */
    static long sunriseBefore(Ephemeris ephemeris, long transit, GeoLocation location) {
        long dayStart = sunrise(ephemeris, transit - 30 * HOUR_MS, location);
        for (int i = 0; i < 3; i++) {
            long next = sunrise(ephemeris, sunset(ephemeris, dayStart, location), location);
            if (next > transit) {
                break;
            }
            dayStart = next;
        }
        return dayStart;
    }

    static int rashiAt(Ephemeris ephemeris, long ms, AyanamsaType ayanamsa) {
        return (int) Math.floor(Sun.getSiderealSunLongitude(ephemeris, ms, ayanamsa) / 30) % 12;
    }

    /** All 12 Sankranti (solar transit) dates for a Gregorian year, one per rashi. */
    public static List<SankrantiEvent> computeSankrantisForYear(Ephemeris ephemeris, Zones zones, int year,
        GeoLocation location, YearlyListingOptions options, BooleanSupplier shouldStop) {
        Validation.validateLocation(location);
        LongToIntFunction offsetAt = ms -> Timezones.resolveUtcOffset(options.timezone(), ms, zones);
        LongToIntFunction rashiAt = ms -> rashiAt(ephemeris, ms, options.ayanamsa());

        // The scan grid's offset only aligns the daily probes: each transit's year comes from its own day.
        long gridOffset = offsetAt.applyAsInt(Timezones.utcDateMs(year, 6, 1));
        long scanStart = Timezones.utcDateMs(year, 0, 1) - gridOffset * MINUTE_MS - DAY_MS;
        long lastDay = Timezones.utcDateMs(year, 11, 31);
        long scanEnd = lastDay + (23 * 60 + 59) * MINUTE_MS - gridOffset * MINUTE_MS + DAY_MS;

        List<SankrantiEvent> out = new ArrayList<>();
        long prevMs = scanStart;
        int prevRashi = rashiAt.applyAsInt(prevMs);
        // The TypeScript loops up to NaN here, which is not at all.
        if (!JsNum.isDate(lastDay)) {
            return out;
        }
        for (long t = scanStart + DAY_MS; t <= scanEnd; t += DAY_MS) {
            Cancel.checkStop(shouldStop);
            int rashi = rashiAt.applyAsInt(t);
            if (rashi != prevRashi) {
                long transit = bisectTransit(prevMs, t, prevRashi, rashiAt);

                long anchor;
                try {
                    long dayStart = sunriseBefore(ephemeris, transit, location);
                    long dayEnd = sunset(ephemeris, dayStart, location);
                    anchor = dayStart;
                    if (transit > dayEnd) {
                        long nextSunrise = sunrise(ephemeris, dayEnd, location);
                        boolean keepsDay = options.region() == FestivalRegion.ODISHA
                            ? transit <= DayFestivals.odiaSankrantiCutMs(dayEnd, nextSunrise, location)
                            : rashi != MAKARA && transit <= (dayEnd + nextSunrise) / 2;
                        if (!keepsDay) {
                            anchor = nextSunrise;
                        }
                    }
                } catch (PanchangException e) {
                    if (!isNoEvent(e)) {
                        throw e;
                    }
                    anchor = transit;
                }

                JsDate.Fields local = JsDate.fields(Timezones.utcToLocalDisplay(anchor, offsetAt.applyAsInt(anchor)));
                long day = Timezones.utcDateMs((int) local.fullYear(), local.month(), local.date());
                long date = Timezones.civilDayValue(day, options.timezone(), zones);
                if (local.fullYear() == year) {
                    out.add(new SankrantiEvent(Instant.ofEpochMilli(date), Instant.ofEpochMilli(transit), rashi,
                        Resolver.resolveMasaName(rashi, options.language())));
                }
            }
            prevMs = t;
            prevRashi = rashi;
        }
        return out;
    }

    /** {@code INVALID_INPUT} where the TypeScript throws a {@code RangeError}. */
    public static void validateOrder(long startMs, long endMs) {
        if (startMs > endMs) {
            throw new PanchangException("start (" + JsNum.isoString(startMs) + ") must be ≤ end ("
                + JsNum.isoString(endMs) + ")", PanchangErrorCode.INVALID_INPUT);
        }
    }

    /** Every festival emission in an inclusive range, one civil day of {@code options.timezone} at a time. */
    public static List<FestivalDay> computeFestivalsInRange(Ephemeris ephemeris, Zones zones, long startMs, long endMs,
        GeoLocation location, YearlyListingOptions options, BooleanSupplier shouldStop) {
        Validation.validateDate(startMs, Years.SUPPORTED);
        Validation.validateDate(endMs, Years.SUPPORTED);
        Validation.validateLocation(location);
        validateOrder(startMs, endMs);
        return festivalsOnCivilDays(ephemeris, zones, startMs, endMs, location, options, shouldStop);
    }

    private static List<FestivalDay> festivalsOnCivilDays(Ephemeris ephemeris, Zones zones, long startMs, long endMs,
        GeoLocation location, YearlyListingOptions options, BooleanSupplier shouldStop) {
        List<FestivalDay> out = new ArrayList<>();
        PanchangOptions dayOptions = PanchangOptions.of(options.timezone())
            .withAyanamsa(options.ayanamsa())
            .withMasaSystem(options.masaSystem())
            .withLanguage(options.language())
            .withRegion(options.region())
            .withSections(List.of(PanchangSection.FESTIVALS, PanchangSection.ECLIPSE))
            .withComputeEndTimes(false);
        LongSupplier next = Timezones.civilDayStepper(startMs, options.timezone(), zones);
        while (true) {
            Cancel.checkStop(shouldStop);
            long t = next.getAsLong();
            if (t > endMs) {
                return out;
            }
            DayLabels day = Panchang.getDailyLabels(
                ephemeris, zones, Timezones.clampToSupported(t), location, dayOptions);
            if (day == null) {
                continue;
            }
            for (FestivalInfo festival : day.festivals()) {
                out.add(new FestivalDay(day.date(), festival));
            }
        }
    }

    /**
     * The next {@code count} eclipses after {@code fromMs}, solar and lunar merged by peak. Only {@code fromMs} is
     * checked against 1900..2100: the walk is not clipped at 2100 and runs until it has {@code count} eclipses.
     */
    public static List<EclipseInfo> getUpcomingEclipses(
        Ephemeris ephemeris, long fromMs, GeoLocation location, int count, BooleanSupplier shouldStop) {
        Validation.validateDate(fromMs, Years.SUPPORTED);
        Validation.validateLocation(location);
        if (count < 1) {
            throw new PanchangException("count must be a positive integer, got " + count,
                PanchangErrorCode.INVALID_INPUT);
        }
        int yearsAhead = Math.max(3, count);
        double withinDays = yearsAhead * 366.0;

        List<EclipseInfo> collected = new ArrayList<>();
        long cursor = fromMs;

        while (collected.size() < count) {
            Cancel.checkStop(shouldStop);
            EclipseInfo sol = Eclipse.getUpcomingSolarEclipse(ephemeris, cursor, location, withinDays, Language.EN);
            EclipseInfo lun = Eclipse.getUpcomingLunarEclipse(ephemeris, cursor, location, withinDays, Language.EN);
            if (sol == null && lun == null) {
                break;
            }
            EclipseInfo next;
            if (sol == null) {
                next = lun;
            } else if (lun == null) {
                next = sol;
            } else {
                next = sol.peak().isBefore(lun.peak()) ? sol : lun;
            }

            collected.add(next);
            cursor = next.end().toEpochMilli() + 1000;
        }

        return collected;
    }

    /** The next eclipse of one kind from an instant within so many days, or null. */
    @FunctionalInterface
    private interface NextEclipse {
        EclipseInfo from(long ms, double withinDays);
    }

    /** Every eclipse peaking in a range, sorted by {@code peak}; solar ones are location-filtered. */
    public static List<EclipseInfo> computeEclipsesInRange(
        Ephemeris ephemeris, long startMs, long endMs, GeoLocation location, BooleanSupplier shouldStop) {
        Validation.validateDate(startMs, Years.SUPPORTED);
        Validation.validateDate(endMs, Years.SUPPORTED);
        Validation.validateLocation(location);
        validateOrder(startMs, endMs);

        List<EclipseInfo> all = walk(startMs, endMs, shouldStop, (from, days) ->
            Eclipse.getUpcomingSolarEclipse(ephemeris, from, location, days, Language.EN));
        all.addAll(walk(startMs, endMs, shouldStop, (from, days) ->
            Eclipse.getUpcomingLunarEclipse(ephemeris, from, location, days, Language.EN)));
        all.sort(Comparator.comparing(EclipseInfo::peak));
        return all;
    }

    /**
     * A walk only finds syzygies at or after {@code startMs}; the search from a day earlier adds one that peaks after
     * it.
     */
    private static List<EclipseInfo> walk(long startMs, long endMs, BooleanSupplier shouldStop, NextEclipse next) {
        double spanDays = Math.ceil((double) (endMs - startMs) / DAY_MS) + 1;
        int maxSteps = (int) Math.ceil(spanDays / 20) + 50;
        List<EclipseInfo> acc = new ArrayList<>();
        long cursor = startMs;
        for (int step = 0; step < maxSteps; step++) {
            Cancel.checkStop(shouldStop);
            EclipseInfo e = next.from(cursor, spanDays);
            if (e == null || e.peak().toEpochMilli() > endMs) {
                break;
            }
            if (e.peak().toEpochMilli() >= startMs) {
                acc.add(e);
            }
            cursor = e.end().toEpochMilli() + 1000;
        }
        Cancel.checkStop(shouldStop);
        EclipseInfo early = next.from(startMs - DAY_MS, 2);
        if (early != null) {
            long peak = early.peak().toEpochMilli();
            if (peak >= startMs && peak <= endMs
                && acc.stream().noneMatch(e -> Math.abs(e.peak().toEpochMilli() - peak) < DAY_MS)) {
                acc.add(0, early);
            }
        }
        return acc;
    }

    /** Every festival emission in local calendar year {@code year}, each day queried at its local midnight. */
    public static List<FestivalDay> computeFestivalsForYear(Ephemeris ephemeris, Zones zones, int year,
        GeoLocation location, YearlyListingOptions options, BooleanSupplier shouldStop) {
        Window window = Timezones.localYearWindow(year, options.timezone(), zones);
        Validation.validateLocalYearWindow(year, window.startMs(), window.endMs());
        Validation.validateLocation(location);
        return festivalsOnCivilDays(
            ephemeris, zones, window.startMs(), window.endMs(), location, options, shouldStop);
    }

    /**
     * Every eclipse peaking in local calendar year {@code year}, as {@link #computeEclipsesInRange} lists them.
     */
    public static List<EclipseInfo> computeEclipsesForYear(Ephemeris ephemeris, Zones zones, int year,
        GeoLocation location, Timezone timezone, BooleanSupplier shouldStop) {
        Window window = Timezones.localYearWindow(year, timezone, zones);
        Validation.validateLocalYearWindow(year, window.startMs(), window.endMs());
        return computeEclipsesInRange(ephemeris, Timezones.clampToSupported(window.startMs()),
            Timezones.clampToSupported(window.endMs()), location, shouldStop);
    }
}

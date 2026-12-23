package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.core.Panchang;
import io.github.ishankgupta95.panchang.internal.core.Panchang.DayLabels;
import io.github.ishankgupta95.panchang.internal.core.Samvat;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Calendar.ConvertOptions;
import io.github.ishankgupta95.panchang.types.Calendar.HinduCalendarCoords;
import io.github.ishankgupta95.panchang.types.Calendar.HinduDateCoords;
import io.github.ishankgupta95.panchang.types.Calendar.Paksha;
import io.github.ishankgupta95.panchang.types.Elements.TithiInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongToIntFunction;

public final class Convert {
    private static final long MINUTE_MS = 60_000L;
    private static final long DAY_MS = 86_400_000L;

    private Convert() {
    }

    /**
     * The converters read only a day's sunrise tithi, vara, lunar month and samvat, which no section and no end-time
     * search changes, so every section is off.
     */
    private static PanchangOptions labelOptions(ConvertOptions options) {
        return PanchangOptions.of(options.timezone())
            .withAyanamsa(options.ayanamsa())
            .withMasaSystem(options.masaSystem())
            .withLanguage(options.language())
            .withSections(List.of())
            .withComputeEndTimes(false);
    }

    /**
     * Gregorian date → Hindu lunisolar coordinates at sunrise of the calendar day containing {@code ms} in
     * {@code options.timezone}. West of UTC a UTC-midnight label names the day before; pass an instant inside the
     * wanted local day, such as a date {@link #convertHinduToGregorian} returns.
     */
    public static HinduCalendarCoords convertGregorianToHindu(
        Ephemeris ephemeris, Zones zones, long ms, GeoLocation location, ConvertOptions options) {
        Validation.validateDate(ms, Years.SUPPORTED);
        Validation.validateLocation(location);
        DayLabels day = Panchang.getDailyLabels(ephemeris, zones, ms, location, labelOptions(options));
        if (day == null) {
            throw new PanchangException("Cannot convert " + JsNum.isoString(ms)
                + " to Hindu calendar: polar location with no sunrise", PanchangErrorCode.NO_SUNRISE);
        }
        TithiInfo tithiAtSunrise = day.tithi();
        return new HinduCalendarCoords(
            tithiAtSunrise.name(),
            tithiAtSunrise.index() + 1,
            tithiAtSunrise.number(),
            tithiAtSunrise.index() < 15 ? Paksha.SHUKLA : Paksha.KRISHNA,
            day.chandramasa().name(),
            day.chandramasa().index(),
            day.chandramasa().isAdhika(),
            day.samvat().vikramSamvat(),
            day.samvat().shakaSamvat(),
            day.vara().name(),
            day.vara().index());
    }

    /**
     * Hindu lunisolar coordinates → Gregorian dates, each the UTC midnight that falls within a local day whose sunrise
     * carries them (that date's own UTC midnight at or east of UTC, the next one west of it, so read them in
     * {@code options.timezone}); more than one when the tithi repeats. A {@code vikramSamvat} whose scan window leaves
     * 1900..2100 (or the range of JavaScript's {@code Date}) gives {@code INVALID_DATE}.
     */
    public static List<Instant> convertHinduToGregorian(Ephemeris ephemeris, Zones zones, HinduDateCoords coords,
        GeoLocation location, ConvertOptions options) {
        Validation.validateLocation(location);
        if (coords.masaIndex() < 0 || coords.masaIndex() > 11) {
            throw new PanchangException("masaIndex must be in [0, 11], got " + coords.masaIndex(),
                PanchangErrorCode.INVALID_INPUT);
        }
        if (coords.pakshaTithi() < 1 || coords.pakshaTithi() > 15) {
            throw new PanchangException("pakshaTithi must be in [1, 15], got " + coords.pakshaTithi(),
                PanchangErrorCode.INVALID_INPUT);
        }

        // The smallest int has nothing below it; it is as far from any date.
        int ceYear = Math.max(coords.vikramSamvat(), Integer.MIN_VALUE + 57) - 57;
        boolean wrapsYearEnd = options.masaSystem() == MasaSystem.PURNIMANTA
            && coords.masaIndex() == 0 && coords.paksha() == Paksha.KRISHNA;
        long masaMid = wrapsYearEnd
            ? Timezones.utcDateMs(ceYear + 1, 2, 10)
            : Timezones.utcDateMs(ceYear, 2, 25) + coords.masaIndex() * 30 * DAY_MS;
        Validation.validateDate(masaMid - 50 * DAY_MS, Years.ANY);
        Validation.validateDate(masaMid + 60 * DAY_MS, Years.ANY);

        PanchangOptions dayOptions = labelOptions(options);
        List<Instant> out = scan(
            ephemeris, zones, masaMid - 50 * DAY_MS, masaMid + 60 * DAY_MS, coords, location, dayOptions);
        if (!wrapsYearEnd) {
            return out;
        }
        // An Adhika Chaitra's Krishna paksha opens the samvat year instead of closing it.
        long adhikaMid = Timezones.utcDateMs(ceYear, 2, 25);
        List<Instant> all = scan(ephemeris, zones,
            Math.max(adhikaMid - 50 * DAY_MS, Timezones.SUPPORTED_START_MS),
            Math.min(adhikaMid + 60 * DAY_MS, Timezones.SUPPORTED_END_MS), coords, location, dayOptions);
        all.addAll(out);
        return all;
    }

    /** The days from {@code first} to {@code last} whose sunrise carries {@code coords}. */
    private static List<Instant> scan(Ephemeris ephemeris, Zones zones, long first, long last, HinduDateCoords coords,
        GeoLocation location, PanchangOptions dayOptions) {
        int targetTithi = coords.paksha() == Paksha.SHUKLA ? coords.pakshaTithi() - 1 : coords.pakshaTithi() - 1 + 15;
        List<Instant> out = new ArrayList<>();
        for (long day = first; day <= last; day += DAY_MS) {
            Validation.validateDate(day, Years.SUPPORTED);
            Long t = Timezones.instantInCivilDay(day, dayOptions.timezone(), zones);
            if (t == null) {
                continue;
            }
            DayLabels p = Panchang.getDailyLabels(ephemeris, zones, t, location, dayOptions);
            if (p == null) {
                continue;
            }
            if (p.tithi().index() == targetTithi
                && p.chandramasa().index() == coords.masaIndex()
                && p.samvat().vikramSamvat() == coords.vikramSamvat()
                && (!coords.adhikaOnly() || p.chandramasa().isAdhika())) {
                out.add(Instant.ofEpochMilli(Timezones.civilDayValue(day, dayOptions.timezone(), zones)));
            }
        }
        return out;
    }

    private static final int KALIYUGA_EPOCH_YEAR = -3101; // Kali Yuga begins 18 Feb 3102 BCE (proleptic).

    /** Kali Yuga year, incrementing at Chaitra Shukla Pratipada, not on the Gregorian anniversary. */
    public static int getKaliYugaYear(Ephemeris ephemeris, long ms) {
        Validation.validateDate(ms, Years.SUPPORTED);
        int y = JsDate.utcFullYear(ms);
        boolean pastNewYear = ms >= Samvat.chaitraNewMoon(ephemeris, y);
        return y - KALIYUGA_EPOCH_YEAR + (pastNewYear ? 0 : -1);
    }

    /**
     * The day the Hindu year begins: Chaitra Shukla Pratipada (the day containing it when no sunrise does, as for
     * Ugadi), or, in Tamil Nadu, Kerala, Punjab, Bengal, Assam, Odisha and Nepal, the Mesha Sankranti day by that
     * region's rule (Nepal's Baisakh 1: the transit's civil date; Odisha's Pana Sankranti: the same, or the next date
     * when the transit falls later than 0.315 of the night after sunset). Either way the value is the UTC midnight that
     * falls within that local day, the date's own UTC midnight at or east of UTC and the next one west of it, so read
     * it in {@code options.timezone}. Null when there is none, near the poles.
     */
    public static Instant getHinduNewYear(Ephemeris ephemeris, Zones zones, int gregorianYear, FestivalRegion region,
        GeoLocation location, ConvertOptions options) {
        Validation.validateLocation(location);

        return switch (region) {
            case TAMIL_NADU, KERALA, PUNJAB, WEST_BENGAL, ASSAM, ODISHA, NEPAL ->
                findMeshaSankranti(ephemeris, zones, gregorianYear, region, location, options);
            default -> findChaitraShuklaPratipada(ephemeris, zones, gregorianYear, location, options);
        };
    }

    private record SunriseLabels(long day, int masa, boolean adhika, int tithi) {
    }

    private static Instant findChaitraShuklaPratipada(
        Ephemeris ephemeris, Zones zones, int gregorianYear, GeoLocation location, ConvertOptions options) {
        PanchangOptions amantaOptions = labelOptions(options).withMasaSystem(MasaSystem.AMANTA);
        long first = Timezones.utcDateMs(gregorianYear, 1, 15);
        long last = Timezones.utcDateMs(gregorianYear, 4, 15);
        // The TypeScript loops up to NaN here, which is not at all.
        if (!JsNum.isDate(first) || !JsNum.isDate(last)) {
            return null;
        }
        SunriseLabels prev = null;
        for (long day = first; day <= last; day += DAY_MS) {
            Validation.validateDate(day, Years.SUPPORTED);
            Long t = Timezones.instantInCivilDay(day, options.timezone(), zones);
            if (t == null) {
                continue;
            }
            DayLabels p = Panchang.getDailyLabels(ephemeris, zones, t, location, amantaOptions);
            if (p == null) {
                continue;
            }
            int masa = p.chandramasa().index();
            boolean adhika = p.chandramasa().isAdhika();
            int tithi = p.tithi().index();
            if (masa == 0 && !adhika && prev != null && (prev.masa != 0 || prev.adhika)) {
                boolean kshayaPratipada =
                    prev.day == day - DAY_MS && !prev.adhika && prev.tithi == 29 && tithi == 1;
                return Instant.ofEpochMilli(
                    Timezones.civilDayValue(kshayaPratipada ? prev.day : day, options.timezone(), zones));
            }
            prev = new SunriseLabels(day, masa, adhika, tithi);
        }
        return null;
    }

    private enum MeshaDayRule { SANKRANTI_DAY, CIVIL_DAY, NEXT_SUNRISE, CIVIL_DAY_PLUS_1, NIGHT_CUTOFF }

    /**
     * Pana Sankranti moves to the next civil date once the transit is this far into the night, in thousandths of sunset
     * to sunrise: the reference almanac's Bhubaneswar dates put the boundary between 305 (2067, same date) and 327
     * (2028, next date).
     */
    private static final long PANA_NIGHT_CUTOFF_PER_MILLE = 315;

    private static MeshaDayRule meshaDayRuleFor(FestivalRegion region) {
        return switch (region) {
            case PUNJAB, NEPAL -> MeshaDayRule.CIVIL_DAY;
            case KERALA -> MeshaDayRule.NEXT_SUNRISE;
            case WEST_BENGAL -> MeshaDayRule.CIVIL_DAY_PLUS_1;
            case ODISHA -> MeshaDayRule.NIGHT_CUTOFF;
            default -> MeshaDayRule.SANKRANTI_DAY;
        };
    }

    private static Instant findMeshaSankranti(Ephemeris ephemeris, Zones zones, int gregorianYear,
        FestivalRegion region, GeoLocation location, ConvertOptions options) {
        LongToIntFunction rashiAt = ms -> Yearly.rashiAt(ephemeris, ms, options.ayanamsa());
        long gridOffset =
            Timezones.resolveUtcOffset(options.timezone(), Timezones.utcDateMs(gregorianYear, 3, 1), zones);

        long scanStart = Timezones.utcDateMs(gregorianYear, 3, 1) - gridOffset * MINUTE_MS - DAY_MS;
        long scanEnd = Timezones.utcDateMs(gregorianYear, 3, 20) - gridOffset * MINUTE_MS;
        Long found = null;
        long prevMs = scanStart;
        int prevRashi = rashiAt.applyAsInt(prevMs);
        for (long t = scanStart + DAY_MS; t <= scanEnd; t += DAY_MS) {
            int rashi = rashiAt.applyAsInt(t);
            if (rashi != prevRashi && rashi == 0) {
                found = Yearly.bisectTransit(prevMs, t, prevRashi, rashiAt);
                break;
            }
            prevMs = t;
            prevRashi = rashi;
        }
        if (found == null) {
            return null;
        }
        long transit = found;

        MeshaDayRule rule = meshaDayRuleFor(region);
        if (rule == MeshaDayRule.CIVIL_DAY) {
            return civilDay(transit, 0, options, zones);
        }
        if (rule == MeshaDayRule.CIVIL_DAY_PLUS_1) {
            return civilDay(transit, 1, options, zones);
        }

        long anchor;
        try {
            anchor = meshaAnchor(ephemeris, transit, rule, location);
        } catch (PanchangException e) {
            if (!Yearly.isNoEvent(e)) {
                throw e;
            }
            anchor = transit;
        }
        return civilDay(anchor, 0, options, zones);
    }

    /** The instant whose civil day the rule takes. */
    private static long meshaAnchor(Ephemeris ephemeris, long transit, MeshaDayRule rule, GeoLocation location) {
        long dayStart = Yearly.sunriseBefore(ephemeris, transit, location);
        if (rule == MeshaDayRule.NEXT_SUNRISE) {
            return dayStart >= transit ? dayStart
                : Yearly.sunrise(ephemeris, Yearly.sunset(ephemeris, dayStart, location), location);
        }
        long dayEnd = Yearly.sunset(ephemeris, dayStart, location);
        if (rule == MeshaDayRule.NIGHT_CUTOFF) {
            if (transit <= dayEnd) {
                return transit;
            }
            long nextSunrise = Yearly.sunrise(ephemeris, dayEnd, location);
            boolean late = 1000 * (transit - dayEnd) > PANA_NIGHT_CUTOFF_PER_MILLE * (nextSunrise - dayEnd);
            return late ? nextSunrise : transit;
        }
        return transit <= dayEnd ? dayStart : Yearly.sunrise(ephemeris, dayEnd, location);
    }

    private static Instant civilDay(long ms, int dayShift, ConvertOptions options, Zones zones) {
        int offset = Timezones.resolveUtcOffset(options.timezone(), ms, zones);
        JsDate.Fields local = JsDate.fields(ms + offset * MINUTE_MS);
        long day = Timezones.utcDateMs((int) local.fullYear(), local.month(), local.date() + dayShift);
        return Instant.ofEpochMilli(Timezones.civilDayValue(day, options.timezone(), zones));
    }
}

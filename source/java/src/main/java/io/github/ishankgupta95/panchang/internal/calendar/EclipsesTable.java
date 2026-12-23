package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseTableDay;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseTableEntry;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseTableEntryRaw;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipsesFile;
import io.github.ishankgupta95.panchang.types.EclipseTables.RawEclipseTableDay;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.time.Instant;
import java.util.List;

public final class EclipsesTable {
    private EclipsesTable() {
    }

    public static TableYearRange readEclipsesYearRange(EclipsesFile source) {
        return new TableYearRange(source.meta().startYear(), source.meta().endYear());
    }

    private static EclipseTableEntry flatten(EclipseTableEntryRaw raw, Language lang) {
        return new EclipseTableEntry(
            TableFile.pick(raw.name(), lang),
            raw.kind(),
            raw.subtype(),
            raw.start(),
            raw.peak(),
            raw.end(),
            raw.obscuration(),
            raw.magnitude(),
            raw.visibleFromLocation(),
            raw.visibleAtPeak(),
            raw.sutak(),
            raw.description() == null ? null : TableFile.pick(raw.description(), lang));
    }

    private static EclipseTableDay flatten(RawEclipseTableDay day, Language lang) {
        return new EclipseTableDay(day.date(), day.eclipses().stream().map(e -> flatten(e, lang)).toList());
    }

    /** Eclipse days for a year; null out of range, an empty list in range with none. */
    public static List<EclipseTableDay> readEclipsesForYear(EclipsesFile source, int year, Language lang) {
        List<RawEclipseTableDay> days = source.years().get(year);
        return days == null ? null : days.stream().map(day -> flatten(day, lang)).toList();
    }

    /** Eclipses on one date, ISO {@code YYYY-MM-DD}, matched on the peak's local date. */
    public static List<EclipseTableEntry> readEclipsesForDate(EclipsesFile source, String date, Language lang) {
        RawEclipseTableDay day = TableFile.dayOn(source.years(), date, RawEclipseTableDay::date);
        return day == null ? List.of() : flatten(day, lang).eclipses();
    }

    /** Eclipses on the date of an instant at the table's own offset. */
    public static List<EclipseTableEntry> readEclipsesForDate(EclipsesFile source, Instant date, Language lang) {
        return readEclipsesForDate(
            source, TableFile.toDateKey(date, source.meta().timezoneOffsetMinutes()), lang);
    }
}

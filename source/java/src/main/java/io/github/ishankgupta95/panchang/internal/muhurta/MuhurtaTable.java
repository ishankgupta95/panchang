package io.github.ishankgupta95.panchang.internal.muhurta;

import io.github.ishankgupta95.panchang.internal.calendar.TableFile;
import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFile;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaTableDay;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.PackedMuhurtaTableDay;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

public final class MuhurtaTable {
    private MuhurtaTable() {
    }

    /** Inclusive Gregorian year range a table covers. */
    public static TableYearRange readMuhurtaYearRange(MuhurtaFile source) {
        return new TableYearRange(source.meta().startYear(), source.meta().endYear());
    }

    public static String readMuhurtaOccasion(MuhurtaFile source) {
        return source.meta().occasion();
    }

    /** An index the dictionary does not have is passed over. */
    private static MuhurtaTableDay flatten(MuhurtaFile source, PackedMuhurtaTableDay day) {
        return new MuhurtaTableDay(day.date(), day.s(), day.p() == 1, day.f().stream()
            .filter(i -> i >= 0 && i < source.dict().size())
            .map(source.dict()::get)
            .toList());
    }

    /** Scored days for a year, ordered by date; null when out of range. */
    public static List<MuhurtaTableDay> readMuhurtaForYear(MuhurtaFile source, int year) {
        List<PackedMuhurtaTableDay> days = source.years().get(year);
        return days == null ? null : days.stream().map(day -> flatten(source, day)).toList();
    }

    /**
     * @param date ISO {@code YYYY-MM-DD}
     * @return null when the table does not have the day
     */
    public static MuhurtaTableDay readMuhurtaForDate(MuhurtaFile source, String date) {
        PackedMuhurtaTableDay day = TableFile.dayOn(source.years(), date, PackedMuhurtaTableDay::date);
        return day == null ? null : flatten(source, day);
    }

    /** The same for the date of an instant in the table's reference time zone. */
    public static MuhurtaTableDay readMuhurtaForDate(MuhurtaFile source, Instant date) {
        return readMuhurtaForDate(source, TableFile.toDateKey(date, source.meta().timezoneOffsetMinutes()));
    }

    /** The best days of the whole table, the earlier first among equals. */
    public static List<MuhurtaTableDay> readBestMuhurtaDays(MuhurtaFile source, int limit) {
        return source.years().values().stream()
            .flatMap(List::stream)
            .sorted(Comparator.comparingInt(PackedMuhurtaTableDay::s).reversed()
                .thenComparing(PackedMuhurtaTableDay::date))
            .limit(Math.max(0, limit))
            .map(day -> flatten(source, day))
            .toList();
    }
}

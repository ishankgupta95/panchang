package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.FestivalTables.AnyFestivalsFile;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalDictEntry;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalTableDay;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalTableEntry;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalTableEntryRaw;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalsFile;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalsFileV1;
import io.github.ishankgupta95.panchang.types.FestivalTables.PackedFestivalTableDay;
import io.github.ishankgupta95.panchang.types.FestivalTables.RawFestivalTableDay;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.time.Instant;
import java.util.List;

public final class FestivalsTable {
    private FestivalsTable() {
    }

    public static TableYearRange readFestivalsYearRange(AnyFestivalsFile source) {
        return new TableYearRange(source.meta().startYear(), source.meta().endYear());
    }

    private static FestivalTableEntry flattenDict(FestivalDictEntry entry, Language lang) {
        return new FestivalTableEntry(entry.key(), TableFile.pick(entry.name(), lang), entry.type(),
            entry.description() == null ? null : TableFile.pick(entry.description(), lang));
    }

    private static FestivalTableEntry flattenV1(FestivalTableEntryRaw raw, Language lang) {
        return new FestivalTableEntry("", TableFile.pick(raw.name(), lang), raw.type(),
            raw.description() == null ? null : TableFile.pick(raw.description(), lang));
    }

    /** An index the dictionary does not have is passed over. */
    private static FestivalTableDay unpack(FestivalsFile file, PackedFestivalTableDay day, Language lang) {
        return new FestivalTableDay(day.date(), day.festivals().stream()
            .filter(i -> i >= 0 && i < file.dict().size())
            .map(i -> flattenDict(file.dict().get(i), lang))
            .toList());
    }

    private static FestivalTableDay unpackV1(RawFestivalTableDay day, Language lang) {
        return new FestivalTableDay(
            day.date(), day.festivals().stream().map(raw -> flattenV1(raw, lang)).toList());
    }

    /** Festival days for a year; null when out of range. */
    public static List<FestivalTableDay> readFestivalsForYear(AnyFestivalsFile source, int year, Language lang) {
        if (source instanceof FestivalsFile file) {
            List<PackedFestivalTableDay> days = file.years().get(year);
            return days == null ? null : days.stream().map(day -> unpack(file, day, lang)).toList();
        }
        List<RawFestivalTableDay> days = ((FestivalsFileV1) source).years().get(year);
        return days == null ? null : days.stream().map(day -> unpackV1(day, lang)).toList();
    }

    /** Festival emissions for one date, ISO {@code YYYY-MM-DD}. */
    public static List<FestivalTableEntry> readFestivalsForDate(AnyFestivalsFile source, String date, Language lang) {
        FestivalTableDay found;
        if (source instanceof FestivalsFile file) {
            PackedFestivalTableDay day = TableFile.dayOn(file.years(), date, PackedFestivalTableDay::date);
            found = day == null ? null : unpack(file, day, lang);
        } else {
            RawFestivalTableDay day =
                TableFile.dayOn(((FestivalsFileV1) source).years(), date, RawFestivalTableDay::date);
            found = day == null ? null : unpackV1(day, lang);
        }
        return found == null ? List.of() : found.festivals();
    }

    /** Festival emissions for the date of an instant at the table's own offset. */
    public static List<FestivalTableEntry> readFestivalsForDate(
        AnyFestivalsFile source, Instant date, Language lang) {
        return readFestivalsForDate(
            source, TableFile.toDateKey(date, source.meta().timezoneOffsetMinutes()), lang);
    }
}

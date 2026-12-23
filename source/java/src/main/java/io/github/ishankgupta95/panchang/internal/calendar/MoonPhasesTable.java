package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.AnyMoonPhasesFile;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseDictEntry;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseTableDay;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseTableEntry;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseTableEntryRaw;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhasesFile;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhasesFileV1;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.PackedMoonPhaseTableDay;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.RawMoonPhaseTableDay;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.List;

public final class MoonPhasesTable {
    private MoonPhasesTable() {
    }

    public static TableYearRange readMoonPhasesYearRange(AnyMoonPhasesFile source) {
        return new TableYearRange(source.meta().startYear(), source.meta().endYear());
    }

    /**
     * {@code INVALID_INPUT} for an instant JavaScript's {@code Date} cannot hold, where the TypeScript throws a
     * {@code RangeError}. Only a table made by hand has one.
     */
    private static MoonPhaseTableEntry flattenDict(MoonPhaseDictEntry entry, long epochMs, Language lang) {
        if (!JsNum.isDate(epochMs)) {
            throw new PanchangException("Invalid time value", PanchangErrorCode.INVALID_INPUT);
        }
        return new MoonPhaseTableEntry(TableFile.pick(entry.name(), lang), entry.phase(), JsNum.isoString(epochMs),
            entry.description() == null ? null : TableFile.pick(entry.description(), lang));
    }

    private static MoonPhaseTableEntry flattenV1(MoonPhaseTableEntryRaw raw, Language lang) {
        return new MoonPhaseTableEntry(TableFile.pick(raw.name(), lang), raw.phase(), raw.time(),
            raw.description() == null ? null : TableFile.pick(raw.description(), lang));
    }

    /** An index the dictionary does not have is passed over. */
    private static MoonPhaseTableDay unpack(MoonPhasesFile file, PackedMoonPhaseTableDay day, Language lang) {
        return new MoonPhaseTableDay(day.date(), day.phases().stream()
            .filter(p -> p.i() >= 0 && p.i() < file.dict().size())
            .map(p -> flattenDict(file.dict().get(p.i()), p.t(), lang))
            .toList());
    }

    private static MoonPhaseTableDay unpackV1(RawMoonPhaseTableDay day, Language lang) {
        return new MoonPhaseTableDay(day.date(), day.phases().stream().map(raw -> flattenV1(raw, lang)).toList());
    }

    /** Moon-phase days for a Gregorian year; null outside the table's range. */
    public static List<MoonPhaseTableDay> readMoonPhasesForYear(AnyMoonPhasesFile source, int year, Language lang) {
        if (source instanceof MoonPhasesFile file) {
            List<PackedMoonPhaseTableDay> days = file.years().get(year);
            return days == null ? null : days.stream().map(day -> unpack(file, day, lang)).toList();
        }
        List<RawMoonPhaseTableDay> days = ((MoonPhasesFileV1) source).years().get(year);
        return days == null ? null : days.stream().map(day -> unpackV1(day, lang)).toList();
    }

    /** Moon phases on one date, ISO {@code YYYY-MM-DD}. */
    public static List<MoonPhaseTableEntry> readMoonPhasesForDate(
        AnyMoonPhasesFile source, String date, Language lang) {
        MoonPhaseTableDay found;
        if (source instanceof MoonPhasesFile file) {
            PackedMoonPhaseTableDay day = TableFile.dayOn(file.years(), date, PackedMoonPhaseTableDay::date);
            found = day == null ? null : unpack(file, day, lang);
        } else {
            RawMoonPhaseTableDay day =
                TableFile.dayOn(((MoonPhasesFileV1) source).years(), date, RawMoonPhaseTableDay::date);
            found = day == null ? null : unpackV1(day, lang);
        }
        return found == null ? List.of() : found.phases();
    }

    /** Moon phases on the date of an instant in the table's reference time zone. */
    public static List<MoonPhaseTableEntry> readMoonPhasesForDate(
        AnyMoonPhasesFile source, Instant date, Language lang) {
        return readMoonPhasesForDate(
            source, TableFile.toDateKey(date, source.meta().timezoneOffsetMinutes()), lang);
    }
}

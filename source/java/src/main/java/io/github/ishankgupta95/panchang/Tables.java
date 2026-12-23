package io.github.ishankgupta95.panchang;

import static java.util.Objects.requireNonNull;

import io.github.ishankgupta95.panchang.internal.calendar.EclipsesTable;
import io.github.ishankgupta95.panchang.internal.calendar.FestivalsTable;
import io.github.ishankgupta95.panchang.internal.calendar.MoonPhasesTable;
import io.github.ishankgupta95.panchang.internal.muhurta.MuhurtaTable;
import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseTableDay;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseTableEntry;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipsesFile;
import io.github.ishankgupta95.panchang.types.FestivalTables.AnyFestivalsFile;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalTableDay;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalTableEntry;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.AnyMoonPhasesFile;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseTableDay;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseTableEntry;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFile;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaTableDay;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.time.Instant;
import java.util.List;

/**
 * Reading the table files of the TypeScript package, or those a {@link Session} builds. No session is needed.
 *
 * <p>A file comes from its text by the {@code fromJson} of its type: {@link AnyFestivalsFile#fromJson},
 * {@link EclipsesFile#fromJson}, {@link AnyMoonPhasesFile#fromJson} and {@link MuhurtaFile#fromJson}. The festival and
 * the moon phase files have two shapes, and both are read.
 */
public final class Tables {
    private Tables() {
    }

    /**
     * The first and the last Gregorian year a table covers.
     *
     * @param source the table
     * @return the two years
     */
    public static TableYearRange readFestivalsYearRange(AnyFestivalsFile source) {
        return FestivalsTable.readFestivalsYearRange(requireNonNull(source, "source"));
    }

    /**
     * The days of a year that have festivals.
     *
     * @param source the table
     * @param year the Gregorian year
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the days, or null for a year the table does not cover
     */
    public static List<FestivalTableDay> readFestivalsForYear(AnyFestivalsFile source, int year, Language lang) {
        return FestivalsTable.readFestivalsForYear(
            requireNonNull(source, "source"), year, requireNonNull(lang, "lang"));
    }

    /**
     * The festivals of one date.
     *
     * @param source the table
     * @param date the date as {@code YYYY-MM-DD}
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the festivals; an empty list when there are none
     */
    public static List<FestivalTableEntry> readFestivalsForDate(AnyFestivalsFile source, String date, Language lang) {
        return FestivalsTable.readFestivalsForDate(
            requireNonNull(source, "source"), requireNonNull(date, "date"), requireNonNull(lang, "lang"));
    }

    /**
     * The festivals of one date.
     *
     * @param source the table
     * @param date an instant, whose date is read at the table's own offset
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the festivals; an empty list when there are none
     */
    public static List<FestivalTableEntry> readFestivalsForDate(AnyFestivalsFile source, Instant date, Language lang) {
        return FestivalsTable.readFestivalsForDate(
            requireNonNull(source, "source"), requireNonNull(date, "date"), requireNonNull(lang, "lang"));
    }

    /**
     * The first and the last Gregorian year a table covers.
     *
     * @param source the table
     * @return the two years
     */
    public static TableYearRange readEclipsesYearRange(EclipsesFile source) {
        return EclipsesTable.readEclipsesYearRange(requireNonNull(source, "source"));
    }

    /**
     * The days of a year that have eclipses.
     *
     * @param source the table
     * @param year the Gregorian year
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the days, or null for a year the table does not cover
     */
    public static List<EclipseTableDay> readEclipsesForYear(EclipsesFile source, int year, Language lang) {
        return EclipsesTable.readEclipsesForYear(requireNonNull(source, "source"), year, requireNonNull(lang, "lang"));
    }

    /**
     * The eclipses of one date, which is that of the peak.
     *
     * @param source the table
     * @param date the date as {@code YYYY-MM-DD}
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the eclipses; an empty list when there are none
     */
    public static List<EclipseTableEntry> readEclipsesForDate(EclipsesFile source, String date, Language lang) {
        return EclipsesTable.readEclipsesForDate(
            requireNonNull(source, "source"), requireNonNull(date, "date"), requireNonNull(lang, "lang"));
    }

    /**
     * The eclipses of one date, which is that of the peak.
     *
     * @param source the table
     * @param date an instant, whose date is read at the table's own offset
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the eclipses; an empty list when there are none
     */
    public static List<EclipseTableEntry> readEclipsesForDate(EclipsesFile source, Instant date, Language lang) {
        return EclipsesTable.readEclipsesForDate(
            requireNonNull(source, "source"), requireNonNull(date, "date"), requireNonNull(lang, "lang"));
    }

    /**
     * The first and the last Gregorian year a table covers.
     *
     * @param source the table
     * @return the two years
     */
    public static TableYearRange readMoonPhasesYearRange(AnyMoonPhasesFile source) {
        return MoonPhasesTable.readMoonPhasesYearRange(requireNonNull(source, "source"));
    }

    /**
     * The days of a year that have moon phases.
     *
     * @param source the table
     * @param year the Gregorian year
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the days, or null for a year the table does not cover
     */
    public static List<MoonPhaseTableDay> readMoonPhasesForYear(AnyMoonPhasesFile source, int year, Language lang) {
        return MoonPhasesTable.readMoonPhasesForYear(
            requireNonNull(source, "source"), year, requireNonNull(lang, "lang"));
    }

    /**
     * The moon phases of one date.
     *
     * @param source the table
     * @param date the date as {@code YYYY-MM-DD}
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the moon phases; an empty list when there are none
     */
    public static List<MoonPhaseTableEntry> readMoonPhasesForDate(
        AnyMoonPhasesFile source, String date, Language lang) {
        return MoonPhasesTable.readMoonPhasesForDate(
            requireNonNull(source, "source"), requireNonNull(date, "date"), requireNonNull(lang, "lang"));
    }

    /**
     * The moon phases of one date.
     *
     * @param source the table
     * @param date an instant, whose date is read at the table's own offset
     * @param lang the language of the names; where a name has no text in it, the first language it has
     * @return the moon phases; an empty list when there are none
     */
    public static List<MoonPhaseTableEntry> readMoonPhasesForDate(
        AnyMoonPhasesFile source, Instant date, Language lang) {
        return MoonPhasesTable.readMoonPhasesForDate(
            requireNonNull(source, "source"), requireNonNull(date, "date"), requireNonNull(lang, "lang"));
    }

    /**
     * The first and the last Gregorian year a table covers.
     *
     * @param source the table
     * @return the two years
     */
    public static TableYearRange readMuhurtaYearRange(MuhurtaFile source) {
        return MuhurtaTable.readMuhurtaYearRange(requireNonNull(source, "source"));
    }

    /**
     * The occasion of the rule the table was made with.
     *
     * @param source the table
     * @return the occasion
     */
    public static String readMuhurtaOccasion(MuhurtaFile source) {
        return MuhurtaTable.readMuhurtaOccasion(requireNonNull(source, "source"));
    }

    /**
     * The scored days of a year, ordered by date.
     *
     * @param source the table
     * @param year the Gregorian year
     * @return the days, or null for a year the table does not cover
     */
    public static List<MuhurtaTableDay> readMuhurtaForYear(MuhurtaFile source, int year) {
        return MuhurtaTable.readMuhurtaForYear(requireNonNull(source, "source"), year);
    }

    /**
     * The score of one date.
     *
     * @param source the table
     * @param date the date as {@code YYYY-MM-DD}
     * @return the day, or null when the table does not have it
     */
    public static MuhurtaTableDay readMuhurtaForDate(MuhurtaFile source, String date) {
        return MuhurtaTable.readMuhurtaForDate(requireNonNull(source, "source"), requireNonNull(date, "date"));
    }

    /**
     * The score of one date.
     *
     * @param source the table
     * @param date an instant, whose date is read at the table's own offset
     * @return the day, or null when the table does not have it
     */
    public static MuhurtaTableDay readMuhurtaForDate(MuhurtaFile source, Instant date) {
        return MuhurtaTable.readMuhurtaForDate(requireNonNull(source, "source"), requireNonNull(date, "date"));
    }

    /**
     * The best days of the whole table, the earlier first among equals.
     *
     * @param source the table
     * @param limit how many at most
     * @return the days, best first
     */
    public static List<MuhurtaTableDay> readBestMuhurtaDays(MuhurtaFile source, int limit) {
        return MuhurtaTable.readBestMuhurtaDays(requireNonNull(source, "source"), limit);
    }
}

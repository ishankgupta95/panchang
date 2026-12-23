package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.internal.calendar.TableFile;
import io.github.ishankgupta95.panchang.internal.json.JsonReader;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseName;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.List;
import java.util.Map;

/**
 * The Moon-phase table, as its file has it and as it is read. A {@code Map} by language has the languages in the order
 * they were asked for, and one by year has the years in rising order.
 */
public final class MoonPhaseTables {
    private MoonPhaseTables() {
    }

    /**
     * Exactly four per table, referenced by index.
     *
     * @param phase the phase this row names
     * @param name the phase's display name in each table language, a fixed string per phase such as "New Moon" or
     *     "अमावस्या"
     * @param description A line about the phase in each language; null, and no key in the file, when it has none
     */
    public record MoonPhaseDictEntry(
        MoonPhaseName phase, Map<Language, String> name, @OmittedWhenNull Map<Language, String> description) {
        private static MoonPhaseDictEntry read(JsonReader at) {
            return new MoonPhaseDictEntry(
                at.field("phase").member(MoonPhaseName.class),
                TableFile.readLocalized(at.field("name")),
                TableFile.readDescription(at));
        }
    }

    /**
     * One phase of a table, in one language.
     *
     * @param name the phase's display name in the requested language, or in the first language present when the table
     *     lacks it
     * @param phase the phase the entry records
     * @param time ISO UTC instant; the phase is global, only its local date depends on the time zone
     * @param description the phase's gloss in the requested language, or in the first language present
     */
    public record MoonPhaseTableEntry(
        String name, MoonPhaseName phase, String time, @OmittedWhenNull String description) {
    }

    /**
     * One phase as the second format stores it: a dictionary index and an instant.
     *
     * @param i Index into the dictionary
     * @param t The phase instant as epoch milliseconds
     */
    public record PackedMoonPhaseEvent(int i, long t) {
        private static PackedMoonPhaseEvent read(JsonReader at) {
            return new PackedMoonPhaseEvent(at.field("i").whole(), at.field("t").instant());
        }
    }

    /**
     * One dated row of a format 2 Moon phases table. {@code Session.buildMoonPhasesTable} emits rows sorted by date
     * and only for dates on which a phase falls.
     *
     * @param date the civil date as YYYY-MM-DD that the instant falls on at the table's fixed offset
     *     ({@code MoonPhaseTableMeta.timezoneOffsetMinutes})
     * @param phases the phase instants that fall on that date
     */
    public record PackedMoonPhaseTableDay(String date, List<PackedMoonPhaseEvent> phases) {
        private static PackedMoonPhaseTableDay read(JsonReader at) {
            return new PackedMoonPhaseTableDay(
                at.field("date").date(), at.field("phases").list(PackedMoonPhaseEvent::read));
        }
    }

    /**
     * One dated row of a Moon phases table as the Moon phase table readers of the panchang package return it.
     *
     * @param date the civil date as YYYY-MM-DD at the table's fixed offset
     * @param phases the phase instants on that date in table order. A dictionary index outside the table's dict is
     *     skipped.
     */
    public record MoonPhaseTableDay(String date, List<MoonPhaseTableEntry> phases) {
    }

    /**
     * No coordinates: lunar phases are location-independent instants.
     *
     * @param format 2 is the dictionary-encoded layout; null the first one, still read
     * @param referenceLocation the free-text label given in the build options, copied verbatim; empty when none was
     *     given
     * @param timezoneOffsetMinutes the fixed UTC offset in minutes (330 for IST) each phase instant was shifted by to
     *     pick its date key
     * @param languages the languages every name and description carries, in the order the build options gave them; en
     *     then hi when they gave none
     * @param startYear the first year the table covers, inclusive
     * @param endYear the last year the table covers, inclusive
     * @param generatedAt the text given in the build options; empty when none was
     * @param note the free-text note given in the build options, or, when {@code note} was null, the builder's
     *     default text explaining that phases are worldwide instants dated in the table's offset
     */
    public record MoonPhaseTableMeta(
        @OmittedWhenNull Integer format,
        String referenceLocation,
        int timezoneOffsetMinutes,
        List<Language> languages,
        int startYear,
        int endYear,
        String generatedAt,
        String note) {
        private static MoonPhaseTableMeta read(JsonReader at) {
            return new MoonPhaseTableMeta(
                TableFile.readFormat(at),
                at.field("referenceLocation").text(),
                at.field("timezoneOffsetMinutes").whole(),
                TableFile.readLanguages(at),
                at.field("startYear").whole(),
                at.field("endYear").whole(),
                at.field("generatedAt").text(),
                at.field("note").text());
        }
    }

    /** A table of either format. One with a dictionary is of the second. */
    public sealed interface AnyMoonPhasesFile permits MoonPhasesFile, MoonPhasesFileV1 {
        /** {@return what the table was built for} */
        MoonPhaseTableMeta meta();

        /** {@return the text of the file: JSON with an indent of two spaces, and a new line at the end} */
        default String toJson() {
            return TableFile.toFile(this);
        }

        /**
         * Reads the text of a file. What is not such a table gives {@code INVALID_INPUT}, which names the place; keys
         * that are not known are passed over.
         *
         * @param text the text of the file
         * @return the table
         */
        static AnyMoonPhasesFile fromJson(String text) {
            JsonReader file = JsonReader.of(text);
            MoonPhaseTableMeta meta = MoonPhaseTableMeta.read(file.field("_meta"));
            JsonReader dict = file.optional("_dict");
            if (dict != null && dict.isList()) {
                return new MoonPhasesFile(
                    meta, dict.list(MoonPhaseDictEntry::read),
                    TableFile.readYears(file, PackedMoonPhaseTableDay::read));
            }
            return new MoonPhasesFileV1(meta, TableFile.readYears(file, RawMoonPhaseTableDay::read));
        }
    }

    /**
     * A moon phases table of the second format: the four phases in a dictionary, and days that index it. It is what
     * {@code Session.buildMoonPhasesTable} returns.
     *
     * @param meta what the table was built for; {@code _meta} in the file
     * @param dict the phase dictionary that {@code PackedMoonPhaseEvent.i} indexes
     * @param years the days with a phase, by year, in date order
     */
    public record MoonPhasesFile(
        @JsonName("_meta") MoonPhaseTableMeta meta,
        @JsonName("_dict") List<MoonPhaseDictEntry> dict,
        Map<Integer, List<PackedMoonPhaseTableDay>> years) implements AnyMoonPhasesFile {
    }

    /**
     * An entry of a table of the first format.
     *
     * @param name the phase's name in each language
     * @param phase the phase the entry records
     * @param time the phase instant as an ISO 8601 UTC string, passed through unchanged by the reader
     * @param description null, and no key in the file, when the phase has none
     */
    public record MoonPhaseTableEntryRaw(
        Map<Language, String> name,
        MoonPhaseName phase,
        String time,
        @OmittedWhenNull Map<Language, String> description) {
        private static MoonPhaseTableEntryRaw read(JsonReader at) {
            return new MoonPhaseTableEntryRaw(
                TableFile.readLocalized(at.field("name")),
                at.field("phase").member(MoonPhaseName.class),
                at.field("time").text(),
                TableFile.readDescription(at));
        }
    }

    /**
     * One dated row of a v1 (4.x) Moon phases table, with its entries stored inline rather than as packed events.
     *
     * @param date the civil date as YYYY-MM-DD at the table's fixed offset
     * @param phases the day's entries in file order
     */
    public record RawMoonPhaseTableDay(String date, List<MoonPhaseTableEntryRaw> phases) {
        private static RawMoonPhaseTableDay read(JsonReader at) {
            return new RawMoonPhaseTableDay(
                at.field("date").date(), at.field("phases").list(MoonPhaseTableEntryRaw::read));
        }
    }

    /**
     * A table of the first format, every text in its place. No builder makes one any longer.
     *
     * @param meta what the table was built for; {@code _meta} in the file
     * @param years the days with a phase, by year
     */
    public record MoonPhasesFileV1(
        @JsonName("_meta") MoonPhaseTableMeta meta,
        Map<Integer, List<RawMoonPhaseTableDay>> years) implements AnyMoonPhasesFile {
    }
}

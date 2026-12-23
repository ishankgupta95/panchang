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

    /** Exactly four per table, referenced by index. */
    public record MoonPhaseDictEntry(
        MoonPhaseName phase, Map<Language, String> name, @OmittedWhenNull Map<Language, String> description) {
        private static MoonPhaseDictEntry read(JsonReader at) {
            return new MoonPhaseDictEntry(
                at.field("phase").member(MoonPhaseName.class),
                TableFile.readLocalized(at.field("name")),
                TableFile.readDescription(at));
        }
    }

    /** @param time ISO UTC instant; the phase is global, only its local date depends on the time zone */
    public record MoonPhaseTableEntry(
        String name, MoonPhaseName phase, String time, @OmittedWhenNull String description) {
    }

    /**
     * @param i Index into the dictionary
     * @param t The phase instant as epoch milliseconds
     */
    public record PackedMoonPhaseEvent(int i, long t) {
        private static PackedMoonPhaseEvent read(JsonReader at) {
            return new PackedMoonPhaseEvent(at.field("i").whole(), at.field("t").instant());
        }
    }

    public record PackedMoonPhaseTableDay(String date, List<PackedMoonPhaseEvent> phases) {
        private static PackedMoonPhaseTableDay read(JsonReader at) {
            return new PackedMoonPhaseTableDay(
                at.field("date").date(), at.field("phases").list(PackedMoonPhaseEvent::read));
        }
    }

    public record MoonPhaseTableDay(String date, List<MoonPhaseTableEntry> phases) {
    }

    /**
     * No coordinates: lunar phases are location-independent instants.
     *
     * @param format 2 is the dictionary-encoded layout; null the first one, still read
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
        MoonPhaseTableMeta meta();

        /** The text of the file: JSON with an indent of two spaces, and a new line at the end. */
        default String toJson() {
            return TableFile.toFile(this);
        }

        /**
         * Reads the text of a file. What is not such a table gives {@code INVALID_INPUT}, which names the place; keys
         * that are not known are passed over.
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

    public record MoonPhasesFile(
        @JsonName("_meta") MoonPhaseTableMeta meta,
        @JsonName("_dict") List<MoonPhaseDictEntry> dict,
        Map<Integer, List<PackedMoonPhaseTableDay>> years) implements AnyMoonPhasesFile {
    }

    /** An entry of a table of the first format. */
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

    public record RawMoonPhaseTableDay(String date, List<MoonPhaseTableEntryRaw> phases) {
        private static RawMoonPhaseTableDay read(JsonReader at) {
            return new RawMoonPhaseTableDay(
                at.field("date").date(), at.field("phases").list(MoonPhaseTableEntryRaw::read));
        }
    }

    /** A table of the first format, every text in its place. No builder makes one any longer. */
    public record MoonPhasesFileV1(
        @JsonName("_meta") MoonPhaseTableMeta meta,
        Map<Integer, List<RawMoonPhaseTableDay>> years) implements AnyMoonPhasesFile {
    }
}

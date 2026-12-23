package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.internal.calendar.TableFile;
import io.github.ishankgupta95.panchang.internal.json.JsonReader;
import io.github.ishankgupta95.panchang.types.Elements.FestivalType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.List;
import java.util.Map;

/**
 * The festival table, as its file has it and as it is read. A {@code Map} by language has the languages in the order
 * they were asked for, and one by year has the years in rising order.
 */
public final class FestivalTables {
    private FestivalTables() {
    }

    /** Deduplicated across the whole table. */
    public record FestivalDictEntry(
        String key,
        FestivalType type,
        Map<Language, String> name,
        @OmittedWhenNull Map<Language, String> description) {
        private static FestivalDictEntry read(JsonReader at) {
            return new FestivalDictEntry(
                at.field("key").text(),
                at.field("type").member(FestivalType.class),
                TableFile.readLocalized(at.field("name")),
                TableFile.readDescription(at));
        }
    }

    /** @param key Empty in a table of the first format, which has none */
    public record FestivalTableEntry(
        String key, String name, FestivalType type, @OmittedWhenNull String description) {
    }

    /** @param date ISO {@code YYYY-MM-DD} in the table's reference time zone */
    public record FestivalTableDay(String date, List<FestivalTableEntry> festivals) {
    }

    /** A day as it sits in the emitted JSON: indices into the dictionary. */
    public record PackedFestivalTableDay(String date, List<Integer> festivals) {
        private static PackedFestivalTableDay read(JsonReader at) {
            return new PackedFestivalTableDay(
                at.field("date").date(), at.field("festivals").list(JsonReader::whole));
        }
    }

    /** @param format 2 is the dictionary-encoded layout; null the first one, still read */
    public record FestivalTableMeta(
        @OmittedWhenNull Integer format,
        String referenceLocation,
        double latitude,
        double longitude,
        int timezoneOffsetMinutes,
        String ayanamsa,
        String masaSystem,
        String region,
        List<Language> languages,
        int startYear,
        int endYear,
        String generatedAt,
        String note) {
        private static FestivalTableMeta read(JsonReader at) {
            return new FestivalTableMeta(
                TableFile.readFormat(at),
                at.field("referenceLocation").text(),
                at.field("latitude").number(),
                at.field("longitude").number(),
                at.field("timezoneOffsetMinutes").whole(),
                at.field("ayanamsa").text(),
                at.field("masaSystem").text(),
                at.field("region").text(),
                TableFile.readLanguages(at),
                at.field("startYear").whole(),
                at.field("endYear").whole(),
                at.field("generatedAt").text(),
                at.field("note").text());
        }
    }

    /** A table of either format. One with a dictionary is of the second. */
    public sealed interface AnyFestivalsFile permits FestivalsFile, FestivalsFileV1 {
        FestivalTableMeta meta();

        /** The text of the file: JSON with an indent of two spaces, and a new line at the end. */
        default String toJson() {
            return TableFile.toFile(this);
        }

        /**
         * Reads the text of a file. What is not such a table gives {@code INVALID_INPUT}, which names the place; keys
         * that are not known are passed over.
         */
        static AnyFestivalsFile fromJson(String text) {
            JsonReader file = JsonReader.of(text);
            FestivalTableMeta meta = FestivalTableMeta.read(file.field("_meta"));
            JsonReader dict = file.optional("_dict");
            if (dict != null && dict.isList()) {
                return new FestivalsFile(
                    meta, dict.list(FestivalDictEntry::read), TableFile.readYears(file, PackedFestivalTableDay::read));
            }
            return new FestivalsFileV1(meta, TableFile.readYears(file, RawFestivalTableDay::read));
        }
    }

    public record FestivalsFile(
        @JsonName("_meta") FestivalTableMeta meta,
        @JsonName("_dict") List<FestivalDictEntry> dict,
        Map<Integer, List<PackedFestivalTableDay>> years) implements AnyFestivalsFile {
    }

    /** An entry of a table of the first format. */
    public record FestivalTableEntryRaw(
        Map<Language, String> name, FestivalType type, @OmittedWhenNull Map<Language, String> description) {
        private static FestivalTableEntryRaw read(JsonReader at) {
            return new FestivalTableEntryRaw(
                TableFile.readLocalized(at.field("name")),
                at.field("type").member(FestivalType.class),
                TableFile.readDescription(at));
        }
    }

    public record RawFestivalTableDay(String date, List<FestivalTableEntryRaw> festivals) {
        private static RawFestivalTableDay read(JsonReader at) {
            return new RawFestivalTableDay(
                at.field("date").date(), at.field("festivals").list(FestivalTableEntryRaw::read));
        }
    }

    /** A table of the first format, every text in its place. No builder makes one any longer. */
    public record FestivalsFileV1(
        @JsonName("_meta") FestivalTableMeta meta,
        Map<Integer, List<RawFestivalTableDay>> years) implements AnyFestivalsFile {
    }
}

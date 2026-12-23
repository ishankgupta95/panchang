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

    /**
     * Deduplicated across the whole table.
     *
     * @param key the festival's stable identifier, copied from {@code FestivalInfo.key}
     * @param type the kind of the festival
     * @param name the festival's name in each language the table was built for
     * @param description null, and no key in the file, when the festival has none
     */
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

    /**
     * One festival of a table, in one language.
     *
     * @param key empty in a table of the first format, which has none
     * @param name the festival's name in the requested language, or in the first language present when the table
     *     lacks it
     * @param type the kind of the festival
     * @param description the entry's description in the requested language, or in the first language present
     */
    public record FestivalTableEntry(
        String key, String name, FestivalType type, @OmittedWhenNull String description) {
    }

    /**
     * One local date of a festivals table, with its festivals in one language.
     *
     * @param date ISO {@code YYYY-MM-DD} in the table's reference time zone
     * @param festivals the day's entries in table order. A dictionary index outside the table's dict is skipped.
     */
    public record FestivalTableDay(String date, List<FestivalTableEntry> festivals) {
    }

    /**
     * A day as it sits in the emitted JSON: indices into the dictionary.
     *
     * @param date the civil date as YYYY-MM-DD at the table's fixed offset
     *     ({@code FestivalTableMeta.timezoneOffsetMinutes})
     * @param festivals holds 0-based indices into {@code FestivalsFile.dict}, in the order the day's festivals were
     *     emitted
     */
    public record PackedFestivalTableDay(String date, List<Integer> festivals) {
        private static PackedFestivalTableDay read(JsonReader at) {
            return new PackedFestivalTableDay(
                at.field("date").date(), at.field("festivals").list(JsonReader::whole));
        }
    }

    /**
     * What a festivals table was built for: the place, the offset, the region and the years it is right for.
     *
     * @param format 2 is the dictionary-encoded layout; null the first one, still read
     * @param referenceLocation the free-text place name given in the build options, copied verbatim; empty when none
     *     was given
     * @param latitude the build location's latitude in degrees, north positive, within -90 to 90
     * @param longitude the build location's longitude in degrees, east positive, within -180 to 180
     * @param timezoneOffsetMinutes the fixed UTC offset in minutes (330 for IST) that every date key in the table was
     *     computed in
     * @param ayanamsa the text of the ayanamsa the festivals were computed with
     * @param masaSystem the text of the month system the festivals were computed with
     * @param region the text of the region the table was built for
     * @param languages the languages every name and description carries, in the order the build options gave them; en
     *     then hi when they gave none
     * @param startYear the first Gregorian year present in years, inclusive
     * @param endYear the last Gregorian year present in years, inclusive
     * @param generatedAt the text given in the build options; empty when none was
     * @param note the free-text note given in the build options, or, when {@code note} was null, the builder's
     *     default text saying eclipses are excluded
     */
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
        /** {@return what the table was built for} */
        FestivalTableMeta meta();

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

    /**
     * A festivals table of the second format: every festival once in a dictionary, and days that index it. It is what
     * {@code Session.buildFestivalsTable} returns.
     *
     * @param meta what the table was built for; {@code _meta} in the file
     * @param dict the festivals that the days index; {@code _dict} in the file
     * @param years the days with a festival, by year, in date order. A year without one is there and empty.
     */
    public record FestivalsFile(
        @JsonName("_meta") FestivalTableMeta meta,
        @JsonName("_dict") List<FestivalDictEntry> dict,
        Map<Integer, List<PackedFestivalTableDay>> years) implements AnyFestivalsFile {
    }

    /**
     * An entry of a table of the first format.
     *
     * @param name the festival's name in each language
     * @param type the kind of the festival
     * @param description null, and no key in the file, when the festival has none
     */
    public record FestivalTableEntryRaw(
        Map<Language, String> name, FestivalType type, @OmittedWhenNull Map<Language, String> description) {
        private static FestivalTableEntryRaw read(JsonReader at) {
            return new FestivalTableEntryRaw(
                TableFile.readLocalized(at.field("name")),
                at.field("type").member(FestivalType.class),
                TableFile.readDescription(at));
        }
    }

    /**
     * One dated row of a v1 (4.x) festivals table, with its entries stored inline rather than as dictionary indices.
     *
     * @param date the civil date as YYYY-MM-DD at the table's fixed offset
     * @param festivals the day's entries in file order
     */
    public record RawFestivalTableDay(String date, List<FestivalTableEntryRaw> festivals) {
        private static RawFestivalTableDay read(JsonReader at) {
            return new RawFestivalTableDay(
                at.field("date").date(), at.field("festivals").list(FestivalTableEntryRaw::read));
        }
    }

    /**
     * A table of the first format, every text in its place. No builder makes one any longer.
     *
     * @param meta what the table was built for; {@code _meta} in the file
     * @param years the days with a festival, by year
     */
    public record FestivalsFileV1(
        @JsonName("_meta") FestivalTableMeta meta,
        Map<Integer, List<RawFestivalTableDay>> years) implements AnyFestivalsFile {
    }
}

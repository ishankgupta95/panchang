package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.internal.calendar.TableFile;
import io.github.ishankgupta95.panchang.internal.json.JsonReader;
import io.github.ishankgupta95.panchang.types.Elements.EclipseKind;
import io.github.ishankgupta95.panchang.types.Elements.EclipseSubtype;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.List;
import java.util.Map;

/**
 * The eclipse table, as its file has it and as it is read. A {@code Map} by language has the languages in the order
 * they were asked for, and one by year has the years in rising order.
 */
public final class EclipseTables {
    private EclipseTables() {
    }

    /**
     * Sutak kāla: emitted only for eclipses visible from the location.
     *
     * @param start ISO UTC: 12h before first contact for solar, 9h for lunar
     * @param end ISO UTC: coincides with the eclipse's end (moksha)
     */
    public record EclipseSutak(String start, String end) {
    }

    /**
     * One eclipse as it sits in the JSON, every locale present. The order is that of the object the builder makes, not
     * that of the TypeScript's interface.
     *
     * @param start ISO UTC: first contact (penumbral for lunar, partial begin for solar)
     * @param obscuration Fraction of the disc's <b>area</b> covered at peak, [0, 1]; umbral for lunar
     * @param magnitude The <i>diameter</i> fraction catalogues publish: &gt;1 total, &lt;0 penumbral lunar
     * @param visibleFromLocation Above the horizon during at least one phase
     */
    public record EclipseTableEntryRaw(
        Map<Language, String> name,
        EclipseKind kind,
        EclipseSubtype subtype,
        String start,
        String peak,
        String end,
        double obscuration,
        double magnitude,
        boolean visibleFromLocation,
        boolean visibleAtPeak,
        @OmittedWhenNull Map<Language, String> description,
        @OmittedWhenNull EclipseSutak sutak) {
        private static EclipseTableEntryRaw read(JsonReader at) {
            JsonReader sutak = at.optional("sutak");
            return new EclipseTableEntryRaw(
                TableFile.readLocalized(at.field("name")),
                at.field("kind").member(EclipseKind.class),
                at.field("subtype").member(EclipseSubtype.class),
                at.field("start").text(),
                at.field("peak").text(),
                at.field("end").text(),
                at.field("obscuration").number(),
                at.field("magnitude").number(),
                at.field("visibleFromLocation").bool(),
                at.field("visibleAtPeak").bool(),
                TableFile.readDescription(at),
                sutak == null ? null : new EclipseSutak(sutak.field("start").text(), sutak.field("end").text()));
        }
    }

    /** An {@link EclipseTableEntryRaw} in one language. */
    public record EclipseTableEntry(
        String name,
        EclipseKind kind,
        EclipseSubtype subtype,
        String start,
        String peak,
        String end,
        double obscuration,
        double magnitude,
        boolean visibleFromLocation,
        boolean visibleAtPeak,
        @OmittedWhenNull EclipseSutak sutak,
        @OmittedWhenNull String description) {
    }

    public record RawEclipseTableDay(String date, List<EclipseTableEntryRaw> eclipses) {
        private static RawEclipseTableDay read(JsonReader at) {
            return new RawEclipseTableDay(
                at.field("date").date(), at.field("eclipses").list(EclipseTableEntryRaw::read));
        }
    }

    /** @param date ISO {@code YYYY-MM-DD}, in the table's reference time zone */
    public record EclipseTableDay(String date, List<EclipseTableEntry> eclipses) {
    }

    public record EclipseTableMeta(
        String referenceLocation,
        double latitude,
        double longitude,
        int timezoneOffsetMinutes,
        boolean visibleOnly,
        List<Language> languages,
        int startYear,
        int endYear,
        String generatedAt,
        String note) {
        private static EclipseTableMeta read(JsonReader at) {
            return new EclipseTableMeta(
                at.field("referenceLocation").text(),
                at.field("latitude").number(),
                at.field("longitude").number(),
                at.field("timezoneOffsetMinutes").whole(),
                at.field("visibleOnly").bool(),
                TableFile.readLanguages(at),
                at.field("startYear").whole(),
                at.field("endYear").whole(),
                at.field("generatedAt").text(),
                at.field("note").text());
        }
    }

    public record EclipsesFile(
        @JsonName("_meta") EclipseTableMeta meta,
        Map<Integer, List<RawEclipseTableDay>> years) {
        /** The text of the file: JSON with an indent of two spaces, and a new line at the end. */
        public String toJson() {
            return TableFile.toFile(this);
        }

        /**
         * Reads the text of a file. What is not such a table gives {@code INVALID_INPUT}, which names the place; keys
         * that are not known are passed over.
         */
        public static EclipsesFile fromJson(String text) {
            JsonReader file = JsonReader.of(text);
            return new EclipsesFile(
                EclipseTableMeta.read(file.field("_meta")), TableFile.readYears(file, RawEclipseTableDay::read));
        }
    }
}

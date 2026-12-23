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
     * @param name such as "Partial Solar Eclipse", in each language of the table
     * @param kind solar or lunar
     * @param subtype the depth: as seen locally for solar, worldwide for lunar
     * @param start ISO UTC: first contact (penumbral for lunar, partial begin for solar)
     * @param peak the instant of greatest eclipse; its local date at the table offset is the day the entry is filed
     *     under
     * @param end last contact: partial end at the location for solar, penumbral end for lunar
     * @param obscuration Fraction of the disc's <b>area</b> covered at peak, [0, 1]; umbral for lunar
     * @param magnitude The <i>diameter</i> fraction catalogues publish: &gt;1 total, &lt;0 penumbral lunar
     * @param visibleFromLocation Above the horizon during at least one phase
     * @param visibleAtPeak true when the eclipsed body is above the horizon at {@code peak}
     * @param description A line per language with the obscuration in percent, or that there is no sutak; null when a
     *     file has none
     * @param sutak the sutak window. Only an eclipse that is visible from the place and not penumbral has one.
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

    /**
     * An {@link EclipseTableEntryRaw} in one language.
     *
     * @param name {@code EclipseTableEntryRaw.name} in the requested language, or in the first language present when
     *     the table lacks it
     * @param kind solar or lunar
     * @param subtype the depth: as seen locally for solar, worldwide for lunar
     * @param start first contact, copied from {@code EclipseTableEntryRaw.start}
     * @param peak the instant of greatest eclipse
     * @param end last contact, copied from {@code EclipseTableEntryRaw.end}
     * @param obscuration the fraction of the disc area covered at {@code peak}, 0 to 1
     * @param magnitude the catalogue diameter fraction at the peak
     * @param visibleFromLocation true when the eclipsed body is above the horizon at the reference location during
     *     some phase
     * @param visibleAtPeak true when the eclipsed body is above the horizon at {@code peak}
     * @param sutak the sutak window, null when the entry has none
     * @param description the entry's description in the requested language, or in the first language present
     */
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

    /**
     * One local date of an eclipses table with its entries.
     *
     * @param date the local calendar date, YYYY-MM-DD, at the table's {@code timezoneOffsetMinutes}
     * @param eclipses holds at least one entry, ascending by peak
     */
    public record RawEclipseTableDay(String date, List<EclipseTableEntryRaw> eclipses) {
        private static RawEclipseTableDay read(JsonReader at) {
            return new RawEclipseTableDay(
                at.field("date").date(), at.field("eclipses").list(EclipseTableEntryRaw::read));
        }
    }

    /**
     * One local date of an eclipses table, with its entries in one language.
     *
     * @param date ISO {@code YYYY-MM-DD}, in the table's reference time zone
     * @param eclipses the date's entries in table order
     */
    public record EclipseTableDay(String date, List<EclipseTableEntry> eclipses) {
    }

    /**
     * The _meta block of an {@code EclipsesFile}: the options the table was built with, after defaults were applied.
     *
     * @param referenceLocation the label given in the build options, verbatim
     * @param latitude the reference location's latitude, degrees north
     * @param longitude the reference location's longitude, degrees east
     * @param timezoneOffsetMinutes the fixed offset, minutes east of UTC, that the date keys are written in
     * @param visibleOnly the resolved option: true when null was given
     * @param languages the resolved list in emission order; {@code Language.EN} then {@code Language.HI} when none
     *     was given
     * @param startYear the first year the table covers, inclusive
     * @param endYear the last year the table covers, inclusive
     * @param generatedAt the text given in the build options; empty when none was
     * @param note the explanatory note: the caller's, or the default text describing the visibility and sutak rules
     */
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

    /**
     * An eclipses table: what {@code Session.buildEclipsesTable} returns, and the shape of its file.
     *
     * @param meta what the table was built for; {@code _meta} in the file
     * @param years the days with an eclipse, by year, ascending by date. A year without one is there and empty.
     */
    public record EclipsesFile(
        @JsonName("_meta") EclipseTableMeta meta,
        Map<Integer, List<RawEclipseTableDay>> years) {
        /** {@return the text of the file: JSON with an indent of two spaces, and a new line at the end} */
        public String toJson() {
            return TableFile.toFile(this);
        }

        /**
         * Reads the text of a file. What is not such a table gives {@code INVALID_INPUT}, which names the place; keys
         * that are not known are passed over.
         *
         * @param text the text of the file
         * @return the table
         */
        public static EclipsesFile fromJson(String text) {
            JsonReader file = JsonReader.of(text);
            return new EclipsesFile(
                EclipseTableMeta.read(file.field("_meta")), TableFile.readYears(file, RawEclipseTableDay::read));
        }
    }
}

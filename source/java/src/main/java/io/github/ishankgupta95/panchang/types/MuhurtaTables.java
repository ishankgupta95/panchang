package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.internal.calendar.TableFile;
import io.github.ishankgupta95.panchang.internal.json.JsonReader;
import java.util.List;
import java.util.Map;

/** The muhurta table, as its file has it and as it is read. The {@code Map} by year has the years in rising order. */
public final class MuhurtaTables {
    private MuhurtaTables() {
    }

    public enum MuhurtaAxis implements StringEnum {
        TITHI("tithi"),
        NAKSHATRA("nakshatra"),
        VARA("vara"),
        KARANA("karana"),
        YOGA("yoga"),
        SPECIAL_YOGA("specialYoga"),
        VARA_TITHI_YOGA("varaTithiYoga"),
        /** The day was zeroed. */
        EXCLUSION("exclusion");

        private final String value;

        MuhurtaAxis(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * The localizable form of {@code MuhurtaScore.reasons}.
     *
     * @param delta Points contributed; 0 for a hard exclusion
     */
    public record MuhurtaFactor(String code, MuhurtaAxis axis, @OmittedWhenNull Integer index, int delta) {
        private static MuhurtaFactor read(JsonReader at) {
            JsonReader index = at.optional("index");
            return new MuhurtaFactor(
                at.field("code").text(),
                at.field("axis").member(MuhurtaAxis.class),
                index == null ? null : index.whole(),
                at.field("delta").whole());
        }
    }

    /**
     * @param date ISO {@code YYYY-MM-DD} in the table's reference time zone
     * @param score 0..100
     */
    public record MuhurtaTableDay(String date, int score, boolean passes, List<MuhurtaFactor> factors) {
    }

    /**
     * A scored day as it sits in the emitted JSON: factors interned, keys terse.
     *
     * @param s Score, 0..100
     * @param p 1 = passes, else 0
     * @param f Indices into the dictionary
     */
    public record PackedMuhurtaTableDay(String date, int s, int p, List<Integer> f) {
        private static PackedMuhurtaTableDay read(JsonReader at) {
            JsonReader passes = at.field("p");
            int p = passes.whole();
            if (p != 0 && p != 1) {
                throw passes.fail("0 or 1");
            }
            return new PackedMuhurtaTableDay(
                at.field("date").date(), at.field("s").whole(), p, at.field("f").list(JsonReader::whole));
        }
    }

    /**
     * @param format Always 2
     * @param includeFailures When false, only days that pass the rule are stored
     * @param occasionName The builder adds it last, wherever the TypeScript's interface has it
     */
    public record MuhurtaTableMeta(
        int format,
        String occasion,
        String referenceLocation,
        double latitude,
        double longitude,
        int timezoneOffsetMinutes,
        String ayanamsa,
        String masaSystem,
        int startYear,
        int endYear,
        boolean includeFailures,
        String generatedAt,
        String note,
        @OmittedWhenNull String occasionName) {
        private static MuhurtaTableMeta read(JsonReader at) {
            JsonReader name = at.optional("occasionName");
            String occasionName = name == null ? null : name.text();
            at.field("format");
            return new MuhurtaTableMeta(
                TableFile.readFormat(at),
                at.field("occasion").text(),
                at.field("referenceLocation").text(),
                at.field("latitude").number(),
                at.field("longitude").number(),
                at.field("timezoneOffsetMinutes").whole(),
                at.field("ayanamsa").text(),
                at.field("masaSystem").text(),
                at.field("startYear").whole(),
                at.field("endYear").whole(),
                at.field("includeFailures").bool(),
                at.field("generatedAt").text(),
                at.field("note").text(),
                occasionName);
        }
    }

    public record MuhurtaFile(
        @JsonName("_meta") MuhurtaTableMeta meta,
        @JsonName("_dict") List<MuhurtaFactor> dict,
        Map<Integer, List<PackedMuhurtaTableDay>> years) {
        /** The text of the file: JSON with an indent of two spaces, and a new line at the end. */
        public String toJson() {
            return TableFile.toFile(this);
        }

        /**
         * Reads the text of a file. What is not such a table gives {@code INVALID_INPUT}, which names the place; keys
         * that are not known are passed over.
         */
        public static MuhurtaFile fromJson(String text) {
            JsonReader file = JsonReader.of(text);
            return new MuhurtaFile(
                MuhurtaTableMeta.read(file.field("_meta")),
                file.field("_dict").list(MuhurtaFactor::read),
                TableFile.readYears(file, PackedMuhurtaTableDay::read));
        }
    }
}

package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.internal.calendar.TableFile;
import io.github.ishankgupta95.panchang.internal.json.JsonReader;
import java.util.List;
import java.util.Map;

/** The muhurta table, as its file has it and as it is read. The {@code Map} by year has the years in rising order. */
public final class MuhurtaTables {
    private MuhurtaTables() {
    }

    /** What a factor of a muhurta score looks at. */
    public enum MuhurtaAxis implements StringEnum {
        /** A tithi list match; the factor carries the tithi index. */
        TITHI("tithi"),
        /** A nakshatra list match; the factor carries the index. */
        NAKSHATRA("nakshatra"),
        /** A vara list match; the factor carries the vara index. */
        VARA("vara"),
        /** Carries only the Bhadra penalty (code bhadra, delta -15). */
        KARANA("karana"),
        /** A yoga list match; the factor carries the yoga index. */
        YOGA("yoga"),
        /**
         * A day-level special yoga: +5 for Amrit Siddhi, Sarvartha Siddhi, Ravi Pushya or Guru Pushya, -10 for
         * Jwalamukhi.
         */
        SPECIAL_YOGA("specialYoga"),
        /** A vara and tithi combination yoga, code vara_tithi_ followed by the {@code VaraTithiYogaType}. */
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
     * @param code the factor: auspicious_ or inauspicious_ plus tithi, nakshatra, vara or yoga; vara_tithi_ plus the
     *     yoga type; bhadra; a special yoga type; or an exclusion code
     * @param axis what the factor looks at
     * @param index the index of the tithi, nakshatra, vara or yoga that matched; null, and no key in JSON, for every
     *     other axis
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
     * One scored day of a {@code MuhurtaFile} as the muhurta table readers of the panchang package return it: a
     * {@code PackedMuhurtaTableDay} with its factor indices resolved against the file's dict.
     *
     * @param date ISO {@code YYYY-MM-DD} in the table's reference time zone
     * @param score 0..100
     * @param passes true when the packed p flag is 1
     * @param factors every input to the score, in the order applied
     */
    public record MuhurtaTableDay(String date, int score, boolean passes, List<MuhurtaFactor> factors) {
    }

    /**
     * A scored day as it sits in the emitted JSON: factors interned, keys terse.
     *
     * @param date the local calendar date, YYYY-MM-DD, at the table's {@code timezoneOffsetMinutes}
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
     * Describes how a {@code MuhurtaFile} was built.
     *
     * @param format Always 2
     * @param occasion the rule's {@code occasion}
     * @param referenceLocation the label given at build time, empty if none
     * @param latitude the scored location's latitude in degrees
     * @param longitude the scored location's longitude in degrees
     * @param timezoneOffsetMinutes minutes east of UTC that every date and year boundary goes by
     * @param ayanamsa the {@code AyanamsaType} used, after the {@code AyanamsaType.LAHIRI} default
     * @param masaSystem the {@code MasaSystem} used, after the {@code MasaSystem.PURNIMANTA} default
     * @param startYear the first year stored, inclusive
     * @param endYear the last year stored, inclusive
     * @param includeFailures When false, only days that pass the rule are stored
     * @param generatedAt the text given in the build options; empty when none was
     * @param note the caller's note, or the library's standard text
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

    /**
     * A muhurta table for one rule at one place: what {@code Session.buildMuhurtaTable} returns, and the shape of its
     * file.
     *
     * @param meta what the table was built for; {@code _meta} in the file
     * @param dict the factors that the days index; {@code _dict} in the file
     * @param years maps each calendar year as a decimal string (2026) to its days in ascending date order
     */
    public record MuhurtaFile(
        @JsonName("_meta") MuhurtaTableMeta meta,
        @JsonName("_dict") List<MuhurtaFactor> dict,
        Map<Integer, List<PackedMuhurtaTableDay>> years) {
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
        public static MuhurtaFile fromJson(String text) {
            JsonReader file = JsonReader.of(text);
            return new MuhurtaFile(
                MuhurtaTableMeta.read(file.field("_meta")),
                file.field("_dict").list(MuhurtaFactor::read),
                TableFile.readYears(file, PackedMuhurtaTableDay::read));
        }
    }
}

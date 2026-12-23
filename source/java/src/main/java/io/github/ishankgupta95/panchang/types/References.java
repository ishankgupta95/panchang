package io.github.ishankgupta95.panchang.types;

/** Where a result is for, when a caller has no location of its own. */
public final class References {
    private References() {
    }

    /** Which of the three reference frames a result was computed in. */
    public enum PanchangReference implements StringEnum {
        /** Ujjain, 23.1765 N 75.7885 E. */
        TRADITIONAL("traditional"),
        /** The Central Station, 23.1833 N 82.5 E, on the meridian that defines IST. */
        MODERN("modern"),
        /** A location the caller supplied; only in a result. */
        PRACTICAL("practical");

        private final String value;

        PanchangReference(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** The reference points a caller can ask for when it has no location of its own. */
    public enum ReferenceMode implements StringEnum {
        /** Ujjain, 23.1765 N 75.7885 E. */
        TRADITIONAL("traditional"),
        /** The Central Station, 23.1833 N 82.5 E, on the meridian that defines IST. */
        MODERN("modern");

        private final String value;

        ReferenceMode(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * A location, and which of the three frames it came from.
     *
     * @param location the coordinates to go by
     * @param reference which reference point they are
     */
    public record ResolvedLocation(GeoLocation location, PanchangReference reference) {
    }
}

package io.github.ishankgupta95.panchang.types;

/** Where a result is for, when a caller has no location of its own. */
public final class References {
    private References() {
    }

    /** Which of the three reference frames a result was computed in. */
    public enum PanchangReference implements StringEnum {
        TRADITIONAL("traditional"),
        MODERN("modern"),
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
        TRADITIONAL("traditional"),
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

    /** A location, and which of the three frames it came from. */
    public record ResolvedLocation(GeoLocation location, PanchangReference reference) {
    }
}

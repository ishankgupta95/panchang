package io.github.ishankgupta95.panchang.types;

/** Input that fails validation, or a numerical search that cannot converge. */
public class PanchangException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** What went wrong. */
    private final PanchangErrorCode code;

    /**
     * With a message for a person and a code for a program.
     *
     * @param message what went wrong
     * @param code what to tell errors apart by
     */
    public PanchangException(String message, PanchangErrorCode code) {
        super(message);
        this.code = code;
    }

    /** {@return what to tell errors apart by} */
    public PanchangErrorCode code() {
        return code;
    }

    /** Error codes the library gives. The text of an error is not part of the semver contract. */
    public enum PanchangErrorCode implements StringEnum {
        /** Not a number from -90 to 90. */
        INVALID_LATITUDE("INVALID_LATITUDE"),
        /** Not a number from -180 to 180. */
        INVALID_LONGITUDE("INVALID_LONGITUDE"),
        /** Not a height an observer can have. */
        INVALID_ELEVATION("INVALID_ELEVATION"),
        /** Outside the years 1900 to 2100, or no instant at all. */
        INVALID_DATE("INVALID_DATE"),
        /** Not a time zone, or an offset further out than there are. */
        INVALID_TIMEZONE("INVALID_TIMEZONE"),
        /** Not an ayanamsa. */
        INVALID_AYANAMSA("INVALID_AYANAMSA"),
        /** Also where the TypeScript throws a {@code RangeError}, which has no code there. */
        INVALID_INPUT("INVALID_INPUT"),
        /** The offset of a time zone could not be found. */
        TIMEZONE_RESOLUTION_FAILED("TIMEZONE_RESOLUTION_FAILED"),
        /** The Sun does not rise there on that day, and the question needs it. */
        NO_SUNRISE("NO_SUNRISE"),
        /** The Sun does not set there on that day, and the question needs it. */
        NO_SUNSET("NO_SUNSET"),
        /** A search did not come to an end. */
        SEARCH_DIVERGED("SEARCH_DIVERGED"),
        /** Placidus houses do not exist this near a pole. */
        CIRCUMPOLAR("CIRCUMPOLAR"),
        /** The search for a Placidus cusp did not come to an end. */
        PLACIDUS_DIVERGED("PLACIDUS_DIVERGED"),
        /** A Saham needs another that is not there. */
        SAHAM_DEPENDENCY_ERROR("SAHAM_DEPENDENCY_ERROR"),
        /**
         * The caller stopped a long calculation. The TypeScript has no such code: a call there cannot be stopped.
         */
        CANCELLED("CANCELLED");

        private final String value;

        PanchangErrorCode(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }
}

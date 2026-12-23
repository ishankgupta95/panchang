package io.github.ishankgupta95.panchang.types;

/** Input that fails validation, or a numerical search that cannot converge. */
public class PanchangException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final PanchangErrorCode code;

    public PanchangException(String message, PanchangErrorCode code) {
        super(message);
        this.code = code;
    }

    /** What to tell errors apart by. */
    public PanchangErrorCode code() {
        return code;
    }

    /** Error codes the library gives. The text of an error is not part of the semver contract. */
    public enum PanchangErrorCode implements StringEnum {
        INVALID_LATITUDE("INVALID_LATITUDE"),
        INVALID_LONGITUDE("INVALID_LONGITUDE"),
        INVALID_ELEVATION("INVALID_ELEVATION"),
        INVALID_DATE("INVALID_DATE"),
        INVALID_TIMEZONE("INVALID_TIMEZONE"),
        INVALID_AYANAMSA("INVALID_AYANAMSA"),
        /** Also where the TypeScript throws a {@code RangeError}, which has no code there. */
        INVALID_INPUT("INVALID_INPUT"),
        TIMEZONE_RESOLUTION_FAILED("TIMEZONE_RESOLUTION_FAILED"),
        NO_SUNRISE("NO_SUNRISE"),
        NO_SUNSET("NO_SUNSET"),
        SEARCH_DIVERGED("SEARCH_DIVERGED"),
        CIRCUMPOLAR("CIRCUMPOLAR"),
        PLACIDUS_DIVERGED("PLACIDUS_DIVERGED"),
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

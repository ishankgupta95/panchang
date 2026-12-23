package io.github.ishankgupta95.panchang.internal.utils;

import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.function.BooleanSupplier;

/**
 * How a long calculation is told to stop: a {@code shouldStop} that says whether the caller has had enough. It is asked
 * before each civil day or each eclipse of a long listing, so it must be quick. TypeScript has nothing for this: a
 * caller there cannot interrupt a call that is running.
 */
public final class Cancel {
    /** For a caller that always wants the whole answer. */
    public static final BooleanSupplier NEVER = () -> false;

    private Cancel() {
    }

    /** {@code CANCELLED} once the caller says to stop. */
    public static void checkStop(BooleanSupplier shouldStop) {
        if (shouldStop.getAsBoolean()) {
            throw new PanchangException("The calculation was stopped by its caller", PanchangErrorCode.CANCELLED);
        }
    }
}

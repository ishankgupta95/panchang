package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.utils.Search;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaType;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.LongToDoubleFunction;

public final class Panchaka {
    /** Panchaka begins at Dhanishtha's 3rd pada. */
    private static final double PANCHAKA_START_DEG = 300;

    private Panchaka() {
    }

    /** Panchaka: the Moon in the last five nakshatras, Dhanishtha's 3rd pada to the 360° wrap. */
    public static boolean computePanchaka(double siderealMoon) {
        return siderealMoon >= PANCHAKA_START_DEG;
    }

    /** No source names a Panchaka for Wednesday or Thursday, hence {@code SAMANYA} there. */
    private static final List<PanchakaType> PANCHAKA_TYPE_BY_ONSET_VARA = List.of(
        PanchakaType.ROGA,
        PanchakaType.RAJA,
        PanchakaType.AGNI,
        PanchakaType.SAMANYA,
        PanchakaType.SAMANYA,
        PanchakaType.CHORA,
        PanchakaType.MRITYU);

    /** Classify a Panchaka spell from the vara of the Hindu day it began on, 0 = Sunday. */
    public static PanchakaType classifyPanchaka(int onsetVaraIndex) {
        Validation.assertVaraIndex(onsetVaraIndex, "onsetVaraIndex");
        return PANCHAKA_TYPE_BY_ONSET_VARA.get(onsetVaraIndex);
    }

    /** Whether a Panchaka type carries a dosha: false only for {@code SAMANYA}. */
    public static boolean isPanchakaDosha(PanchakaType type) {
        return type != PanchakaType.SAMANYA;
    }

    /** The instant the running Panchaka spell began; empty when it was not active at {@code referenceMs}. */
    public static OptionalLong findPanchakaOnset(long referenceMs, LongToDoubleFunction getMoon) {
        Validation.validateDate(referenceMs, Years.ANY);
        if (!computePanchaka(getMoon.applyAsDouble(referenceMs))) {
            return OptionalLong.empty();
        }

        long loMs = referenceMs - 7 * 86_400_000L;
        if (computePanchaka(getMoon.applyAsDouble(loMs))) {
            return OptionalLong.empty();
        }

        return Search.solveAngleCrossing(loMs, referenceMs, PANCHAKA_START_DEG, getMoon,
            ms -> !computePanchaka(getMoon.applyAsDouble(ms)));
    }
}

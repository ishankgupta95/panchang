package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.utils.Angle.normalize360;
import static io.github.ishankgupta95.panchang.internal.utils.Constants.KARANA_SPAN;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.Elements.KaranaInfo;
import io.github.ishankgupta95.panchang.types.Elements.KaranaType;
import java.util.function.LongToDoubleFunction;

public final class Karana {
    private Karana() {
    }

    /**
     * Index 0 = Kimstughna (fixed), 1-56 = the 7-Karana movable cycle (Bava→Vishti, repeating 8 times), 57-59 =
     * Shakuni, Chatushpada, Naga (fixed).
     */
    public static KaranaInfo computeKaranaFromLongitudes(double siderealMoon, double siderealSun, String name) {
        double angle = normalize360(siderealMoon - siderealSun);
        int index = (int) Math.floor(angle / KARANA_SPAN);
        double elapsed = angle - index * KARANA_SPAN;
        double completionPercentage = (elapsed / KARANA_SPAN) * 100;
        return new KaranaInfo(
            index, name, getKaranaType(index), JsNum.round(completionPercentage * 100) / 100, null);
    }

    public static KaranaType getKaranaType(int index) {
        return index == 0 || index >= 57 ? KaranaType.FIXED : KaranaType.MOVABLE;
    }

    public static int getKaranaIndexAtTime(
        long ms, LongToDoubleFunction getCachedMoon, LongToDoubleFunction getCachedSun) {
        double angle = normalize360(getCachedMoon.applyAsDouble(ms) - getCachedSun.applyAsDouble(ms));
        return (int) Math.floor(angle / KARANA_SPAN);
    }

    public static int getKaranaIndex(double siderealMoon, double siderealSun) {
        return (int) Math.floor(normalize360(siderealMoon - siderealSun) / KARANA_SPAN);
    }
}

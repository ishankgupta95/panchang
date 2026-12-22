package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.utils.Angle.normalize360;
import static io.github.ishankgupta95.panchang.internal.utils.Constants.TITHI_SPAN;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.Elements.TithiInfo;
import java.util.function.LongToDoubleFunction;

public final class Tithi {
    private Tithi() {
    }

    /** Index 0-14 = Shukla Paksha, 15-29 = Krishna Paksha. */
    public static TithiInfo computeTithiFromLongitudes(
        double siderealMoon, double siderealSun, String name, String paksha) {
        double angle = normalize360(siderealMoon - siderealSun);
        int index = (int) Math.floor(angle / TITHI_SPAN);
        double elapsed = angle - index * TITHI_SPAN;
        double completionPercentage = (elapsed / TITHI_SPAN) * 100;
        int number = index < 15 ? index + 1 : index - 14;
        return new TithiInfo(index, name, paksha, number, JsNum.round(completionPercentage * 100) / 100, null);
    }

    public static int getTithiIndexAtTime(
        long ms, LongToDoubleFunction getCachedMoon, LongToDoubleFunction getCachedSun) {
        double angle = normalize360(getCachedMoon.applyAsDouble(ms) - getCachedSun.applyAsDouble(ms));
        return (int) Math.floor(angle / TITHI_SPAN);
    }

    public static int getTithiIndexFromLons(double siderealMoon, double siderealSun) {
        return (int) Math.floor(normalize360(siderealMoon - siderealSun) / TITHI_SPAN);
    }
}

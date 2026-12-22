package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.utils.Angle.normalize360;
import static io.github.ishankgupta95.panchang.internal.utils.Constants.YOGA_SPAN;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.Elements.YogaInfo;
import java.util.function.LongToDoubleFunction;

public final class Yoga {
    private Yoga() {
    }

    public static YogaInfo computeYogaFromLongitudes(double siderealMoon, double siderealSun, String name) {
        double angle = normalize360(siderealSun + siderealMoon);
        int index = (int) Math.floor(angle / YOGA_SPAN);
        double elapsed = angle - index * YOGA_SPAN;
        double completionPercentage = (elapsed / YOGA_SPAN) * 100;
        return new YogaInfo(index, name, JsNum.round(completionPercentage * 100) / 100, null);
    }

    public static int getYogaIndexAtTime(
        long ms, LongToDoubleFunction getCachedMoon, LongToDoubleFunction getCachedSun) {
        double angle = normalize360(getCachedSun.applyAsDouble(ms) + getCachedMoon.applyAsDouble(ms));
        return (int) Math.floor(angle / YOGA_SPAN);
    }

    public static int getYogaIndex(double siderealMoon, double siderealSun) {
        return (int) Math.floor(normalize360(siderealSun + siderealMoon) / YOGA_SPAN);
    }
}

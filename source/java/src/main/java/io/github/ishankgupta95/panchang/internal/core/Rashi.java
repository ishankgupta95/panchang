package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.utils.Constants.nakshatraOf;

import io.github.ishankgupta95.panchang.types.Elements.NakshatraIndexInfo;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import java.util.function.IntFunction;

public final class Rashi {
    private Rashi() {
    }

    public static RashiInfo computeChandraRashi(double siderealMoon, IntFunction<String> nameFn) {
        int index = (int) Math.floor(siderealMoon / 30);
        return new RashiInfo(index, nameFn.apply(index));
    }

    public static NakshatraIndexInfo computeSuryaNakshatra(double siderealSun, IntFunction<String> nameFn) {
        int index = nakshatraOf(siderealSun);
        return new NakshatraIndexInfo(index, nameFn.apply(index));
    }
}

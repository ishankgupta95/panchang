package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.utils.Constants.NAKSHATRA_PADA_SPAN;
import static io.github.ishankgupta95.panchang.internal.utils.Constants.NAKSHATRA_SPAN;
import static io.github.ishankgupta95.panchang.internal.utils.Constants.nakshatraOf;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraInfo;
import java.util.function.LongToDoubleFunction;

public final class Nakshatra {
    private Nakshatra() {
    }

    public static NakshatraInfo computeNakshatraFromLongitude(double siderealMoon, String name) {
        int index = nakshatraOf(siderealMoon);
        double degreesInNakshatra = Math.max(siderealMoon - index * NAKSHATRA_SPAN, 0);
        int pada = Math.min((int) Math.floor(degreesInNakshatra / NAKSHATRA_PADA_SPAN) + 1, 4);
        double completionPercentage = (degreesInNakshatra / NAKSHATRA_SPAN) * 100;
        return new NakshatraInfo(index, name, pada, JsNum.round(degreesInNakshatra * 10000) / 10000,
            JsNum.round(completionPercentage * 100) / 100, null);
    }

    public static int getNakshatraIndexAtTime(long ms, LongToDoubleFunction getCachedMoon) {
        return nakshatraOf(getCachedMoon.applyAsDouble(ms));
    }
}

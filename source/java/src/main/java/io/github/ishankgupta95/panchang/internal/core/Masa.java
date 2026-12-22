package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.types.Results.MasaInfo;
import java.util.function.IntFunction;

public final class Masa {
    private Masa() {
    }

    /** Saura Masa: 0 = Mesha … 11 = Meena. */
    public static MasaInfo computeMasa(double siderealSunLon, IntFunction<String> nameResolver) {
        int index = (int) Math.floor(siderealSunLon / 30);
        return new MasaInfo(index, nameResolver.apply(index));
    }
}

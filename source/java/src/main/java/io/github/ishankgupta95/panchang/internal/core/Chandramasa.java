package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon.NewMoonBounds;
import io.github.ishankgupta95.panchang.types.Elements.ChandraMasaInfo;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import java.util.function.LongFunction;
import java.util.function.LongToDoubleFunction;

public final class Chandramasa {
    private Chandramasa() {
    }

    /** The name of a month. */
    @FunctionalInterface
    public interface MasaName {
        String of(int index, boolean isAdhika);
    }

    private static int rashiAt(long ms, LongToDoubleFunction getSiderealSun) {
        return (int) Math.floor((getSiderealSun.applyAsDouble(ms) % 360 + 360) % 360 / 30);
    }

    /**
     * The Amavasya initiating an Amanta month falls one rashi behind the month's name (Sun in Meena → Chaitra).
     * Mean-motion new moons overshoot the Sankranti boundary near aphelion, where Adhika Jyeshtha/Ashadha occur, so the
     * TRUE ones are required.
     */
    public static ChandraMasaInfo computeChandraMasa(double siderealSun, double siderealMoon, MasaName nameFn,
        MasaSystem system, long refMs, LongToDoubleFunction getSiderealSun, LongFunction<NewMoonBounds> getBounds) {
        double elongation = ((siderealMoon - siderealSun) + 360) % 360;

        NewMoonBounds bounds = getBounds.apply(refMs);
        int solarMonthAtPrev = rashiAt(bounds.prev(), getSiderealSun);
        int solarMonthAtNext = rashiAt(bounds.next(), getSiderealSun);

        boolean isAdhika = solarMonthAtPrev == solarMonthAtNext;

        int amantaIndex = (solarMonthAtPrev + 1) % 12;
        String amantaName = nameFn.of(amantaIndex, isAdhika);

        boolean isKrishnaPaksha = elongation >= 180;
        int purnimantaIndex = isKrishnaPaksha && !isAdhika ? (amantaIndex + 1) % 12 : amantaIndex;
        String purnimantaName = nameFn.of(purnimantaIndex, isAdhika);

        boolean amanta = system == MasaSystem.AMANTA;
        return new ChandraMasaInfo(amanta ? amantaIndex : purnimantaIndex, amanta ? amantaName : purnimantaName,
            isAdhika, system, amantaIndex, amantaName, purnimantaIndex, purnimantaName);
    }

    /**
     * Whether the lunation after today's is adhika. Bathukamma opens on the last Amavasya before Navaratri, so an
     * Adhika Ashwin (2020) moves it on a month.
     */
    public static boolean isNextMasaAdhika(
        long refMs, LongToDoubleFunction getSiderealSun, LongFunction<NewMoonBounds> getBounds) {
        long next = getBounds.apply(refMs).next();
        NewMoonBounds following = getBounds.apply(next + 15L * 86_400_000L);
        return rashiAt(next, getSiderealSun) == rashiAt(following.next(), getSiderealSun);
    }

    /**
     * The amanta month a kshaya lunation swallows (its two Sankrantis name two months, and it keeps the first), or
     * null. 1983: Pausha held Magha too, and Adhika Phalguna followed.
     */
    public static Integer lostMasaIndex(
        long refMs, LongToDoubleFunction getSiderealSun, LongFunction<NewMoonBounds> getBounds) {
        NewMoonBounds bounds = getBounds.apply(refMs);
        int atPrev = rashiAt(bounds.prev(), getSiderealSun);
        int atNext = rashiAt(bounds.next(), getSiderealSun);
        return (atNext - atPrev + 12) % 12 == 2 ? (atPrev + 2) % 12 : null;
    }
}

package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.TithiPraveshaChart;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;

public final class TithiPravesha {
    private static final double DAY_MS = 86_400_000;

    private static final double MOON_SUN_DIFF_DEG_PER_DAY = 360 / 29.5306;

    /** For the instants with the Moon {@code targetDelta} degrees ahead of the Sun. */
    private final Ephemeris ephemeris;
    private final double targetDelta;
    private final AyanamsaType ayanamsaType;

    private TithiPravesha(Ephemeris ephemeris, double targetDelta, AyanamsaType ayanamsaType) {
        this.ephemeris = ephemeris;
        this.targetDelta = targetDelta;
        this.ayanamsaType = ayanamsaType;
    }

    /**
     * Tithi-Pravesha chart for the native's {@code yearAge}-th annual cycle. {@code INVALID_DATE} for one after 2100.
     *
     * @param yearAge 1-indexed annual cycle (1 = first tithi-pravesha).
     */
    public static TithiPraveshaChart computeTithiPravesha(
        Ephemeris ephemeris, long natalBirth, int yearAge, GeoLocation location, BirthChartOptions options) {
        Validation.validateDate(natalBirth, Years.SUPPORTED);
        Validation.validateLocation(location);
        if (yearAge < 1) {
            throw new PanchangException(
                "Tithi-Pravesha yearAge must be a positive integer (1 = first cycle); got " + yearAge,
                PanchangErrorCode.INVALID_INPUT);
        }

        AyanamsaType ayanamsaType = options.ayanamsa() == null ? AyanamsaType.LAHIRI : options.ayanamsa();

        double natalSun = Sun.getSiderealSunLongitude(ephemeris, natalBirth, ayanamsaType);
        double natalMoon = Moon.getSiderealMoonLongitude(ephemeris, natalBirth, ayanamsaType);
        double targetDelta = Angle.normalize360(natalMoon - natalSun);
        int natalTithi = computeNatalTithiIndex(natalSun, natalMoon);

        long solarReturn =
            Varshaphala.findSolarReturn(ephemeris, natalBirth, yearAge, natalSun, ayanamsaType);

        long praveshInstant = new TithiPravesha(ephemeris, targetDelta, ayanamsaType)
            .findTithiPraveshaInNatalSign(solarReturn, rashiOf(natalSun));

        BirthChart chart = Charts.computeRashiChart(ephemeris, praveshInstant, location, options);

        double praveshSun = Sun.getSiderealSunLongitude(ephemeris, praveshInstant, ayanamsaType);
        double praveshMoon = Moon.getSiderealMoonLongitude(ephemeris, praveshInstant, ayanamsaType);
        int praveshTithi = computeNatalTithiIndex(praveshSun, praveshMoon);

        return new TithiPraveshaChart(Instant.ofEpochMilli(praveshInstant), natalTithi, praveshTithi,
            chart.lagna(), chart.planets(), chart.bhava());
    }

    static int computeNatalTithiIndex(double sunLon, double moonLon) {
        double diff = Angle.normalize360(moonLon - sunLon);
        return Math.min(29, (int) Math.floor(diff / 12));
    }

    private static int rashiOf(double longitude) {
        return (int) Math.floor(longitude / 30);
    }

    private static final double SYNODIC_MONTH_MS = 29.530589 * DAY_MS;

    /**
     * The match with the Sun in the natal sign, trying first t1, the one Newton reaches from the solar return; when
     * neither qualifies, the one nearer the solar return.
     */
    private long findTithiPraveshaInNatalSign(long solarReturn, int natalSunRashi) {
        long t1 = findTithiPravesha(solarReturn);
        double sunAtT1 = Sun.getSiderealSunLongitude(ephemeris, t1, ayanamsaType);
        if (rashiOf(sunAtT1) == natalSunRashi) {
            return t1;
        }

        int dir = t1 < solarReturn ? 1 : -1;
        long t2 = findTithiPravesha(JsNum.timeClip(t1 + dir * SYNODIC_MONTH_MS));
        double sunAtT2 = Sun.getSiderealSunLongitude(ephemeris, t2, ayanamsaType);
        if (rashiOf(sunAtT2) == natalSunRashi) {
            return t2;
        }

        long dT1 = Math.abs(t1 - solarReturn);
        long dT2 = Math.abs(t2 - solarReturn);
        return dT1 <= dT2 ? t1 : t2;
    }

    /**
     * Newton on the wrapped Moon-Sun phase deviation; exactly one zero per synodic period around {@code center}.
     */
    private long findTithiPravesha(long center) {
        double t = center;
        final double tolDeg = 0.0001;

        for (int iter = 0; iter < 25; iter++) {
            long t0 = JsNum.timeClip(t);
            double moon = Moon.getSiderealMoonLongitude(ephemeris, t0, ayanamsaType);
            double sun = Sun.getSiderealSunLongitude(ephemeris, t0, ayanamsaType);
            double d = Angle.normalize360(moon - sun);
            double phaseDelta = (targetDelta - d + 540) % 360 - 180;

            if (Math.abs(phaseDelta) < tolDeg) {
                break;
            }
            t += (phaseDelta / MOON_SUN_DIFF_DEG_PER_DAY) * DAY_MS;
        }

        return JsNum.timeClip(JsNum.round(t));
    }
}

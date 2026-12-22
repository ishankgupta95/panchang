package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Horizon;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.jyotish.SahamsTables.SahamFormula;
import io.github.ishankgupta95.panchang.internal.jyotish.SahamsTables.SahamOperand;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.MunthaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetShadbala;
import io.github.ishankgupta95.panchang.types.Jyotish.SahamName;
import io.github.ishankgupta95.panchang.types.Jyotish.SahamPosition;
import io.github.ishankgupta95.panchang.types.Jyotish.VarshaphalaChart;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Varshaphala {
    private Varshaphala() {
    }

    private static final double DAY_MS = 86_400_000;

    private static final double SIDEREAL_YEAR_DAYS = 365.25636;

    private static final double SUN_DEG_PER_DAY = 360 / SIDEREAL_YEAR_DAYS;

    /**
     * Varshaphala (Tajik annual horoscope) for one solar-return year: varsha lagna, Muntha, year lord and the 27 Sahams
     * of Neelakantha's <i>Tajika Neelakanthi</i>. {@code INVALID_DATE} for a solar return after 2100, and
     * {@code NO_SUNRISE} or {@code NO_SUNSET} where the Sun does not rise or set.
     *
     * @param yearAge 1-indexed solar-return year; must be a positive integer.
     * @param location Location for the varsha cusps, natal by classical convention.
     */
    public static VarshaphalaChart computeVarshaphala(
        Ephemeris ephemeris, long natalBirth, int yearAge, GeoLocation location, BirthChartOptions options) {
        Validation.validateDate(natalBirth, Years.SUPPORTED);
        Validation.validateLocation(location);
        if (yearAge < 1) {
            throw new PanchangException(
                "Varshaphala yearAge must be a positive integer (1 = first solar return); got " + yearAge,
                PanchangErrorCode.INVALID_INPUT);
        }

        AyanamsaType ayanamsaType = options.ayanamsa() == null ? AyanamsaType.LAHIRI : options.ayanamsa();
        Language lang = options.language();

        double natalSun = Sun.getSiderealSunLongitude(ephemeris, natalBirth, ayanamsaType);
        long solarReturnInstant = findSolarReturn(ephemeris, natalBirth, yearAge, natalSun, ayanamsaType);

        NatalBasis basis = NatalBasis.computeNatalBasis(ephemeris, solarReturnInstant, location, options);
        BirthChart varshaChart = Charts.rashiChartFromBasis(ephemeris, basis, options);
        boolean isDay = isDayBirth(ephemeris, solarReturnInstant, location);

        LagnaInfo natalLagna = Lagna.computeLagna(ephemeris, natalBirth, location, ayanamsaType, lang);
        MunthaInfo muntha =
            buildMuntha(natalLagna.rashi().index(), yearAge, varshaChart.lagna().rashi().index());
        Map<GrahaName, PlanetShadbala> shadbala = Shadbala.shadbalaForChart(ephemeris, varshaChart, basis);
        GrahaName yearLord = pickYearLord(varshaChart, muntha.lord(), isDay, shadbala);

        Map<SahamName, SahamPosition> sahams = computeSahams(varshaChart, isDay, lang);

        return new VarshaphalaChart(
            Instant.ofEpochMilli(solarReturnInstant),
            varshaChart.lagna(),
            muntha,
            yearLord,
            sahams,
            isDay,
            varshaChart.planets(),
            varshaChart.bhava());
    }

    /** Also used by {@code TithiPravesha}. */
    static long findSolarReturn(
        Ephemeris ephemeris, long natalBirth, int yearAge, double natalSun, AyanamsaType ayanamsaType) {
        // A `Date` cuts off the fraction, which this running total keeps.
        double t = natalBirth + yearAge * SIDEREAL_YEAR_DAYS * DAY_MS;

        final double tolDeg = 0.0001;
        for (int iter = 0; iter < 25; iter++) {
            double lon = Sun.getSiderealSunLongitude(ephemeris, JsNum.timeClip(t), ayanamsaType);
            double delta = (lon - natalSun + 540) % 360 - 180;
            if (Math.abs(delta) < tolDeg) {
                break;
            }
            t -= (delta / SUN_DEG_PER_DAY) * DAY_MS;
        }

        return JsNum.timeClip(JsNum.round(t));
    }

    /**
     * Apparent <i>centre</i>, deliberately not the refracted upper limb used by {@code computeSunrise} and
     * {@code computeSunset}.
     */
    private static boolean isDayBirth(Ephemeris ephemeris, long ms, GeoLocation location) {
        return Horizon.isSunAboveHorizon(ephemeris, ms, location);
    }

    private static MunthaInfo buildMuntha(int natalLagnaRashi, int yearAge, int varshaLagnaRashi) {
        int munthaRashi = (natalLagnaRashi + yearAge % 12) % 12;
        return new MunthaInfo(
            munthaRashi, Doshas.rashiLordName(munthaRashi), Charts.houseFrom(varshaLagnaRashi, munthaRashi));
    }

    private static final List<GrahaName> TRIRAASHI_BY_DAY =
        List.of(GrahaName.SUN, GrahaName.VENUS, GrahaName.SATURN, GrahaName.VENUS);
    private static final List<GrahaName> TRIRAASHI_BY_NIGHT =
        List.of(GrahaName.JUPITER, GrahaName.MOON, GrahaName.MERCURY, GrahaName.MARS);

    /**
     * Triraashi Pati: element index {@code rashi % 4} = fire, earth, air, water (B.V. Raman, <i>Annual Horoscope</i>
     * Ch. 2). {@code rashi} is in 0..11.
     */
    static GrahaName triraashiPati(int rashi, boolean isDay) {
        return (isDay ? TRIRAASHI_BY_DAY : TRIRAASHI_BY_NIGHT).get(rashi % 4);
    }

    /** The strongest of the four candidates. On equal strength the earlier one stands. */
    private static GrahaName pickYearLord(
        BirthChart varshaChart, GrahaName munthaLord, boolean isDay, Map<GrahaName, PlanetShadbala> shadbala) {
        int lagnaRashi = varshaChart.lagna().rashi().index();
        GrahaName lagnaLord = Doshas.rashiLordName(lagnaRashi);

        PlanetPlacement sunPlacement = Charts.placed(varshaChart, GrahaName.SUN);
        GrahaName sunRashiLord = Doshas.rashiLordName(sunPlacement.rashi().index());

        GrahaName triraashi = triraashiPati(lagnaRashi, isDay);

        GrahaName best = lagnaLord;
        for (GrahaName candidate : List.of(munthaLord, sunRashiLord, triraashi)) {
            if (shadbala.get(candidate).total() > shadbala.get(best).total()) {
                best = candidate;
            }
        }
        return best;
    }

    /** {@code punya} is null until that saham is known. */
    private static double resolveOperand(SahamOperand op, BirthChart varshaChart, Double punya) {
        int lagnaRashi = varshaChart.lagna().rashi().index();
        return switch (op) {
            case SUN -> longitudeOf(varshaChart, GrahaName.SUN);
            case MOON -> longitudeOf(varshaChart, GrahaName.MOON);
            case MARS -> longitudeOf(varshaChart, GrahaName.MARS);
            case MERCURY -> longitudeOf(varshaChart, GrahaName.MERCURY);
            case JUPITER -> longitudeOf(varshaChart, GrahaName.JUPITER);
            case VENUS -> longitudeOf(varshaChart, GrahaName.VENUS);
            case SATURN -> longitudeOf(varshaChart, GrahaName.SATURN);
            case ASC -> varshaChart.lagna().siderealLongitude();
            case ASC_LORD -> longitudeOf(varshaChart, Doshas.rashiLordName(lagnaRashi));
            case HOUSE11_CUSP -> (lagnaRashi + 10) % 12 * 30;
            case PUNYA -> {
                if (punya == null) {
                    throw new PanchangException(
                        "Saham operand Punya referenced before Punya was computed",
                        PanchangErrorCode.SAHAM_DEPENDENCY_ERROR);
                }
                yield punya;
            }
        };
    }

    private static double longitudeOf(BirthChart chart, GrahaName graha) {
        return Charts.placed(chart, graha).longitude();
    }

    /**
     * Tajika completion rule (<i>Tajika Neelakanthi</i>): after {@code X − Y + Z}, add one rashi if Z is not met
     * walking the zodiac from Y toward X. The check uses the <i>effective</i> X/Y, after any night swap.
     */
    static double evaluateSaham(SahamFormula formula, boolean isDay, BirthChart varshaChart, Double punya) {
        SahamOperand xOp = formula.swap() && !isDay ? formula.y() : formula.x();
        SahamOperand yOp = formula.swap() && !isDay ? formula.x() : formula.y();
        double x = resolveOperand(xOp, varshaChart, punya);
        double y = resolveOperand(yOp, varshaChart, punya);
        double z = resolveOperand(formula.z(), varshaChart, punya);
        boolean zInArcYtoX = Angle.normalize360(z - y) <= Angle.normalize360(x - y);
        return Angle.normalize360(x - y + z + (zInArcYtoX ? 0 : 30));
    }

    private static Map<SahamName, SahamPosition> computeSahams(BirthChart varshaChart, boolean isDay, Language lang) {
        int lagnaRashi = varshaChart.lagna().rashi().index();
        Double punya = null;
        Map<SahamName, SahamPosition> out = new EnumMap<>(SahamName.class);
        for (SahamFormula formula : SahamsTables.SAHAM_FORMULAS) {
            double lon = evaluateSaham(formula, isDay, varshaChart, punya);
            if (formula.name() == SahamName.PUNYA) {
                punya = lon;
            }
            int rashi = (int) Math.floor(lon / 30);
            out.put(formula.name(), new SahamPosition(
                lon, rashi, Resolver.resolveMasaName(rashi, lang), Charts.houseFrom(lagnaRashi, rashi)));
        }
        return Collections.unmodifiableMap(out);
    }
}

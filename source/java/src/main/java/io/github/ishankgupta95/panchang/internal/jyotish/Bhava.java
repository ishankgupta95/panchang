package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ayanamsa;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Topocentric;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.OwnMath;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BhavaChart;
import io.github.ishankgupta95.panchang.types.Jyotish.HouseInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.List;
import java.util.stream.IntStream;

public final class Bhava {
    private static final double TWO_PI = 2 * Math.PI;
    /**
     * The fixed-point step slows toward the polar circle: 60 steps settle every cusp to |φ| ≈ 66.2°, and up to 93 are
     * needed just below 90° - ε, where every cusp still exists. Beyond the circle the old cap stands, so no error there
     * changes.
     */
    private static final int PLACIDUS_MAX_STEPS = 60;
    private static final int PLACIDUS_MAX_STEPS_BELOW_POLAR_CIRCLE = 200;

    private Bhava() {
    }

    /**
     * The 12 house cusps (bhavas): whole-sign (default), equal, Placidus.
     *
     * <p>{@code CIRCUMPOLAR} when a Placidus intermediate cusp is circumpolar and {@code PLACIDUS_DIVERGED} when its
     * iteration does not settle; both happen only beyond the polar circles (|φ| > 90° - ε, about 66.56°), where
     * whole-sign and equal still work.
     */
    public static BhavaChart computeBhava(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);
        // The lagna alone, resolved as computeNatalBasis resolves it: the cusps never read the planets, and the lagna
        // raises every error the planets would, first.
        AyanamsaType ayanamsaType = options.ayanamsa() == null ? AyanamsaType.LAHIRI : options.ayanamsa();
        Language lang = options.language();
        LagnaInfo lagna = Lagna.computeLagna(ephemeris, birthDate, location, ayanamsaType, lang);
        return bhavaFromBasis(ephemeris, birthDate, location, ayanamsaType, lang, lagna,
            options.houseSystem() == null ? HouseSystem.WHOLE_SIGN : options.houseSystem());
    }

    /**
     * The parts of a {@code NatalBasis} are given one by one: {@link #computeBhava} has no planets to make one from.
     */
    public static BhavaChart bhavaFromBasis(Ephemeris ephemeris, long birthDate, GeoLocation location,
        AyanamsaType ayanamsaType, Language lang, LagnaInfo lagna, HouseSystem system) {
        double ascSidereal = lagna.siderealLongitude();

        double lstDeg = Angle.normalize360(
            Topocentric.greenwichApparentSiderealDegrees(ephemeris, birthDate) + location.longitude());
        double epsilonRad = Topocentric.trueObliquityRadians(ephemeris, birthDate);
        double mcTropical = computeMcTropical(lstDeg, epsilonRad);
        double ayanamsa = Ayanamsa.computeAyanamsa(birthDate, ayanamsaType);
        double mcSidereal = Angle.normalize360(mcTropical - ayanamsa);

        double[] cuspLongitudes =
            buildCusps(system, ascSidereal, mcTropical, ayanamsa, lstDeg, location.latitude(), epsilonRad);

        List<HouseInfo> houses = IntStream.range(0, 12).mapToObj(i -> {
            double lon = cuspLongitudes[i];
            int rashiIndex = (int) Math.floor(lon / 30);
            return new HouseInfo(i + 1, lon, new RashiInfo(rashiIndex, Resolver.resolveMasaName(rashiIndex, lang)),
                lon - rashiIndex * 30);
        }).toList();

        return new BhavaChart(system, houses, ascSidereal, mcSidereal);
    }

    private static double[] buildCusps(HouseSystem system, double ascSidereal, double mcTropical, double ayanamsa,
        double lstDeg, double latitudeDeg, double epsilonRad) {
        return switch (system) {
            case WHOLE_SIGN -> {
                double ascRashiStart = Math.floor(ascSidereal / 30) * 30;
                yield IntStream.range(0, 12).mapToDouble(i -> Angle.normalize360(ascRashiStart + i * 30)).toArray();
            }
            case EQUAL ->
                IntStream.range(0, 12).mapToDouble(i -> Angle.normalize360(ascSidereal + i * 30)).toArray();
            case PLACIDUS_KP -> placidusCusps(mcTropical, ayanamsa, lstDeg, latitudeDeg, epsilonRad);
        };
    }

    private static double computeMcTropical(double lstDeg, double epsilonRad) {
        double theta = Angle.degToRad(lstDeg);
        double mc = OwnMath.atan2(OwnMath.sin(theta), OwnMath.cos(theta) * OwnMath.cos(epsilonRad));
        return Angle.normalize360(Angle.radToDeg(mc));
    }

    private static double[] placidusCusps(
        double mcTropical, double ayanamsa, double lstDeg, double latitudeDeg, double epsilonRad) {
        double thetaRad = Angle.degToRad(lstDeg);
        double phiRad = Angle.degToRad(latitudeDeg);

        double ascTropical = computeAscTropical(thetaRad, phiRad, epsilonRad);

        // In this order: the first cusp that fails gives the error.
        double cusp11Trop = solvePlacidus(11, thetaRad, phiRad, epsilonRad, Angle.normalize360(mcTropical + 30));
        double cusp12Trop = solvePlacidus(12, thetaRad, phiRad, epsilonRad, Angle.normalize360(mcTropical + 60));
        double cusp2Trop = solvePlacidus(2, thetaRad, phiRad, epsilonRad, Angle.normalize360(ascTropical + 30));
        double cusp3Trop = solvePlacidus(3, thetaRad, phiRad, epsilonRad, Angle.normalize360(ascTropical + 60));

        double[] cusps = {
            ascTropical,
            cusp2Trop,
            cusp3Trop,
            Angle.normalize360(mcTropical + 180),
            Angle.normalize360(cusp11Trop + 180),
            Angle.normalize360(cusp12Trop + 180),
            Angle.normalize360(ascTropical + 180),
            Angle.normalize360(cusp2Trop + 180),
            Angle.normalize360(cusp3Trop + 180),
            mcTropical,
            cusp11Trop,
            cusp12Trop,
        };
        for (int i = 0; i < cusps.length; i++) {
            cusps[i] = Angle.normalize360(cusps[i] - ayanamsa);
        }
        return cusps;
    }

    private static double computeAscTropical(double thetaRad, double phiRad, double epsilonRad) {
        double num = OwnMath.cos(thetaRad);
        double den =
            -OwnMath.sin(epsilonRad) * OwnMath.tan(phiRad) - OwnMath.cos(epsilonRad) * OwnMath.sin(thetaRad);
        return Angle.normalize360(Angle.radToDeg(OwnMath.atan2(num, den)));
    }

    /** @param cusp 2, 3, 11 or 12; the others are opposite one of them, or an angle */
    private static double solvePlacidus(
        int cusp, double thetaRad, double phiRad, double epsilonRad, double initialGuessDeg) {
        double lambdaRad = Angle.degToRad(initialGuessDeg);
        double tanPhi = OwnMath.tan(phiRad);
        double sinEps = OwnMath.sin(epsilonRad);
        double cosEps = OwnMath.cos(epsilonRad);
        double tolRad = Angle.degToRad(1e-7);
        int maxSteps = Math.abs(tanPhi * OwnMath.tan(epsilonRad)) < 1
            ? PLACIDUS_MAX_STEPS_BELOW_POLAR_CIRCLE
            : PLACIDUS_MAX_STEPS;

        for (int i = 0; i < maxSteps; i++) {
            double sinLambda = OwnMath.sin(lambdaRad);
            double cosLambda = OwnMath.cos(lambdaRad);
            double alpha = OwnMath.atan2(sinLambda * cosEps, cosLambda);
            double delta = OwnMath.asin(sinLambda * sinEps);

            double cosArg = -tanPhi * OwnMath.tan(delta);
            if (cosArg <= -1 || cosArg >= 1) {
                throw new PanchangException(
                    "Placidus cusp " + cusp + " undefined at latitude " + JsNum.toFixed(Angle.radToDeg(phiRad), 2)
                        + "° (circumpolar). Use 'whole-sign' or 'equal'.",
                    PanchangErrorCode.CIRCUMPOLAR);
            }
            double sda = OwnMath.acos(cosArg);
            double sna = Math.PI - sda;

            double targetAlpha = switch (cusp) {
                case 11 -> thetaRad + sda / 3;
                case 12 -> thetaRad + 2 * sda / 3;
                case 2 -> thetaRad + sda + sna / 3;
                default -> thetaRad + sda + 2 * sna / 3;
            };

            double dAlpha = targetAlpha - alpha;
            dAlpha = ((dAlpha + Math.PI) % TWO_PI + TWO_PI) % TWO_PI - Math.PI;

            lambdaRad += dAlpha;
            if (Math.abs(dAlpha) < tolRad) {
                return Angle.normalize360(Angle.radToDeg(lambdaRad));
            }
        }
        throw new PanchangException(
            "Placidus cusp " + cusp + " did not converge", PanchangErrorCode.PLACIDUS_DIVERGED);
    }
}

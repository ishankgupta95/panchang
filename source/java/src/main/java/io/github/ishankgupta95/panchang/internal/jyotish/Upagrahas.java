package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.astronomy.Sunrise;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.utils.Angle;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.UpagrahaPosition;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.List;

public final class Upagrahas {
    private Upagrahas() {
    }

    static final List<Integer> DAY_GULIKA_SLOT = Constants.GULIKA_SLOTS;

    /**
     * Phaladeepika Ch. 5: the first night segment is ruled by the planet 5 weekdays from the birth-day lord; these are
     * the slots where Saturn then falls.
     */
    static final List<Integer> NIGHT_GULIKA_SLOT = List.of(2, 1, 0, 6, 5, 4, 3);

    /** Classical Tajik / BPHS offsets. */
    static final double DHUMA_OFFSET_DEG = 133 + 20 / 60.0;
    static final double UPAKETU_OFFSET_DEG = 16 + 40 / 60.0;

    /**
     * The seven Upagrahas: Gulika is the ascendant at the <i>start</i> of Saturn's one-eighth day or night segment,
     * Mandi at its <i>midpoint</i>, the other five fixed offsets from the sidereal Sun.
     *
     * <p>Houses are whole-sign from the natal lagna whatever {@code options.houseSystem()} says. {@code NO_SUNRISE} or
     * {@code NO_SUNSET} where the Sun does not rise or set.
     */
    public static Jyotish.Upagrahas computeUpagrahas(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);

        AyanamsaType ayanamsaType = options.ayanamsa() != null ? options.ayanamsa() : AyanamsaType.LAHIRI;
        Language lang = options.language();

        LagnaInfo natalLagna = Lagna.computeLagna(ephemeris, birthDate, location, ayanamsaType, lang);
        int natalLagnaRashi = natalLagna.rashi().index();

        double sunLon = Sun.getSiderealSunLongitude(ephemeris, birthDate, ayanamsaType);

        GulikaSegment gulikaTimes = locateGulikaSegment(ephemeris, birthDate, location);
        double gulikaLon =
            Lagna.computeLagna(ephemeris, gulikaTimes.start(), location, ayanamsaType, lang).siderealLongitude();
        double mandiLon =
            Lagna.computeLagna(ephemeris, gulikaTimes.midpoint(), location, ayanamsaType, lang).siderealLongitude();

        double dhuma = Angle.normalize360(sunLon + DHUMA_OFFSET_DEG);
        double vyatipata = Angle.normalize360(360 - dhuma);
        double parivesha = Angle.normalize360(vyatipata + 180);
        double indrachapa = Angle.normalize360(360 - parivesha);
        double upaketu = Angle.normalize360(indrachapa + UPAKETU_OFFSET_DEG);

        return new Jyotish.Upagrahas(
            makeUpagrahaPos(gulikaLon, natalLagnaRashi, lang),
            makeUpagrahaPos(mandiLon, natalLagnaRashi, lang),
            makeUpagrahaPos(dhuma, natalLagnaRashi, lang),
            makeUpagrahaPos(vyatipata, natalLagnaRashi, lang),
            makeUpagrahaPos(parivesha, natalLagnaRashi, lang),
            makeUpagrahaPos(indrachapa, natalLagnaRashi, lang),
            makeUpagrahaPos(upaketu, natalLagnaRashi, lang));
    }

    private static UpagrahaPosition makeUpagrahaPos(double longitude, int natalLagnaRashi, Language lang) {
        double lon = Angle.normalize360(longitude);
        int rashi = (int) Math.floor(lon / 30);
        return new UpagrahaPosition(
            lon, rashi, Resolver.resolveMasaName(rashi, lang), Charts.houseFrom(natalLagnaRashi, rashi));
    }

    record GulikaSegment(long start, long midpoint) {
    }

    static GulikaSegment locateGulikaSegment(Ephemeris ephemeris, long birthDate, GeoLocation location) {
        long sunrise = Lagna.findSunriseBefore(ephemeris, birthDate, location);
        long sunset = Sunrise.computeSunset(ephemeris, sunrise, location, Sunrise.DEFAULT_LIMIT_DAYS);
        int varaIndex = JsDate.utcDay((long) (sunrise + (location.longitude() / 15) * 3_600_000));

        long from;
        long to;
        int slot;
        if (birthDate < sunset) {
            from = sunrise;
            to = sunset;
            slot = DAY_GULIKA_SLOT.get(varaIndex);
        } else {
            from = sunset;
            to = Sunrise.computeSunrise(ephemeris, sunset + 60_000, location, Sunrise.DEFAULT_LIMIT_DAYS);
            slot = NIGHT_GULIKA_SLOT.get(varaIndex);
        }

        // Each instant is cut to a whole millisecond before the next is taken from it, as a `Date` does.
        double segLen = (to - from) / 8.0;
        long start = (long) (from + slot * segLen);
        long end = (long) (start + segLen);
        long midpoint = (long) ((start + end) / 2.0);
        return new GulikaSegment(start, midpoint);
    }
}

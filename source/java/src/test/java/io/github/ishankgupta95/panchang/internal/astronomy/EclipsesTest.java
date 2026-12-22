package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCache;
import io.github.ishankgupta95.panchang.internal.astronomy.Cache.LongitudeCacheMode;
import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse.SyzygyLongitudes;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LocalSolarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LunarEclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.LunarShadow;
import io.github.ishankgupta95.panchang.internal.astronomy.EclipseGeometry.SolarView;
import io.github.ishankgupta95.panchang.internal.astronomy.Horizon.HorizonBody;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon.NewMoonBounds;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon.NewMoonCache;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseEvent;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** {@code eclipse-golden.json} and {@code edges-golden.json}. */
class EclipsesTest {
    private static final long DAY = 86_400_000;

    private final Ephemeris e = new Ephemeris();

    private static List<Golden> list(Golden golden, String key, int length) {
        List<Golden> items = golden.get(key).items();
        assertEquals(length, items.size(), key);
        return items;
    }

    private static boolean isNull(Golden value) {
        return value.value() == null;
    }

    private static OptionalLong wholeOrNull(Golden value) {
        return isNull(value) ? OptionalLong.empty() : OptionalLong.of(value.whole());
    }

    private static OptionalLong ms(Instant instant) {
        return instant == null ? OptionalLong.empty() : OptionalLong.of(instant.toEpochMilli());
    }

    /** {@code assertEquals} compares the bits. */
    private static void checkNumber(Golden of, String name, double got) {
        assertEquals(of.get(name).num(), got, name + " of " + of);
    }

    private static void checkInstant(Golden of, String name, OptionalLong got) {
        assertEquals(wholeOrNull(of.get(name)), got, name + " of " + of);
    }

    private static void checkInfo(Golden want, EclipseInfo got) {
        if (isNull(want)) {
            assertNull(got);
            return;
        }
        assertNotNull(got, want.toString());
        assertEquals(want.get("kind").str(), got.kind().value());
        assertEquals(want.get("subtype").str(), got.subtype().value());
        assertEquals(want.get("description").str(), got.description());
        assertEquals(want.get("visibleFromLocation").value(), got.visibleFromLocation());
        checkNumber(want, "obscuration", got.obscuration());
        checkNumber(want, "magnitude", got.magnitude());
        checkInstant(want, "start", ms(got.start()));
        checkInstant(want, "peak", ms(got.peak()));
        checkInstant(want, "end", ms(got.end()));
        checkInstant(want, "sutakStart", ms(got.sutakStart()));
        checkInstant(want, "sutakEnd", ms(got.sutakEnd()));
    }

    private static Language language(Golden of) {
        return switch (of.get("lang").str()) {
            case "en" -> Language.EN;
            case "hi" -> Language.HI;
            default -> throw new IllegalArgumentException(of.toString());
        };
    }

    private static GeoLocation site(Golden golden, Golden of) {
        String name = of.get("site").str();
        Golden site = golden.get("sites").items().stream()
            .filter(s -> s.get("name").str().equals(name)).findFirst().orElseThrow();
        return new GeoLocation(
            site.get("latitude").num(), site.get("longitude").num(), site.get("elevation").num());
    }

    @Test
    void eclipseGeometryMatchesTypeScript() {
        Golden golden = Golden.read("astronomy/eclipse-golden.json");
        for (Golden c : list(golden, "shadows", 84)) {
            LunarShadow s = EclipseGeometry.lunarShadowAt(e, c.get("ms").whole());
            checkNumber(c, "separation", s.separation());
            checkNumber(c, "umbra", s.umbra());
            checkNumber(c, "penumbra", s.penumbra());
            checkNumber(c, "moonSemidiameter", s.moonSemidiameter());
        }
        for (Golden c : list(golden, "views", 120)) {
            SolarView v = EclipseGeometry.solarViewAt(e, c.get("ms").whole(), site(golden, c));
            checkNumber(c, "separation", v.separation());
            checkNumber(c, "sunSemidiameter", v.sunSemidiameter());
            checkNumber(c, "moonSemidiameter", v.moonSemidiameter());
            checkNumber(c, "sunAltitude", v.sunAltitude());
            checkNumber(c, "sunAzimuth", v.sunAzimuth());
        }
        for (Golden c : list(golden, "obscurations", 144)) {
            checkNumber(c, "value", EclipseGeometry.discObscuration(
                c.get("separation").num(), c.get("disc").num(), c.get("cover").num()));
        }
        for (Golden c : list(golden, "lunar", 12)) {
            OptionalLong opposition = Lunation.searchMoonPhase(e, 180, c.get("seed").whole() - 3 * DAY, 8);
            checkInstant(c, "opposition", opposition);
            LunarEclipse got = EclipseGeometry.findLunarEclipse(e, opposition.getAsLong()).orElse(null);
            Golden want = c.get("eclipse");
            assertEquals(isNull(want), got == null);
            if (got != null) {
                assertEquals(want.get("kind").str(), got.kind().value());
                checkInstant(want, "peak", OptionalLong.of(got.peak()));
                checkInstant(want, "penumbralBegin", OptionalLong.of(got.penumbralBegin()));
                checkInstant(want, "penumbralEnd", OptionalLong.of(got.penumbralEnd()));
                checkInstant(want, "partialBegin", got.partialBegin());
                checkInstant(want, "partialEnd", got.partialEnd());
                checkInstant(want, "totalBegin", got.totalBegin());
                checkInstant(want, "totalEnd", got.totalEnd());
                checkNumber(want, "penumbralMagnitude", got.penumbralMagnitude());
                checkNumber(want, "umbralMagnitude", got.umbralMagnitude());
                checkNumber(want, "umbralObscuration", got.umbralObscuration());
            }
        }
        int none = 0;
        for (Golden c : list(golden, "solar", 40)) {
            OptionalLong conjunction = Lunation.searchMoonPhase(e, 0, c.get("seed").whole() - 2 * DAY, 5);
            checkInstant(c, "conjunction", conjunction);
            LocalSolarEclipse got = EclipseGeometry
                .findLocalSolarEclipse(e, conjunction.getAsLong(), site(golden, c)).orElse(null);
            Golden want = c.get("eclipse");
            assertEquals(isNull(want), got == null);
            if (got == null) {
                none++;
                continue;
            }
            assertEquals(want.get("kind").str(), got.kind().value());
            checkInstant(want, "peak", OptionalLong.of(got.peak()));
            checkInstant(want, "partialBegin", OptionalLong.of(got.partialBegin()));
            checkInstant(want, "partialEnd", OptionalLong.of(got.partialEnd()));
            checkInstant(want, "centralBegin", got.centralBegin());
            checkInstant(want, "centralEnd", got.centralEnd());
            checkNumber(want, "obscuration", got.obscuration());
            checkNumber(want, "magnitude", got.magnitude());
            checkNumber(want, "peakAltitude", got.peakAltitude());
            checkNumber(want, "beginAltitude", got.beginAltitude());
            checkNumber(want, "endAltitude", got.endAltitude());
            checkNumber(want, "peakAzimuth", got.peakAzimuth());
        }
        assertTrue(none > 0 && none < 40);
    }

    @Test
    void eclipseSearchesMatchTypeScript() {
        Golden golden = Golden.read("astronomy/eclipse-golden.json");
        for (Golden c : list(golden, "published", 88)) {
            long seed = c.get("seed").whole();
            GeoLocation place = site(golden, c);
            checkInfo(c.get("info"), c.get("fn").str().equals("lunar")
                ? Eclipse.getUpcomingLunarEclipse(e, seed - 3 * DAY, place, 6, language(c))
                : Eclipse.getUpcomingSolarEclipse(e, seed - 2 * DAY, place, 5, language(c)));
        }
        for (Golden c : list(golden, "duringDay", 60)) {
            long sunrise = c.get("sunrise").whole();
            checkInfo(c.get("info"),
                Eclipse.getEclipseDuringDay(e, sunrise, sunrise + DAY, site(golden, c), Language.EN));
        }
        for (Golden c : list(golden, "horizon", 160)) {
            long ms = c.get("ms").whole();
            GeoLocation place = site(golden, c);
            assertEquals(c.get("sun").value(), Eclipse.isBodyAboveHorizon(e, ms, place, HorizonBody.SUN));
            assertEquals(c.get("moon").value(), Eclipse.isBodyAboveHorizon(e, ms, place, HorizonBody.MOON));
        }
        for (Golden c : list(golden, "anyPhase", 48)) {
            GeoLocation place = site(golden, c);
            EclipseInfo info =
                Eclipse.getUpcomingLunarEclipse(e, c.get("seed").whole() - 3 * DAY, place, 6, Language.EN);
            assertEquals(c.get("visible").value(),
                info == null ? null : Eclipse.isEclipseVisibleAnyPhase(e, info, place));
        }
    }

    private static GeoLocation place(Golden of) {
        List<Golden> parts = of.get("place").items();
        return new GeoLocation(parts.get(0).num(), parts.get(1).num(), (Double) parts.get(2).value());
    }

    /** Checks the value of a case, or that it is refused alike. The TypeScript has no code for some errors. */
    private static <T> void checkOutcome(Golden of, Supplier<T> call, Consumer<T> check) {
        if (!of.keys().contains("refused")) {
            check.accept(call.get());
            return;
        }
        PanchangException error = assertThrows(PanchangException.class, call::get, of.toString());
        String code = of.get("refused").items().get(0).str();
        assertEquals(code.equals("RangeError") ? "INVALID_INPUT" : code, error.code().name());
        assertEquals(of.get("refused").items().get(1).str(), error.getMessage());
    }

    /** An Invalid Date is no instant here. */
    private static void checkValue(Golden of, OptionalLong got) {
        Golden want = of.get("value");
        assertEquals("invalid".equals(want.value()) ? OptionalLong.empty() : wholeOrNull(want), got, of.toString());
    }

    /** NaN is null in JSON. */
    private static void checkNumber(Golden want, double got) {
        assertEquals(isNull(want) ? Double.NaN : want.num(), got);
    }

    @Test
    void cornersOfThePositionsAndSearchesMatchTypeScript() {
        Golden golden = Golden.read("astronomy/edges-golden.json");
        List<Golden> instants = list(golden, "instants", 6);
        List<Golden> obliquities = list(golden, "trueObliquityRadians", 6);
        Golden sidereal = golden.get("sidereal");
        assertEquals(AyanamsaType.values().length, sidereal.keys().size());
        for (int i = 0; i < instants.size(); i++) {
            long ms = instants.get(i).whole();
            checkNumber(obliquities.get(i), Topocentric.trueObliquityRadians(e, ms));
            for (AyanamsaType ayanamsa : AyanamsaType.values()) {
                Golden of = sidereal.get(ayanamsa.value());
                checkNumber(of.get("sun").items().get(i), Sun.getSiderealSunLongitude(e, ms, ayanamsa));
                checkNumber(of.get("moon").items().get(i), Moon.getSiderealMoonLongitude(e, ms, ayanamsa));
            }
        }

        for (Golden c : list(golden, "searches", 120)) {
            long from = c.get("from").whole();
            double limit = c.get("limit").num();
            GeoLocation place = place(c);
            checkOutcome(c, () -> switch (c.get("fn").str()) {
                case "computeSunrise" -> OptionalLong.of(Sunrise.computeSunrise(e, from, place, limit));
                case "computeSunset" -> OptionalLong.of(Sunrise.computeSunset(e, from, place, limit));
                case "getMoonrise" -> Moonrise.getMoonrise(e, from, place, limit);
                case "getMoonset" -> Moonrise.getMoonset(e, from, place, limit);
                default -> throw new IllegalArgumentException(c.toString());
            }, got -> checkValue(c, got));
        }
        for (Golden c : list(golden, "phases", 65)) {
            checkValue(c, Lunation.searchMoonPhase(
                e, c.get("target").num(), c.get("from").whole(), c.get("limit").num()));
        }
        for (Golden c : list(golden, "bounds", 14)) {
            assertEquals(List.of("invalid", "invalid"), c.get("value").value());
            assertEquals(PanchangErrorCode.SEARCH_DIVERGED, assertThrows(PanchangException.class,
                () -> NewMoon.boundingNewMoons(e, c.get("at").whole())).code());
        }
        List<Golden> cached = list(golden, "cachedBounds", 66);
        NewMoonCache cache = new NewMoonCache();
        // The TypeScript asks for each end first, from the middle of its lunation.
        for (int i = 0; i < cached.size(); i += 11) {
            cache.bounding(e, cached.get(i).get("at").whole());
        }
        for (Golden c : cached) {
            List<Golden> want = c.get("value").items();
            assertEquals(new NewMoonBounds(want.get(0).whole(), want.get(1).whole()),
                cache.bounding(e, c.get("at").whole()), c.toString());
            assertEquals(c.get("hits").whole(), cache.hits(), c.toString());
        }
        Zones zones = Zones.system();
        for (Golden c : list(golden, "phaseLists", 14)) {
            checkOutcome(c, () -> phaseList(c, zones), got -> assertEquals(
                c.get("value").items().stream().map(v -> v.items().get(0).str() + v.items().get(1).whole()).toList(),
                got.stream().map(v -> v.phase().value() + v.time().toEpochMilli()).toList()));
        }
    }

    private List<MoonPhaseEvent> phaseList(Golden of, Zones zones) {
        if (of.keys().contains("start")) {
            return MoonPhase.computeMoonPhasesInRange(e, of.get("start").whole(), of.get("end").whole());
        }
        Timezone timezone = of.get("timezone").value() instanceof Double minutes
            ? new Timezone.Offset(minutes.intValue())
            : new Timezone.Name(of.get("timezone").str());
        return MoonPhase.computeMoonPhasesForYear(e, (int) of.get("year").whole(), timezone, zones);
    }

    @Test
    void cornersOfTheEclipseSearchesMatchTypeScript() {
        Golden golden = Golden.read("astronomy/edges-golden.json");
        int[] hiddenPeaks = {0};
        for (Golden c : list(golden, "eclipses", 92)) {
            long from = c.get("from").whole();
            double within = c.get("within").num();
            GeoLocation place = place(c);
            checkOutcome(c, () -> c.get("fn").str().equals("solar")
                ? Eclipse.getUpcomingSolarEclipse(e, from, place, within, language(c))
                : Eclipse.getUpcomingLunarEclipse(e, from, place, within, language(c)), got -> {
                    checkInfo(c.get("value"), got);
                    if (got != null) {
                        assertEquals(c.get("anyPhase").value(), Eclipse.isEclipseVisibleAnyPhase(e, got, place));
                        hiddenPeaks[0] += got.visibleFromLocation() ? 0 : 1;
                    }
                });
        }
        assertTrue(hiddenPeaks[0] >= 40);

        LongitudeCache cache = new LongitudeCache(e, AyanamsaType.LAHIRI, LongitudeCacheMode.INTERPOLATED);
        Map<String, SyzygyLongitudes> kinds = Map.of(
            "interpolated", new SyzygyLongitudes(cache::getTropicalMoon, cache::getTropicalSun),
            "never", new SyzygyLongitudes(ms -> 10, ms -> 0),
            "opposite", new SyzygyLongitudes(
                ms -> Moon.getTropicalMoonLongitude(e, ms) + 180, ms -> Sun.getTropicalSunLongitude(e, ms)));
        for (Golden c : list(golden, "days", 198)) {
            SyzygyLongitudes longitudes = kinds.get(c.get("longitudes").str());
            assertEquals(c.get("longitudes").str().equals("direct"), longitudes == null);
            long sunrise = c.get("sunrise").whole();
            long next = c.get("next").whole();
            checkOutcome(c, () -> longitudes == null
                ? Eclipse.getEclipseDuringDay(e, sunrise, next, place(c), Language.EN)
                : Eclipse.getEclipseDuringDay(e, sunrise, next, place(c), Language.EN, longitudes),
                got -> checkInfo(c.get("value"), got));
        }
    }
}

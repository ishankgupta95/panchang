package io.github.ishankgupta95.panchang.internal.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.core.Samvat;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.utils.Cancel;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Calendar.ConvertOptions;
import io.github.ishankgupta95.panchang.types.Calendar.FestivalDay;
import io.github.ishankgupta95.panchang.types.Calendar.HinduCalendarCoords;
import io.github.ishankgupta95.panchang.types.Calendar.HinduDateCoords;
import io.github.ishankgupta95.panchang.types.Calendar.SankrantiEvent;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The golden {@code yearly}, which has the listings of a year and the converters. */
class GoldensTest {
    private static final Golden GOLDEN = Golden.read("calendar/yearly-golden.json");

    private static List<Golden> cases(String name, int count) {
        List<Golden> cases = GOLDEN.get(name).items();
        assertEquals(count, cases.size(), name);
        return cases;
    }

    /** The offset or the name a golden has for a time zone. */
    static Timezone timezone(Golden golden) {
        return golden.value() instanceof String name ? Timezone.name(name) : Timezone.offset((int) golden.whole());
    }

    /** The golden's text for a failure. */
    private static String tag(PanchangException error) {
        return "error:" + (error.code() == PanchangErrorCode.INVALID_INPUT ? "RangeError" : error.code().value());
    }

    /** The names the TypeScript still knows, which only the goldens have. */
    static FestivalRegion region(String name) {
        return switch (name) {
            case "tamil" -> FestivalRegion.TAMIL_NADU;
            case "bengal" -> FestivalRegion.WEST_BENGAL;
            case "north-india" -> FestivalRegion.ALL;
            default -> Golden.member(FestivalRegion.class, name);
        };
    }

    private static long midnight(String date) {
        return LocalDate.parse(date).toEpochDay() * 86_400_000L;
    }

    private static String orN(Instant instant) {
        return instant == null ? "n" : Long.toString(instant.toEpochMilli());
    }

    private static String joined(List<Instant> dates) {
        return dates.stream().map(GoldensTest::orN).collect(Collectors.joining(","));
    }

    private static void checkInstants(Golden want, List<Instant> dates, String what) {
        want.check(dates.stream().map(date -> (double) date.toEpochMilli()).toList(), what);
    }

    private static Golden located(String name) {
        return GOLDEN.get("locations").items().stream()
            .filter(l -> l.get("name").str().equals(name)).findFirst().orElseThrow();
    }

    private static String sha(List<String> lines) {
        Digest digest = new Digest();
        lines.forEach(digest::pushText);
        return digest.hex();
    }

    private static String festival(FestivalDay day) {
        return day.date().toEpochMilli() + "|" + day.festival().key();
    }

    private record LocationYear(Golden location, int year, Golden want) {
    }

    private static String checkYear(LocationYear row) {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        GeoLocation at = row.location.place();
        Golden want = row.want;
        int year = row.year;
        YearlyListingOptions options = YearlyListingOptions.of(timezone(row.location.get("timezone")));
        String label = row.location.get("name").str() + "|" + year;
        assertEquals(want.get("label").str(), label);

        List<Instant> ekadashi =
            Yearly.computeEkadashiDatesForYear(e, zones, year, at, options, Cancel.NEVER);
        checkInstants(want.get("ekadashi"), ekadashi, label);
        StringBuilder line = new StringBuilder(label + " E:" + joined(ekadashi) + " ");

        List<SankrantiEvent> sankrantis =
            Yearly.computeSankrantisForYear(e, zones, year, at, options, Cancel.NEVER);
        assertEquals(want.get("sankrantis").items().size(), sankrantis.size(), label);
        for (SankrantiEvent s : sankrantis) {
            line.append(orN(s.date())).append('/').append(orN(s.moment())).append('/')
                .append(s.rashi()).append('/').append(s.rashiName()).append(';');
        }

        List<EclipseInfo> eclipses =
            Yearly.computeEclipsesForYear(e, zones, year, at, options.timezone(), Cancel.NEVER);
        List<Golden> wanted = want.get("eclipses").items();
        assertEquals(wanted.size(), eclipses.size(), label);
        for (int i = 0; i < wanted.size(); i++) {
            EclipseInfo got = eclipses.get(i);
            assertEquals(wanted.get(i).get("obscuration").num(), got.obscuration(), label);
            assertEquals(wanted.get(i).get("magnitude").num(), got.magnitude(), label);
            line.append(String.join("/", got.kind().value(), got.subtype().value(), orN(got.start()), orN(got.peak()),
                orN(got.end()), got.visibleFromLocation() ? "1" : "0", orN(got.sutakStart()), orN(got.sutakEnd())))
                .append(';');
        }

        List<FestivalDay> festivals =
            Yearly.computeFestivalsForYear(e, zones, year, at, options, Cancel.NEVER);
        assertEquals(want.get("festivalCount").whole(), festivals.size(), label);
        String first = festivals.isEmpty() ? "n" : festival(festivals.get(0));
        String last = festivals.isEmpty() ? "n" : festival(festivals.get(festivals.size() - 1));
        return line + "F:" + festivals.size() + "/" + first + "/" + last + "\n";
    }

    @Test
    void everyYearIsThatOfTheTypescript() {
        List<LocationYear> rows = new ArrayList<>();
        List<Golden> wanted = cases("cases", 14);
        for (Golden location : GOLDEN.get("locations").items()) {
            for (Golden year : location.get("years").items()) {
                rows.add(new LocationYear(location, (int) year.whole(), wanted.get(rows.size())));
            }
        }
        assertEquals(14, rows.size());
        assertEquals(GOLDEN.get("digest").str(),
            sha(rows.parallelStream().map(GoldensTest::checkYear).toList()));
    }

    private static String checkConversion(Golden c) {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        String key = c.get("key").str();
        String[] parts = key.split("\\|");
        Golden location = located(parts[0]);
        GeoLocation at = location.place();
        ConvertOptions options = ConvertOptions.of(timezone(location.get("timezone")));
        long ms = midnight(parts[1]);

        HinduCalendarCoords hindu;
        try {
            hindu = Convert.convertGregorianToHindu(e, zones, ms, at, options);
        } catch (PanchangException error) {
            assertEquals(c.get("hindu").str(), tag(error), key);
            return key + " " + tag(error) + "\n";
        }
        c.get("hindu").check(hindu, key);
        List<Instant> back = Convert.convertHinduToGregorian(e, zones, HinduDateCoords.from(hindu), at, options);
        checkInstants(c.get("roundTrip"), back, key);
        assertEquals(c.get("roundTripContains").bool(), back.contains(Instant.ofEpochMilli(ms)), key);
        return key + " " + String.join("/",
            "" + hindu.tithi(), "" + hindu.pakshaTithi(), hindu.paksha().value(), "" + hindu.masaIndex(),
            hindu.isAdhika() ? "1" : "0", "" + hindu.vikramSamvat(), "" + hindu.shakaSamvat(), "" + hindu.varaIndex(),
            hindu.tithiName(), hindu.masaName(), hindu.varaName()) + " " + joined(back) + "\n";
    }

    @Test
    void everyConversionIsThatOfTheTypescript() {
        List<String> lines =
            cases("convertCases", 182).parallelStream().map(GoldensTest::checkConversion).toList();
        assertEquals(GOLDEN.get("convertDigest").str(), sha(lines));
    }

    @Test
    void erasAndNewYearsAreThoseOfTheTypescript() {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        for (Golden c : cases("eras", 49)) {
            long ms = midnight(c.get("key").str());
            c.get("samvat").check(Samvat.computeSamvat(e, ms), c.get("key").str());
            assertEquals(c.get("kaliYuga").whole(), Convert.getKaliYugaYear(e, ms));
        }

        cases("newYears", 375).parallelStream().forEach(c -> {
            String key = c.get("key").str();
            String[] parts = key.split("\\|");
            Golden location = located(parts[0]);
            Instant got = Convert.getHinduNewYear(e, zones, Integer.parseInt(parts[1]), region(parts[2]),
                location.place(), ConvertOptions.of(timezone(location.get("timezone"))));
            c.get("at").check(got == null ? null : (double) got.toEpochMilli(), key);
        });
    }

    @Test
    void upcomingEclipsesAreThoseOfTheTypescript() {
        cases("upcoming", 9).parallelStream().forEach(c -> {
            String key = c.get("key").str();
            String[] parts = key.split("\\|");
            List<EclipseInfo> got = Yearly.getUpcomingEclipses(new Ephemeris(), midnight(parts[1]),
                located(parts[0]).place(), Integer.parseInt(parts[2]), Cancel.NEVER);
            c.get("eclipses").check(got.stream().map(e -> String.join("/", e.kind().value(), e.subtype().value(),
                orN(e.peak()), e.visibleFromLocation() ? "1" : "0")).toList(), key);
        });
    }

    /** That a call stops at the third time it asks, and gives no part of its answer. */
    static void checkStops(String what, Consumer<BooleanSupplier> call) {
        AtomicInteger asked = new AtomicInteger();
        PanchangException error = assertThrows(PanchangException.class,
            () -> call.accept(() -> asked.incrementAndGet() > 2), what);
        assertEquals(PanchangErrorCode.CANCELLED, error.code(), what);
        assertEquals(3, asked.get(), what);
    }

    @Test
    void aLongListingCanBeStopped() {
        Ephemeris e = new Ephemeris();
        Zones zones = Zones.system();
        GeoLocation at = new GeoLocation(18.52, 73.86);
        YearlyListingOptions options = YearlyListingOptions.of(Timezone.offset(330));
        long from = JsDate.utcMs(2025, 0, 1);
        long to = JsDate.utcMs(2026, 0, 1);
        checkStops("ekadashi", stop -> Yearly.computeEkadashiDatesForYear(e, zones, 2025, at, options, stop));
        checkStops("sankrantis", stop -> Yearly.computeSankrantisForYear(e, zones, 2025, at, options, stop));
        checkStops("festivals", stop -> Yearly.computeFestivalsForYear(e, zones, 2025, at, options, stop));
        checkStops("festivals in a range",
            stop -> Yearly.computeFestivalsInRange(e, zones, from, to, at, options, stop));
        checkStops("eclipses", stop -> Yearly.computeEclipsesInRange(e, from, to, at, stop));
        checkStops("eclipses of a year",
            stop -> Yearly.computeEclipsesForYear(e, zones, 2025, at, options.timezone(), stop));
        checkStops("upcoming eclipses", stop -> Yearly.getUpcomingEclipses(e, from, at, 5, stop));

        // Ten days without an eclipse: before each step and before the look back, solar and then lunar.
        AtomicInteger asked = new AtomicInteger();
        assertEquals(List.of(), Yearly.computeEclipsesInRange(e, from, from + 10 * 86_400_000L, at, () -> {
            asked.incrementAndGet();
            return false;
        }));
        assertEquals(4, asked.get());
    }
}

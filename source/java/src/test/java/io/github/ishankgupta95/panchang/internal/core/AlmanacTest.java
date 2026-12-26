package io.github.ishankgupta95.panchang.internal.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Calendar.ConvertOptions;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangSection;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Against {@code testdata/almanac/}: the names and days others publish, which the goldens cannot hold because they are
 * the TypeScript's own.
 */
class AlmanacTest {
    private final Session session = new Session();
    private final Golden fixture = Golden.testData("almanac/almanac-ekadashi-names-2026-2027.json");

    private void check(
        Golden year, String date, String festival, String published, Language language, MasaSystem masa) {
        PanchangOptions options = PanchangOptions.of(Timezone.offset((int) year.get("timezone").whole()))
            .withLanguage(language).withMasaSystem(masa).withSections(List.of(PanchangSection.FESTIVALS));
        List<String> found = session
            .dailyPanchang(Instant.parse(date + "T12:00:00Z"), year.get("location").place(), options)
            .festivals().stream().filter(f -> f.key().equals(festival)).map(FestivalInfo::description).toList();
        Golden spellings = fixture.get("spellings").get(language.value());
        String expected = spellings.keys().contains(published) ? spellings.get(published).str() : published;
        assertEquals(List.of(expected), found, date + " " + festival + " " + masa);
    }

    @Test
    void ekadashiNamesAreTheAlmanacs() {
        int names = 0;
        for (Golden year : fixture.get("years").items()) {
            for (Golden fast : year.get("fasts").items()) {
                String date = fast.get("date").str();
                for (MasaSystem masa : MasaSystem.values()) {
                    check(year, date, "smarta_ekadashi", fast.get("name").str(), Language.EN, masa);
                    names++;
                }
                if (fast.keys().contains("hindi")) {
                    check(year, date, "smarta_ekadashi", fast.get("hindi").str(), Language.HI, MasaSystem.PURNIMANTA);
                    names++;
                }
            }
            for (Golden gauna : year.get("gauna").items()) {
                check(year, gauna.get("date").str(), "vaishnava_ekadashi", gauna.get("name").str(), Language.EN,
                    MasaSystem.PURNIMANTA);
                names++;
            }
        }
        // 24 and 25 fasts in two month systems, 24 in Hindi, 4 Gauna.
        assertEquals(126, names);
    }

    /** Each date is the festival's only day within three days of it. */
    @Test
    void festivalsFallOnThePublishedDays() {
        List<Golden> rows = Golden.testData("almanac/almanac-festival-selection-2026-09.json").get("dates").items();
        assertTrue(rows.size() >= 290, rows.size() + " dates");
        for (Golden row : rows) {
            String key = row.get("festival").str();
            int minutes = (int) row.get("timezone").whole();
            ZoneOffset zone = ZoneOffset.ofTotalSeconds(minutes * 60);
            LocalDate date = LocalDate.parse(row.get("date").str());
            Instant midnight = date.atStartOfDay(zone).toInstant();
            YearlyListingOptions options = YearlyListingOptions.of(Timezone.offset(minutes));
            if (row.keys().contains("region")) {
                options = options.withRegion(row.get("region").member(FestivalRegion.class));
            }
            List<LocalDate> found = session
                .festivalsInRange(
                    midnight.minus(Duration.ofDays(3)), midnight.plus(Duration.ofDays(3)), row.get("location").place(),
                    options)
                .stream().filter(day -> day.festival().key().equals(key))
                .map(day -> day.date().atOffset(zone).toLocalDate()).toList();
            assertEquals(List.of(date), found, key + " " + row.get("city").str());
        }
    }

    /** Each list holds every day of its festivals in that year, so a second one in another month shows. */
    @Test
    void festivalsOfAYearAreThePublishedLists() {
        List<Golden> lists = Golden.testData("almanac/almanac-festival-selection-2026-09.json").get("lists").items();
        assertTrue(lists.size() >= 12, lists.size() + " lists");
        for (Golden list : lists) {
            List<String> keys = list.get("keys").items().stream().map(Golden::str).toList();
            List<String> published = list.get("dates").items().stream().map(Golden::str).toList();
            int minutes = (int) list.get("timezone").whole();
            int year = (int) list.get("year").whole();
            List<String> found = session
                .festivalsForYear(year, list.get("location").place(), YearlyListingOptions.of(Timezone.offset(minutes)))
                .stream().filter(day -> keys.contains(day.festival().key()))
                .map(day -> day.date().atOffset(ZoneOffset.ofTotalSeconds(minutes * 60)).toLocalDate().toString())
                .toList();
            assertEquals(published, found, keys + " " + year);
        }
    }

    /** In UTC the day Purnima begins at Delhi in 2041 is a civil day whose sunrise is two tithis earlier. */
    @Test
    void aForeignZoneLosesNoSharadPurnima() {
        GeoLocation delhi = new GeoLocation(28.6139, 77.209);
        long found = session.festivalsForYear(2041, delhi, YearlyListingOptions.of(Timezone.offset(0))).stream()
            .filter(day -> day.festival().key().equals("sharad_purnima")).count();
        assertEquals(1, found);
    }

    @Test
    void odishasNewYearIsThePublishedDate() {
        Golden pana = Golden.testData("almanac/almanac-day-convention-2026-09.json").get("panaSankranti");
        ConvertOptions options = ConvertOptions.of(Timezone.offset((int) pana.get("timezone").whole()));
        int dates = 0;
        for (Golden entry : pana.get("entries").items()) {
            Instant day = session.hinduNewYear(
                (int) entry.get("year").whole(), FestivalRegion.ODISHA, pana.get("location").place(), options);
            assertEquals(entry.get("date").str(), day.atOffset(ZoneOffset.UTC).toLocalDate().toString());
            dates++;
        }
        assertEquals(18, dates);
    }
}

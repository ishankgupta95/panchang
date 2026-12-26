//! Against `testdata/almanac/`: the names and days others publish, which the goldens cannot hold because they
//! are the TypeScript's own.

use crate::json::Json;
use crate::session::Session;
use crate::testing::{for_each_in_parallel, member, place, read_test_data};
use crate::types::*;

#[test]
fn ekadashi_names_are_the_almanacs() {
    let text = read_test_data("almanac/almanac-ekadashi-names-2026-2027.json");
    let fixture = Json::parse(&text).unwrap();
    let session = Session::new();
    let check = |year: &Json, row: &Json, name: &str, festival: &str, language, masa_system| {
        let (date, published) = (row.get("date").str(), row.get(name).str());
        let part = |from: usize, to: usize| date[from..to].parse::<i32>().unwrap();
        let noon = JsDate::utc_time(part(0, 4), part(5, 7) - 1, part(8, 10), 12, 0, 0);
        let options = PanchangOptions {
            language,
            masa_system,
            sections: Some(vec![PanchangSection::Festivals]),
            ..PanchangOptions::new(year.get("timezone").whole() as i32)
        };
        let day = session.daily_panchang(noon, &place(year.get("location")), &options);
        let festivals = day.unwrap().unwrap().festivals;
        let found = festivals.iter().filter(|f| f.key == festival);
        let found: Vec<&str> = found.map(|f| f.description.as_deref().unwrap()).collect();
        let spellings = fixture.get("spellings").get(language.as_str());
        let expected = spellings.field(published).map_or(published, Json::str);
        assert_eq!(found, [expected], "{date} {festival} {masa_system:?}");
    };

    let mut names = 0;
    for year in fixture.get("years").items() {
        for fast in year.get("fasts").items() {
            for &masa_system in MasaSystem::ALL {
                check(
                    year,
                    fast,
                    "name",
                    "smarta_ekadashi",
                    Language::En,
                    masa_system,
                );
                names += 1;
            }
            if fast.field("hindi").is_some() {
                check(
                    year,
                    fast,
                    "hindi",
                    "smarta_ekadashi",
                    Language::Hi,
                    MasaSystem::Purnimanta,
                );
                names += 1;
            }
        }
        for gauna in year.get("gauna").items() {
            check(
                year,
                gauna,
                "name",
                "vaishnava_ekadashi",
                Language::En,
                MasaSystem::Purnimanta,
            );
            names += 1;
        }
    }
    // 24 and 25 fasts in two month systems, 24 in Hindi, 4 Gauna.
    assert_eq!(names, 126);
}

/// Each date is the festival's only day within three days of it.
#[test]
fn festivals_fall_on_the_published_days() {
    const DAY_MS: i64 = 86_400_000;
    let text = read_test_data("almanac/almanac-festival-selection-2026-09.json");
    let fixture = Json::parse(&text).unwrap();
    let rows = fixture.get("dates").items();
    assert!(rows.len() >= 290, "{} dates", rows.len());
    for_each_in_parallel(rows, |row| {
        let (key, date) = (row.get("festival").str(), row.get("date").str());
        let part = |from: usize, to: usize| date[from..to].parse::<i32>().unwrap();
        let minutes = row.get("timezone").whole() as i32;
        let zone = i64::from(minutes) * 60_000;
        let midnight =
            JsDate::utc_time(part(0, 4), part(5, 7) - 1, part(8, 10), 0, 0, 0).ms() - zone;
        let region = row.field("region").map_or(FestivalRegion::All, |region| {
            member(FestivalRegion::ALL, region.str())
        });
        let options = YearlyListingOptions {
            region,
            ..YearlyListingOptions::new(minutes)
        };
        let days = Session::new().festivals_in_range(
            JsDate::from_ms(midnight - 3 * DAY_MS),
            JsDate::from_ms(midnight + 3 * DAY_MS),
            &place(row.get("location")),
            &options,
        );
        let found: Vec<String> = { days.unwrap().iter() }
            .filter(|day| day.festival.key == key)
            .map(|day| JsDate::from_ms(day.date.ms() + zone).to_string()[..10].to_owned())
            .collect();
        assert_eq!(found, [date], "{key} {}", row.get("city").str());
    });
}

/// Each list holds every day of its festivals in that year, so a second one in another month shows.
#[test]
fn festivals_of_a_year_are_the_published_lists() {
    let text = read_test_data("almanac/almanac-festival-selection-2026-09.json");
    let fixture = Json::parse(&text).unwrap();
    let lists = fixture.get("lists").items();
    assert!(lists.len() >= 12, "{} lists", lists.len());
    for_each_in_parallel(lists, |list| {
        let keys: Vec<&str> = list.get("keys").items().iter().map(Json::str).collect();
        let published: Vec<&str> = list.get("dates").items().iter().map(Json::str).collect();
        let minutes = list.get("timezone").whole() as i32;
        let year = list.get("year").whole() as i32;
        let days = Session::new().festivals_for_year(
            year,
            &place(list.get("location")),
            &YearlyListingOptions::new(minutes),
        );
        let found: Vec<String> = { days.unwrap().iter() }
            .filter(|day| keys.iter().any(|&key| day.festival.key == key))
            .map(|day| {
                let local = day.date.ms() + i64::from(minutes) * 60_000;
                JsDate::from_ms(local).to_string()[..10].to_owned()
            })
            .collect();
        assert_eq!(found, published, "{keys:?} {year}");
    });
}

/// In UTC the day Purnima begins at Delhi in 2041 is a civil day whose sunrise is two tithis earlier.
#[test]
fn a_foreign_zone_loses_no_sharad_purnima() {
    let delhi = GeoLocation::new(28.6139, 77.209);
    let options = YearlyListingOptions::new(0);
    let days = Session::new().festivals_for_year(2041, &delhi, &options);
    let days = days.unwrap();
    let found = days.iter().filter(|d| d.festival.key == "sharad_purnima");
    assert_eq!(found.count(), 1);
}

#[test]
fn odishas_new_year_is_the_published_date() {
    let text = read_test_data("almanac/almanac-day-convention-2026-09.json");
    let fixture = Json::parse(&text).unwrap();
    let pana = fixture.get("panaSankranti");
    let session = Session::new();
    let options = ConvertOptions::new(pana.get("timezone").whole() as i32);
    let place = place(pana.get("location"));
    let mut dates = 0;
    for entry in pana.get("entries").items() {
        let year = entry.get("year").whole() as i32;
        let day = session.hindu_new_year(year, FestivalRegion::Odisha, &place, &options);
        let found = day.unwrap().unwrap().to_string();
        assert_eq!(&found[..10], entry.get("date").str());
        dates += 1;
    }
    assert_eq!(dates, 18);
}

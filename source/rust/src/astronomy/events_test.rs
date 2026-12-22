//! `riseset-golden.json` and `lunation-golden.json`.

use super::ephemeris::Ephemeris;
use super::lunation::{
    moon_sun_elongation, next_moon_quarter, search_moon_phase, search_moon_quarter,
};
use super::moon_phase::{compute_moon_phases_for_year, compute_moon_phases_in_range};
use super::moonrise::{get_moonrise, get_moonset};
use super::new_moon::{bounding_new_moons, NewMoonBounds, NewMoonCache};
use super::rise_set::{day_events, Direction, RiseSetBody, RiseSetKey};
use super::rise_set_cache::{canonical_day_events, resolve_event};
use super::sunrise::{compute_sunrise, compute_sunset};
use crate::json::Json;
use crate::testing::read_golden;
use crate::types::{GeoLocation, MoonPhaseEvent, PanchangErrorCode, Timezone};
use crate::utils::timezone::utc_date_ms;
use crate::utils::zones::Zones;

fn body(case: &Json) -> RiseSetBody {
    match case.get("body").str() {
        "sun" => RiseSetBody::Sun,
        "moon" => RiseSetBody::Moon,
        other => panic!("{other}"),
    }
}

fn direction(case: &Json) -> Direction {
    match case.get("direction").num() {
        1.0 => Direction::Rise,
        -1.0 => Direction::Set,
        other => panic!("{other}"),
    }
}

fn place(golden: &Json, name: &str) -> GeoLocation {
    let found = golden.get("locations").items().iter();
    location(
        found
            .into_iter()
            .find(|l| l.get("name").str() == name)
            .unwrap(),
    )
}

fn location(of: &Json) -> GeoLocation {
    GeoLocation {
        latitude: of.get("latitude").num(),
        longitude: of.get("longitude").num(),
        elevation: Some(of.get("elevation").num()),
    }
}

fn whole(value: &Json) -> i64 {
    let ms = value.num() as i64;
    assert_eq!(ms as f64, value.num());
    ms
}

fn whole_or_null(value: &Json) -> Option<i64> {
    (!matches!(value, Json::Null)).then(|| whole(value))
}

fn bits(values: &[f64]) -> Vec<u64> {
    values.iter().map(|x| x.to_bits()).collect()
}

fn nums(list: &Json) -> Vec<f64> {
    list.items().iter().map(Json::num).collect()
}

#[test]
fn days_of_rise_and_set_match_typescript() {
    let golden = read_golden("astronomy/riseset-golden.json");
    let e = Ephemeris::new();
    let days = golden.get("dayCases").items();
    let canonical = golden.get("canonicalCases").items();
    assert_eq!((days.len(), canonical.len()), (560, 28));
    for case in days {
        let day = whole(case.get("dayIndex"));
        let got = day_events(&e, body(case), direction(case), &location(case), day);
        assert_eq!(bits(&got), bits(&nums(case.get("events"))), "{case:?}");
    }
    for case in canonical {
        let day = whole(case.get("dayIndex"));
        let place = place(&golden, case.get("location").str());
        let got = canonical_day_events(&e, body(case), direction(case), &place, day);
        assert_eq!(bits(&got), bits(&nums(case.get("events"))), "{case:?}");
    }
}

/// Two of these ports' keys are equal exactly when the TypeScript's two strings are.
#[test]
fn rise_and_set_keys_are_equal_when_typescripts_are() {
    let golden = read_golden("astronomy/riseset-golden.json");
    let cases = golden.get("keyCases").items();
    assert_eq!(cases.len(), 6);
    let key = |case: &Json| {
        let inputs = case.get("inputs");
        let day = whole(inputs.get("dayIndex"));
        let scan = RiseSetKey::new(body(inputs), &location(inputs), day);
        (scan, direction(inputs))
    };
    for a in cases {
        for b in cases {
            let same = |name: &str| a.get(name).str() == b.get(name).str();
            assert_eq!(key(a).0 == key(b).0, same("scanKey"), "{a:?} {b:?}");
            assert_eq!(key(a) == key(b), same("eventKey"), "{a:?} {b:?}");
        }
    }
    let at = |latitude: f64, elevation: Option<f64>| {
        let place = GeoLocation {
            latitude,
            longitude: 0.0,
            elevation,
        };
        RiseSetKey::new(RiseSetBody::Sun, &place, 1)
    };
    assert!(at(0.0, None) == at(-0.0, Some(-0.0)));
    assert!(at(0.0, None) != at(f64::MIN_POSITIVE, None));
}

#[test]
fn rise_and_set_searches_match_typescript() {
    let golden = read_golden("astronomy/riseset-golden.json");
    let e = Ephemeris::new();
    let resolve = golden.get("resolveCases").items();
    let mut empty = 0;
    for case in resolve {
        let place = place(&golden, case.get("location").str());
        let from = whole(case.get("fromMs"));
        let limit = case.get("limitDays").num();
        let got = resolve_event(&e, body(case), direction(case), from, &place, limit).unwrap();
        assert_eq!(got, whole_or_null(case.get("result")), "{case:?}");
        empty += usize::from(got.is_none());
    }
    assert!(empty > 0 && empty < resolve.len() && resolve.len() == 672);

    let wrappers = golden.get("wrapperCases").items();
    assert_eq!(wrappers.len(), 140);
    let (mut refused, mut empty) = (0, 0);
    for case in wrappers {
        let place = place(&golden, case.get("location").str());
        let from = whole(case.get("fromMs"));
        let limit = case.get("limitDays").num();
        let got = match case.get("fn").str() {
            "computeSunrise" => compute_sunrise(&e, from, &place, limit).map(Some),
            "computeSunset" => compute_sunset(&e, from, &place, limit).map(Some),
            "getMoonrise" => get_moonrise(&e, from, &place, limit),
            "getMoonset" => get_moonset(&e, from, &place, limit),
            other => panic!("{other}"),
        };
        match got {
            Ok(ms) => {
                assert!(matches!(case.get("error"), Json::Null), "{case:?}");
                assert_eq!(ms, whole_or_null(case.get("result")), "{case:?}");
                empty += usize::from(ms.is_none());
            }
            Err(error) => {
                assert_eq!(error.code().as_str(), case.get("error").str(), "{case:?}");
                refused += 1;
            }
        }
    }
    assert!(refused > 0 && empty > 0 && refused + empty < wrappers.len());
}

#[test]
fn a_search_stops_at_the_range_of_the_solver() {
    const DAY: i64 = 86_400_000;
    let e = Ephemeris::new();
    let pune = GeoLocation {
        latitude: 18.52,
        longitude: 73.86,
        elevation: None,
    };
    let last = (1_i64 << 52) / DAY - 1;
    let at = |from: i64| {
        let (body, direction) = (RiseSetBody::Sun, Direction::Rise);
        resolve_event(&e, body, direction, from, &pune, 0.0).map_err(|e| e.code())
    };
    assert!(at((last - 1) * DAY).is_ok());
    for from in [(last + 1) * DAY - 1, -(last + 2) * DAY, i64::MAX, i64::MIN] {
        assert_eq!(at(from), Err(PanchangErrorCode::InvalidDate));
    }
}

#[test]
fn moon_phases_match_typescript() {
    let golden = read_golden("astronomy/lunation-golden.json");
    let e = Ephemeris::new();
    let instants: Vec<i64> = golden.get("instants").items().iter().map(whole).collect();
    let each = |key: &str| {
        let list = golden.get(key).items();
        assert_eq!(list.len(), instants.len());
        instants.iter().copied().zip(list)
    };
    assert_eq!(instants.len(), 421);

    for (ms, want) in each("elongation") {
        let got = moon_sun_elongation(&e, ms);
        assert_eq!(got.to_bits(), want.num().to_bits(), "elongation at {ms}");
    }
    let searches = golden.get("searches");
    let targets = [
        ("t0", 0.0, 45.0),
        ("t90", 90.0, 45.0),
        ("t180", 180.0, 45.0),
        ("t270", 270.0, 45.0),
        ("t137.5", 137.5, 45.0),
        ("t0_narrow", 0.0, 0.5),
    ];
    assert_eq!(searches.entries().len(), targets.len());
    for (name, target, limit) in targets {
        let list = searches.get(name).items();
        assert_eq!(list.len(), instants.len());
        for (&ms, want) in instants.iter().zip(list) {
            let got = search_moon_phase(&e, target, ms, limit);
            assert_eq!(got, whole_or_null(want), "{name} from {ms}");
        }
    }
    for (ms, want) in each("quarters") {
        let first = search_moon_quarter(&e, ms).unwrap();
        let next = next_moon_quarter(&e, first).unwrap();
        let got = [
            i64::from(first.quarter),
            first.time,
            i64::from(next.quarter),
            next.time,
        ];
        let want = ["quarter", "time", "nextQuarter", "nextTime"].map(|key| whole(want.get(key)));
        assert_eq!(got, want, "quarter from {ms}");
    }
    let bounds = |of: &Json| NewMoonBounds {
        prev: whole(of.get("prev")),
        next: whole(of.get("next")),
    };
    for (ms, want) in each("bounds") {
        assert_eq!(bounding_new_moons(&e, ms).unwrap(), bounds(want), "{ms}");
    }
    let mut cache = NewMoonCache::default();
    for (ms, want) in each("cached") {
        assert_eq!(cache.bounding(&e, ms).unwrap(), bounds(want), "{ms}");
    }
    assert!(cache.hits > 0 && cache.hits + cache.misses == instants.len());
}

#[test]
fn lists_of_moon_phases_match_typescript() {
    let golden = read_golden("astronomy/lunation-golden.json");
    let e = Ephemeris::new();
    let check = |got: Vec<MoonPhaseEvent>, case: &Json| {
        let want = case.get("events").items();
        assert!(want.len() > 40);
        assert_eq!(got.len(), want.len(), "{}", case.get("year").num());
        for (got, want) in got.iter().zip(want) {
            assert_eq!(got.phase.as_str(), want.get("phase").str());
            assert_eq!(got.time.ms(), whole(want.get("time")));
        }
    };
    let ranges = golden.get("phasesInRange").items();
    assert_eq!(ranges.len(), 5);
    for case in ranges {
        let year = case.get("year").num() as i32;
        let (start, end) = (utc_date_ms(year, 0, 1), utc_date_ms(year + 1, 0, 1) - 1);
        check(compute_moon_phases_in_range(&e, start, end).unwrap(), case);
    }
    let years = golden.get("phasesForYear").items();
    assert_eq!(years.len(), 4);
    let zones = Zones::system();
    for case in years {
        let timezone = match case.get("timezone") {
            Json::Number(minutes) => Timezone::Offset(*minutes as i32),
            name => Timezone::from(name.str()),
        };
        let year = case.get("year").num() as i32;
        check(
            compute_moon_phases_for_year(&e, year, &timezone, &zones).unwrap(),
            case,
        );
    }
    let refused = compute_moon_phases_in_range(&e, 1, 0).unwrap_err();
    assert_eq!(refused.code(), PanchangErrorCode::InvalidInput);
}

//! What the TypeScript does not have, and so no golden shows: stopping a call, the clock, indented JSON.

use std::sync::atomic::{AtomicU32, Ordering};
use std::sync::Arc;

use panchang::types::*;
use panchang::Session;

const YEAR: i32 = 2026;

fn pune() -> GeoLocation {
    GeoLocation::new(18.5204, 73.8567)
}

/// Makes every call that can take long, one after the other, and hands each result to `check`.
fn long_calls(session: &Session, check: impl Fn(&str, Result<(), PanchangError>)) {
    let (from, to) = (JsDate::utc(YEAR, 1, 1), JsDate::utc(YEAR, 7, 30));
    let zone = Timezone::from(330);
    let listing = YearlyListingOptions::new(330);
    let scoring = MuhurtaScoreOptions::new(330);
    let rule = panchang::stock_muhurta_rule("vivah").unwrap();
    let place = &pune();
    let festivals = BuildFestivalsTableOptions::new(*place, 330, YEAR, YEAR);
    let eclipses = BuildEclipsesTableOptions::new(*place, 330, YEAR, YEAR);
    let muhurta = BuildMuhurtaTableOptions::new(rule.clone(), *place, 330, YEAR, YEAR);
    macro_rules! each {
        ($($name:ident($($arg:expr),*);)*) => {
            $(check(stringify!($name), session.$name($($arg),*).map(|_| ()));)*
        };
    }
    each! {
        upcoming_eclipses(from, place, 10);
        eclipses_in_range(from, to, place);
        eclipses_for_year(YEAR, place, &zone);
        ekadashi_dates_for_year(YEAR, place, &listing);
        sankrantis_for_year(YEAR, place, &listing);
        festivals_in_range(from, to, place, &listing);
        festivals_for_year(YEAR, place, &listing);
        auspicious_dates_in_range(&rule, from, to, place, &scoring);
        auspicious_dates_for_year(YEAR, &rule, place, &scoring);
        build_festivals_table(&festivals);
        build_eclipses_table(&eclipses);
        build_muhurta_table(&muhurta);
    }
}

#[test]
fn every_long_call_can_be_stopped() {
    let session = Session::new();
    let asked = Arc::new(AtomicU32::new(0));
    let count = Arc::clone(&asked);
    // Not at once: a call that asks only at its start would run on.
    let stoppable = session.stopping_when(move || count.fetch_add(1, Ordering::Relaxed) % 3 == 2);
    long_calls(&stoppable, |name, result| {
        let error = result.expect_err(name);
        assert_eq!(error.code(), PanchangErrorCode::Cancelled, "{name}");
        assert_eq!(asked.swap(0, Ordering::Relaxed), 3, "{name}");
    });
    // The session it came from does not ask, and what was stopped has left nothing wrong behind.
    let listing = YearlyListingOptions::new(330);
    let festivals = |session: &Session| {
        let days = session.festivals_for_year(YEAR, &pune(), &listing);
        days.unwrap()
    };
    assert_eq!(festivals(&session), festivals(&Session::new()));
    long_calls(&session, |name, result| assert!(result.is_ok(), "{name}"));
}

#[test]
fn now_is_the_time_of_the_system() {
    let before: JsDate = std::time::SystemTime::now().into();
    let now = JsDate::now();
    assert!(before <= now && now <= std::time::SystemTime::now().into());
}

#[test]
fn json_is_on_one_line_or_indented() {
    let options = BuildMoonPhasesTableOptions::new(330, 2026, 2027);
    let table = Session::new().build_moon_phases_table(&options).unwrap();
    let range = panchang::tables::read_moon_phases_year_range(&table.into());
    assert_eq!(panchang::to_json(&range), r#"{"start":2026,"end":2027}"#);
    let indented = "{\n  \"start\": 2026,\n  \"end\": 2027\n}";
    assert_eq!(panchang::to_json_pretty(&range), indented);
}

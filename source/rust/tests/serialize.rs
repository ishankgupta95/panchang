//! `serde` has the keys, their order and the texts of `to_json`. Only its numbers are its own: `1.0` for `1`.
#![cfg(feature = "serde")]

use panchang::types::*;
use panchang::{to_json, Session, WriteJson};
use serde::Serialize;

/// `to_json` writes a whole number without a point.
fn as_ours(json: &str) -> String {
    let mut out = String::new();
    let mut quoted = false;
    let mut rest = json;
    while let Some(c) = rest.chars().next() {
        rest = &rest[c.len_utf8()..];
        if c == '"' {
            quoted = !quoted;
        }
        let ends = |text: &str| text.is_empty() || text.starts_with([',', '}', ']']);
        if !quoted && c == '.' && rest.starts_with('0') && ends(&rest[1..]) {
            rest = &rest[1..];
            continue;
        }
        out.push(c);
    }
    out
}

fn check<T: Serialize + WriteJson>(value: &T) {
    let ours = to_json(value);
    assert!(
        !ours.contains('\\'),
        "a text with an escape, which this test cannot read"
    );
    assert_eq!(as_ours(&serde_json::to_string(value).unwrap()), ours);
}

#[test]
fn serde_gives_the_keys_and_values_of_to_json() {
    let session = Session::new();
    let pune = GeoLocation::new(18.5204, 73.8567);
    let date = JsDate::utc(2026, 0, 14);
    let options = PanchangOptions::new(330);
    for day in 0..30 {
        let date = JsDate::from_ms(date.ms() + day * 86_400_000);
        check(&session.daily_panchang(date, &pune, &options).unwrap());
    }
    let instant = InstantPanchangOptions::default();
    check(&session.instant_panchang(date, &pune, &instant).unwrap());
    let birth = BirthChartOptions::default();
    let chart = session.rashi_chart(date, &pune, &birth).unwrap();
    check(&chart);
    check(&session.shadbala(date, &pune, &birth).unwrap());
    check(&session.navamsa(date, &pune, &birth).unwrap());
    check(&session.varshaphala(date, 30, &pune, &birth).unwrap());
    check(&panchang::ashtakavarga(
        &chart,
        AshtakavargaOptions::default(),
    ));
    check(&panchang::argala(&chart, ArgalaOptions::default()));
    check(&panchang::jaimini_karakas(&chart).unwrap());
    check(&panchang::kp_significators(&chart).unwrap());
    check(&panchang::vimshottari_dasha(date, 100.0, date).unwrap());
    let name = |i: i32| Text::from(i.to_string());
    let quality = |q: ChoghadiyaQuality| Text::from(q.as_str());
    let later = JsDate::from_ms(date.ms() + 43_200_000);
    let next = JsDate::from_ms(date.ms() + 86_400_000);
    check(&panchang::do_ghati(date, later, next, &name, &quality).unwrap());
    check(&panchang::gowri_panchangam(date, later, next, 3, &name, &quality).unwrap());

    let festivals = BuildFestivalsTableOptions::new(pune, 330, 2026, 2026);
    check(&session.build_festivals_table(&festivals).unwrap());
    let eclipses = BuildEclipsesTableOptions::new(pune, 330, 2026, 2028);
    check(&session.build_eclipses_table(&eclipses).unwrap());
    let phases = BuildMoonPhasesTableOptions::new(330, 2026, 2026);
    check(&session.build_moon_phases_table(&phases).unwrap());
    let rule = panchang::stock_muhurta_rule("vivah").unwrap();
    let muhurta = BuildMuhurtaTableOptions::new(rule, pune, 330, 2026, 2026);
    check(&session.build_muhurta_table(&muhurta).unwrap());
}

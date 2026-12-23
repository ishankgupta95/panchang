//! The golden `yearly`, which has the listings of a year and the converters.

use std::fmt::Write as _;

use super::convert::*;
use super::yearly::*;
use crate::astronomy::ephemeris::Ephemeris;
use crate::core::samvat::compute_samvat;
use crate::jsnum::utc_ms;
use crate::json::Json;
use crate::testing::{
    as_json, for_each_in_parallel, in_order, iso_ms, member, place, read_golden, sha,
};
use crate::types::*;
use crate::utils::cancel::NEVER;
use crate::utils::zones::Zones;

/// The offset or the name a golden has for a time zone.
pub(super) fn timezone(json: &Json) -> Timezone {
    match json {
        Json::String(name) => Timezone::from(name.as_str()),
        offset => Timezone::Offset(offset.whole() as i32),
    }
}

/// The golden's text for a failure.
fn tag(error: &PanchangError) -> String {
    match error.code() {
        PanchangErrorCode::InvalidInput => "error:RangeError".into(),
        code => format!("error:{code}"),
    }
}

/// The names the TypeScript still knows, which only the goldens have.
pub(super) fn region(name: &str) -> FestivalRegion {
    match name {
        "tamil" => FestivalRegion::TamilNadu,
        "bengal" => FestivalRegion::WestBengal,
        "north-india" => FestivalRegion::All,
        name => member(FestivalRegion::ALL, name),
    }
}

fn or_n(date: Option<JsDate>) -> String {
    date.map_or("n".into(), |date| date.ms().to_string())
}

fn joined(dates: &[JsDate]) -> String {
    let texts: Vec<_> = dates.iter().map(|d| d.ms().to_string()).collect();
    texts.join(",")
}

fn instants(dates: &[JsDate]) -> Json {
    Json::Array(dates.iter().map(|d| Json::Number(d.ms() as f64)).collect())
}

fn located<'a>(golden: &'a Json, name: &str) -> &'a Json {
    let mut all = golden.get("locations").items().iter();
    all.find(|l| l.get("name").str() == name).unwrap()
}

#[test]
fn every_year_is_that_of_the_typescript() {
    let golden = read_golden("calendar/yearly-golden.json");
    let mut years = Vec::new();
    for location in golden.get("locations").items() {
        for year in location.get("years").items() {
            years.push((location, year.whole() as i32));
        }
    }
    let cases = golden.get("cases").items();
    assert_eq!((years.len(), cases.len()), (14, 14));
    let rows: Vec<_> = years.into_iter().zip(cases).collect();

    let all = in_order(&rows, |((location, year), want)| {
        let (e, zones, at) = (Ephemeris::new(), Zones::system(), place(location));
        let options = YearlyListingOptions::new(timezone(location.get("timezone")));
        let label = format!("{}|{year}", location.get("name").str());
        assert_eq!(label, want.get("label").str());

        let ekadashi =
            compute_ekadashi_dates_for_year(&e, &zones, *year, &at, &options, NEVER).unwrap();
        assert_eq!(&instants(&ekadashi), want.get("ekadashi"), "{label}");
        let mut line = format!("{label} E:{} ", joined(&ekadashi));

        let sankrantis =
            compute_sankrantis_for_year(&e, &zones, *year, &at, &options, NEVER).unwrap();
        let wanted = want.get("sankrantis").items();
        assert_eq!(sankrantis.len(), wanted.len(), "{label}");
        for (got, want) in sankrantis.iter().zip(wanted) {
            assert_eq!(got.date.ms(), want.get("date").whole(), "{label}");
            assert_eq!(got.moment.ms(), want.get("moment").whole(), "{label}");
            assert_eq!(i64::from(got.rashi), want.get("rashi").whole(), "{label}");
            assert_eq!(got.rashi_name, want.get("rashiName").str(), "{label}");
            let (date, moment) = (got.date.ms(), got.moment.ms());
            write!(line, "{date}/{moment}/{}/{};", got.rashi, got.rashi_name).unwrap();
        }

        let timezone = &options.timezone;
        let eclipses = compute_eclipses_for_year(&e, &zones, *year, &at, timezone, NEVER).unwrap();
        let wanted = want.get("eclipses").items();
        assert_eq!(eclipses.len(), wanted.len(), "{label}");
        for (got, want) in eclipses.iter().zip(wanted) {
            assert_eq!(got.obscuration, want.get("obscuration").num(), "{label}");
            assert_eq!(got.magnitude, want.get("magnitude").num(), "{label}");
            write!(
                line,
                "{}/{}/{}/{}/{}/{}/{}/{};",
                got.kind,
                got.subtype,
                got.start.ms(),
                got.peak.ms(),
                got.end.ms(),
                i32::from(got.visible_from_location),
                or_n(got.sutak_start),
                or_n(got.sutak_end)
            )
            .unwrap();
        }

        let festivals =
            compute_festivals_for_year(&e, &zones, *year, &at, &options, NEVER).unwrap();
        let count = want.get("festivalCount").whole();
        assert_eq!(festivals.len() as i64, count, "{label}");
        let text = |day: Option<&FestivalDay>| {
            day.map_or("n".into(), |d| {
                format!("{}|{}", d.date.ms(), d.festival.key)
            })
        };
        let (first, last) = (text(festivals.first()), text(festivals.last()));
        line + &format!("F:{count}/{first}/{last}\n")
    });
    assert_eq!(sha(&all), golden.get("digest").str());
}

#[test]
fn every_conversion_is_that_of_the_typescript() {
    let golden = read_golden("calendar/yearly-golden.json");
    let cases = golden.get("convertCases").items();
    assert_eq!(cases.len(), 182);
    let all = in_order(cases, |case| {
        let (e, zones) = (Ephemeris::new(), Zones::system());
        let key = case.get("key").str();
        let (name, date) = key.split_once('|').unwrap();
        let location = located(&golden, name);
        let options = ConvertOptions::new(timezone(location.get("timezone")));
        let (at, ms) = (place(location), iso_ms(&format!("{date}T00:00:00.000Z")));

        let hindu = match convert_gregorian_to_hindu(&e, &zones, ms, &at, &options) {
            Ok(hindu) => hindu,
            Err(error) => {
                assert_eq!(tag(&error), case.get("hindu").str(), "{key}");
                return format!("{key} {}\n", tag(&error));
            }
        };
        assert_eq!(&as_json(&hindu), case.get("hindu"), "{key}");
        let back = HinduDateCoords::from(&hindu);
        let back = convert_hindu_to_gregorian(&e, &zones, &back, &at, &options).unwrap();
        assert_eq!(&instants(&back), case.get("roundTrip"), "{key}");
        let contains = back.contains(&JsDate::from_ms(ms));
        assert_eq!(&Json::Bool(contains), case.get("roundTripContains"));
        format!(
            "{key} {}/{}/{}/{}/{}/{}/{}/{}/{}/{}/{} {}\n",
            hindu.tithi,
            hindu.paksha_tithi,
            hindu.paksha,
            hindu.masa_index,
            i32::from(hindu.is_adhika),
            hindu.vikram_samvat,
            hindu.shaka_samvat,
            hindu.vara_index,
            hindu.tithi_name,
            hindu.masa_name,
            hindu.vara_name,
            joined(&back)
        )
    });
    assert_eq!(sha(&all), golden.get("convertDigest").str());
}

#[test]
fn eras_and_new_years_are_those_of_the_typescript() {
    let golden = read_golden("calendar/yearly-golden.json");
    let (e, zones) = (Ephemeris::new(), Zones::system());
    let eras = golden.get("eras").items();
    assert_eq!(eras.len(), 49);
    for case in eras {
        let ms = iso_ms(&format!("{}T00:00:00.000Z", case.get("key").str()));
        assert_eq!(
            &as_json(&compute_samvat(&e, ms).unwrap()),
            case.get("samvat")
        );
        let kali = get_kali_yuga_year(&e, ms).unwrap();
        assert_eq!(i64::from(kali), case.get("kaliYuga").whole());
    }

    let cases = golden.get("newYears").items();
    assert_eq!(cases.len(), 375);
    for_each_in_parallel(cases, |case| {
        let key = case.get("key").str();
        let [name, year, wanted] = key.split('|').collect::<Vec<_>>()[..] else {
            panic!("{key}");
        };
        let location = located(&golden, name);
        let options = ConvertOptions::new(timezone(location.get("timezone")));
        let (year, at) = (year.parse().unwrap(), place(location));
        let got = get_hindu_new_year(&e, &zones, year, region(wanted), &at, &options).unwrap();
        let got = got.map_or(Json::Null, |date| Json::Number(date.ms() as f64));
        assert_eq!(&got, case.get("at"), "{key}");
    });
}

#[test]
fn upcoming_eclipses_are_those_of_the_typescript() {
    let golden = read_golden("calendar/yearly-golden.json");
    let cases = golden.get("upcoming").items();
    assert_eq!(cases.len(), 9);
    for_each_in_parallel(cases, |case| {
        let key = case.get("key").str();
        let [name, from, count] = key.split('|').collect::<Vec<_>>()[..] else {
            panic!("{key}");
        };
        let (at, from) = (
            place(located(&golden, name)),
            iso_ms(&format!("{from}T00:00:00.000Z")),
        );
        let count = count.parse().unwrap();
        let got = get_upcoming_eclipses(&Ephemeris::new(), from, &at, count, NEVER).unwrap();
        let got: Vec<_> = { got.iter() }
            .map(|e| {
                let visible = i32::from(e.visible_from_location);
                format!("{}/{}/{}/{visible}", e.kind, e.subtype, e.peak.ms())
            })
            .collect();
        assert_eq!(&as_json(&got), case.get("eclipses"), "{key}");
    });
}

/// A caller that says to stop gets no part of the answer, and is asked again at every step.
#[test]
fn a_long_listing_can_be_stopped() {
    use std::cell::Cell;
    let (e, zones) = (Ephemeris::new(), Zones::system());
    let (at, options) = (
        GeoLocation::new(18.52, 73.86),
        YearlyListingOptions::new(330),
    );
    let (from, to) = (utc_ms(2025, 0, 1), utc_ms(2026, 0, 1));
    let asked = Cell::new(0);
    let after = |n: i32| {
        asked.set(0);
        let asked = &asked;
        move || {
            asked.set(asked.get() + 1);
            asked.get() > n
        }
    };
    let check = |what: &str, code: Option<PanchangErrorCode>| {
        assert_eq!(code, Some(PanchangErrorCode::Cancelled), "{what}");
        assert_eq!(asked.get(), 3, "{what}");
    };
    let stop = after(2);
    let got = compute_ekadashi_dates_for_year(&e, &zones, 2025, &at, &options, &stop);
    check("ekadashi", got.err().map(|e| e.code()));
    let stop = after(2);
    let got = compute_sankrantis_for_year(&e, &zones, 2025, &at, &options, &stop);
    check("sankrantis", got.err().map(|e| e.code()));
    let stop = after(2);
    let got = compute_festivals_for_year(&e, &zones, 2025, &at, &options, &stop);
    check("festivals", got.err().map(|e| e.code()));
    let stop = after(2);
    let got = compute_festivals_in_range(&e, &zones, from, to, &at, &options, &stop);
    check("festivals in a range", got.err().map(|e| e.code()));
    let stop = after(2);
    let got = compute_eclipses_in_range(&e, from, to, &at, &stop);
    check("eclipses", got.err().map(|e| e.code()));
    let stop = after(2);
    let got = compute_eclipses_for_year(&e, &zones, 2025, &at, &options.timezone, &stop);
    check("eclipses of a year", got.err().map(|e| e.code()));
    let stop = after(2);
    let got = get_upcoming_eclipses(&e, from, &at, 5, &stop);
    check("upcoming eclipses", got.err().map(|e| e.code()));

    // Ten days without an eclipse: before each step and before the look back, solar and then lunar.
    let stop = after(i32::MAX);
    let got = compute_eclipses_in_range(&e, from, from + 10 * 86_400_000, &at, &stop);
    assert_eq!((got.unwrap().len(), asked.get()), (0, 4));
}

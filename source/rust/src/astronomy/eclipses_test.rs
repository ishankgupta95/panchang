//! `eclipse-golden.json` and `edges-golden.json`.

use super::cache::{LongitudeCache, LongitudeCacheMode};
use super::eclipse::{
    get_eclipse_during_day, get_upcoming_lunar_eclipse, get_upcoming_solar_eclipse,
    is_body_above_horizon, is_eclipse_visible_any_phase,
};
use super::eclipse_geometry::{
    disc_obscuration, find_local_solar_eclipse, find_lunar_eclipse, lunar_shadow_at, solar_view_at,
};
use super::ephemeris::Ephemeris;
use super::horizon::HorizonBody;
use super::lunation::search_moon_phase;
use super::moon::{get_sidereal_moon_longitude, get_tropical_moon_longitude};
use super::moon_phase::{compute_moon_phases_for_year, compute_moon_phases_in_range};
use super::moonrise::{get_moonrise, get_moonset};
use super::new_moon::{bounding_new_moons, NewMoonBounds, NewMoonCache};
use super::sun::{get_sidereal_sun_longitude, get_tropical_sun_longitude};
use super::sunrise::{compute_sunrise, compute_sunset};
use super::topocentric::true_obliquity_radians;
use crate::json::Json;
use crate::testing::read_golden;
use crate::types::{
    AyanamsaType, EclipseInfo, GeoLocation, JsDate, Language, PanchangError, SyzygyLongitudes,
    Timezone,
};
use crate::utils::zones::Zones;

const DAY: i64 = 86_400_000;

fn whole(value: &Json) -> i64 {
    let ms = value.num() as i64;
    assert_eq!(ms as f64, value.num());
    ms
}

fn is_null(value: &Json) -> bool {
    matches!(value, Json::Null)
}

fn whole_or_null(value: &Json) -> Option<i64> {
    (!is_null(value)).then(|| whole(value))
}

fn is_true(value: &Json) -> bool {
    match value {
        Json::Bool(b) => *b,
        other => panic!("{other:?}"),
    }
}

/// The named fields of `of`, to the bit.
fn check_numbers(of: &Json, fields: &[(&str, f64)]) {
    for (name, got) in fields {
        let want = of.get(name).num();
        assert_eq!(got.to_bits(), want.to_bits(), "{name} of {of:?}: {got}");
    }
}

fn check_instants(of: &Json, fields: &[(&str, Option<i64>)]) {
    for (name, got) in fields {
        assert_eq!(*got, whole_or_null(of.get(name)), "{name} of {of:?}");
    }
}

fn check_info(got: Option<&EclipseInfo>, want: &Json) {
    let Some(got) = got else {
        assert!(is_null(want), "nothing found, want {want:?}");
        return;
    };
    let ms = |date: JsDate| Some(date.ms());
    assert_eq!(got.kind.as_str(), want.get("kind").str());
    assert_eq!(got.subtype.as_str(), want.get("subtype").str());
    assert_eq!(got.description, want.get("description").str());
    let visible = is_true(want.get("visibleFromLocation"));
    assert_eq!(got.visible_from_location, visible, "{want:?}");
    check_numbers(
        want,
        &[
            ("obscuration", got.obscuration),
            ("magnitude", got.magnitude),
        ],
    );
    check_instants(
        want,
        &[
            ("start", ms(got.start)),
            ("peak", ms(got.peak)),
            ("end", ms(got.end)),
            ("sutakStart", got.sutak_start.and_then(ms)),
            ("sutakEnd", got.sutak_end.and_then(ms)),
        ],
    );
}

fn language(of: &Json) -> Language {
    match of.get("lang").str() {
        "en" => Language::En,
        "hi" => Language::Hi,
        other => panic!("{other}"),
    }
}

struct Sites(Vec<(String, GeoLocation)>);

impl Sites {
    fn of(&self, case: &Json) -> &GeoLocation {
        let name = case.get("site").str();
        &self.0.iter().find(|(n, _)| n == name).unwrap().1
    }
}

fn sites(golden: &Json) -> Sites {
    let site = |s: &Json| {
        let place = GeoLocation {
            latitude: s.get("latitude").num(),
            longitude: s.get("longitude").num(),
            elevation: Some(s.get("elevation").num()),
        };
        (s.get("name").str().to_string(), place)
    };
    Sites(golden.get("sites").items().iter().map(site).collect())
}

#[test]
fn eclipse_geometry_matches_typescript() {
    let golden = read_golden("astronomy/eclipse-golden.json");
    let sites = sites(&golden);
    let e = Ephemeris::new();
    let list = |key: &str, length: usize| {
        let items = golden.get(key).items();
        assert_eq!(items.len(), length, "{key}");
        items
    };
    for case in list("shadows", 84) {
        let s = lunar_shadow_at(&e, whole(case.get("ms")));
        check_numbers(
            case,
            &[
                ("separation", s.separation),
                ("umbra", s.umbra),
                ("penumbra", s.penumbra),
                ("moonSemidiameter", s.moon_semidiameter),
            ],
        );
    }
    for case in list("views", 120) {
        let v = solar_view_at(&e, whole(case.get("ms")), sites.of(case));
        check_numbers(
            case,
            &[
                ("separation", v.separation),
                ("sunSemidiameter", v.sun_semidiameter),
                ("moonSemidiameter", v.moon_semidiameter),
                ("sunAltitude", v.sun_altitude),
                ("sunAzimuth", v.sun_azimuth),
            ],
        );
    }
    for case in list("obscurations", 144) {
        let part = |key: &str| case.get(key).num();
        let got = disc_obscuration(part("separation"), part("disc"), part("cover"));
        check_numbers(case, &[("value", got)]);
    }
    for case in list("lunar", 12) {
        let seed = whole(case.get("seed"));
        let opposition = search_moon_phase(&e, 180.0, seed - 3 * DAY, 8.0);
        assert_eq!(opposition, whole_or_null(case.get("opposition")));
        let want = case.get("eclipse");
        let Some(got) = opposition.and_then(|ms| find_lunar_eclipse(&e, ms)) else {
            assert!(is_null(want), "{want:?}");
            continue;
        };
        assert_eq!(got.kind.as_str(), want.get("kind").str());
        check_instants(
            want,
            &[
                ("peak", Some(got.peak)),
                ("penumbralBegin", Some(got.penumbral_begin)),
                ("penumbralEnd", Some(got.penumbral_end)),
                ("partialBegin", got.partial_begin),
                ("partialEnd", got.partial_end),
                ("totalBegin", got.total_begin),
                ("totalEnd", got.total_end),
            ],
        );
        check_numbers(
            want,
            &[
                ("penumbralMagnitude", got.penumbral_magnitude),
                ("umbralMagnitude", got.umbral_magnitude),
                ("umbralObscuration", got.umbral_obscuration),
            ],
        );
    }
    let mut none = 0;
    for case in list("solar", 40) {
        let seed = whole(case.get("seed"));
        let conjunction = search_moon_phase(&e, 0.0, seed - 2 * DAY, 5.0);
        assert_eq!(conjunction, whole_or_null(case.get("conjunction")));
        let want = case.get("eclipse");
        let found = conjunction.and_then(|ms| find_local_solar_eclipse(&e, ms, sites.of(case)));
        let Some(got) = found else {
            assert!(is_null(want), "{want:?}");
            none += 1;
            continue;
        };
        assert_eq!(got.kind.as_str(), want.get("kind").str());
        check_instants(
            want,
            &[
                ("peak", Some(got.peak)),
                ("partialBegin", Some(got.partial_begin)),
                ("partialEnd", Some(got.partial_end)),
                ("centralBegin", got.central_begin),
                ("centralEnd", got.central_end),
            ],
        );
        check_numbers(
            want,
            &[
                ("obscuration", got.obscuration),
                ("magnitude", got.magnitude),
                ("peakAltitude", got.peak_altitude),
                ("beginAltitude", got.begin_altitude),
                ("endAltitude", got.end_altitude),
                ("peakAzimuth", got.peak_azimuth),
            ],
        );
    }
    assert!(none > 0 && none < 40);
}

#[test]
fn eclipse_searches_match_typescript() {
    let golden = read_golden("astronomy/eclipse-golden.json");
    let sites = sites(&golden);
    let e = Ephemeris::new();
    let list = |key: &str, length: usize| {
        let items = golden.get(key).items();
        assert_eq!(items.len(), length, "{key}");
        items
    };
    for case in list("published", 88) {
        let (seed, place, lang) = (whole(case.get("seed")), sites.of(case), language(case));
        let got = match case.get("fn").str() {
            "lunar" => get_upcoming_lunar_eclipse(&e, seed - 3 * DAY, place, 6.0, lang),
            "solar" => get_upcoming_solar_eclipse(&e, seed - 2 * DAY, place, 5.0, lang),
            other => panic!("{other}"),
        };
        check_info(got.unwrap().as_ref(), case.get("info"));
    }
    for case in list("duringDay", 60) {
        let sunrise = whole(case.get("sunrise"));
        let (place, lang) = (sites.of(case), Language::En);
        let got = get_eclipse_during_day(&e, sunrise, sunrise + DAY, place, lang, None);
        check_info(got.unwrap().as_ref(), case.get("info"));
    }
    for case in list("horizon", 160) {
        let above = |body| is_body_above_horizon(&e, whole(case.get("ms")), sites.of(case), body);
        assert_eq!(above(HorizonBody::Sun), is_true(case.get("sun")));
        assert_eq!(above(HorizonBody::Moon), is_true(case.get("moon")));
    }
    for case in list("anyPhase", 48) {
        let (seed, place) = (whole(case.get("seed")), sites.of(case));
        let found = get_upcoming_lunar_eclipse(&e, seed - 3 * DAY, place, 6.0, Language::En);
        let got = found
            .unwrap()
            .map(|info| is_eclipse_visible_any_phase(&e, &info, place));
        let want = case.get("visible");
        assert_eq!(got, (!is_null(want)).then(|| is_true(want)));
    }
}

fn place(of: &Json) -> GeoLocation {
    let [latitude, longitude, elevation] = of.get("place").items() else {
        panic!("{of:?}");
    };
    GeoLocation {
        latitude: latitude.num(),
        longitude: longitude.num(),
        elevation: (!is_null(elevation)).then(|| elevation.num()),
    }
}

/// The value of a case, or the same refusal. The TypeScript has no code for some errors.
fn check_outcome<T>(got: Result<T, PanchangError>, case: &Json) -> Option<T> {
    match (got, case.field("refused")) {
        (Ok(got), None) => Some(got),
        (Err(error), Some(want)) => {
            let code = match want.items()[0].str() {
                "RangeError" => "INVALID_INPUT",
                code => code,
            };
            assert_eq!(error.code().as_str(), code, "{case:?}");
            assert_eq!(error.to_string(), want.items()[1].str());
            None
        }
        (Ok(_), Some(want)) => panic!("not refused: {want:?}"),
        (Err(error), None) => panic!("{error}: {case:?}"),
    }
}

/// An Invalid Date is no instant here.
fn check_instant(got: Option<i64>, want: &Json, case: &Json) {
    let want = match want {
        Json::String(text) => {
            assert_eq!(text, "invalid");
            None
        }
        want => whole_or_null(want),
    };
    assert_eq!(got, want, "{case:?}");
}

/// NaN is null in JSON.
fn check_number(got: f64, want: &Json) {
    match want {
        Json::Null => assert!(got.is_nan(), "{got}"),
        want => assert_eq!(got.to_bits(), want.num().to_bits()),
    }
}

#[test]
fn corners_of_the_positions_and_searches_match_typescript() {
    let golden = read_golden("astronomy/edges-golden.json");
    let e = Ephemeris::new();
    let instants: Vec<i64> = golden.get("instants").items().iter().map(whole).collect();
    let obliquities = golden.get("trueObliquityRadians").items();
    assert_eq!((instants.len(), obliquities.len()), (6, 6));
    for (&ms, want) in instants.iter().zip(obliquities) {
        check_number(true_obliquity_radians(&e, ms), want);
    }
    let sidereal = golden.get("sidereal");
    assert_eq!(sidereal.entries().len(), AyanamsaType::ALL.len());
    for &ayanamsa in AyanamsaType::ALL {
        let of = sidereal.get(ayanamsa.as_str());
        for (i, &ms) in instants.iter().enumerate() {
            let sun = get_sidereal_sun_longitude(&e, ms, ayanamsa).unwrap();
            let moon = get_sidereal_moon_longitude(&e, ms, ayanamsa).unwrap();
            check_number(sun, &of.get("sun").items()[i]);
            check_number(moon, &of.get("moon").items()[i]);
        }
    }

    let searches = golden.get("searches").items();
    assert_eq!(searches.len(), 120);
    for case in searches {
        let (from, place, limit) = (
            whole(case.get("from")),
            place(case),
            case.get("limit").num(),
        );
        let got = match case.get("fn").str() {
            "computeSunrise" => compute_sunrise(&e, from, &place, limit).map(Some),
            "computeSunset" => compute_sunset(&e, from, &place, limit).map(Some),
            "getMoonrise" => get_moonrise(&e, from, &place, limit),
            "getMoonset" => get_moonset(&e, from, &place, limit),
            other => panic!("{other}"),
        };
        if let Some(got) = check_outcome(got, case) {
            check_instant(got, case.get("value"), case);
        }
    }

    let phases = golden.get("phases").items();
    assert_eq!(phases.len(), 65);
    for case in phases {
        let (target, limit) = (case.get("target").num(), case.get("limit").num());
        let got = search_moon_phase(&e, target, whole(case.get("from")), limit);
        check_instant(got, case.get("value"), case);
    }
    let bounds = golden.get("bounds").items();
    assert_eq!(bounds.len(), 14);
    for case in bounds {
        for want in case.get("value").items() {
            assert_eq!(want.str(), "invalid");
        }
        let error = bounding_new_moons(&e, whole(case.get("at"))).unwrap_err();
        assert_eq!(error.code().as_str(), "SEARCH_DIVERGED");
    }

    let cached = golden.get("cachedBounds").items();
    assert_eq!(cached.len(), 66);
    let mut cache = NewMoonCache::default();
    // The TypeScript asks for each end first, from the middle of its lunation.
    for month in cached.chunks(11) {
        cache.bounding(&e, whole(month[0].get("at"))).unwrap();
    }
    for case in cached {
        let got = cache.bounding(&e, whole(case.get("at"))).unwrap();
        let [prev, next] = [0, 1].map(|i| whole(&case.get("value").items()[i]));
        assert_eq!(got, NewMoonBounds { prev, next }, "{case:?}");
        assert_eq!(cache.hits as f64, case.get("hits").num(), "{case:?}");
    }

    let lists = golden.get("phaseLists").items();
    assert_eq!(lists.len(), 14);
    let zones = Zones::system();
    for case in lists {
        let got = if case.field("year").is_some() {
            let timezone = match case.get("timezone") {
                Json::Number(minutes) => Timezone::Offset(*minutes as i32),
                name => Timezone::from(name.str()),
            };
            let year = case.get("year").num() as i32;
            compute_moon_phases_for_year(&e, year, &timezone, &zones)
        } else {
            compute_moon_phases_in_range(&e, whole(case.get("start")), whole(case.get("end")))
        };
        if let Some(got) = check_outcome(got, case) {
            let want = case.get("value").items();
            assert_eq!(got.len(), want.len());
            for (got, want) in got.iter().zip(want) {
                assert_eq!(got.phase.as_str(), want.items()[0].str());
                assert_eq!(got.time.ms(), whole(&want.items()[1]));
            }
        }
    }
}

#[test]
fn corners_of_the_eclipse_searches_match_typescript() {
    let golden = read_golden("astronomy/edges-golden.json");
    let e = Ephemeris::new();
    let eclipses = golden.get("eclipses").items();
    assert_eq!(eclipses.len(), 92);
    let mut hidden_peaks = 0;
    for case in eclipses {
        let (from, place, lang) = (whole(case.get("from")), place(case), language(case));
        let within = case.get("within").num();
        let got = match case.get("fn").str() {
            "solar" => get_upcoming_solar_eclipse(&e, from, &place, within, lang),
            "lunar" => get_upcoming_lunar_eclipse(&e, from, &place, within, lang),
            other => panic!("{other}"),
        };
        let Some(got) = check_outcome(got, case) else {
            continue;
        };
        check_info(got.as_ref(), case.get("value"));
        if let Some(info) = got {
            let any = is_eclipse_visible_any_phase(&e, &info, &place);
            assert_eq!(any, is_true(case.get("anyPhase")));
            hidden_peaks += usize::from(!info.visible_from_location);
        }
    }
    assert!(hidden_peaks >= 40);

    let days = golden.get("days").items();
    assert_eq!(days.len(), 198);
    let cache = LongitudeCache::new(&e, AyanamsaType::Lahiri, LongitudeCacheMode::Interpolated);
    let interpolated = SyzygyLongitudes {
        tropical_moon: &|date| cache.get_tropical_moon(date.ms()),
        tropical_sun: &|date| cache.get_tropical_sun(date.ms()),
    };
    let never = SyzygyLongitudes {
        tropical_moon: &|_| 10.0,
        tropical_sun: &|_| 0.0,
    };
    let opposite = SyzygyLongitudes {
        tropical_moon: &|date| get_tropical_moon_longitude(&e, date.ms()) + 180.0,
        tropical_sun: &|date| get_tropical_sun_longitude(&e, date.ms()),
    };
    for case in days {
        let longitudes = match case.get("longitudes").str() {
            "direct" => None,
            "interpolated" => Some(interpolated),
            "never" => Some(never),
            "opposite" => Some(opposite),
            other => panic!("{other}"),
        };
        let (sunrise, next) = (whole(case.get("sunrise")), whole(case.get("next")));
        let (place, lang) = (place(case), Language::En);
        let got = get_eclipse_during_day(&e, sunrise, next, &place, lang, longitudes);
        if let Some(got) = check_outcome(got, case) {
            check_info(got.as_ref(), case.get("value"));
        }
    }
}

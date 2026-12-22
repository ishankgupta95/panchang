//! The goldens `varshaphala` and `kp`, which also has tithi-pravesha and prashna.

use super::charts::compute_rashi_chart;
use super::dasha::DASHA_ORDER;
use super::kp_sub_lord::*;
use super::prashna::compute_prashna_chart;
use super::sahams_tables::{ALL_SAHAM_NAMES, SAHAM_FORMULAS};
use super::tithi_pravesha::*;
use super::varshaphala::*;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::json::Json;
use crate::testing::{as_json, for_each_in_parallel, member, place, read_golden, Digest};
use crate::types::*;

const PUNE: GeoLocation = GeoLocation::new(18.5204, 73.8567);

/// The place of that name in the golden's `locations`.
fn located(golden: &Json, name: &Json) -> GeoLocation {
    let mut locations = golden.get("locations").items().iter();
    place(locations.find(|l| l.get("name") == name).unwrap())
}

#[test]
fn varshaphala_is_that_of_the_typescript() {
    let golden = read_golden("jyotish/varshaphala-golden.json");
    let options = BirthChartOptions::default();
    let e = Ephemeris::new();

    assert_eq!(
        &as_json(&ALL_SAHAM_NAMES.to_vec()),
        golden.get("sahamNames")
    );
    let formulas = golden.get("sahamFormulas").items();
    assert_eq!(formulas.len(), SAHAM_FORMULAS.len());
    for (ours, want) in SAHAM_FORMULAS.iter().zip(formulas) {
        assert_eq!(ours.name.as_str(), want.get("name").str());
        assert_eq!(ours.x.as_str(), want.get("x").str());
        assert_eq!(ours.y.as_str(), want.get("y").str());
        assert_eq!(ours.z.as_str(), want.get("z").str());
        assert_eq!(&Json::Bool(ours.swap), want.get("swap"));
    }

    assert_eq!(golden.get("sweep").items().len(), 24);
    for_each_in_parallel(golden.get("sweep").items(), |case| {
        let (ms, age) = (case.get("ms").whole(), case.get("age").whole() as i32);
        let at = located(&golden, case.get("loc"));
        let got = compute_varshaphala(&Ephemeris::new(), ms, age, &at, &options).unwrap();
        assert_eq!(&as_json(&got), case.get("chart"), "{ms}, age {age}");
    });

    let solar_return = |ms: i64, age: i32, ayanamsa: AyanamsaType, case: &Json| {
        let natal_sun = get_sidereal_sun_longitude(&e, ms, ayanamsa).unwrap();
        assert_eq!(natal_sun, case.get("natalSun").num());
        let got = find_solar_return(&e, ms, age, natal_sun, ayanamsa).unwrap();
        assert_eq!(got, case.get("instant").whole(), "{ms}, age {age}");
        got
    };
    assert_eq!(golden.get("solarReturns").items().len(), 144);
    for case in golden.get("solarReturns").items() {
        let age = case.get("age").whole() as i32;
        solar_return(case.get("ms").whole(), age, AyanamsaType::Lahiri, case);
    }
    let mut lahiri_at_30 = 0;
    assert_eq!(golden.get("solarReturnsByAyanamsa").items().len(), 5);
    for case in golden.get("solarReturnsByAyanamsa").items() {
        let ayanamsa = member(AyanamsaType::ALL, case.get("ayanamsa").str());
        let got = solar_return(case.get("ms").whole(), 30, ayanamsa, case);
        if ayanamsa == AyanamsaType::Lahiri {
            lahiri_at_30 = got;
        }
    }

    assert_eq!(golden.get("triraashi").items().len(), 12);
    for case in golden.get("triraashi").items() {
        let rashi = case.get("rashi").whole() as i32;
        assert_eq!(triraashi_pati(rashi, true).as_str(), case.get("day").str());
        assert_eq!(
            triraashi_pati(rashi, false).as_str(),
            case.get("night").str()
        );
    }

    let chart = compute_rashi_chart(&e, lahiri_at_30, &PUNE, &options).unwrap();
    assert_eq!(golden.get("perFormula").items().len(), 2);
    for half in golden.get("perFormula").items() {
        let is_day = *half.get("isDay") == Json::Bool(true);
        let mut punya = None;
        for (formula, row) in SAHAM_FORMULAS.iter().zip(half.get("rows").items()) {
            let got = evaluate_saham(formula, is_day, &chart, punya).unwrap();
            assert_eq!(got, row.get("longitude").num(), "{}", formula.name);
            punya = punya.or(Some(got));
        }
        let needs_punya =
            { SAHAM_FORMULAS.iter() }.filter_map(|f| evaluate_saham(f, is_day, &chart, None).err());
        let codes: Vec<_> = needs_punya.map(|error| error.code()).collect();
        assert!(!codes.is_empty());
        assert!(codes
            .iter()
            .all(|&c| c == PanchangErrorCode::SahamDependencyError));
    }

    let birth = golden.get("births").items()[0].whole();
    for case in golden.get("badAges").items() {
        // An `i32` has no 2.5.
        if case.get("age").num().fract() != 0.0 {
            continue;
        }
        let age = case.get("age").whole() as i32;
        let got = compute_varshaphala(&e, birth, age, &PUNE, &options);
        assert_eq!(got.unwrap_err().code().as_str(), case.get("code").str());
    }
}

#[test]
fn kp_is_that_of_the_typescript() {
    let golden = read_golden("jyotish/kp-golden.json");
    let options = BirthChartOptions::default();
    let e = Ephemeris::new();

    let mut cum = 0.0;
    assert_eq!(golden.get("subCumulativeWidths").items().len(), 9);
    for (lord, want) in DASHA_ORDER
        .into_iter()
        .zip(golden.get("subCumulativeWidths").items())
    {
        cum += sub_width(lord);
        assert_eq!(cum, want.num());
    }

    let step = golden.get("sweepStep").num();
    let mut digests: [Digest; 5] = std::array::from_fn(|_| Digest::new());
    for i in 0..golden.get("sweepPoints").whole() {
        let info = compute_kp_sub_lord(i as f64 * step).unwrap();
        for (digest, value) in digests.iter_mut().zip([
            info.rashi,
            info.nakshatra,
            info.sign_lord as i32,
            info.star_lord as i32,
            info.sub_lord as i32,
        ]) {
            digest.push(f64::from(value));
        }
    }
    let names = ["rashi", "nakshatra", "signLord", "starLord", "subLord"];
    for (digest, name) in digests.into_iter().zip(names) {
        assert_eq!(
            digest.hex(),
            golden.get("digests").get(name).str(),
            "{name}"
        );
    }

    assert_eq!(golden.get("explicit").items().len(), 90);
    for case in golden.get("explicit").items() {
        let info = compute_kp_sub_lord(case.get("lon").num()).unwrap();
        assert_eq!(i64::from(info.rashi), case.get("rashi").whole());
        assert_eq!(i64::from(info.nakshatra), case.get("nakshatra").whole());
        assert_eq!(info.sign_lord.as_str(), case.get("signLord").str());
        assert_eq!(info.star_lord.as_str(), case.get("starLord").str());
        assert_eq!(info.sub_lord.as_str(), case.get("subLord").str());
    }
    assert_eq!(golden.get("boundaries").items().len(), 485);
    for case in golden.get("boundaries").items() {
        let info = compute_kp_sub_lord(case.get("lon").num()).unwrap();
        assert_eq!(info.sub_lord as i64, case.get("sub").whole());
        assert_eq!(info.star_lord as i64, case.get("star").whole());
    }

    // Places are named in the golden, and Reykjavik is not in its list.
    let events = read_golden("jyotish/chartrules-golden.json");
    let events = events.get("events").items();
    let charts = golden.get("kpCharts").items();
    assert_eq!((events.len(), charts.len()), (5, 5));
    for (event, case) in events.iter().zip(charts) {
        let ms = case.get("ms").whole();
        assert_eq!(ms, event.get("ms").whole());
        let at = place(event.get("loc"));
        let cuspal = compute_kp_cuspal_sub_lords(&e, ms, &at, &options).unwrap();
        assert_eq!(&as_json(&cuspal), case.get("cuspal"));
        let chart = compute_rashi_chart(&e, ms, &at, &options).unwrap();
        let significators = compute_kp_significators(&chart).unwrap();
        assert_eq!(&as_json(&significators), case.get("significators"));
    }

    let mut whole_sign = options;
    whole_sign.house_system = Some(HouseSystem::WholeSign);
    let mut lahiri = options;
    lahiri.ayanamsa = Some(AyanamsaType::Lahiri);
    let ms = events[0].get("ms").whole();
    let at = place(events[0].get("loc"));
    for (options, name) in [
        (options, "bare"),
        (whole_sign, "wholeSignRequested"),
        (lahiri, "lahiriRequested"),
    ] {
        let got = compute_kp_cuspal_sub_lords(&e, ms, &at, &options).unwrap();
        assert_eq!(
            &as_json(&got),
            golden.get("kpOptionArms").get(name),
            "{name}"
        );
    }

    let prashna = golden.get("prashna");
    let (ms, at) = (prashna.get("at").whole(), place(prashna.get("loc")));
    for (options, name) in [
        (options, "bare"),
        (options, "equivalent"),
        (whole_sign, "wholeSign"),
        (lahiri, "lahiri"),
    ] {
        let got = compute_prashna_chart(&e, ms, &at, &options).unwrap();
        assert_eq!(&as_json(&got), prashna.get(name), "{name}");
    }
}

#[test]
fn tithi_pravesha_is_that_of_the_typescript() {
    let golden = read_golden("jyotish/kp-golden.json");
    let options = BirthChartOptions::default();

    assert_eq!(golden.get("tithiIndex").items().len(), 420);
    for case in golden.get("tithiIndex").items() {
        let got = compute_natal_tithi_index(case.get("sun").num(), case.get("moon").num());
        assert_eq!(i64::from(got), case.get("idx").whole());
    }

    assert_eq!(golden.get("tpSweep").items().len(), 48);
    for_each_in_parallel(golden.get("tpSweep").items(), |case| {
        let (ms, age) = (case.get("ms").whole(), case.get("age").whole() as i32);
        let at = located(&golden, case.get("loc"));
        let got = compute_tithi_pravesha(&Ephemeris::new(), ms, age, &at, &options).unwrap();
        assert_eq!(&as_json(&got), case.get("chart"), "{ms}, age {age}");
    });

    let birth = golden.get("tpBirths").items()[0].whole();
    assert_eq!(golden.get("badTpAges").items().len(), 2);
    for case in golden.get("badTpAges").items() {
        let age = case.get("age").whole() as i32;
        let got = compute_tithi_pravesha(&Ephemeris::new(), birth, age, &PUNE, &options);
        assert_eq!(got.unwrap_err().code().as_str(), case.get("code").str());
    }
}

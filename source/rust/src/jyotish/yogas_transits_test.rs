//! The goldens `yogas`, `sadesati` and `upagrahas`.

use super::charts::{compute_navamsa, compute_rashi_chart};
use super::sade_sati::compute_sade_sati;
use super::upagrahas::*;
use super::yogas::compute_yogas;
use super::yogas_catalog::YOGA_CATALOG;
use crate::astronomy::ephemeris::Ephemeris;
use crate::json::Json;
use crate::testing::{as_json, for_each_in_parallel, member, place, read_golden};
use crate::types::*;

/// The place of that name in the golden's `locations`.
fn located(golden: &Json, name: &Json) -> GeoLocation {
    let mut locations = golden.get("locations").items().iter();
    place(locations.find(|l| l.get("name") == name).unwrap())
}

#[test]
fn yogas_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/yogas-golden.json");
    let options = BirthChartOptions::default();
    let catalog = golden.get("catalog").items();
    assert_eq!(YOGA_CATALOG.len(), catalog.len());
    for (rule, want) in YOGA_CATALOG.iter().zip(catalog) {
        assert_eq!(rule.name.as_str(), want.get("name").str());
        assert_eq!(rule.r#type.as_str(), want.get("type").str());
    }
    assert_eq!(&as_json(&YogaType::ALL.to_vec()), golden.get("types"));

    let sweep = golden.get("sweep").items();
    assert_eq!(sweep.len(), 400);
    for_each_in_parallel(sweep, |case| {
        let e = Ephemeris::new();
        let ms = case.get("ms").whole();
        let at = located(&golden, case.get("loc"));
        let chart = compute_rashi_chart(&e, ms, &at, &options).unwrap();
        let navamsa = compute_navamsa(&e, ms, &at, &options).unwrap();
        let plain = compute_yogas(&chart, &ComputeYogasOptions::default()).unwrap();
        assert_eq!(&as_json(&plain), case.get("yogas"), "{ms}");
        let with_navamsa = ComputeYogasOptions {
            navamsa: Some(&navamsa),
            ..Default::default()
        };
        let got = compute_yogas(&chart, &with_navamsa).unwrap();
        assert_eq!(&as_json(&got), case.get("yogasWithNavamsa"), "{ms}");
    });
    // A rule that never fires is compared with nothing.
    for rule in &YOGA_CATALOG {
        let fires = |case: &Json| {
            let mut yogas = case.get("yogasWithNavamsa").items().iter();
            yogas.any(|y| y.get("name").str() == rule.name.as_str())
        };
        assert!(sweep.iter().any(fires), "{} never fires", rule.name);
    }

    let e = Ephemeris::new();
    let ms = golden.get("filterAt").whole();
    let at = place(&golden.get("locations").items()[0]);
    let chart = compute_rashi_chart(&e, ms, &at, &options).unwrap();
    let navamsa = compute_navamsa(&e, ms, &at, &options).unwrap();
    let check = |types: &[YogaType], node_aspects: NodeAspects, want: &Json| {
        let options = ComputeYogasOptions {
            types,
            navamsa: Some(&navamsa),
            node_aspects,
        };
        assert_eq!(&as_json(&compute_yogas(&chart, &options).unwrap()), want);
    };
    let by_type = golden.get("byType").entries();
    assert_eq!(by_type.len(), YogaType::ALL.len());
    for (name, want) in by_type {
        check(&[member(YogaType::ALL, name)], NodeAspects::SevenOnly, want);
    }
    let two = [YogaType::Raja, YogaType::Dhana];
    check(&two, NodeAspects::SevenOnly, golden.get("twoTypes"));
    check(&[], NodeAspects::SevenOnly, golden.get("emptyFilter"));
    check(&[], NodeAspects::FiveAndNine, golden.get("nodeAspects59"));
}

#[test]
fn sade_sati_is_that_of_the_typescript() {
    let golden = read_golden("jyotish/sadesati-golden.json");
    let e = Ephemeris::new();
    let check = |rashi: i32, ms: i64, ayanamsa: AyanamsaType, want: &Json| {
        let got = compute_sade_sati(&e, rashi, ms, ayanamsa).unwrap();
        assert_eq!(&as_json(&got), want, "rashi {rashi} at {ms}, {ayanamsa}");
    };
    assert_eq!(golden.get("sweep").items().len(), 288);
    for case in golden.get("sweep").items() {
        let rashi = case.get("rashi").whole() as i32;
        check(
            rashi,
            case.get("ms").whole(),
            AyanamsaType::Lahiri,
            case.get("result"),
        );
    }
    let walk_rashi = golden.get("walkRashi").whole() as i32;
    assert_eq!(golden.get("walk").items().len(), 61);
    for case in golden.get("walk").items() {
        check(
            walk_rashi,
            case.get("ms").whole(),
            AyanamsaType::Lahiri,
            case.get("result"),
        );
    }
    let at = golden.get("ayanamsaAt").whole();
    assert_eq!(golden.get("byAyanamsa").items().len(), 5);
    for case in golden.get("byAyanamsa").items() {
        let ayanamsa = member(AyanamsaType::ALL, case.get("ayanamsa").str());
        check(3, at, ayanamsa, case.get("result"));
    }
    check(3, at, AyanamsaType::Lahiri, golden.get("defaultAyanamsa"));
}

#[test]
fn upagrahas_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/upagrahas-golden.json");
    let e = Ephemeris::new();
    let defaults = BirthChartOptions::default();
    assert_eq!(
        &as_json(&DAY_GULIKA_SLOT.to_vec()),
        golden.get("dayGulikaSlot")
    );
    assert_eq!(
        &as_json(&NIGHT_GULIKA_SLOT.to_vec()),
        golden.get("nightGulikaSlot")
    );
    assert_eq!(DHUMA_OFFSET_DEG, golden.get("dhumaOffsetDeg").num());
    assert_eq!(UPAKETU_OFFSET_DEG, golden.get("upaketuOffsetDeg").num());

    assert_eq!(golden.get("sweep").items().len(), 408);
    for case in golden.get("sweep").items() {
        let ms = case.get("ms").whole();
        let at = located(&golden, case.get("loc"));
        let got = compute_upagrahas(&e, ms, &at, &defaults);
        if *case.get("ok") == Json::Bool(false) {
            assert_eq!(got.unwrap_err().code().as_str(), case.get("code").str());
            continue;
        }
        assert_eq!(&as_json(&got.unwrap()), case.get("upagrahas"), "{ms}");
        let segment = locate_gulika_segment(&e, ms, &at).unwrap();
        for (ours, name) in [
            (segment.start, "segmentStart"),
            (segment.midpoint, "segmentMidpoint"),
        ] {
            assert_eq!(&as_json(&JsDate::from_ms(ours)), case.get(name), "{ms}");
        }
    }

    let ms = golden.get("optAt").whole();
    let at = place(&golden.get("locations").items()[0]);
    let check = |options: BirthChartOptions, want: &Json| {
        let got = compute_upagrahas(&e, ms, &at, &options).unwrap();
        assert_eq!(&as_json(&got), want);
    };
    assert_eq!(golden.get("byLanguage").items().len(), 2);
    for case in golden.get("byLanguage").items() {
        let mut options = defaults;
        options.language = member(Language::ALL, case.get("language").str());
        check(options, case.get("result"));
    }
    assert_eq!(golden.get("byAyanamsa").items().len(), 5);
    for case in golden.get("byAyanamsa").items() {
        let mut options = defaults;
        options.ayanamsa = Some(member(AyanamsaType::ALL, case.get("ayanamsa").str()));
        check(options, case.get("result"));
    }
    check(defaults, golden.get("defaults"));
    let mut placidus = defaults;
    placidus.house_system = Some(HouseSystem::PlacidusKp);
    check(placidus, golden.get("withPlacidus"));
}

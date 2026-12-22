//! The golden `dasha`.

use std::collections::BTreeMap;

use super::dasha::*;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon::get_sidereal_moon_longitude;
use crate::json::Json;
use crate::testing::{as_json, for_each_in_parallel, iso_ms, member, place, read_golden};
use crate::types::*;
use crate::utils::constants::nakshatra_of;

const LAHIRI: AyanamsaType = AyanamsaType::Lahiri;

fn table<K: AsRef<str> + Ord>(
    keys: &[K],
    values: &[impl Clone + Into<Json>],
) -> BTreeMap<String, Json> {
    let pairs = keys.iter().zip(values);
    pairs
        .map(|(k, v)| (k.as_ref().to_string(), v.clone().into()))
        .collect()
}

#[test]
fn dasha_tables_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/dasha-golden.json");
    let of = |name: &str| -> BTreeMap<String, Json> {
        golden.get(name).entries().iter().cloned().collect()
    };
    assert_eq!(
        table(&DASHA_ORDER, &DASHA_YEARS.map(Json::Number)),
        of("dashaYears")
    );
    assert_eq!(
        table(&ASHTOTTARI_ORDER, &ASHTOTTARI_YEARS.map(Json::Number)),
        of("ashtottariYears")
    );
    assert_eq!(
        table(&YOGINI_ORDER, &YOGINI_YEARS.map(Json::Number)),
        of("yoginiYears")
    );
    let planets = YOGINI_PLANET.map(|p| Json::String(p.to_string()));
    assert_eq!(table(&YOGINI_ORDER, &planets), of("yoginiPlanet"));
    for (name, ours) in [
        ("dashaOrder", as_json(&DASHA_ORDER)),
        ("nakshatraLord", as_json(&NAKSHATRA_LORD)),
        ("ashtottariOrder", as_json(&ASHTOTTARI_ORDER)),
        (
            "ashtottariGroups",
            as_json(&ASHTOTTARI_NAKSHATRA_GROUPS.map(<[i32]>::to_vec)),
        ),
        ("yoginiOrder", as_json(&YOGINI_ORDER)),
        ("charaRashiYears", as_json(&CHARA_RASHI_YEARS)),
        ("vishamaPadaRashis", as_json(&VISHAMA_PADA_RASHIS)),
        ("samaPadaRashis", as_json(&SAMA_PADA_RASHIS)),
    ] {
        assert_eq!(&ours, golden.get(name), "{name}");
    }
    // Two tables are found by an enum's own number.
    assert!(DASHA_ORDER.iter().eq(DashaLord::ALL) && YOGINI_ORDER.iter().eq(YoginiName::ALL));
}

/// The current index at each of the golden's offsets from birth.
fn check_pins(golden: &Json, case: &Json, name: &str, index: impl Fn(i64) -> i32) {
    let (offsets, want) = (golden.get("pinOffsets").items(), case.get(name).items());
    assert_eq!((offsets.len(), want.len()), (7, 7));
    let ms = case.get("ms").whole();
    for (offset, want) in offsets.iter().zip(want) {
        let got = index(ms + offset.whole());
        assert_eq!(i64::from(got), want.whole(), "{name} of {ms} at {offset:?}");
    }
}

#[test]
fn dashas_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/dasha-golden.json");
    let as_of = iso_ms(golden.get("_meta").get("asOf").str());
    let locations = golden.get("locations").items();
    assert_eq!(golden.get("sweep").items().len(), 45);
    for_each_in_parallel(golden.get("sweep").items(), |case| {
        let e = Ephemeris::new();
        let ms = case.get("ms").whole();
        let at = { locations.iter() }.find(|l| l.get("name") == case.get("loc"));
        let at = place(at.unwrap());
        let moon = get_sidereal_moon_longitude(&e, ms, LAHIRI).unwrap();
        assert_eq!(moon, case.get("moonLon").num(), "{ms}");

        let vimshottari = |t| compute_vimshottari_dasha(ms, moon, t).unwrap();
        let vim = vimshottari(as_of);
        assert_eq!(&as_json(&vim), case.get("vimshottari"), "{ms}");
        check_pins(&golden, case, "vimshottariAtPins", |t| {
            vimshottari(t).current_index
        });

        let ashtottari = |t| compute_ashtottari_dasha(ms, moon, t).unwrap();
        assert_eq!(&as_json(&ashtottari(as_of)), case.get("ashtottari"), "{ms}");
        check_pins(&golden, case, "ashtottariAtPins", |t| {
            ashtottari(t).current_index
        });

        let yogini = |t| compute_yogini_dasha(ms, moon, t).unwrap();
        assert_eq!(&as_json(&yogini(as_of)), case.get("yogini"), "{ms}");
        check_pins(&golden, case, "yoginiAtPins", |t| yogini(t).current_index);

        let chara = |t| compute_chara_dasha(&e, ms, &at, LAHIRI, t).unwrap();
        assert_eq!(&as_json(&chara(as_of)), case.get("chara"), "{ms}");
        check_pins(&golden, case, "charaAtPins", |t| chara(t).current_index);

        let fixed = |t| compute_narayan_dasha(&e, ms, &at, LAHIRI, t).unwrap();
        assert_eq!(&as_json(&fixed(as_of)), case.get("narayanFixed"), "{ms}");
        check_pins(&golden, case, "narayanFixedAtPins", |t| {
            fixed(t).current_index
        });

        let variable = |t| compute_narayan_dasha_variable(&e, ms, &at, LAHIRI, t).unwrap();
        assert_eq!(
            &as_json(&variable(as_of)),
            case.get("narayanVariable"),
            "{ms}"
        );
        check_pins(&golden, case, "narayanVariableAtPins", |t| {
            variable(t).current_index
        });

        let antardasha = &vim.maha_dashas[1].antar_dashas[0];
        assert_eq!(&as_json(antardasha), case.get("pratyantarOf"), "{ms}");
        let got = compute_vimshottari_pratyantar(antardasha).unwrap();
        assert_eq!(&as_json(&got), case.get("pratyantar"), "{ms}");
        let birth = &vim.maha_dashas[0];
        let got = compute_vimshottari_pratyantar_in(birth, &birth.antar_dashas[0]).unwrap();
        assert_eq!(&as_json(&got), case.get("pratyantarIn"), "{ms}");
    });
}

#[test]
fn dashas_at_the_edge_of_a_nakshatra_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/dasha-golden.json");
    let as_of = iso_ms(golden.get("_meta").get("asOf").str());
    let birth = golden.get("boundaryBirthMs").whole();
    let cases = golden.get("boundary").items();
    assert_eq!(cases.len(), 26);
    for case in cases {
        let moon = case.get("moonLon").num();
        assert_eq!(i64::from(nakshatra_of(moon)), case.get("nakIdx").whole());
        let vim = compute_vimshottari_dasha(birth, moon, as_of).unwrap();
        assert_eq!(&as_json(&vim), case.get("vimshottari"), "{moon}");
        let ashtottari = compute_ashtottari_dasha(birth, moon, as_of).unwrap();
        assert_eq!(&as_json(&ashtottari), case.get("ashtottari"), "{moon}");
        let yogini = compute_yogini_dasha(birth, moon, as_of).unwrap();
        assert_eq!(&as_json(&yogini), case.get("yogini"), "{moon}");
    }

    let e = Ephemeris::new();
    let moon = get_sidereal_moon_longitude(&e, birth, LAHIRI).unwrap();
    assert_eq!(moon, golden.get("boundaryBirthMoonLon").num());
    let vim = compute_vimshottari_dasha(birth, moon, as_of).unwrap();
    let cases = golden.get("pratyantarAll").items();
    assert_eq!(cases.len(), 18);
    for case in cases {
        let maha = &vim.maha_dashas[case.get("maha").whole() as usize];
        let antar = &maha.antar_dashas[case.get("antar").whole() as usize];
        assert_eq!(antar.lord.as_str(), case.get("lord").str());
        let periods = compute_vimshottari_pratyantar(antar).unwrap();
        assert_eq!(&as_json(&periods), case.get("periods"));
        let periods = compute_vimshottari_pratyantar_in(maha, antar).unwrap();
        assert_eq!(&as_json(&periods), case.get("periodsIn"));
    }

    let cases = golden.get("fromBirth").items();
    assert_eq!(cases.len(), 5);
    for case in cases {
        let ayanamsa = member(AyanamsaType::ALL, case.get("ayanamsa").str());
        let got = compute_vimshottari_dasha_from_birth(&e, birth, ayanamsa, as_of).unwrap();
        assert_eq!(&as_json(&got), case.get("result"), "{ayanamsa}");
        if ayanamsa == LAHIRI {
            assert_eq!(&as_json(&got), golden.get("fromBirthDefault"));
        }
    }

    // The end of a period is the start of the next.
    let case = &golden.get("sweep").items()[0];
    let (ms, moon) = (case.get("ms").whole(), case.get("moonLon").num());
    assert_eq!(golden.get("halfOpenPins").items().len(), 9);
    for pin in golden.get("halfOpenPins").items() {
        let got = compute_vimshottari_dasha(ms, moon, pin.get("pinMs").whole()).unwrap();
        assert_eq!(
            i64::from(got.current_index),
            pin.get("index").whole(),
            "{pin:?}"
        );
    }
}

#[test]
fn every_rule_for_two_lords_gives_the_years_of_the_typescript() {
    let golden = read_golden("jyotish/dasha-golden.json");
    let as_of = iso_ms(golden.get("_meta").get("asOf").str());
    let e = Ephemeris::new();
    let pune = GeoLocation::new(18.5204, 73.8567);
    for (part, count) in [("rule4", 20), ("rule4dTie", 12)] {
        let cases = golden.get(part).items();
        assert_eq!(cases.len(), count);
        for case in cases {
            let ms = case.get("ms").whole();
            let got = compute_narayan_dasha_variable(&e, ms, &pune, LAHIRI, as_of).unwrap();
            assert_eq!(
                &as_json(&got),
                case.get("variable"),
                "{:?}",
                case.get("label")
            );
        }
    }
}

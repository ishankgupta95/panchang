//! The golden `edges`: polar places, the ends of the years, bad input, and charts made by hand.

use super::argala::compute_argala;
use super::arudha::compute_arudhas;
use super::ashtakavarga::compute_ashtakavarga;
use super::aspects::compute_aspects;
use super::bhava::compute_bhava;
use super::charts::{compute_navamsa, compute_rashi_chart};
use super::dasha::*;
use super::doshas::*;
use super::karakas::{compute_jaimini8_karakas, compute_jaimini_karakas};
use super::kp_sub_lord::*;
use super::lagna::*;
use super::matching::compute_ashtakoot;
use super::pathu_porutham::compute_pathu_porutham;
use super::prashna::compute_prashna_chart;
use super::sade_sati::compute_sade_sati;
use super::shadbala::{compute_bhava_bala, compute_shadbala};
use super::tithi_pravesha::compute_tithi_pravesha;
use super::upagrahas::compute_upagrahas;
use super::varshaphala::compute_varshaphala;
use super::yogas::compute_yogas;
use crate::astronomy::ephemeris::Ephemeris;
use crate::json::Json;
use crate::json_writer::{JsonWriter, WriteJson};
use crate::testing::{for_each_in_parallel, member, read_golden, Sha256};
use crate::types::*;

const LAHIRI: AyanamsaType = AyanamsaType::Lahiri;
const EN: Language = Language::En;

/// One call of a case: the digest of its JSON, or a refusal with the same code and text. Where the
/// TypeScript crashes, or answers with a hole in the value, the code is `INVALID_INPUT`.
fn check<T: WriteJson>(case: &Json, call: &str, got: Result<T, PanchangError>) {
    match (got, case.get(call).field("refused")) {
        (Ok(got), None) => {
            let mut json = JsonWriter::compact();
            got.write_json(&mut json);
            let mut digest = Sha256::default();
            digest.update(json.finish().as_bytes());
            assert_eq!(digest.hex(), case.get(call).str(), "{call}: {case:?}");
        }
        (Err(error), Some(want)) => {
            let (code, text) = (want.items()[0].str(), want.items()[1].str());
            let own_text = matches!(code, "TypeError" | "hole");
            let code = match code {
                "TypeError" | "hole" | "RangeError" => "INVALID_INPUT",
                code => code,
            };
            assert_eq!(error.code().as_str(), code, "{call}: {case:?}");
            if !own_text {
                assert_eq!(error.to_string(), text, "{call}: {case:?}");
            }
        }
        (Ok(_), Some(want)) => panic!("{call} not refused: {want:?}, {case:?}"),
        (Err(error), None) => panic!("{call}: {error}: {case:?}"),
    }
}

/// The cases of that name. Every key of one that is no input is a call, so none can be missed.
fn cases<'a>(
    golden: &'a Json,
    name: &str,
    count: usize,
    inputs: usize,
    calls: usize,
) -> &'a [Json] {
    let cases = golden.get(name).items();
    assert_eq!(cases.len(), count, "{name}");
    for case in cases {
        assert_eq!(case.entries().len(), inputs + calls, "{name}");
    }
    cases
}

fn number(json: &Json) -> f64 {
    match json {
        Json::String(text) => match text.as_str() {
            "NaN" => f64::NAN,
            "Infinity" => f64::INFINITY,
            "-Infinity" => f64::NEG_INFINITY,
            other => panic!("{other}"),
        },
        json => json.num(),
    }
}

/// An invalid date is one past the range of JavaScript.
fn instant(json: &Json) -> i64 {
    match json {
        Json::String(_) => i64::MAX,
        json => json.whole(),
    }
}

fn location(json: &Json) -> GeoLocation {
    GeoLocation {
        latitude: json.get("latitude").num(),
        longitude: json.get("longitude").num(),
        elevation: json.field("elevation").map(Json::num),
    }
}

#[test]
fn births_at_the_edges_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/edges-golden.json");
    let as_of = golden.get("asOf").whole();
    let births = cases(&golden, "births", 16, 2, 17);
    for_each_in_parallel(births, |case| {
        let e = &Ephemeris::new();
        let (at, ms) = (&location(case.get("location")), instant(case.get("at")));
        let o = &BirthChartOptions::default();
        let kp = BirthChartOptions {
            house_system: Some(HouseSystem::PlacidusKp),
            ..BirthChartOptions::default()
        };
        check(case, "rashiChart", compute_rashi_chart(e, ms, at, o));
        check(case, "navamsa", compute_navamsa(e, ms, at, o));
        check(case, "horaLagna", compute_hora_lagna(e, ms, at, LAHIRI, EN));
        check(
            case,
            "ghatiLagna",
            compute_ghati_lagna(e, ms, at, LAHIRI, EN),
        );
        check(
            case,
            "bhavaLagna",
            compute_bhava_lagna(e, ms, at, LAHIRI, EN),
        );
        let sripati = compute_sripati_lagna_with_cusps(e, ms, at, LAHIRI, EN);
        check(case, "sripatiCusps", sripati);
        check(case, "placidus", compute_bhava(e, ms, at, &kp));
        check(case, "shadbala", compute_shadbala(e, ms, at, o));
        check(case, "bhavaBala", compute_bhava_bala(e, ms, at, o));
        check(case, "upagrahas", compute_upagrahas(e, ms, at, o));
        let vimshottari = compute_vimshottari_dasha_from_birth(e, ms, LAHIRI, as_of);
        check(case, "vimshottari", vimshottari);
        check(case, "chara", compute_chara_dasha(e, ms, at, LAHIRI, as_of));
        let narayan = compute_narayan_dasha_variable(e, ms, at, LAHIRI, as_of);
        check(case, "narayan", narayan);
        check(case, "varshaphala", compute_varshaphala(e, ms, 1, at, o));
        check(
            case,
            "tithiPravesha",
            compute_tithi_pravesha(e, ms, 1, at, o),
        );
        check(case, "kpCuspal", compute_kp_cuspal_sub_lords(e, ms, at, o));
        check(case, "prashna", compute_prashna_chart(e, ms, at, o));
    });
}

/// The chart with one thing changed, in `planets` and in `by_planet`.
fn edited(chart: &BirthChart, edit: &Json) -> BirthChart {
    let mut out = chart.clone();
    let mut planet = None;
    for (key, value) in edit.entries() {
        if key == "drop" {
            for name in value.items() {
                let dropped = member(GrahaName::ALL, name.str());
                out.planets.retain(|p| p.planet != dropped);
                out.by_planet.remove(&dropped);
            }
            continue;
        }
        if key == "lagna" {
            out.lagna.rashi.index = value.whole() as i32;
            continue;
        }
        if key == "planet" {
            planet = Some(member(GrahaName::ALL, value.str()));
            continue;
        }
        let planet = planet.expect("the planet comes first");
        let both = out.planets.iter_mut().chain(out.by_planet.values_mut());
        for placement in both.filter(|p| p.planet == planet) {
            match key.as_str() {
                "house" => placement.house = value.whole() as i32,
                "rashi" => placement.rashi.index = value.whole() as i32,
                "longitude" => placement.longitude = number(value),
                other => panic!("{other}"),
            }
        }
    }
    out
}

#[test]
fn charts_made_by_hand_are_read_as_the_typescript_does() {
    let golden = read_golden("jyotish/edges-golden.json");
    let from = golden.get("handmadeFrom");
    let (at, ms) = (location(from.get("location")), from.get("at").whole());
    let options = BirthChartOptions::default();
    let good = compute_rashi_chart(&Ephemeris::new(), ms, &at, &options).unwrap();
    for case in cases(&golden, "handmade", 24, 1, 12) {
        let chart = &edited(&good, case.get("edit"));
        let yogas = compute_yogas(chart, &ComputeYogasOptions::default());
        check(case, "yogas", yogas);
        check(case, "karakas7", compute_jaimini_karakas(chart));
        check(case, "karakas8", compute_jaimini8_karakas(chart));
        let reductions = AshtakavargaOptions { reductions: true };
        let ashtakavarga = compute_ashtakavarga(chart, reductions);
        check(case, "ashtakavarga", Ok(ashtakavarga));
        let trikona = ArgalaOptions {
            include_trikonargala: true,
        };
        check(case, "argala", Ok(compute_argala(chart, trikona)));
        check(case, "arudhas", compute_arudhas(chart, EN));
        let node_aspects = NodeAspects::FiveAndNine;
        let aspects = compute_aspects(chart, &AspectsOptions { node_aspects });
        check(case, "aspects", Ok(aspects));
        check(case, "mangal", compute_mangal_dosha(chart));
        let compatibility = compute_mangal_compatibility(&good, chart);
        check(case, "compatibility", compatibility);
        check(case, "kaalSarp", compute_kaal_sarp(chart));
        check(case, "pitru", compute_pitru_dosha(chart));
        check(case, "kpSignificators", compute_kp_significators(chart));
    }
}

#[test]
fn ages_dashas_and_moons_at_the_edges_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/edges-golden.json");
    let e = &Ephemeris::new();
    let from = golden.get("handmadeFrom");
    let (at, birth) = (&location(from.get("location")), from.get("at").whole());
    let o = &BirthChartOptions::default();
    for case in cases(&golden, "ages", 9, 1, 2) {
        let age = case.get("age").whole() as i32;
        check(
            case,
            "varshaphala",
            compute_varshaphala(e, birth, age, at, o),
        );
        let pravesha = compute_tithi_pravesha(e, birth, age, at, o);
        check(case, "tithiPravesha", pravesha);
    }
    for case in cases(&golden, "dashas", 16, 3, 3) {
        let (ms, as_of) = (instant(case.get("at")), instant(case.get("asOf")));
        let moon = number(case.get("moon"));
        let vimshottari = compute_vimshottari_dasha(ms, moon, as_of);
        check(case, "vimshottari", vimshottari);
        check(
            case,
            "ashtottari",
            compute_ashtottari_dasha(ms, moon, as_of),
        );
        check(case, "yogini", compute_yogini_dasha(ms, moon, as_of));
    }
    for case in cases(&golden, "sadeSatis", 7, 2, 1) {
        let (rashi, as_of) = (case.get("rashi").whole() as i32, instant(case.get("asOf")));
        check(case, "sadeSati", compute_sade_sati(e, rashi, as_of, LAHIRI));
    }
    for case in cases(&golden, "moons", 22, 2, 2) {
        let moon = |json: &Json| {
            let index = |key: &str| json.field(key).map(|i| i.whole() as i32);
            NatalMoon {
                rashi: index("rashi").unwrap(),
                nakshatra: index("nakshatra").unwrap(),
                lagna_rashi: index("lagnaRashi"),
                navamsa_rashi: index("navamsaRashi"),
                nakshatra_pada: index("nakshatraPada"),
            }
        };
        let (boy, girl) = (&moon(case.get("boy")), &moon(case.get("girl")));
        let ashtakoot = compute_ashtakoot(boy, girl, AshtakootOptions::default());
        check(case, "ashtakoot", ashtakoot);
        check(case, "pathuPorutham", compute_pathu_porutham(boy, girl));
    }
    for case in cases(&golden, "subLords", 6, 1, 1) {
        check(
            case,
            "subLord",
            compute_kp_sub_lord(number(case.get("longitude"))),
        );
    }
}

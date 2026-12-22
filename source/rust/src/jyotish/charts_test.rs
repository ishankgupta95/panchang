//! The goldens `charts`, `vargas` and `foundations`.

use super::aspects::compute_aspects;
use super::bhava::compute_bhava;
use super::charts::{compute_navamsa, compute_rashi_chart, index_planets, navamsa_longitude};
use super::dignity::compute_dignity;
use super::divisionals::*;
use super::lagna::*;
use super::matching_tables::*;
use super::natal_basis::{compute_natal_basis, graha_list, NatalBasis};
use super::planets::{compute_planetary_positions, sidereal_graha_longitudes, GRAHA_ABBR};
use crate::astronomy::ephemeris::Ephemeris;
use crate::json::Json;
use crate::json_writer::WriteJson;
use crate::testing::{
    as_json, for_each_in_parallel, instants, iso_ms, member, place, read_golden, Digest,
};
use crate::types::*;

const LAHIRI: AyanamsaType = AyanamsaType::Lahiri;
const EN: Language = Language::En;

/// The result, or the code of the error, against `{ok, chart}` or `{ok, code}`.
fn check_outcome(got: Result<impl WriteJson, PanchangError>, want: &Json, what: &str) {
    match got {
        Ok(chart) => assert_eq!(&as_json(&chart), want.get("chart"), "{what}"),
        Err(e) => {
            assert_eq!(want.get("ok"), &Json::Bool(false), "{what}: {e}");
            assert_eq!(e.code().as_str(), want.get("code").str(), "{what}");
        }
    }
}

fn index_text(i: i32) -> Text {
    i.to_string().into()
}

#[test]
fn nodes_and_positions_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/charts-golden.json");
    let abbr = golden.get("grahaAbbr").entries();
    assert_eq!(abbr.len(), 9);
    for ((graha, short), (name, want)) in GrahaName::ALL.iter().zip(GRAHA_ABBR).zip(abbr) {
        assert_eq!((graha.as_str(), short), (name.as_str(), want.str()));
    }

    let (low, high) = (golden.get("msLo").num(), golden.get("msHi").num());
    let seed = golden.get("seed").num() as u32 ^ 0x0D0E;
    let samples = instants(seed, golden.get("nodeSamples").num() as usize, low, high);
    let digests = golden.get("nodeDigests");
    assert_eq!(digests.entries().len(), 3);
    for_each_in_parallel(&[NodeType::Mean, NodeType::True], |&node| {
        let ephemeris = Ephemeris::new();
        let (mut rahu, mut ketu) = (Digest::new(), Digest::new());
        for &ms in &samples {
            let lon = sidereal_graha_longitudes(&ephemeris, ms as i64, LAHIRI, node).unwrap();
            rahu.push(lon[7]);
            ketu.push(lon[8]);
        }
        let name = format!("rahuSidereal:{node}");
        assert_eq!(rahu.hex(), digests.get(&name).str(), "{name}");
        if node == NodeType::Mean {
            assert_eq!(ketu.hex(), digests.get("ketuSidereal:mean").str());
        }
    });

    let ephemeris = Ephemeris::new();
    let cases = golden.get("nodeCases").items();
    assert_eq!(cases.len(), 400);
    for case in cases {
        let ms = case.get("ms").whole();
        for (node, name) in [(NodeType::Mean, "Mean"), (NodeType::True, "True")] {
            let lon = sidereal_graha_longitudes(&ephemeris, ms, LAHIRI, node).unwrap();
            assert_eq!(lon[7], case.get(&format!("rahu{name}")).num(), "{ms}");
            assert_eq!(lon[8], case.get(&format!("ketu{name}")).num(), "{ms}");
        }
    }

    let cases = golden.get("positions").items();
    assert_eq!(cases.len(), 25);
    for case in cases {
        let ms = case.get("ms").whole();
        for &node in NodeType::ALL {
            let got =
                compute_planetary_positions(&ephemeris, ms, LAHIRI, &index_text, &index_text, node);
            assert_eq!(&as_json(&got.unwrap()), case.get(node.as_str()), "{ms}");
        }
    }
}

#[test]
fn lagnas_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/charts-golden.json");
    let (low, high) = (golden.get("msLo").num(), golden.get("msHi").num());
    let seed = golden.get("seed").num() as u32 ^ 0x1A61;
    let samples = instants(seed, golden.get("lagnaSamples").num() as usize, low, high);
    let case_instants = golden.get("caseInstants").items();
    assert_eq!(golden.get("locations").items().len(), 3);
    for_each_in_parallel(golden.get("locations").items(), |location| {
        let ephemeris = Ephemeris::new();
        let name = location.get("name").str();
        let at = place(location);
        let mut sums: [Digest; 5] = std::array::from_fn(|_| Digest::new());
        for &ms in &samples {
            let l = compute_lagna(&ephemeris, ms as i64, &at, LAHIRI, EN).unwrap();
            let leaves = [
                l.sidereal_longitude,
                l.degree_in_rashi,
                l.rashi.index.into(),
                l.nakshatra.index.into(),
                l.pada.into(),
            ];
            for (sum, leaf) in sums.iter_mut().zip(leaves) {
                sum.push(leaf);
            }
        }
        let digests = golden.get("lagnaDigests").get(name);
        let keys = [
            "siderealLongitude",
            "degreeInRashi",
            "rashiIndex",
            "nakshatraIndex",
            "pada",
        ];
        for (key, sum) in keys.iter().zip(sums) {
            assert_eq!(sum.hex(), digests.get(key).str(), "{name} {key}");
        }

        let cases = golden.get("lagnaCases").get(name).items();
        assert_eq!((cases.len(), case_instants.len()), (48, 48));
        for (case, ms) in cases.iter().zip(case_instants) {
            for (key, ayanamsa, lang) in [
                ("en", LAHIRI, EN),
                ("hi", LAHIRI, Language::Hi),
                ("raman", AyanamsaType::Raman, EN),
            ] {
                let got = compute_lagna(&ephemeris, ms.whole(), &at, ayanamsa, lang).unwrap();
                assert_eq!(&as_json(&got), case.get(key), "{name} {ms:?} {key}");
            }
        }
    });
}

#[test]
fn special_lagnas_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/charts-golden.json");
    let special = golden.get("special").entries();
    assert_eq!(special.len(), 2);
    for_each_in_parallel(special, |(name, cases)| {
        let ephemeris = Ephemeris::new();
        let locations = golden.get("locations").items();
        let at = locations.iter().find(|l| l.get("name").str() == name);
        let at = place(at.unwrap());
        assert_eq!(cases.items().len(), 120);
        for case in cases.items() {
            let ms = case.get("ms").whole();
            let sunrise = find_sunrise_before(&ephemeris, ms, &at).unwrap();
            assert_eq!(sunrise, case.get("sunriseBefore").whole(), "{name} {ms}");
            type Special = fn(
                &Ephemeris,
                i64,
                &GeoLocation,
                AyanamsaType,
                Language,
            ) -> Result<LagnaInfo, PanchangError>;
            let kinds: [(&str, Special); 4] = [
                ("hora", compute_hora_lagna),
                ("ghati", compute_ghati_lagna),
                ("bhava", compute_bhava_lagna),
                ("sripati", compute_sripati_lagna),
            ];
            for (key, f) in kinds {
                let got = f(&ephemeris, ms, &at, LAHIRI, EN).unwrap();
                assert_eq!(&as_json(&got), case.get(key), "{name} {ms} {key}");
            }
            let got = compute_sripati_lagna_with_cusps(&ephemeris, ms, &at, LAHIRI, EN).unwrap();
            assert_eq!(&as_json(&got.cusps), case.get("sripatiCusps"), "{ms}");
        }
    });
}

fn check_basis(basis: &NatalBasis, want: &Json) {
    assert_eq!(basis.ayanamsa_type.as_str(), want.get("ayanamsaType").str());
    assert_eq!(basis.lang.as_str(), want.get("lang").str());
    assert_eq!(basis.node_type.as_str(), want.get("nodeType").str());
    assert_eq!(&as_json(&basis.lagna), want.get("lagna"));
    assert_eq!(&as_json(&basis.positions), want.get("positions"));
}

#[test]
fn the_natal_basis_is_that_of_the_typescript() {
    let golden = read_golden("jyotish/charts-golden.json");
    let ephemeris = Ephemeris::new();
    let events = golden.get("events").items();
    let cases = golden.get("basis").items();
    assert_eq!((events.len(), cases.len()), (5, 5));
    for (event, case) in events.iter().zip(cases) {
        let (ms, at) = (event.get("ms").whole(), place(event.get("loc")));
        let options = BirthChartOptions::default();
        let basis = compute_natal_basis(&ephemeris, ms, &at, &options).unwrap();
        check_basis(&basis, case);
        let order = graha_list(&basis).map(|pos| pos.planet);
        assert_eq!(&as_json(&order), case.get("grahaOrder"));
    }
    let case = golden.get("basisWithOptions");
    let options = BirthChartOptions {
        ayanamsa: Some(AyanamsaType::Raman),
        language: Language::Hi,
        node_type: NodeType::True,
        ..BirthChartOptions::default()
    };
    let ms = iso_ms(case.get("birthDate").str());
    let at = place(case.get("location"));
    let basis = compute_natal_basis(&ephemeris, ms, &at, &options).unwrap();
    assert_eq!((basis.birth_date, basis.location), (ms, at));
    check_basis(&basis, case);
}

#[test]
fn varga_rules_are_bit_identical() {
    let golden = read_golden("jyotish/vargas-golden.json");
    let longitudes = golden.get("longitudes").items();
    let count = golden.get("caseCount").num() as usize;
    assert_eq!((longitudes.len(), count), (8783, 1583));
    type Rule = fn(f64) -> f64;
    let rules: [(Divisional, Rule); 7] = [
        (Divisional::D2, hora_longitude),
        (Divisional::D3, drekkana_longitude),
        (Divisional::D7, saptamsa_longitude),
        (Divisional::D9, navamsa_longitude),
        (Divisional::D10, dasamsa_longitude),
        (Divisional::D12, dwadasamsa_longitude),
        (Divisional::D30, trimsamsa_longitude),
    ];
    for (varga, rule) in rules {
        let values = golden.get("transformValues").get(varga.as_str()).items();
        assert_eq!(values.len(), count);
        for (lon, want) in longitudes.iter().zip(values) {
            let got = rule(lon.num());
            assert_eq!(got.to_bits(), want.num().to_bits(), "{varga} {lon:?}");
        }
        let mut digest = Digest::new();
        for lon in longitudes {
            digest.push(rule(lon.num()));
        }
        let want = golden.get("transformDigests").get(varga.as_str());
        assert_eq!(digest.hex(), want.str(), "{varga}");
    }
}

#[test]
fn charts_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/vargas-golden.json");
    let ephemeris = Ephemeris::new();
    let defaults = BirthChartOptions::default();
    let events = golden.get("events").items();
    assert_eq!(events.len(), 5);
    for (i, event) in events.iter().enumerate() {
        let (ms, at) = (event.get("ms").whole(), place(event.get("loc")));
        let name = event.get("name").str();
        for &system in HouseSystem::ALL {
            let options = BirthChartOptions {
                house_system: Some(system),
                ..defaults
            };
            let want = |part: &str| {
                let case = &golden.get(part).items()[i];
                case.get("systems").get(system.as_str()).clone()
            };
            let what = format!("{name} {system}");
            let bhava = compute_bhava(&ephemeris, ms, &at, &options);
            check_outcome(bhava, &want("bhava"), &what);
            let chart = compute_rashi_chart(&ephemeris, ms, &at, &options);
            check_outcome(chart, &want("rashiCharts"), &what);
        }
        let case = &golden.get("vargaCharts").items()[i];
        assert_eq!(case.get("charts").entries().len(), 7);
        for &varga in Divisional::ALL {
            let got = compute_divisional_chart(&ephemeris, ms, &at, varga, &defaults).unwrap();
            let want = case.get("charts").get(varga.as_str());
            assert_eq!(&as_json(&got), want, "{name} {varga}");
        }
        let got = compute_navamsa(&ephemeris, ms, &at, &defaults).unwrap();
        assert_eq!(&as_json(&got), case.get("navamsa"), "{name}");
        if i == 2 {
            let chart = compute_rashi_chart(&ephemeris, ms, &at, &defaults).unwrap();
            let indexed = index_planets(&chart.planets);
            assert_eq!(&as_json(&indexed), golden.get("indexedSample"));
        }
    }

    let pune = GeoLocation::new(18.5204, 73.8567);
    let instants = golden.get("chartInstants").items();
    assert_eq!(instants.len(), 200);
    let mut houses = Digest::new();
    let mut rashis: [Digest; 7] = std::array::from_fn(|_| Digest::new());
    for ms in instants {
        let ms = ms.whole();
        let chart = compute_rashi_chart(&ephemeris, ms, &pune, &defaults).unwrap();
        let in_base_13 = |acc: f64, digit: i32| acc * 13.0 + f64::from(digit);
        houses.push(chart.planets.iter().map(|p| p.house).fold(0.0, in_base_13));
        for (digest, &varga) in rashis.iter_mut().zip(Divisional::ALL) {
            let c = compute_divisional_chart(&ephemeris, ms, &pune, varga, &defaults).unwrap();
            let first = f64::from(c.lagna_rashi.index);
            digest.push(
                c.planets
                    .iter()
                    .map(|p| p.rashi.index)
                    .fold(first, in_base_13),
            );
        }
    }
    assert_eq!(houses.hex(), golden.get("houseDigest").str());
    for (digest, varga) in rashis.into_iter().zip(Divisional::ALL) {
        let want = golden.get("vargaRashiDigests").get(varga.as_str());
        assert_eq!(digest.hex(), want.str(), "{varga}");
    }
}

#[test]
fn placidus_fails_at_the_latitudes_of_the_typescript() {
    let golden = read_golden("jyotish/vargas-golden.json");
    let ephemeris = Ephemeris::new();
    let options = BirthChartOptions {
        house_system: Some(HouseSystem::PlacidusKp),
        ..BirthChartOptions::default()
    };
    let cases = golden.get("placidusLatitudeSweep").items();
    assert_eq!(cases.len(), 90);
    let ms = iso_ms("2025-01-14T06:00:00.000Z");
    for case in cases {
        let at = GeoLocation::new(case.get("latitude").num(), 77.209);
        let got = compute_bhava(&ephemeris, ms, &at, &options);
        let code = got.err().map(|e| e.code());
        assert_eq!(&as_json(&code), case.get("code"), "{at:?}");
    }
}

/// A chart that has only what the aspects read.
fn chart_of_houses(houses: impl Iterator<Item = (GrahaName, i32)>) -> BirthChart {
    let nowhere = || RashiInfo {
        index: 0,
        name: "".into(),
    };
    let planets: Vec<PlanetPlacement> = houses
        .map(|(planet, house)| PlanetPlacement {
            planet,
            longitude: 0.0,
            rashi: nowhere(),
            degree_in_rashi: 0.0,
            house,
            is_retrograde: false,
        })
        .collect();
    BirthChart {
        divisional: "D1".into(),
        lagna: LagnaInfo {
            sidereal_longitude: 0.0,
            rashi: nowhere(),
            degree_in_rashi: 0.0,
            nakshatra: NakshatraIndexInfo {
                index: 0,
                name: "".into(),
            },
            pada: 1,
        },
        bhava: BhavaChart {
            system: HouseSystem::WholeSign,
            houses: vec![],
            ascendant_longitude: 0.0,
            mc_longitude: 0.0,
        },
        by_planet: index_planets(&planets),
        planets,
    }
}

#[test]
fn dignities_and_aspects_are_those_of_the_typescript_for_every_input() {
    let golden = read_golden("jyotish/foundations-golden.json");
    let cases = golden.get("dignity").items();
    assert_eq!(cases.len(), 108);
    for case in cases {
        let graha = member(GrahaName::ALL, case.get("graha").str());
        let rashi = case.get("rashi").whole() as i32;
        let got = compute_dignity(graha, rashi).unwrap();
        assert_eq!(got.as_str(), case.get("dignity").str(), "{graha} {rashi}");
    }
    for rashi in [-1, 12] {
        let e = compute_dignity(GrahaName::Sun, rashi).unwrap_err();
        assert_eq!(e.code(), PanchangErrorCode::InvalidInput);
    }

    let cases = golden.get("aspects").items();
    assert_eq!(cases.len(), 24);
    for case in cases {
        let houses = case.get("houses").entries().iter();
        let chart = chart_of_houses(
            houses.map(|(name, house)| (member(GrahaName::ALL, name), house.whole() as i32)),
        );
        let node_aspects = member(NodeAspects::ALL, case.get("nodeAspects").str());
        let got = compute_aspects(&chart, &AspectsOptions { node_aspects });
        assert_eq!(&as_json(&got), case.get("result"));
    }
    let chart = chart_of_houses(GrahaName::ALL.iter().copied().zip(1..));
    let got = compute_aspects(&chart, &AspectsOptions::default());
    assert_eq!(&as_json(&got), golden.get("aspectsDefault"));
}

#[test]
fn matching_tables_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/foundations-golden.json");
    let texts = |names: &[&'static str]| as_json(names);
    let whole = |numbers: &[usize]| as_json(&numbers.iter().map(|&n| n as f64).collect::<Vec<_>>());
    let ours = [
        ("varnaOrder", texts(&Varna::ALL.map(Varna::as_str))),
        ("varnaRank", as_json(&VARNA_RANK)),
        ("rashiVarna", texts(&RASHI_VARNA.map(Varna::as_str))),
        ("vashyaOrder", texts(&Vashya::ALL.map(Vashya::as_str))),
        ("vashyaIndex", whole(&Vashya::ALL.map(vashya_index))),
        ("rashiVashya", texts(&RASHI_VASHYA.map(Vashya::as_str))),
        ("vashyaScore", as_json(&VASHYA_SCORE)),
        ("yoniOrder", texts(&YoniAnimal::ALL.map(YoniAnimal::as_str))),
        ("yoniIndex", whole(&YoniAnimal::ALL.map(yoni_index))),
        (
            "nakshatraYoni",
            texts(&NAKSHATRA_YONI.map(YoniAnimal::as_str)),
        ),
        ("yoniScore", as_json(&YONI_SCORE)),
        ("rashiLord", as_json(&RASHI_LORD)),
        ("naisargikaMaitri", as_json(&NAISARGIKA_MAITRI)),
        ("grahaMaitriScore", as_json(&GRAHA_MAITRI_SCORE)),
        ("maitriIdx", whole(&[-1, 0, 1].map(maitri_idx))),
        ("ganaOrder", texts(&Gana::ALL.map(Gana::as_str))),
        ("ganaIdx", whole(&Gana::ALL.map(gana_idx))),
        ("nakshatraGana", texts(&NAKSHATRA_GANA.map(Gana::as_str))),
        ("ganaScore", as_json(&GANA_SCORE)),
        ("nadiOrder", texts(&Nadi::ALL.map(Nadi::as_str))),
        ("nakshatraNadi", texts(&NAKSHATRA_NADI.map(Nadi::as_str))),
        (
            "inauspiciousTaraRemainders",
            as_json(&INAUSPICIOUS_TARA_REMAINDERS),
        ),
        ("bhakootDoshicDistances", as_json(&BHAKOOT_DOSHIC_DISTANCES)),
    ];
    let tables = golden.get("tables");
    assert_eq!(tables.entries().len(), ours.len());
    for (name, table) in ours {
        assert_eq!(&table, tables.get(name), "{name}");
    }
}

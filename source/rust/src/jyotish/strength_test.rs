//! The golden `shadbala`, and `chartrules` without its doshas.

use super::argala::compute_argala;
use super::arudha::compute_arudhas;
use super::ashtakavarga::*;
use super::ashtakavarga_tables::*;
use super::charts::compute_rashi_chart;
use super::karakas::{compute_jaimini8_karakas, compute_jaimini_karakas};
use super::shadbala::*;
use crate::astronomy::ephemeris::Ephemeris;
use crate::json::Json;
use crate::testing::{as_json, for_each_in_parallel, member, place, read_golden, Digest};
use crate::types::*;

const REDUCED: AshtakavargaOptions = AshtakavargaOptions { reductions: true };
const TRIKONA: ArgalaOptions = ArgalaOptions {
    include_trikonargala: true,
};

#[test]
fn shadbala_is_that_of_the_typescript() {
    let golden = read_golden("jyotish/shadbala-golden.json");
    assert_eq!(&as_json(&BHAVA_DIK_VALUES), golden.get("bhavaDikValues"));
    let options = BirthChartOptions::default();
    let check = |e: &Ephemeris, case: &Json, at: &GeoLocation| {
        let ms = case.get("ms").whole();
        let got = compute_shadbala(e, ms, at, &options).unwrap();
        assert_eq!(&as_json(&got), case.get("shadbala"), "{ms}");
        let got = compute_bhava_bala(e, ms, at, &options).unwrap();
        assert_eq!(&as_json(&got), case.get("bhavaBala"), "{ms}");
    };
    let e = Ephemeris::new();
    let (events, cases) = (golden.get("events").items(), golden.get("perEvent").items());
    assert_eq!((events.len(), cases.len()), (5, 5));
    for (event, case) in events.iter().zip(cases) {
        let at = place(event.get("loc"));
        if *case.get("ok") == Json::Bool(true) {
            check(&e, case, &at);
        } else {
            let got = compute_shadbala(&e, case.get("ms").whole(), &at, &options);
            assert_eq!(got.unwrap_err().code().as_str(), case.get("code").str());
        }
    }
    assert_eq!(golden.get("sweep").items().len(), 60);
    for_each_in_parallel(golden.get("sweep").items(), |case| {
        check(&Ephemeris::new(), case, &GeoLocation::new(18.5204, 73.8567));
    });

    assert_eq!(golden.get("ojha").items().len(), 12);
    for case in golden.get("ojha").items() {
        let rashi = case.get("rashi").whole() as i32;
        for (graha, want) in case.get("values").entries() {
            let got = ojha_yugma_bala(member(GrahaName::ALL, graha), rashi, rashi);
            assert_eq!(got, want.num(), "{graha} in {rashi}");
        }
    }
}

#[test]
fn chart_rules_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/chartrules-golden.json");
    let e = Ephemeris::new();
    let options = BirthChartOptions::default();
    let (events, cases) = (golden.get("events").items(), golden.get("perEvent").items());
    assert_eq!((events.len(), cases.len()), (5, 5));
    for (event, case) in events.iter().zip(cases) {
        let at = place(event.get("loc"));
        let ms = event.get("ms").whole();
        let chart = compute_rashi_chart(&e, ms, &at, &options).unwrap();
        for (name, ours) in [
            (
                "ashtakavarga",
                as_json(&compute_ashtakavarga(&chart, Default::default())),
            ),
            (
                "ashtakavargaReduced",
                as_json(&compute_ashtakavarga(&chart, REDUCED)),
            ),
            (
                "karakas7",
                as_json(&compute_jaimini_karakas(&chart).unwrap()),
            ),
            (
                "karakas8",
                as_json(&compute_jaimini8_karakas(&chart).unwrap()),
            ),
            (
                "argala",
                as_json(&compute_argala(&chart, Default::default())),
            ),
            ("argalaTrikona", as_json(&compute_argala(&chart, TRIKONA))),
            (
                "arudhasEn",
                as_json(&compute_arudhas(&chart, Language::En).unwrap()),
            ),
            (
                "arudhasHi",
                as_json(&compute_arudhas(&chart, Language::Hi).unwrap()),
            ),
        ] {
            assert_eq!(&ours, case.get(name), "{name} at {ms}");
        }
    }

    let pune = GeoLocation::new(18.5204, 73.8567);
    let fold = |values: &mut dyn Iterator<Item = i32>, radix: i32| {
        f64::from(values.fold(0, |acc, v| (acc * radix + v) % 1_000_003))
    };
    let mut digests: [Digest; 4] = std::array::from_fn(|_| Digest::new());
    assert_eq!(golden.get("chartInstants").items().len(), 200);
    for ms in golden.get("chartInstants").items() {
        let chart = compute_rashi_chart(&e, ms.whole(), &pune, &options).unwrap();
        let varga = compute_ashtakavarga(&chart, REDUCED);
        let arudhas = compute_arudhas(&chart, Language::En).unwrap();
        let argala = compute_argala(&chart, ArgalaOptions::default());
        let count = |a: &ArgalaPerBhava| (a.argala.len() * 10 + a.virodhargala.len()) as i32;
        let leaves = [
            fold(&mut varga.sarvashtaka.into_iter(), 61),
            fold(&mut varga.reduced.unwrap().sarvashtaka.into_iter(), 61),
            fold(&mut arudhas.iter().map(|a| a.arudha_rashi), 13),
            fold(&mut argala.iter().map(count), 23),
        ];
        for (digest, leaf) in digests.iter_mut().zip(leaves) {
            digest.push(leaf);
        }
    }
    let names = [
        "sarvashtaka",
        "sarvashtakaReduced",
        "arudhaRashis",
        "argalaCounts",
    ];
    for (digest, name) in digests.into_iter().zip(names) {
        assert_eq!(
            digest.hex(),
            golden.get("digests").get(name).str(),
            "{name}"
        );
    }
}

#[test]
fn ashtakavarga_grids_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/chartrules-golden.json");
    let tables = golden.get("tables");
    let contributors = ASHTAKAVARGA_CONTRIBUTORS.map(|c| Json::String(c.as_str().to_string()));
    assert_eq!(contributors, tables.get("contributors").items());
    assert_eq!(&as_json(&ASHTAKAVARGA_RECEIVERS), tables.get("receivers"));
    assert_eq!(tables.get("beneficOffsets").entries().len(), 7);
    for (i, receiver) in ASHTAKAVARGA_RECEIVERS.iter().enumerate() {
        let want = tables.get("beneficOffsets").get(receiver.as_str());
        for (j, contributor) in ASHTAKAVARGA_CONTRIBUTORS.iter().enumerate() {
            let offsets = as_json(&BENEFIC_OFFSETS[i][j].to_vec());
            assert_eq!(&offsets, want.get(contributor.as_str()));
        }
        let total = tables.get("bhinnashtakaTotal").get(receiver.as_str());
        assert_eq!(i64::from(BHINNASHTAKA_TOTAL[i]), total.whole());
    }
    assert_eq!(
        i64::from(SARVASHTAKA_TOTAL),
        tables.get("sarvashtakaTotal").whole()
    );
    let pairs = EKADHIPATYA_PAIRS.map(|p| p.to_vec());
    assert_eq!(&as_json(&pairs), tables.get("ekadhipatyaPairs"));
    assert_eq!(
        &as_json(&TRIKONA_TRIADS.map(|t| t.to_vec())),
        tables.get("trikonaTriads")
    );

    assert_eq!(golden.get("bhinnashtakaSweep").items().len(), 12);
    for case in golden.get("bhinnashtakaSweep").items() {
        let rashis = [Some(case.get("rashi").whole() as i32); 8];
        for (i, receiver) in ASHTAKAVARGA_RECEIVERS.iter().enumerate() {
            let want = case.get("grids").get(receiver.as_str());
            assert_eq!(&as_json(&bhinnashtaka_for(i, &rashis)), want);
        }
    }

    let numbers =
        |json: &Json| -> Vec<i32> { json.items().iter().map(|x| x.whole() as i32).collect() };
    let grids = golden.get("sodhanaGrids").items();
    let occupancies = golden.get("sodhanaOccupancies").items();
    assert_eq!((grids.len(), occupancies.len()), (48, 8));
    for (i, grid) in grids.iter().enumerate() {
        let grid: BhinnashtakaGrid = numbers(grid).try_into().unwrap();
        let want = &golden.get("trikonaResults").items()[i];
        assert_eq!(&as_json(&apply_trikona_sodhana(&grid)), want);
        for (j, occupied) in occupancies.iter().enumerate() {
            let want = &golden.get("ekadhipatyaResults").items()[i].items()[j];
            let got = apply_ekadhipatya_sodhana(&grid, &numbers(occupied));
            assert_eq!(&as_json(&got), want, "grid {i}, occupancy {j}");
        }
    }
}

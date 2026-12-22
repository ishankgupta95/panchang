//! The golden `matching`, and the dosha parts of `chartrules`.

use super::charts::compute_rashi_chart;
use super::doshas::*;
use super::matching::compute_ashtakoot;
use super::pathu_porutham::compute_pathu_porutham;
use super::pathu_porutham_tables::*;
use crate::astronomy::ephemeris::Ephemeris;
use crate::json::Json;
use crate::testing::{as_json, place, read_golden, Digest};
use crate::types::*;

const GANA: AshtakootOptions = AshtakootOptions {
    gana_cancellation: true,
};

fn moon(json: &Json) -> NatalMoon {
    let mut out = NatalMoon::default();
    for (key, value) in json.entries() {
        let value = value.whole() as i32;
        match key.as_str() {
            "rashi" => out.rashi = value,
            "nakshatra" => out.nakshatra = value,
            "lagnaRashi" => out.lagna_rashi = Some(value),
            "navamsaRashi" => out.navamsa_rashi = Some(value),
            "nakshatraPada" => out.nakshatra_pada = Some(value),
            _ => panic!("{key}"),
        }
    }
    out
}

#[test]
fn matches_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/matching-golden.json");
    let tables = golden.get("tables");
    let rajju = NAKSHATRA_RAJJU.map(|r| Json::String(r.as_str().to_string()));
    assert_eq!(rajju, tables.get("nakshatraRajju").items());
    let pairs = |rows: &[[i32; 2]]| as_json(&rows.iter().map(|r| r.to_vec()).collect::<Vec<_>>());
    assert_eq!(&pairs(&VEDHA_PAIRS), tables.get("vedhaPairs"));
    assert_eq!(
        &pairs(&RASHI_DOSHIC_DISTANCES),
        tables.get("rashiDoshicDistances")
    );
    let vedha: Vec<Option<i32>> = (0..27).map(vedha_of).collect();
    assert_eq!(&as_json(&vedha), tables.get("vedhaOf"));
    let distances = as_json(&MAHENDRA_AUSPICIOUS_DISTANCES);
    assert_eq!(&distances, tables.get("mahendraAuspiciousDistances"));
    let remainders = as_json(&DINA_AUSPICIOUS_REMAINDERS);
    assert_eq!(&remainders, tables.get("dinaAuspiciousRemainders"));

    let cases = golden.get("results").items();
    assert_eq!(cases.len(), 164);
    for case in cases {
        let label = case.get("label").str();
        let (boy, girl) = (moon(case.get("boy")), moon(case.get("girl")));
        let got = compute_ashtakoot(&boy, &girl, AshtakootOptions::default()).unwrap();
        assert_eq!(&as_json(&got), case.get("ashtakoot"), "{label}");
        let got = compute_ashtakoot(&boy, &girl, GANA).unwrap();
        assert_eq!(&as_json(&got), case.get("ashtakootGana"), "{label}");
        let got = compute_pathu_porutham(&boy, &girl).unwrap();
        assert_eq!(&as_json(&got), case.get("pathuPorutham"), "{label}");
    }
}

/// Every pair of Moons: 324 by 324.
#[test]
fn the_whole_domain_matches_as_in_the_typescript() {
    const DIGEST_MOD: f64 = 1_000_003.0;
    let golden = read_golden("jyotish/matching-golden.json");
    let moons: Vec<NatalMoon> = (0..12 * 27)
        .map(|i| NatalMoon {
            rashi: i / 27,
            nakshatra: i % 27,
            ..NatalMoon::default()
        })
        .collect();
    let mut digests: [Digest; 4] = std::array::from_fn(|_| Digest::new());
    let mut count = 0;
    for boy in &moons {
        for girl in &moons {
            count += 1;
            let plain = compute_ashtakoot(boy, girl, AshtakootOptions::default()).unwrap();
            let gana = compute_ashtakoot(boy, girl, GANA).unwrap();
            let pathu = compute_pathu_porutham(boy, girl).unwrap();
            let koots = { plain.koots.iter() }
                .fold(0.0, |acc, k| (acc * 17.0 + k.score * 2.0) % DIGEST_MOD);
            let flag = |b: bool| f64::from(u8::from(b));
            let start = f64::from(pathu.total_passes) * 2.0 + flag(pathu.recommended);
            let passes = pathu.poruthams.iter().fold(start, |acc, p| {
                (acc * 5.0 + flag(p.passes) * 2.0 + flag(p.veto == Some(true))) % DIGEST_MOD
            });
            let leaves = [plain.total_score, koots, gana.total_score, passes];
            for (digest, leaf) in digests.iter_mut().zip(leaves) {
                digest.push(leaf);
            }
        }
    }
    assert_eq!(count, golden.get("domainSize").whole());
    let want = golden.get("domainDigests");
    let names = [
        "ashtakootTotal",
        "ashtakootKoots",
        "ashtakootGanaTotal",
        "pathuPasses",
    ];
    for (digest, name) in digests.into_iter().zip(names) {
        assert_eq!(digest.hex(), want.get(name).str(), "{name}");
    }
}

#[test]
fn doshas_are_those_of_the_typescript() {
    let golden = read_golden("jyotish/chartrules-golden.json");
    let e = Ephemeris::new();
    let options = BirthChartOptions::default();
    let events = golden.get("events").items();
    let chart = |event: &Json| {
        let at = place(event.get("loc"));
        compute_rashi_chart(&e, event.get("ms").whole(), &at, &options).unwrap()
    };
    let charts: Vec<BirthChart> = events.iter().map(chart).collect();
    assert_eq!((charts.len(), golden.get("pairs").items().len()), (5, 5));
    for (i, case) in golden.get("perEvent").items().iter().enumerate() {
        let got = compute_mangal_dosha(&charts[i]).unwrap();
        assert_eq!(&as_json(&got), case.get("mangal"));
        let got = compute_kaal_sarp(&charts[i]).unwrap();
        assert_eq!(&as_json(&got), case.get("kaalSarp"));
        let got = compute_pitru_dosha(&charts[i]).unwrap();
        assert_eq!(&as_json(&got), case.get("pitru"));

        let pair = &golden.get("pairs").items()[i];
        let got = compute_mangal_compatibility(&charts[i], &charts[(i + 1) % 5]).unwrap();
        assert_eq!(&as_json(&got), pair.get("compatibility"));
    }

    let pune = GeoLocation::new(18.5204, 73.8567);
    let mut digest = Digest::new();
    assert_eq!(golden.get("chartInstants").items().len(), 200);
    for ms in golden.get("chartInstants").items() {
        let chart = compute_rashi_chart(&e, ms.whole(), &pune, &options).unwrap();
        let mangal = compute_mangal_dosha(&chart).unwrap();
        let kaal_sarp = compute_kaal_sarp(&chart).unwrap();
        let pitru = compute_pitru_dosha(&chart).unwrap();
        let flags = i32::from(mangal.afflicted) * 4
            + i32::from(kaal_sarp.afflicted) * 2
            + i32::from(pitru.afflicted)
            + 8 * i32::from(kaal_sarp.partial)
            + 16 * kaal_sarp.rahu_house
            + 256 * pitru.reasons.len() as i32;
        digest.push(f64::from(flags));
    }
    assert_eq!(digest.hex(), golden.get("digests").get("doshaFlags").str());
}

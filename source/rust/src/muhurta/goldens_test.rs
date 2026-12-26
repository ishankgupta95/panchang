//! The golden `muhurta`: the stock rules, the yogas, the scores and the table files.

use std::cell::Cell;
use std::collections::HashMap;

use super::build_muhurta_table::build_muhurta_table;
use super::engine::*;
use super::muhurta_table::*;
use super::rules::STOCK_MUHURTA_RULES;
use super::vara_tithi_yogas::compute_vara_tithi_yogas;
use crate::astronomy::ephemeris::Ephemeris;
use crate::calendar::edges_test::window;
use crate::jsnum::utc_ms;
use crate::json::Json;
use crate::testing::{as_json, in_order, place, read_golden, sha};
use crate::types::*;
use crate::utils::cancel::NEVER;
use crate::utils::zones::Zones;

const DAY_MS: i64 = 86_400_000;
const PUNE: GeoLocation = GeoLocation {
    latitude: 18.5204,
    longitude: 73.8567,
    elevation: None,
};

fn stock(id: &str) -> MuhurtaRule {
    let found = STOCK_MUHURTA_RULES.iter().find(|(name, _)| *name == id);
    MuhurtaRule::from(found.unwrap().1)
}

/// `MU_SYNTHETIC` of the generator: what no stock rule asks for.
fn synthetic(id: &str) -> MuhurtaRule {
    let all = |count: i32| (0..count).collect::<Vec<_>>();
    let mut rule = MuhurtaRule::new(id.to_string());
    match id {
        "syn-yoga" => {
            rule.auspicious_yogas = all(8);
            rule.inauspicious_yogas = (16..27).collect();
        }
        "syn-shukla" => rule.require_paksha = Some(Paksha::Shukla),
        "syn-krishna" => rule.require_paksha = Some(Paksha::Krishna),
        "syn-bhadra-exclude" => rule.bhadra = Some(BhadraMode::Exclude),
        "syn-bhadra-ignore" => rule.bhadra = Some(BhadraMode::Ignore),
        "syn-bhadra-legacy" => rule.exclude_bhadra = true,
        "syn-bhadra-both" => {
            rule.bhadra = Some(BhadraMode::Penalize);
            rule.exclude_bhadra = true;
        }
        "syn-novty" | "syn-vty-explicit-true" => {
            rule.vara_tithi_yogas = id != "syn-novty";
            rule.auspicious_tithis = vec![0, 5, 10, 15, 20, 25];
        }
        "syn-panchaka" => rule.exclude_panchaka = true,
        "syn-gandamula" => rule.exclude_ganda_mula = true,
        "syn-eclipse" => rule.exclude_eclipse = true,
        "syn-adhika" => rule.exclude_adhika_masa = true,
        "syn-ekadashi" => rule.exclude_ekadashi = true,
        "syn-kharmas" => rule.exclude_kharmas = true,
        "syn-chaturmas" => rule.exclude_chaturmas = true,
        "syn-amavasya" => rule.exclude_amavasya = true,
        "syn-solar-months" => rule.exclude_solar_months = vec![3, 9],
        "syn-lunar-months" => rule.exclude_lunar_months = vec![0, 4, 9],
        "syn-pitru" => rule.exclude_pitru_paksha = true,
        "syn-combustion" => rule.exclude_combustion = true,
        "syn-window-any" => rule.window = Some(MuhurtaWindowRule::default()),
        "syn-window-cuts" => {
            rule.bhadra = Some(BhadraMode::Penalize);
            rule.window = Some(MuhurtaWindowRule {
                exclude_yogas: vec![0, 5, 8, 9, 12, 14, 16, 18, 26],
                exclude_vishti: true,
                exclude_fixed_karanas: true,
                ..MuhurtaWindowRule::default()
            });
        }
        "syn-window-gandanta" => {
            rule.bhadra = Some(BhadraMode::Penalize);
            rule.window = Some(MuhurtaWindowRule {
                nakshatras: Some(vec![9, 18, 26]),
                exclude_gandanta: true,
                ..MuhurtaWindowRule::default()
            });
        }
        "syn-window-limits" => {
            rule.window = Some(MuhurtaWindowRule {
                tithis: Some(vec![1, 4, 6, 9, 11, 16, 19, 21, 24, 26]),
                varas: Some(vec![1, 2, 4, 6]),
                daylight_share: Some(0.7),
                latest_start_hours: Some(5.5),
                ..MuhurtaWindowRule::default()
            });
        }
        "syn-window-none" => {
            rule.window = Some(MuhurtaWindowRule {
                nakshatras: Some(Vec::new()),
                ..MuhurtaWindowRule::default()
            });
        }
        "syn-clamp-high" => {
            rule.auspicious_tithis = all(30);
            rule.auspicious_nakshatras = all(27);
            rule.auspicious_varas = all(7);
            rule.auspicious_yogas = all(27);
        }
        "syn-clamp-low" => {
            rule.inauspicious_tithis = all(30);
            rule.inauspicious_nakshatras = all(27);
            rule.inauspicious_varas = all(7);
            rule.inauspicious_yogas = all(27);
            rule.bhadra = Some(BhadraMode::Penalize);
        }
        "syn-unnamed" => {}
        _ => panic!("no rule {id}"),
    }
    rule
}

fn texts(golden: &Json) -> Vec<&str> {
    golden.items().iter().map(Json::str).collect()
}

#[test]
fn the_stock_rules_are_those_of_the_typescript() {
    let golden = read_golden("muhurta/muhurta-golden.json");
    let table = golden.get("ruleTable").items();
    assert_eq!((table.len(), STOCK_MUHURTA_RULES.len()), (13, 13));
    for row in table {
        let (id, want) = (row.get("id").str(), row.get("rule"));
        let rule = stock(id);
        let indices = |key: &str| match want.field(key) {
            Some(list) => { list.items().iter() }.map(|i| i.whole() as i32).collect(),
            None => Vec::new(),
        };
        let flag = |key: &str| want.field(key) == Some(&Json::Bool(true));
        let mut expected = MuhurtaRule::new(want.get("occasion").str().to_string());
        expected.name = Some(want.get("name").str().to_string().into());
        expected.auspicious_tithis = indices("auspiciousTithis");
        expected.inauspicious_tithis = indices("inauspiciousTithis");
        expected.auspicious_nakshatras = indices("auspiciousNakshatras");
        expected.auspicious_varas = indices("auspiciousVaras");
        expected.inauspicious_varas = indices("inauspiciousVaras");
        expected.exclude_adhika_masa = flag("excludeAdhikaMasa");
        expected.exclude_eclipse = flag("excludeEclipse");
        expected.exclude_kharmas = flag("excludeKharmas");
        expected.exclude_chaturmas = flag("excludeChaturmas");
        expected.exclude_amavasya = flag("excludeAmavasya");
        expected.exclude_solar_months = indices("excludeSolarMonths");
        expected.exclude_lunar_months = indices("excludeLunarMonths");
        expected.exclude_pitru_paksha = flag("excludePitruPaksha");
        expected.exclude_combustion = flag("excludeCombustion");
        expected.window = want.field("window").map(window);
        assert_eq!(rule, expected, "{id}");
        // No stock rule has any of the others, for which the struct has no field.
        for (key, _) in want.entries() {
            assert!(!key.contains("Yogas") && !key.contains("Bhadra"), "{key}");
            let others = [
                "inauspiciousNakshatras",
                "bhadra",
                "excludeEkadashi",
                "requirePaksha",
                "excludeGandaMula",
                "excludePanchaka",
            ];
            assert!(!others.contains(&key.as_str()), "{key}");
        }
    }
}

#[test]
fn every_vara_and_tithi_forms_the_yogas_of_the_typescript() {
    let golden = read_golden("muhurta/muhurta-golden.json");
    let grid = golden.get("vtyGrid").items();
    assert_eq!(grid.len(), 210);
    for row in grid {
        let (vara, tithi) = (row.get("vara").whole(), row.get("tithi").whole());
        let yogas = compute_vara_tithi_yogas(vara as i32, tithi as i32).unwrap();
        assert_eq!(&as_json(&yogas), row.get("yogas"), "{vara} {tithi}");
    }
    for (vara, tithi) in [(-1, 0), (7, 0), (0, -1), (0, 30)] {
        let error = compute_vara_tithi_yogas(vara, tithi).unwrap_err();
        assert_eq!(error.code(), PanchangErrorCode::InvalidInput);
    }
}

#[test]
fn every_score_is_that_of_the_typescript() {
    let golden = read_golden("muhurta/muhurta-golden.json");
    let mut rules: Vec<(&str, MuhurtaRule)> = Vec::new();
    rules.extend(
        texts(golden.get("stockIds"))
            .iter()
            .map(|id| (*id, stock(id))),
    );
    rules.extend(
        texts(golden.get("syntheticIds"))
            .iter()
            .map(|id| (*id, synthetic(id))),
    );
    assert_eq!(rules.len(), 42);
    let cases = golden.get("scoreCases").items();
    assert_eq!(cases.len(), 11655);
    let cases: HashMap<&str, &Json> = cases.iter().map(|c| (c.get("label").str(), c)).collect();

    let mut days = Vec::new();
    for span in golden.get("spans").items() {
        let from: Vec<_> = { span.get("from").items().iter() }
            .map(|x| x.whole() as i32)
            .collect();
        let base = utc_ms(from[0], from[1], from[2]) + 6 * 3_600_000;
        days.extend((0..span.get("days").whole()).map(|i| (span, base + i * DAY_MS)));
    }
    assert_eq!(days.len(), 320);

    let (e, zones) = (Ephemeris::new(), Zones::system());
    let all = in_order(&days, |(span, ms)| {
        let options = MuhurtaScoreOptions::new(span.get("timezone").whole() as i32);
        let date = &JsDate::from_ms(*ms).to_string()[..10];
        let mut lines = String::new();
        for (id, rule) in &rules {
            let label = format!("{}|{date}|{id}", span.get("name").str());
            let r = score_muhurta(&e, &zones, *ms, &place(span), rule, &options).unwrap();
            let windows = r.windows.as_ref().map(|windows| {
                let flat = { windows.iter() }.map(|w| format!("{}/{}", w.start.ms(), w.end.ms()));
                flat.collect::<Vec<_>>().join(",")
            });
            if let Some(want) = cases.get(label.as_str()) {
                assert_eq!(i64::from(r.score), want.get("score").whole(), "{label}");
                assert_eq!(&as_json(&r.reasons), want.get("reasons"), "{label}");
                let want = want
                    .field("windows")
                    .map(|windows| texts(windows).join(","));
                assert_eq!(windows, want, "{label}");
            }
            lines += &format!("{label} {} {} ", r.score, i32::from(r.passes));
            for f in &r.factors {
                let index = f.index.map_or("n".into(), |i| i.to_string());
                lines += &format!("{}/{}/{index}/{};", f.code, f.axis, f.delta);
            }
            if let Some(windows) = windows {
                lines += &format!("w {windows} ");
            }
            lines += &format!("| {}\n", r.reasons.join(" ~ "));
        }
        lines
    });
    assert_eq!(sha(&all), golden.get("scoreDigest").str());
}

#[test]
fn every_range_and_table_is_that_of_the_typescript() {
    let golden = read_golden("muhurta/muhurta-golden.json");
    let (e, zones) = (Ephemeris::new(), Zones::system());
    let mut all = String::new();
    let options = |include_failures| MuhurtaScoreOptions {
        include_failures,
        ..MuhurtaScoreOptions::new(330)
    };

    let cases = golden.get("rangeCases").items();
    assert_eq!(cases.len(), 6);
    for case in cases {
        let key = case.get("key").str();
        let (id, failures) = key.split_once('|').unwrap();
        let (rule, options) = (stock(id), options(failures == "true"));
        let (start, end) = (utc_ms(2025, 0, 1), utc_ms(2025, 1, 28));
        let days = compute_auspicious_dates_in_range(
            &e, &zones, &rule, start, end, &PUNE, &options, NEVER,
        );
        let flat: Vec<_> = { days.unwrap().iter() }
            .map(|d| format!("{}/{}/{}", d.date.ms(), d.score, i32::from(d.passes)))
            .collect();
        assert_eq!(flat, texts(case.get("days")), "{key}");
        all += &format!("range {key} {}\n", flat.join(" "));
    }

    let cases = golden.get("tables").items();
    assert_eq!(cases.len(), 4);
    for want in cases {
        let key = want.get("key").str();
        let (id, failures) = key.split_once('|').unwrap();
        let rule = match id {
            "vivah" => stock(id),
            _ => synthetic(id),
        };
        let mut opts = BuildMuhurtaTableOptions::new(rule, PUNE, 330, 2025, 2025);
        opts.include_failures = failures == "true";
        opts.reference_location = "Pune".into();
        opts.generated_at = "2026-08-23T00:00:00.000Z".into();
        let file = build_muhurta_table(&e, &zones, &opts, NEVER).unwrap();
        let json = file.to_json();
        assert_eq!(sha(&json), want.get("sha256").str(), "{key}");
        assert_eq!(MuhurtaFile::from_json(&json).unwrap(), file, "{key}");

        let short = |d: &MuhurtaTableDay| format!("{}/{}/{}", d.date, d.score, i32::from(d.passes));
        let best: Vec<_> = read_best_muhurta_days(&file, 5).iter().map(short).collect();
        assert_eq!(best, texts(want.get("best")), "{key}");
        assert_eq!(&as_json(&read_muhurta_year_range(&file)), want.get("range"));
        assert_eq!(read_muhurta_occasion(&file), want.get("occasion").str());
        let year = read_muhurta_for_year(&file, 2025).unwrap();
        assert_eq!(year.len() as i64, want.get("forYearLength").whole());
        let first = year.first().map(|d| format!("{}/{}", d.date, d.score));
        assert_eq!(&as_json(&first), want.get("forYearFirst"), "{key}");
        let date = read_muhurta_for_date(&file, "2025-02-05");
        assert_eq!(&as_json(&date.as_ref().map(short)), want.get("forDate"));
        assert_eq!(read_muhurta_for_year(&file, 2099), None);

        let entries = as_json(&file.meta);
        let keys: Vec<_> = entries.entries().iter().map(|(k, _)| k.as_str()).collect();
        let (bytes, dict) = (json.len(), file.dict.len());
        all += &format!(
            "table {key} {} {bytes} {dict} {}\n",
            sha(&json),
            keys.join(",")
        );
        for day in best {
            all += &format!("  best {day}\n");
        }
    }

    let rule = stock("seemantham");
    let year =
        compute_auspicious_dates_for_year(&e, &zones, 2025, &rule, &PUNE, &options(false), NEVER);
    let year: Vec<_> = { year.unwrap().iter() }
        .map(|d| format!("{}/{}", d.date.ms(), d.score))
        .collect();
    all += &format!("year seemantham 2025 {} {}\n", year.len(), year.join(" "));
    assert_eq!(sha(&all), golden.get("buildDigest").str());
}

#[test]
fn a_long_search_can_be_stopped() {
    let (e, zones, rule) = (Ephemeris::new(), Zones::system(), stock("vivah"));
    let options = MuhurtaScoreOptions::new(330);
    let table = BuildMuhurtaTableOptions::new(rule.clone(), PUNE, 330, 2025, 2025);
    let asked = Cell::new(0);
    let third = || {
        asked.set(asked.get() + 1);
        asked.get() == 3
    };
    let check = |error: PanchangError| {
        assert_eq!(error.code(), PanchangErrorCode::Cancelled);
        assert_eq!(asked.replace(0), 3);
    };
    let (start, end) = (utc_ms(2025, 0, 1), utc_ms(2025, 1, 28));
    let range =
        compute_auspicious_dates_in_range(&e, &zones, &rule, start, end, &PUNE, &options, &third);
    check(range.unwrap_err());
    let year = compute_auspicious_dates_for_year(&e, &zones, 2025, &rule, &PUNE, &options, &third);
    check(year.unwrap_err());
    check(build_muhurta_table(&e, &zones, &table, &third).unwrap_err());
}

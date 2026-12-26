//! The festival rules against their golden: every case is a context rebuilt from its label, as
//! `parity/goldens.src.ts` builds it.

use std::collections::BTreeSet;

use super::festivals::{
    compute_festivals, ByRule, FestivalComputeContext, FestivalDateRule, JanmashtamiNishita,
    KalaSamples,
};
use crate::testing::{as_json, read_golden};
use crate::types::unlocalized::UtcWindow;
use crate::types::{FestivalInfo, FestivalRegion, JsDate};

fn region(name: &str) -> FestivalRegion {
    let find = |r: &&FestivalRegion| r.as_str() == name;
    *FestivalRegion::ALL.iter().find(find).unwrap()
}

/// A number, or `x` for none.
fn maybe(text: &str) -> Option<i32> {
    (text != "x").then(|| text.parse().unwrap())
}

fn by_rule(rule: FestivalDateRule, tithi: Option<i32>) -> ByRule {
    tithi.map_or_else(ByRule::default, |tithi| ByRule::of(&[(rule, tithi)]))
}

fn aparahna(value: Option<i32>) -> ByRule {
    by_rule(FestivalDateRule::Aparahna, value)
}

fn festivals_of(label: &str) -> Vec<FestivalInfo> {
    let p: Vec<&str> = label.split('|').collect();
    let num = |i: usize| p[i].parse::<i32>().unwrap();
    let run = |ctx: FestivalComputeContext<'_>| {
        let rashi_name = |index| format!("R{index}").into();
        compute_festivals(&ctx, &|key| key.to_string().into(), &rashi_name).unwrap()
    };
    // The day no rule of the grids matches: each kind sets what it is about.
    let plain = || FestivalComputeContext {
        tithi_index: 9,
        nakshatra_index: 26,
        vara_index: 3,
        solar_masa_index: 11,
        chandra_masa_index: 8,
        ..FestivalComputeContext::default()
    };

    match p[0] {
        "N" | "A" => {
            let mut c = plain();
            c.is_adhika = p[0] == "A";
            let (a, b) = (num(2), num(3));
            match p[1] {
                "mt" => (c.chandra_masa_index, c.tithi_index) = (a, b),
                "mv" => (c.chandra_masa_index, c.vara_index) = (a, b),
                "mn" => (c.chandra_masa_index, c.nakshatra_index) = (a, b),
                "sn" => (c.solar_masa_index, c.nakshatra_index) = (a, b),
                grid => panic!("{grid}"),
            }
            run(c)
        }
        "range" => run(FestivalComputeContext {
            chandra_masa_index: 4,
            vara_index: 5,
            tithi_index: num(1),
            ..plain()
        }),
        "kala" => {
            let find = |r: &&FestivalDateRule| r.as_str() == p[1];
            let rule = *FestivalDateRule::ALL.iter().find(find).unwrap();
            run(FestivalComputeContext {
                chandra_masa_index: 6,
                tithi_index: num(2),
                tithi_by_rule: by_rule(rule, Some(num(2))),
                tithi_by_rule_start: by_rule(rule, maybe(p[3])),
                prior_day_tithi_by_rule: by_rule(rule, maybe(p[4])),
                ..plain()
            })
        }
        "cf" => run(FestivalComputeContext {
            chandra_masa_index: 6,
            tithi_index: num(1),
            tithi_by_rule: by_rule(FestivalDateRule::Chandrodaya, maybe(p[2])),
            prior_day_tithi_by_rule: by_rule(FestivalDateRule::Chandrodaya, maybe(p[3])),
            ..plain()
        }),
        "af" => {
            let d: Vec<Option<i32>> = p[1].split('-').map(maybe).collect();
            run(FestivalComputeContext {
                chandra_masa_index: 6,
                tithi_by_rule_start: aparahna(d[0]),
                tithi_by_rule: aparahna(d[1]),
                prior_day_tithi_by_rule_start: aparahna(d[2]),
                prior_day_tithi_by_rule: aparahna(d[3]),
                ..plain()
            })
        }
        "jn" => {
            let bits = num(2);
            run(FestivalComputeContext {
                chandra_masa_index: 5,
                tithi_index: if p[1] == "u" { 22 } else { 21 },
                janmashtami_nishita: Some(JanmashtamiNishita {
                    ashtami_at_nishita: bits & 1 != 0,
                    rohini_at_nishita: bits & 2 != 0,
                    next_day_claims: bits & 4 != 0,
                    prev_day_claimed: bits & 8 != 0,
                    ..JanmashtamiNishita::default()
                }),
                ..plain()
            })
        }
        "ek" => {
            let is = |flag: &str| p[4] == flag;
            run(FestivalComputeContext {
                tithi_index: num(1),
                chandra_masa_index: num(2),
                is_adhika: p[3] == "A",
                ekadashi_dashami_viddha: is("ekadashiDashamiViddha"),
                vaishnava_dwadashi_today: is("vaishnavaDwadashiToday"),
                ekadashi_kshaya_today: is("ekadashiKshayaToday"),
                ekadashi_gauna_today: is("ekadashiGaunaToday"),
                ekadashi_vriddha_dwadashi_today: is("ekadashiVriddhaDwadashiToday"),
                ekadashi_vriddha_dwadashi_tomorrow: is("ekadashiVriddhaDwadashiTomorrow"),
                ekadashi_trisprisha_today: is("ekadashiTrisprishaToday"),
                ekadashi_trisprisha_yesterday: is("ekadashiTrisprishaYesterday"),
                ekadashi_vriddha_first_day: is("ekadashiVriddhaFirstDay"),
                ekadashi_vriddha_trisprisha: is("ekadashiVriddhaTrisprisha"),
                ..plain()
            })
        }
        "sk" => run(FestivalComputeContext {
            region: Some(region(p[1])),
            sankranti_rashi: Some(num(2)),
            sunset_sankranti_rashi: Some(num(2)),
            ..plain()
        }),
        "skn" => run(FestivalComputeContext {
            region: Some(region(p[1])),
            next_day_sankranti_rashi: Some(num(2)),
            ..plain()
        }),
        "rj" => run(FestivalComputeContext {
            region: Some(region(p[1])),
            raja_parba_day: ["raja_pahili", "raja_sankranti", "raja_basi"]
                .into_iter()
                .find(|&key| key == p[2]),
            ..plain()
        }),
        "ny" => run(FestivalComputeContext {
            region: Some(region(p[1])),
            vaisakhi_today: p[2] == "vaisakhiToday",
            vishu_today: p[2] == "vishuToday",
            pohela_boishakh_today: p[2] == "pohelaBoishakhToday",
            ..plain()
        }),
        "kl" => {
            let next_day = || KalaSamples {
                start: ByRule::default(),
                end: aparahna(maybe(p[4])),
            };
            run(FestivalComputeContext {
                chandra_masa_index: 1,
                tithi_index: 28,
                tithi_by_rule_start: aparahna(maybe(p[1])),
                tithi_by_rule: aparahna(maybe(p[2])),
                prior_day_tithi_by_rule: aparahna(maybe(p[3])),
                next_day_tithi_by_rule: if p[4] == "x" { None } else { Some(&next_day) },
                ..plain()
            })
        }
        "nku" => {
            let remaining = || match p[5] {
                "has" => vec![21, 0],
                "no" => vec![0],
                set => panic!("{set}"),
            };
            run(FestivalComputeContext {
                chandra_masa_index: num(1),
                tithi_index: num(2),
                nakshatra_index: num(3),
                prior_day_nakshatra_index: maybe(p[4]),
                remaining_paksha_sunrise_nakshatras: match p[5] {
                    "x" => None,
                    _ => Some(&remaining),
                },
                ..plain()
            })
        }
        "mvs" => run(FestivalComputeContext {
            chandra_masa_index: num(1),
            vara_masa_index: Some(num(2)),
            vara_index: num(3),
            ..plain()
        }),
        "sno" => {
            let later = |_| p[5] == "1";
            run(FestivalComputeContext {
                solar_masa_index: 4,
                nakshatra_index: num(1),
                prior_day_nakshatra_index: maybe(p[2]),
                prior_day_solar_masa_index: maybe(p[3]),
                next_day_nakshatra_index: maybe(p[4]),
                nakshatra_later_in_solar_month: if p[5] == "x" { None } else { Some(&later) },
                ..plain()
            })
        }
        "kt" => {
            let deepam = || p[2] == "1";
            run(FestivalComputeContext {
                region: Some(region(p[3])),
                nakshatra_index: num(4),
                masik_karthigai_today: maybe(p[1]).map(|today| today == 1),
                karthigai_deepam_today: if p[2] == "x" { None } else { Some(&deepam) },
                ..plain()
            })
        }
        "nkk" => {
            let next_day = || KalaSamples {
                start: ByRule::default(),
                end: aparahna(maybe(p[5])),
            };
            run(FestivalComputeContext {
                chandra_masa_index: num(1),
                tithi_index: num(2),
                nakshatra_by_rule_start: aparahna(maybe(p[3])),
                nakshatra_by_rule: aparahna(maybe(p[4])),
                next_day_nakshatra_by_rule: if p[5] == "x" { None } else { Some(&next_day) },
                ..plain()
            })
        }
        "ks" | "ksa" => {
            let kshaya = if p[2] == "x" { "" } else { p[2] };
            let kshaya = kshaya.split('-').filter(|t| !t.is_empty());
            run(FestivalComputeContext {
                tithi_index: if p[0] == "ksa" { 29 } else { 20 },
                is_adhika: p[0] == "ksa",
                chandra_masa_index: num(1),
                kshaya_tithi_indices: kshaya.map(|t| t.parse().unwrap()).collect(),
                next_day_masa_index: maybe(p[3]),
                next_day_is_adhika: maybe(p[3]).map(|_| p[4] == "A"),
                ..plain()
            })
        }
        "extra" => match p[1] {
            "krittika-in-day" => run(FestivalComputeContext {
                nakshatra_index: 5,
                masik_karthigai_today: Some(true),
                ..plain()
            }),
            "purnimanta-naming" => run(FestivalComputeContext {
                tithi_index: 14,
                chandra_masa_index: 7,
                amanta_masa_name: Some("Kartika".into()),
                purnimanta_masa_name: Some("Margashirsha".into()),
                ..plain()
            }),
            "bhadra-notice" => {
                let day = JsDate::utc(2026, 7, 28).ms();
                let clock = |ms| JsDate::from_ms(ms).to_string()[11..16].to_string();
                run(FestivalComputeContext {
                    tithi_index: 14,
                    chandra_masa_index: 4,
                    tithi_by_rule: aparahna(Some(14)),
                    bhadra: Some(UtcWindow {
                        start: JsDate::from_ms(day + 3 * 3_600_000),
                        end: JsDate::from_ms(day + 9 * 3_600_000 + 30 * 60_000),
                    }),
                    format_clock: Some(&clock),
                    ..plain()
                })
            }
            extra => panic!("{extra}"),
        },
        kind => panic!("{kind}"),
    }
}

#[test]
fn festival_rules_are_those_of_the_typescript() {
    let golden = read_golden("core/festivals-golden.json");
    let meta = golden.get("_meta");
    let cases = golden.get("cases").items();
    assert_eq!(cases.len() as i64, meta.get("cases").whole());
    let mut keys = BTreeSet::new();
    for case in cases {
        let label = case.get("label").str();
        let got = festivals_of(label);
        let want = case.get("festivals").items();
        assert_eq!(got.len(), want.len(), "{label}: {got:?}");
        for (got, want) in got.iter().zip(want) {
            assert_eq!(got.key, want.get("key").str(), "{label}");
            assert_eq!(got.r#type.as_str(), want.get("type").str(), "{label}");
            assert_eq!(
                &as_json(&got.description),
                want.get("description"),
                "{label}"
            );
            keys.insert(got.key.to_string());
        }
    }
    assert_eq!(keys.len() as i64, meta.get("distinctKeysEmitted").whole());
}

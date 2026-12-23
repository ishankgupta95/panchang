//! The golden `tables`, which has the table files and what is read from them.

use super::build_eclipses_table::build_eclipses_table;
use super::build_festivals_table::build_festivals_table;
use super::build_moon_phases_table::build_moon_phases_table;
use super::eclipses_table::*;
use super::festivals_table::*;
use super::moon_phases_table::*;
use crate::astronomy::ephemeris::Ephemeris;
use crate::jsnum::utc_ms;
use crate::json::Json;
use crate::json_writer::{JsonWriter, WriteJson};
use crate::testing::{as_json, in_order, member, place, read_golden, sha};
use crate::types::*;
use crate::utils::cancel::NEVER;
use crate::utils::zones::Zones;

const GENERATED_AT: &str = "2026-08-23T00:00:00.000Z";

struct Files {
    festivals: AnyFestivalsFile,
    eclipses: EclipsesFile,
    moon_phases: AnyMoonPhasesFile,
}

fn build(case: &Json) -> Files {
    let (e, zones) = (Ephemeris::new(), Zones::system());
    let whole = |key: &str| case.get(key).whole() as i32;
    let (tz, start, end) = (whole("tz"), whole("startYear"), whole("endYear"));
    let name = case.get("key").str().to_string();
    let languages = match case.field("languages") {
        Some(list) => { list.items().iter() }
            .map(|l| member(Language::ALL, l.str()))
            .collect(),
        None => Language::ALL.to_vec(),
    };

    let mut festivals = BuildFestivalsTableOptions::new(place(case), tz, start, end);
    festivals.languages.clone_from(&languages);
    festivals.reference_location.clone_from(&name);
    festivals.generated_at = GENERATED_AT.into();
    let mut eclipses = BuildEclipsesTableOptions::new(place(case), tz, start, end);
    eclipses.visible_only = case.field("visibleOnly") != Some(&Json::Bool(false));
    eclipses.languages.clone_from(&languages);
    eclipses.reference_location.clone_from(&name);
    eclipses.generated_at = GENERATED_AT.into();
    let mut moon_phases = BuildMoonPhasesTableOptions::new(tz, start, end);
    moon_phases.languages = languages;
    moon_phases.reference_location = name;
    moon_phases.generated_at = GENERATED_AT.into();
    Files {
        festivals: { build_festivals_table(&e, &zones, &festivals, NEVER) }
            .unwrap()
            .into(),
        eclipses: build_eclipses_table(&e, &zones, &eclipses, NEVER).unwrap(),
        moon_phases: { build_moon_phases_table(&e, &zones, &moon_phases) }
            .unwrap()
            .into(),
    }
}

fn compact(value: &(impl WriteJson + ?Sized)) -> String {
    let mut out = JsonWriter::compact();
    value.write_json(&mut out);
    out.finish()
}

/// `maskEclipseFloats` of the generator.
fn masked(file: &str) -> String {
    let lines = file.split_inclusive('\n').map(|line| {
        for key in ["\"obscuration\": ", "\"magnitude\": "] {
            if let Some((before, number)) = line.split_once(key) {
                let after = number.trim_start_matches(|c: char| "0123456789.eE+-".contains(c));
                return format!("{before}{key}<float>{after}");
            }
        }
        line.to_string()
    });
    lines.collect()
}

fn first<T>(days: Option<Vec<T>>, count: usize) -> Vec<T> {
    let mut days = days.unwrap();
    days.truncate(count);
    days
}

#[test]
fn every_table_file_is_that_of_the_typescript() {
    let golden = read_golden("calendar/tables-golden.json");
    let cases = golden.get("cases").items();
    let tables = golden.get("tables").items();
    assert_eq!((cases.len(), tables.len()), (12, 12));
    let rows: Vec<_> = cases.iter().zip(tables).collect();

    let mut all = in_order(&rows, |(case, want)| {
        let key = case.get("key").str();
        assert_eq!(key, want.get("key").str());
        let files = build(case);
        let texts = [
            ("festivals", files.festivals.to_json()),
            ("eclipses", files.eclipses.to_json()),
            ("moonPhases", files.moon_phases.to_json()),
        ];
        let mut lines = String::new();
        for (name, text) in &texts {
            let (sum, masked) = (sha(text), sha(&masked(text)));
            assert_eq!(sum, want.get("sha256").get(name).str(), "{key} {name}");
            assert_eq!(masked, want.get("sha256Masked").get(name).str());
            lines += &format!("{key}|{name} {sum} {} {masked}\n", text.len());
        }

        // A file reads back as what it was made from.
        let [(_, festivals), (_, eclipses), (_, moon_phases)] = &texts;
        assert_eq!(
            AnyFestivalsFile::from_json(festivals).unwrap(),
            files.festivals
        );
        assert_eq!(EclipsesFile::from_json(eclipses).unwrap(), files.eclipses);
        assert_eq!(
            AnyMoonPhasesFile::from_json(moon_phases).unwrap(),
            files.moon_phases
        );

        let year = case.get("startYear").whole() as i32;
        for &lang in Language::ALL {
            let festivals = first(read_festivals_for_year(&files.festivals, year, lang), 6);
            let eclipses = read_eclipses_for_year(&files.eclipses, year, lang).unwrap();
            let moon_phases = read_moon_phases_for_year(&files.moon_phases, year, lang).unwrap();
            let moon_phases = first(moon_phases, 4);
            let read = want.get("read");
            let wanted = |name: &str| read.get(&format!("{name}-{lang}"));
            assert_eq!(&as_json(&festivals), wanted("festivals"), "{key}");
            assert_eq!(&as_json(&eclipses), wanted("eclipses"), "{key}");
            assert_eq!(&as_json(&moon_phases), wanted("moonPhases"), "{key}");
            let (festivals, eclipses) = (compact(&festivals), compact(&eclipses));
            let moon_phases = compact(&moon_phases);
            lines += &format!("{key}|read|{lang} {festivals} {eclipses} {moon_phases}\n");
        }

        let noon = JsDate::from_ms(utc_ms(year, 0, 15) + 12 * 3_600_000);
        let en = Language::En;
        let by_date = format!(
            "{{\"festivals\":{},\"eclipses\":{},\"moonPhases\":{},\"festivalsOutOfRange\":{},\
             \"eclipsesOutOfRange\":{},\"moonPhasesOutOfRange\":{},\"ranges\":{{\"festivals\":{},\
             \"eclipses\":{},\"moonPhases\":{}}}}}",
            compact(&read_festivals_for_date(&files.festivals, noon, en)),
            compact(&read_eclipses_for_date(&files.eclipses, noon, en)),
            compact(&read_moon_phases_for_date(&files.moon_phases, noon, en).unwrap()),
            read_festivals_for_year(&files.festivals, 1800, en).is_none(),
            read_eclipses_for_year(&files.eclipses, 1800, en).is_none(),
            { read_moon_phases_for_year(&files.moon_phases, 1800, en) }
                .unwrap()
                .is_none(),
            compact(&read_festivals_year_range(&files.festivals)),
            compact(&read_eclipses_year_range(&files.eclipses)),
            compact(&read_moon_phases_year_range(&files.moon_phases)),
        );
        assert_eq!(&Json::parse(&by_date).unwrap(), want.get("byDate"), "{key}");
        lines + &format!("{key}|byDate {by_date}\n")
    });

    let v1 = read_v1(golden.get("v1"));
    all += &format!("v1 {v1}\n");
    assert_eq!(sha(&all), golden.get("digest").str());
}

/// What is read from the two tables of the first format, which the golden `edges` has.
fn read_v1(want: &Json) -> String {
    let files = read_golden("calendar/edges-golden.json");
    let text = |name: &str| files.get("v1").get(name).str();
    let festivals = AnyFestivalsFile::from_json(text("festivals")).unwrap();
    let moon_phases = AnyMoonPhasesFile::from_json(text("moonPhases")).unwrap();
    assert_eq!(festivals.to_json(), text("festivals"));
    assert_eq!(moon_phases.to_json(), text("moonPhases"));
    let year = |lang| compact(&read_festivals_for_year(&festivals, 2025, lang));
    let phases = |lang| compact(&read_moon_phases_for_year(&moon_phases, 2025, lang).unwrap());
    let (en, hi) = (Language::En, Language::Hi);
    let got = format!(
        "{{\"festivalsEn\":{},\"festivalsHi\":{},\"festivalsByDate\":{},\
         \"festivalsOutOfRange\":{},\"phasesEn\":{},\"phasesHi\":{},\"phasesByDate\":{},\
         \"range\":{}}}",
        year(en),
        year(hi),
        compact(&read_festivals_for_date(&festivals, "2025-01-14", en)),
        read_festivals_for_year(&festivals, 2026, en).is_none(),
        phases(en),
        phases(hi),
        compact(&read_moon_phases_for_date(&moon_phases, "2025-01-29", hi).unwrap()),
        compact(&read_festivals_year_range(&festivals)),
    );
    assert_eq!(&Json::parse(&got).unwrap(), want);
    got
}

//! The golden `calendar/edges`: what no other one has of `calendar` and `muhurta`, and the table
//! files that are none.

use super::build_eclipses_table::build_eclipses_table;
use super::build_festivals_table::build_festivals_table;
use super::build_moon_phases_table::build_moon_phases_table;
use super::convert::*;
use super::eclipses_table::*;
use super::festivals_table::*;
use super::goldens_test::timezone;
use super::moon_phases_table::*;
use super::yearly::*;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon_phase::compute_moon_phases_in_range;
use crate::json::Json;
use crate::json_writer::{JsonWriter, WriteJson};
use crate::muhurta::build_muhurta_table::build_muhurta_table;
use crate::muhurta::engine::*;
use crate::muhurta::muhurta_table::*;
use crate::testing::{cases, check, for_each_in_parallel, member, read_golden};
use crate::types::*;
use crate::utils::cancel::NEVER;
use crate::utils::zones::Zones;

const GOLDEN: &str = "calendar/edges-golden.json";

fn whole(json: &Json, key: &str) -> i32 {
    json.get(key).whole() as i32
}

fn at(case: &Json) -> GeoLocation {
    let location = case.get("location");
    GeoLocation {
        elevation: location.field("elevation").map(Json::num),
        ..crate::testing::place(location)
    }
}

/// The member a field names, or what a call without it means.
fn choice<T: Copy + AsRef<str>>(json: &Json, key: &str, all: &[T], default: T) -> T {
    json.field(key)
        .map_or(default, |text| member(all, text.str()))
}

fn listing(options: &Json) -> YearlyListingOptions {
    YearlyListingOptions {
        timezone: timezone(options.get("timezone")),
        ayanamsa: member(AyanamsaType::ALL, options.get("ayanamsa").str()),
        masa_system: member(MasaSystem::ALL, options.get("masaSystem").str()),
        language: member(Language::ALL, options.get("language").str()),
        region: member(FestivalRegion::ALL, options.get("region").str()),
    }
}

fn converting(options: &Json) -> ConvertOptions {
    let YearlyListingOptions {
        timezone,
        ayanamsa,
        masa_system,
        language,
        ..
    } = listing(options);
    ConvertOptions {
        timezone,
        ayanamsa,
        masa_system,
        language,
    }
}

fn scoring(options: &Json, include_failures: bool) -> MuhurtaScoreOptions {
    let YearlyListingOptions {
        timezone,
        ayanamsa,
        masa_system,
        language,
        ..
    } = listing(options);
    MuhurtaScoreOptions {
        timezone,
        ayanamsa,
        language,
        masa_system,
        include_failures,
    }
}

fn rule(json: &Json) -> MuhurtaRule {
    let indices = |key: &str| match json.field(key) {
        Some(list) => { list.items().iter() }.map(|i| i.whole() as i32).collect(),
        None => Vec::new(),
    };
    let flag = |key: &str| json.field(key) == Some(&Json::Bool(true));
    MuhurtaRule {
        name: json.field("name").map(|name| name.str().to_string().into()),
        auspicious_tithis: indices("auspiciousTithis"),
        inauspicious_tithis: indices("inauspiciousTithis"),
        auspicious_varas: indices("auspiciousVaras"),
        inauspicious_varas: indices("inauspiciousVaras"),
        auspicious_yogas: indices("auspiciousYogas"),
        bhadra: { json.field("bhadra") }.map(|mode| member(BhadraMode::ALL, mode.str())),
        exclude_bhadra: flag("excludeBhadra"),
        exclude_ekadashi: flag("excludeEkadashi"),
        require_paksha: { json.field("requirePaksha") }.map(|p| member(Paksha::ALL, p.str())),
        exclude_adhika_masa: flag("excludeAdhikaMasa"),
        exclude_eclipse: flag("excludeEclipse"),
        exclude_ganda_mula: flag("excludeGandaMula"),
        exclude_panchaka: flag("excludePanchaka"),
        exclude_kharmas: flag("excludeKharmas"),
        exclude_chaturmas: flag("excludeChaturmas"),
        exclude_amavasya: flag("excludeAmavasya"),
        exclude_solar_months: indices("excludeSolarMonths"),
        exclude_lunar_months: indices("excludeLunarMonths"),
        exclude_pitru_paksha: flag("excludePitruPaksha"),
        exclude_combustion: flag("excludeCombustion"),
        window: json.field("window").map(window),
        vara_tithi_yogas: json.field("varaTithiYogas") != Some(&Json::Bool(false)),
        ..MuhurtaRule::new(json.get("occasion").str().to_string())
    }
}

pub(crate) fn window(json: &Json) -> MuhurtaWindowRule {
    let indices = |key: &str| {
        let list = json.field(key)?.items().iter();
        Some(list.map(|i| i.whole() as i32).collect::<Vec<_>>())
    };
    let flag = |key: &str| json.field(key) == Some(&Json::Bool(true));
    MuhurtaWindowRule {
        nakshatras: indices("nakshatras"),
        tithis: indices("tithis"),
        varas: indices("varas"),
        exclude_yogas: indices("excludeYogas").unwrap_or_default(),
        exclude_vishti: flag("excludeVishti"),
        exclude_fixed_karanas: flag("excludeFixedKaranas"),
        exclude_gandanta: flag("excludeGandanta"),
        daylight_share: json.field("daylightShare").map(Json::num),
        latest_start_hours: json.field("latestStartHours").map(Json::num),
    }
}

#[test]
fn listings_with_other_options_and_in_far_years() {
    let golden = read_golden(GOLDEN);
    for_each_in_parallel(cases(&golden, "listings", 29, 3, 5), |case| {
        let (e, zones, at) = (Ephemeris::new(), Zones::system(), at(case));
        let (year, options) = (whole(case, "year"), listing(case.get("options")));
        let (e, zones, at, options) = (&e, &zones, &at, &options);
        let got = compute_ekadashi_dates_for_year(e, zones, year, at, options, NEVER);
        check(case, "ekadashi", got);
        let got = compute_sankrantis_for_year(e, zones, year, at, options, NEVER);
        check(case, "sankrantis", got);
        let got = compute_festivals_for_year(e, zones, year, at, options, NEVER);
        check(case, "festivals", got);
        let got = compute_eclipses_for_year(e, zones, year, at, &options.timezone, NEVER);
        check(case, "eclipses", got);
        let converting = converting(case.get("options"));
        let got = get_hindu_new_year(e, zones, year, options.region, at, &converting);
        check(case, "newYear", got);
    });
}

#[test]
fn ranges_over_clock_changes_and_out_of_order() {
    let golden = read_golden(GOLDEN);
    for_each_in_parallel(cases(&golden, "ranges", 17, 4, 5), |case| {
        let (e, zones, at) = (Ephemeris::new(), Zones::system(), at(case));
        let (from, to) = (case.get("from").whole(), case.get("to").whole());
        let options = listing(case.get("options"));
        let got = compute_festivals_in_range(&e, &zones, from, to, &at, &options, NEVER);
        check(case, "festivals", got);
        let got = compute_eclipses_in_range(&e, from, to, &at, NEVER);
        check(case, "eclipses", got);
        check(
            case,
            "moonPhases",
            compute_moon_phases_in_range(&e, from, to),
        );
        for (call, failures) in [("auspicious", false), ("everyDay", true)] {
            let options = scoring(case.get("options"), failures);
            let any = MuhurtaRule::new("any");
            let got =
                compute_auspicious_dates_in_range(&e, &zones, &any, from, to, &at, &options, NEVER);
            check(case, call, got);
        }
    });
}

#[test]
fn the_next_eclipses_and_conversions() {
    let golden = read_golden(GOLDEN);
    let (e, zones) = (Ephemeris::new(), Zones::system());
    for case in cases(&golden, "upcoming", 7, 3, 1) {
        let (from, count) = (case.get("from").whole(), whole(case, "count"));
        let got = get_upcoming_eclipses(&e, from, &at(case), count, NEVER);
        check(case, "eclipses", got);
    }
    for case in cases(&golden, "toHindu", 11, 3, 2) {
        let (ms, options) = (case.get("date").whole(), converting(case.get("options")));
        let got = convert_gregorian_to_hindu(&e, &zones, ms, &at(case), &options);
        check(case, "hindu", got);
        check(case, "kaliYuga", get_kali_yuga_year(&e, ms));
    }
    for case in cases(&golden, "toGregorian", 26, 3, 1) {
        let coords = case.get("coords");
        let coords = HinduDateCoords {
            vikram_samvat: whole(coords, "vikramSamvat"),
            masa_index: whole(coords, "masaIndex"),
            paksha: member(Paksha::ALL, coords.get("paksha").str()),
            paksha_tithi: whole(coords, "pakshaTithi"),
            adhika_only: coords.field("adhikaOnly") == Some(&Json::Bool(true)),
        };
        let options = converting(case.get("options"));
        let got = convert_hindu_to_gregorian(&e, &zones, &coords, &at(case), &options);
        check(case, "dates", got);
    }
}

#[test]
fn tables_with_other_options() {
    let golden = read_golden(GOLDEN);
    for_each_in_parallel(cases(&golden, "tables", 20, 1, 4), |case| {
        let (e, zones) = (Ephemeris::new(), Zones::system());
        let options = case.get("options");
        let (at, offset) = (at(options), whole(options, "timezoneOffsetMinutes"));
        let (start, end) = (whole(options, "startYear"), whole(options, "endYear"));
        let languages = match options.field("languages") {
            Some(all) => { all.items().iter() }
                .map(|l| member(Language::ALL, l.str()))
                .collect(),
            None => Language::ALL.to_vec(),
        };
        let note = options.field("note").map(|note| note.str().to_string());
        let ayanamsa = choice(options, "ayanamsa", AyanamsaType::ALL, AyanamsaType::Lahiri);
        let masa_system = choice(
            options,
            "masaSystem",
            MasaSystem::ALL,
            MasaSystem::Purnimanta,
        );

        let festivals = BuildFestivalsTableOptions {
            languages: languages.clone(),
            ayanamsa,
            masa_system,
            region: choice(options, "region", FestivalRegion::ALL, FestivalRegion::All),
            note: note.clone(),
            ..BuildFestivalsTableOptions::new(at, offset, start, end)
        };
        let got = build_festivals_table(&e, &zones, &festivals, NEVER);
        check(case, "festivals", got);
        let eclipses = BuildEclipsesTableOptions {
            languages: languages.clone(),
            visible_only: options.field("visibleOnly") != Some(&Json::Bool(false)),
            note: note.clone(),
            ..BuildEclipsesTableOptions::new(at, offset, start, end)
        };
        let got = build_eclipses_table(&e, &zones, &eclipses, NEVER);
        check(case, "eclipses", got);
        let moon_phases = BuildMoonPhasesTableOptions {
            languages,
            note: note.clone(),
            ..BuildMoonPhasesTableOptions::new(offset, start, end)
        };
        let got = build_moon_phases_table(&e, &zones, &moon_phases);
        check(case, "moonPhases", got);
        let rule = MuhurtaRule {
            name: Some("".into()),
            auspicious_varas: vec![1, 3],
            ..MuhurtaRule::new("")
        };
        let muhurta = BuildMuhurtaTableOptions {
            ayanamsa,
            masa_system,
            note,
            ..BuildMuhurtaTableOptions::new(rule, at, offset, start, end)
        };
        let got = build_muhurta_table(&e, &zones, &muhurta, NEVER);
        check(case, "muhurta", got);
    });
}

#[test]
fn scores_of_rules_no_stock_rule_is_like() {
    let golden = read_golden(GOLDEN);
    let (e, zones) = (Ephemeris::new(), Zones::system());
    for case in cases(&golden, "scores", 46, 4, 1) {
        let (ms, options) = (
            case.get("date").whole(),
            scoring(case.get("options"), false),
        );
        let got = score_muhurta(&e, &zones, ms, &at(case), &rule(case.get("rule")), &options);
        check(case, "score", got);
    }
    for case in cases(&golden, "years", 8, 3, 1) {
        let options = scoring(case.get("options"), false);
        let rule = MuhurtaRule {
            auspicious_varas: vec![5, 6],
            ..MuhurtaRule::new("x")
        };
        let year = whole(case, "year");
        let got =
            compute_auspicious_dates_for_year(&e, &zones, year, &rule, &at(case), &options, NEVER);
        let got = got.map(|days| {
            let alone = |day: MuhurtaDay| MuhurtaScore {
                date: day.date,
                score: day.score,
                passes: day.passes,
                reasons: day.reasons,
                factors: day.factors,
                windows: day.windows,
            };
            days.into_iter().map(alone).collect::<Vec<_>>()
        });
        check(case, "auspicious", got);
    }
}

/// What every file is asked. A text and an instant both name a day.
struct Asked<'a> {
    years: Vec<i32>,
    days: Vec<TableDate<'a>>,
    limits: Vec<usize>,
}

impl<'a> Asked<'a> {
    fn of(golden: &'a Json) -> Asked<'a> {
        let asked = golden.get("asked");
        let mut days: Vec<TableDate<'a>> = Vec::new();
        days.extend(
            asked
                .get("dates")
                .items()
                .iter()
                .map(|d| TableDate::from(d.str())),
        );
        let instants = asked.get("instants").items().iter();
        days.extend(instants.map(|ms| TableDate::from(JsDate::from_ms(ms.whole()))));
        let numbers = |key: &str| asked.get(key).items().iter().map(Json::whole);
        Asked {
            years: numbers("years").map(|y| y as i32).collect(),
            days,
            limits: numbers("limits").map(|l| l as usize).collect(),
        }
    }

    /// The answers of a file with languages: all in English, then all in Hindi.
    fn check<Y: WriteJson, D: WriteJson>(
        &self,
        case: &Json,
        range: TableYearRange,
        year: impl Fn(i32, Language) -> Result<Y, PanchangError>,
        day: impl Fn(TableDate<'a>, Language) -> Result<D, PanchangError>,
    ) {
        check(case, "range", Ok(range));
        let of_years = |l: &Language| self.years.iter().map(|y| year(*y, *l)).collect::<Vec<_>>();
        let years: Result<Vec<Y>, _> = Language::ALL.iter().flat_map(of_years).collect();
        check(case, "years", years);
        let of_days = |l: &Language| self.days.iter().map(|d| day(*d, *l)).collect::<Vec<_>>();
        let days: Result<Vec<D>, _> = Language::ALL.iter().flat_map(of_days).collect();
        check(case, "days", days);
    }
}

/// Reads a file, checks what it answers, and gives its own text back.
fn answers(case: &Json, text: &str, asked: &Asked<'_>) -> String {
    match case.get("kind").str() {
        "festivals" | "festivalsV1" => {
            let file = AnyFestivalsFile::from_json(text).unwrap();
            asked.check(
                case,
                read_festivals_year_range(&file),
                |y, l| Ok(read_festivals_for_year(&file, y, l)),
                |d, l| Ok(read_festivals_for_date(&file, d, l)),
            );
            file.to_json()
        }
        "eclipses" => {
            let file = EclipsesFile::from_json(text).unwrap();
            asked.check(
                case,
                read_eclipses_year_range(&file),
                |y, l| Ok(read_eclipses_for_year(&file, y, l)),
                |d, l| Ok(read_eclipses_for_date(&file, d, l)),
            );
            file.to_json()
        }
        "moonPhases" | "moonPhasesV1" => {
            let file = AnyMoonPhasesFile::from_json(text).unwrap();
            asked.check(
                case,
                read_moon_phases_year_range(&file),
                |y, l| read_moon_phases_for_year(&file, y, l),
                |d, l| read_moon_phases_for_date(&file, d, l),
            );
            file.to_json()
        }
        "muhurta" => {
            let file = MuhurtaFile::from_json(text).unwrap();
            check(case, "range", Ok(read_muhurta_year_range(&file)));
            let years = asked.years.iter().map(|y| read_muhurta_for_year(&file, *y));
            check(case, "years", Ok(years.collect::<Vec<_>>()));
            let days = asked.days.iter().map(|d| read_muhurta_for_date(&file, *d));
            check(case, "days", Ok(days.collect::<Vec<_>>()));
            check(
                case,
                "occasion",
                Ok(read_muhurta_occasion(&file).to_string()),
            );
            let best = { asked.limits.iter() }.map(|limit| read_best_muhurta_days(&file, *limit));
            check(case, "best", Ok(best.collect::<Vec<_>>()));
            file.to_json()
        }
        kind => panic!("no kind {kind}"),
    }
}

/// The error of reading a text as that kind of file.
fn refusal(kind: &str, text: &str) -> PanchangError {
    let read = match kind {
        "festivals" | "festivalsV1" => AnyFestivalsFile::from_json(text).map(|_| ()),
        "eclipses" => EclipsesFile::from_json(text).map(|_| ()),
        "moonPhases" | "moonPhasesV1" => AnyMoonPhasesFile::from_json(text).map(|_| ()),
        "muhurta" => MuhurtaFile::from_json(text).map(|_| ()),
        kind => panic!("no kind {kind}"),
    };
    let error = read.expect_err(text);
    assert_eq!(error.code(), PanchangErrorCode::InvalidInput, "{error}");
    error
}

/// The text of the golden's file of that kind, with the first `from` as `to`.
fn changed(golden: &Json, case: &Json) -> String {
    let mut files = golden.get("files").items().iter();
    let file = files.find(|file| file.get("kind") == case.get("kind"));
    let (text, from) = (file.unwrap().get("text").str(), case.get("from").str());
    assert!(text.contains(from), "{from}");
    text.replacen(from, case.get("to").str(), 1)
}

#[test]
fn table_files_made_by_hand() {
    let golden = read_golden(GOLDEN);
    let asked = Asked::of(&golden);
    let files = golden.get("files").items();
    assert_eq!(files.len(), 6);
    for file in files {
        let muhurta = file.get("kind").str() == "muhurta";
        assert_eq!(file.entries().len(), if muhurta { 7 } else { 5 });
        let text = file.get("text").str();
        // No kind has a field that is lost, in a place of its own or in another order.
        assert_eq!(answers(file, text, &asked), text);
    }
    let loose = golden.get("loose").items();
    assert_eq!(loose.len(), 13);
    for case in loose {
        let written = answers(case, &changed(&golden, case), &asked);
        assert_eq!(answers(case, &written, &asked), written, "{case:?}");
    }
}

#[test]
fn table_files_that_are_none() {
    let golden = read_golden(GOLDEN);
    let broken = golden.get("broken").items();
    assert_eq!(broken.len(), 75);
    for case in broken {
        let error = refusal(case.get("kind").str(), &changed(&golden, case));
        let says = format!("Bad table file: {}", case.get("says").str());
        assert_eq!(error.to_string(), says, "{case:?}");
    }
    for kind in ["festivals", "eclipses", "moonPhases", "muhurta"] {
        let none = golden.get("noJson").items();
        assert_eq!(none.len(), 11);
        for text in none {
            let error = refusal(kind, text.str()).to_string();
            assert!(error.starts_with("Not JSON: "), "{text:?}: {error}");
        }
        let none = golden.get("noTable").items();
        assert_eq!(none.len(), 5);
        for case in none {
            let error = refusal(kind, case.get("text").str()).to_string();
            assert_eq!(error, format!("Bad table file: {}", case.get("says").str()));
        }
    }
}

/// Only a file made in a program can have one: the reader refuses it.
#[test]
fn a_phase_at_no_date_is_refused() {
    let golden = read_golden(GOLDEN);
    let file = golden.get("files").items()[3].get("text").str();
    let AnyMoonPhasesFile::V2(mut file) = AnyMoonPhasesFile::from_json(file).unwrap() else {
        panic!("not of the second format");
    };
    file.years.get_mut(&2025).unwrap()[0].phases[0].t = 8_640_000_000_000_001;
    let file = AnyMoonPhasesFile::V2(file);
    let error = read_moon_phases_for_year(&file, 2025, Language::En).unwrap_err();
    assert_eq!(error.code(), PanchangErrorCode::InvalidInput);
    assert_eq!(error.to_string(), "Invalid time value");
}

#[test]
fn a_file_is_the_same_with_and_without_spaces() {
    let golden = read_golden(GOLDEN);
    let file = golden.get("files").items()[2].get("text").str();
    let file = EclipsesFile::from_json(file).unwrap();
    let mut compact = JsonWriter::compact();
    file.write_json(&mut compact);
    let compact = compact.finish();
    assert!(!compact.contains('\n'));
    assert_eq!(EclipsesFile::from_json(&compact).unwrap(), file);
}

//! Whole days and instants against the goldens.

use std::collections::BTreeMap;
use std::sync::Mutex;

use super::day_festivals::KalaAnchors;
use super::default_location::{reference_location, resolve_location};
use super::panchang::get_daily_labels;
use crate::astronomy::ephemeris::Ephemeris;
use crate::json::Json;
use crate::json_writer::{JsonWriter, WriteJson};
use crate::session::Session;
use crate::testing::{as_json, for_each_in_parallel, iso_ms, read_golden, Sha256};
use crate::types::*;
use crate::utils::zones::Zones;

fn one_of<T: Copy>(all: &[T], name: &str, text: impl Fn(&T) -> &'static str) -> T {
    *all.iter()
        .find(|&t| text(t) == name)
        .unwrap_or_else(|| panic!("{name}"))
}

fn location(json: &Json) -> GeoLocation {
    GeoLocation {
        latitude: json.get("latitude").num(),
        longitude: json.get("longitude").num(),
        elevation: json.field("elevation").map(Json::num),
    }
}

/// The options of a call in a golden: what it leaves out has its default.
fn options(json: &Json) -> PanchangOptions {
    let timezone = match json.field("timezone") {
        Some(Json::String(name)) => Timezone::from(name.as_str()),
        Some(minutes) => Timezone::Offset(minutes.whole() as i32),
        None => Timezone::Offset(0),
    };
    let mut options = PanchangOptions::new(timezone);
    for (key, value) in json.entries() {
        match key.as_str() {
            "timezone" => {}
            "ayanamsa" => {
                options.ayanamsa = one_of(AyanamsaType::ALL, value.str(), |a: &AyanamsaType| {
                    a.as_str()
                });
            }
            "language" => {
                options.language = one_of(Language::ALL, value.str(), |l: &Language| l.as_str());
            }
            "masaSystem" => {
                options.masa_system =
                    one_of(MasaSystem::ALL, value.str(), |m: &MasaSystem| m.as_str());
            }
            "region" => {
                options.region = one_of(FestivalRegion::ALL, value.str(), |r: &FestivalRegion| {
                    r.as_str()
                });
            }
            "computeEndTimes" => options.compute_end_times = *value == Json::Bool(true),
            "janmaRashi" => options.janma_rashi = Some(value.whole() as i32),
            "janmaNakshatra" => options.janma_nakshatra = Some(value.whole() as i32),
            "sections" => {
                let section = |s: &Json| {
                    one_of(PanchangSection::ALL, s.str(), |p: &PanchangSection| {
                        p.as_str()
                    })
                };
                options.sections = Some(value.items().iter().map(section).collect());
            }
            key => panic!("{key}"),
        }
    }
    options
}

fn instant_options(json: &Json) -> InstantPanchangOptions {
    let o = options(json);
    InstantPanchangOptions {
        ayanamsa: o.ayanamsa,
        language: o.language,
        compute_end_times: o.compute_end_times,
        masa_system: o.masa_system,
        janma_rashi: o.janma_rashi,
        janma_nakshatra: o.janma_nakshatra,
        region: o.region,
    }
}

/// A result as a golden has it: an error is its code under `_error`.
fn outcome<T: WriteJson>(result: Result<T, PanchangError>) -> Json {
    match result {
        Ok(value) => as_json(&value),
        Err(e) => Json::Object(vec![(
            "_error".to_string(),
            Json::String(e.code().as_str().to_string()),
        )]),
    }
}

fn date(json: &Json) -> JsDate {
    JsDate::from_ms(iso_ms(json.get("$date").str()))
}

#[test]
fn days_and_instants_are_those_of_the_api_golden() {
    let golden = read_golden("api/api-golden.json");
    let session = Session::new();
    let mut checked = BTreeMap::new();
    for call in golden.get("calls").items() {
        let Some(name) = call.field("fn").map(Json::str) else {
            continue;
        };
        let args = call.get("args").items();
        let mode = |json: &Json| {
            one_of(ReferenceMode::ALL, json.str(), |m: &ReferenceMode| {
                m.as_str()
            })
        };
        let got = match name {
            "getDailyPanchang" => {
                let options = options(&args[2]);
                outcome(session.daily_panchang(date(&args[0]), &location(&args[1]), &options))
            }
            "getInstantPanchang" => {
                let none = Json::Object(Vec::new());
                let options = instant_options(args.get(2).unwrap_or(&none));
                outcome(session.instant_panchang(date(&args[0]), &location(&args[1]), &options))
            }
            "referenceLocation" => as_json(&reference_location(mode(&args[0]))),
            "resolveLocation" => {
                let own = match &args[0] {
                    Json::Null => None,
                    json => Some(location(json)),
                };
                outcome(resolve_location(own.as_ref(), mode(&args[1])))
            }
            _ => continue,
        };
        assert_eq!(&got, call.get("result"), "{}", call.get("id").str());
        *checked.entry(name.to_string()).or_insert(0) += 1;
    }
    let counts: Vec<i32> = checked.into_values().collect();
    assert_eq!(counts, [14, 4, 2, 4]);
}

struct Run {
    /// What the digests are made of.
    festivals: String,
    anchors: String,
    outcome: String,
    /// Of the `cases` with this label.
    case: Json,
}

fn run_day(session: &Session, place: &Json, ms: i64, region: &str) -> Run {
    let geo = GeoLocation {
        latitude: place.get("latitude").num(),
        longitude: place.get("longitude").num(),
        elevation: None,
    };
    let mut options = PanchangOptions::new(place.get("timezone").str());
    options.sections = Some(vec![PanchangSection::Festivals]);
    options.region = one_of(FestivalRegion::ALL, region, |r: &FestivalRegion| r.as_str());
    let date = JsDate::from_ms(ms);
    let day = &date.to_string()[..10];
    let label = format!("{}|{day}|{region}", place.get("name").str());

    let result = session.daily_panchang(date, &geo, &options);
    let outcome = match &result {
        Ok(Some(_)) => "ok".to_string(),
        Ok(None) => "null".to_string(),
        Err(e) => format!("error:{}", e.code()),
    };
    let mut festivals = format!("{label} {outcome} ");
    let mut anchors = String::new();
    let mut case = vec![("label".to_string(), Json::String(label.clone()))];
    if !matches!(result, Ok(Some(_))) {
        for key in ["sunrise", "sunset", "nextSunrise", "anchors", "festivals"] {
            case.push((key.to_string(), Json::Null));
        }
    }
    if let Ok(Some(r)) = &result {
        let [rise, set, next] = [r.sun.rise.ms(), r.sun.set.ms(), r.sun.next_rise.ms()];
        let a = KalaAnchors::of(rise, set, next);
        let a = [
            a.madhyahna,
            a.aparahna,
            a.pradosha,
            a.nishita,
            a.arunodaya,
            a.madhyahna_start,
            a.aparahna_start,
            a.pradosha_start,
            a.nishita_start,
        ];
        anchors = format!("{label} {rise} {set} {next} ");
        for ms in a {
            anchors += &format!("{ms},");
        }
        let number = |ms: i64| Json::Number(ms as f64);
        case.push(("sunrise".to_string(), number(rise)));
        case.push(("sunset".to_string(), number(set)));
        case.push(("nextSunrise".to_string(), number(next)));
        case.push(("anchors".to_string(), Json::Array(a.map(number).to_vec())));
        let mut list = Vec::new();
        for f in &r.festivals {
            let description = f.description.as_deref().unwrap_or("");
            festivals += &format!("{}|{}|{description};", f.key, f.r#type);
            list.push(Json::Object(vec![
                ("key".to_string(), as_json(&f.key)),
                ("type".to_string(), as_json(&f.r#type)),
                ("description".to_string(), as_json(&f.description)),
            ]));
        }
        case.push(("festivals".to_string(), Json::Array(list)));
    }
    case.push(("outcome".to_string(), Json::String(outcome.clone())));
    Run {
        festivals,
        anchors,
        outcome,
        case: Json::Object(case),
    }
}

#[test]
fn festivals_of_real_days_are_those_of_the_typescript() {
    let golden = read_golden("core/dayfestivals-golden.json");
    let mut jobs = Vec::new();
    for place in golden.get("locations").items() {
        let from: Vec<i32> = place
            .get("from")
            .items()
            .iter()
            .map(|n| n.whole() as i32)
            .collect();
        let base = JsDate::utc(from[0], from[1], from[2]).ms() + 6 * 3_600_000;
        let days = place.get("days").whole();
        let regions = if days <= 40 {
            golden
                .get("regions")
                .items()
                .iter()
                .map(Json::str)
                .collect()
        } else {
            vec!["all"]
        };
        // A month at a time, so that no thread is left with a long run at the end.
        for month in (0..days).step_by(30) {
            jobs.push((
                jobs.len(),
                place,
                base,
                month..days.min(month + 30),
                regions.clone(),
            ));
        }
    }

    let session = Session::new();
    let done = Mutex::new(BTreeMap::new());
    for_each_in_parallel(&jobs, |(i, place, base, days, regions)| {
        let mut runs = Vec::new();
        for day in days.clone() {
            for region in regions {
                runs.push(run_day(&session, place, base + day * 86_400_000, region));
            }
        }
        done.lock().unwrap().insert(*i, runs);
    });
    let runs: Vec<Run> = done.into_inner().unwrap().into_values().flatten().collect();
    assert_eq!(runs.len() as i64, golden.get("totalDays").whole());

    let mut outcomes = BTreeMap::new();
    let mut by_label = BTreeMap::new();
    let mut festivals = Sha256::default();
    let mut anchors = Sha256::default();
    for run in &runs {
        *outcomes.entry(run.outcome.as_str()).or_insert(0) += 1;
        festivals.update(run.festivals.as_bytes());
        anchors.update(run.anchors.as_bytes());
        by_label.insert(run.case.get("label").str(), &run.case);
    }
    for want in golden.get("cases").items() {
        let label = want.get("label").str();
        assert_eq!(by_label[label], want, "{label}");
    }
    let counts = golden.get("outcomeCounts").entries();
    assert_eq!(counts.len(), outcomes.len());
    for (outcome, count) in counts {
        assert_eq!(outcomes[outcome.as_str()], count.whole(), "{outcome}");
    }
    assert_eq!(anchors.hex(), golden.get("anchorDigest").str());
    assert_eq!(festivals.hex(), golden.get("digest").str());
}

/// The value of a case, or the same refusal. The TypeScript has no code for some errors.
fn check_outcome<T: WriteJson>(got: Result<T, PanchangError>, case: &Json) {
    match (got, case.field("refused")) {
        (Ok(got), None) => assert_eq!(&as_json(&got), case.get("value"), "{case:?}"),
        (Err(error), Some(want)) => {
            let code = match want.items()[0].str() {
                "RangeError" => "INVALID_INPUT",
                code => code,
            };
            assert_eq!(error.code().as_str(), code, "{case:?}");
            // This one has its own text: the TypeScript's tells of React Native.
            if code != "TIMEZONE_RESOLUTION_FAILED" {
                assert_eq!(error.to_string(), want.items()[1].str());
            }
        }
        (Ok(_), Some(want)) => panic!("not refused: {want:?}"),
        (Err(error), None) => panic!("{error}: {case:?}"),
    }
}

#[test]
fn labels_of_every_day_of_a_run_are_those_of_the_typescript() {
    let golden = read_golden("core/edges-golden.json");
    let runs: Vec<&Json> = golden.get("labels").items().iter().collect();
    assert_eq!(runs.len(), 11);
    let (ephemeris, zones) = (Ephemeris::new(), Zones::system());
    for_each_in_parallel(&runs, |run| {
        let (place, options) = (location(run.get("location")), options(run.get("options")));
        let mut digest = Sha256::default();
        let mut none = 0;
        for day in 0..run.get("days").whole() {
            let ms = run.get("from").whole() + day * 86_400_000;
            let labels = get_daily_labels(&ephemeris, &zones, ms, &place, &options).unwrap();
            none += i64::from(labels.is_none());
            let mut line = JsonWriter::compact();
            labels.write_json(&mut line);
            digest.update((line.finish() + "\n").as_bytes());
        }
        assert_eq!(none, run.get("none").whole(), "{:?}", run.get("options"));
        assert_eq!(
            digest.hex(),
            run.get("digest").str(),
            "{:?}",
            run.get("options")
        );
    });
}

#[test]
fn the_ends_of_the_supported_years_and_bad_input_are_as_in_the_typescript() {
    let golden = read_golden("core/edges-golden.json");
    let session = Session::new();
    let [days, instants] = ["days", "instants"].map(|key| golden.get(key).items());
    assert_eq!((days.len(), instants.len()), (16, 14));
    for case in days {
        let at = JsDate::from_ms(case.get("at").whole());
        let options = options(case.get("options"));
        check_outcome(
            session.daily_panchang(at, &location(case.get("location")), &options),
            case,
        );
    }
    for case in instants {
        let at = JsDate::from_ms(case.get("at").whole());
        let options = instant_options(case.get("options"));
        check_outcome(
            session.instant_panchang(at, &location(case.get("location")), &options),
            case,
        );
    }
}

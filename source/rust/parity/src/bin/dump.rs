//! The Rust half of the parity harness: writes the document of `parity/dump.src.ts` to stdout, for
//! the stages this port has reached.

use std::collections::BTreeMap;
use std::io::Write;
use std::process::ExitCode;
use std::sync::Mutex;

use panchang::astronomy::ephemeris::Ephemeris;
use panchang::astronomy::moonrise::{get_moonrise, get_moonset};
use panchang::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use panchang::jsnum::iso_string;
use panchang::json_writer::{JsonWriter, WriteJson};
use panchang::testing::for_each_in_parallel;
use panchang::types::{
    AyanamsaType, FestivalRegion, GeoLocation, InstantPanchangOptions, JsDate, Language,
    MasaSystem, PanchangError, PanchangOptions, PanchangSection, Timezone,
};
use panchang::Session;

struct Location {
    name: &'static str,
    latitude: f64,
    longitude: f64,
    timezone: Zone,
}

/// Of a [`Location`], which is a constant.
#[derive(Clone, Copy)]
enum Zone {
    Minutes(i32),
    Name(&'static str),
}

impl Location {
    fn geo(&self) -> GeoLocation {
        GeoLocation {
            latitude: self.latitude,
            longitude: self.longitude,
            elevation: None,
        }
    }

    fn timezone(&self) -> Timezone {
        match self.timezone {
            Zone::Minutes(minutes) => Timezone::Offset(minutes),
            Zone::Name(name) => Timezone::from(name),
        }
    }
}

const fn location(name: &'static str, latitude: f64, longitude: f64, timezone: Zone) -> Location {
    Location {
        name,
        latitude,
        longitude,
        timezone,
    }
}

const LOCATIONS: [Location; 6] = [
    location("Pune", 18.5204, 73.8567, Zone::Minutes(330)),
    location("Delhi", 28.6139, 77.2090, Zone::Minutes(330)),
    location("Chennai", 13.0827, 80.2707, Zone::Minutes(330)),
    location("NewYork", 40.7128, -74.0060, Zone::Name("America/New_York")),
    location("London", 51.5074, -0.1278, Zone::Name("Europe/London")),
    location("Reykjavik", 64.1466, -21.9426, Zone::Minutes(0)),
];

struct Epoch {
    name: &'static str,
    start_ms: i64,
    days: i64,
    year: u32,
}

const EPOCHS: [Epoch; 3] = [
    // 1 June 1912, 1 January 2025 and 1 June 2088, at 0:00 UTC.
    Epoch {
        name: "1912",
        start_ms: -1_817_251_200_000,
        days: 60,
        year: 1912,
    },
    Epoch {
        name: "2025",
        start_ms: 1_735_689_600_000,
        days: 200,
        year: 2025,
    },
    Epoch {
        name: "2088",
        start_ms: 3_736_886_400_000,
        days: 60,
        year: 2088,
    },
];

const SHAPES: [&str; 5] = [
    "s1-default",
    "s2-narrow",
    "s3-hi",
    "s4-amanta-tn-raman",
    "s5-janma0",
];
const INSTANT_SHAPES: [&str; 2] = ["i1-default", "i2-full"];

const POLAR: Location = location("Longyearbyen", 78.2232, 15.6267, Zone::Minutes(60));
/// Twelve days each, from 15 June, 15 December, 15 April and 20 October 2025.
const POLAR_WINDOWS: [(&str, i64); 4] = [
    ("midnight-sun", 1_749_945_600_000),
    ("polar-night", 1_765_756_800_000),
    ("shoulder-spring", 1_744_675_200_000),
    ("shoulder-autumn", 1_760_918_400_000),
];
const POLAR_DAYS: i64 = 12;

/// Those of the stage g2: all but the festivals.
const SECTIONS: [PanchangSection; 3] = [
    PanchangSection::Eclipse,
    PanchangSection::MoonTimes,
    PanchangSection::LunarWindows,
];

const DAY_MS: i64 = 86_400_000;

/// 23 August 2026.
const PIN_MS: i64 = 1_787_443_200_000;
const PINNED_GENERATED_AT: &str = "2026-08-23T00:00:00.000Z";

struct Doc(JsonWriter);

impl Doc {
    fn text(&mut self, key: &str, value: &str) {
        self.0.key(key);
        self.0.string(value);
    }

    fn number(&mut self, key: &str, value: f64) {
        self.0.key(key);
        self.0.number(value);
    }

    fn texts(&mut self, key: &str, values: &[&str]) {
        self.0.key(key);
        self.0.begin_array();
        for value in values {
            self.0.string(value);
        }
        self.0.end_array();
    }

    fn object(&mut self, key: &str) {
        self.0.key(key);
        self.0.begin_object();
    }

    fn location_fields(&mut self, l: &Location) {
        self.text("name", l.name);
        self.number("latitude", l.latitude);
        self.number("longitude", l.longitude);
        match l.timezone {
            Zone::Minutes(minutes) => self.number("timezone", f64::from(minutes)),
            Zone::Name(name) => self.text("timezone", name),
        }
    }
}

fn write_meta(doc: &mut Doc, stage: Stage) {
    doc.object("_meta");
    doc.text("document", "panchang-ts parity dump (diff-compare half)");
    doc.text("pinnedNow", &iso_string(PIN_MS));
    doc.text("generatedAtStamp", PINNED_GENERATED_AT);

    doc.0.key("locations");
    doc.0.begin_array();
    for location in &LOCATIONS {
        doc.0.begin_object();
        doc.location_fields(location);
        doc.0.end_object();
    }
    doc.0.end_array();

    doc.0.key("epochs");
    doc.0.begin_array();
    for epoch in &EPOCHS {
        doc.0.begin_object();
        doc.text("name", epoch.name);
        doc.text("start", &iso_string(epoch.start_ms));
        doc.number("days", epoch.days as f64);
        doc.number("year", f64::from(epoch.year));
        doc.0.end_object();
    }
    doc.0.end_array();

    doc.object("daySplit");
    for epoch in &EPOCHS {
        doc.number(epoch.name, epoch.days as f64);
    }
    doc.number("total", EPOCHS.iter().map(|e| e.days as f64).sum());
    doc.0.key("perLocation");
    doc.0.boolean(true);
    doc.0.end_object();

    doc.texts("shapes", &SHAPES);
    doc.texts("instantShapes", &INSTANT_SHAPES);

    doc.object("g2");
    match stage {
        Stage::Meta => {
            doc.text("mode", "PARITY_STAGE=meta: this header alone");
            doc.text(
                "note",
                "Nothing else is in the document. It is the first stage of a new port: \
                 it needs the numbers, the text and the JSON writer, and no astronomy.",
            );
        }
        Stage::G2 => {
            doc.text(
                "mode",
                "PARITY_G2=1: the reduced document Stage G2 can answer",
            );
            doc.texts("dailySections", &SECTIONS.map(PanchangSection::as_str));
            doc.0.key("instantFestivalsBlanked");
            doc.0.boolean(true);
            doc.texts(
                "omittedSections",
                &[
                    "yearly",
                    "charts",
                    "chartPairs",
                    "matching",
                    "muhurta",
                    "convert",
                    "constants",
                    "helpers",
                    "tables",
                ],
            );
            doc.text(
                "note",
                "festivals.ts / dayFestivals.ts are deferred to Stage G4, so the daily \
                 shapes are narrowed away from the festivals block and the instant \
                 results have their festivals array blanked. Everything else in both \
                 sections, including the eclipse block, is compared in full.",
            );
        }
    }
    doc.0.end_object();

    doc.object("polar");
    doc.object("location");
    doc.location_fields(&POLAR);
    doc.0.end_object();
    doc.texts("windows", &POLAR_WINDOWS.map(|(name, _)| name));
    doc.0.end_object();

    doc.object("pinnedLeaves");
    doc.text(
        "reason",
        "dasha.ts's five current* leaves read the wall clock; asOfDate injects it",
    );
    doc.text(
        "leaves",
        "currentIndex, currentMahaDashaLord, currentYogini, currentRashi",
    );
    doc.text("asOf", PINNED_GENERATED_AT);
    doc.0.end_object();
    doc.0.end_object();
}

/// A result, or the error in its place. The text of an error is prose and is not compared.
fn put<T: WriteJson>(doc: &mut Doc, key: &str, result: Result<T, PanchangError>) {
    match result {
        Ok(value) => {
            doc.0.key(key);
            value.write_json(&mut doc.0);
        }
        Err(error) => {
            doc.object(key);
            doc.object("_error");
            doc.text("kind", "PanchangError");
            doc.text("code", error.code().as_str());
            doc.0.end_object();
            doc.0.end_object();
        }
    }
}

fn iso_day(ms: i64) -> String {
    iso_string(ms)[..10].to_string()
}

/// The options of a shape, in the order of [`SHAPES`].
fn shapes(timezone: &Timezone) -> [PanchangOptions; 5] {
    let mut plain = PanchangOptions::new(timezone.clone());
    plain.sections = Some(SECTIONS.to_vec());
    let mut shapes = [(); 5].map(|()| plain.clone());
    shapes[1].sections = Some(Vec::new());
    shapes[1].compute_end_times = false;
    shapes[2].language = Language::Hi;
    shapes[3].masa_system = MasaSystem::Amanta;
    shapes[3].region = FestivalRegion::TamilNadu;
    shapes[3].ayanamsa = AyanamsaType::Raman;
    shapes[4].janma_rashi = Some(0);
    shapes[4].janma_nakshatra = Some(0);
    shapes
}

/// The options of an instant's shape, in the order of [`INSTANT_SHAPES`].
fn instant_shapes() -> [InstantPanchangOptions; 2] {
    let full = InstantPanchangOptions {
        ayanamsa: AyanamsaType::Raman,
        language: Language::Hi,
        masa_system: MasaSystem::Amanta,
        janma_rashi: Some(0),
        janma_nakshatra: Some(0),
        region: FestivalRegion::TamilNadu,
        ..InstantPanchangOptions::default()
    };
    [InstantPanchangOptions::default(), full]
}

fn write_daily(doc: &mut Doc, session: &Session, location: &Location, epoch: &Epoch) {
    let shapes = shapes(&location.timezone());
    for day in 0..epoch.days {
        let ms = epoch.start_ms + day * DAY_MS;
        for (name, options) in SHAPES.iter().zip(&shapes) {
            put(
                doc,
                &format!("{}|{}|{}|{name}", location.name, epoch.name, iso_day(ms)),
                session.daily_panchang(JsDate::from_ms(ms), &location.geo(), options),
            );
        }
    }
}

/// `getInstantPanchang` has no `sections` option, so its festivals are blanked afterwards.
fn put_instant(
    doc: &mut Doc,
    key: &str,
    session: &Session,
    ms: i64,
    location: &Location,
    options: &InstantPanchangOptions,
) {
    let mut result = session.instant_panchang(JsDate::from_ms(ms), &location.geo(), options);
    if let Ok(Some(value)) = &mut result {
        value.festivals.clear();
    }
    put(doc, key, result);
}

fn write_instant(doc: &mut Doc, session: &Session, location: &Location, epoch: &Epoch) {
    let start = epoch.start_ms;
    for ms in [
        start + 17 * 60_000,
        start + 6 * 3_600_000 + 41 * 60_000 + 23_456,
        start + 37 * DAY_MS + 12 * 3_600_000,
        start + 53 * DAY_MS + DAY_MS - 1,
    ] {
        for (name, options) in INSTANT_SHAPES.iter().zip(&instant_shapes()) {
            let key = format!("{}|{}|{}|{name}", location.name, epoch.name, iso_string(ms));
            put_instant(doc, &key, session, ms, location, options);
        }
    }
}

fn write_polar(doc: &mut Doc, session: &Session, name: &str, start_ms: i64) {
    let ephemeris = Ephemeris::new();
    let geo = POLAR.geo();
    let [options, ..] = shapes(&POLAR.timezone());
    let date = JsDate::from_ms;
    let limit = DEFAULT_LIMIT_DAYS;
    for day in 0..POLAR_DAYS {
        let ms = start_ms + day * DAY_MS;
        doc.object(&format!("{name}|{}", iso_day(ms)));
        put(
            doc,
            "daily",
            session.daily_panchang(date(ms), &geo, &options),
        );
        let plain = InstantPanchangOptions::default();
        put_instant(doc, "instant", session, ms, &POLAR, &plain);
        let sunrise = compute_sunrise(&ephemeris, ms, &geo, limit);
        put(doc, "sunrise", sunrise.map(date));
        let sunset = compute_sunset(&ephemeris, ms, &geo, limit);
        put(doc, "sunset", sunset.map(date));
        let moonrise = get_moonrise(&ephemeris, ms, &geo, limit);
        put(doc, "moonrise", moonrise.map(|found| found.map(date)));
        let moonset = get_moonset(&ephemeris, ms, &geo, limit);
        put(doc, "moonset", moonset.map(|found| found.map(date)));
        doc.0.end_object();
    }
}

/// An object whose members the jobs write, a run of them each. All threads use one session, as a
/// program would.
fn object_of<J: Sync>(jobs: &[J], write: impl Fn(&mut Doc, &J) + Sync) -> String {
    let done = Mutex::new(BTreeMap::new());
    let numbered: Vec<(usize, &J)> = jobs.iter().enumerate().collect();
    for_each_in_parallel(&numbered, |(i, job)| {
        let mut doc = Doc(JsonWriter::compact());
        doc.0.begin_object();
        write(&mut doc, job);
        doc.0.end_object();
        let text = doc.0.finish();
        done.lock()
            .unwrap()
            .insert(*i, text[1..text.len() - 1].to_string());
    });
    let parts: Vec<String> = done.into_inner().unwrap().into_values().collect();
    format!("{{{}}}", parts.join(","))
}

#[derive(Clone, Copy)]
enum Stage {
    Meta,
    G2,
}

fn main() -> ExitCode {
    let stage = match std::env::var("PARITY_STAGE").unwrap_or_default().as_str() {
        "meta" => Stage::Meta,
        "g2" => Stage::G2,
        other => {
            eprintln!("dump: PARITY_STAGE must be meta or g2, got \"{other}\"");
            return ExitCode::FAILURE;
        }
    };
    let mut doc = Doc(JsonWriter::compact());
    doc.0.begin_object();
    write_meta(&mut doc, stage);
    doc.0.end_object();
    let mut text = doc.0.finish();
    if let Stage::G2 = stage {
        text.pop();
        let session = Session::new();
        let epochs: Vec<(&Location, &Epoch)> = LOCATIONS
            .iter()
            .flat_map(|location| EPOCHS.iter().map(move |epoch| (location, epoch)))
            .collect();
        text += ",\"daily\":";
        text += &object_of(&epochs, |doc, (l, e)| write_daily(doc, &session, l, e));
        text += ",\"instant\":";
        text += &object_of(&epochs, |doc, (l, e)| write_instant(doc, &session, l, e));
        text += ",\"polar\":";
        text += &object_of(&POLAR_WINDOWS, |doc, (name, start_ms)| {
            write_polar(doc, &session, name, *start_ms);
        });
        text.push('}');
    }
    text.push('\n');
    if let Err(e) = std::io::stdout().write_all(text.as_bytes()) {
        eprintln!("dump: {e}");
        return ExitCode::FAILURE;
    }
    ExitCode::SUCCESS
}

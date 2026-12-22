//! The Rust half of the parity harness: writes the document of `parity/dump.src.ts` to stdout, for
//! the stages this port has reached.

use std::io::Write;
use std::process::ExitCode;

use panchang::jsnum::iso_string;
use panchang::json_writer::JsonWriter;

enum Timezone {
    Minutes(f64),
    Name(&'static str),
}

struct Location {
    name: &'static str,
    latitude: f64,
    longitude: f64,
    timezone: Timezone,
}

const fn location(
    name: &'static str,
    latitude: f64,
    longitude: f64,
    timezone: Timezone,
) -> Location {
    Location {
        name,
        latitude,
        longitude,
        timezone,
    }
}

const LOCATIONS: [Location; 6] = [
    location("Pune", 18.5204, 73.8567, Timezone::Minutes(330.0)),
    location("Delhi", 28.6139, 77.2090, Timezone::Minutes(330.0)),
    location("Chennai", 13.0827, 80.2707, Timezone::Minutes(330.0)),
    location(
        "NewYork",
        40.7128,
        -74.0060,
        Timezone::Name("America/New_York"),
    ),
    location("London", 51.5074, -0.1278, Timezone::Name("Europe/London")),
    location("Reykjavik", 64.1466, -21.9426, Timezone::Minutes(0.0)),
];

struct Epoch {
    name: &'static str,
    start_ms: i64,
    days: u32,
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

const POLAR: Location = location("Longyearbyen", 78.2232, 15.6267, Timezone::Minutes(60.0));
const POLAR_WINDOWS: [&str; 4] = [
    "midnight-sun",
    "polar-night",
    "shoulder-spring",
    "shoulder-autumn",
];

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
            Timezone::Minutes(minutes) => self.number("timezone", minutes),
            Timezone::Name(name) => self.text("timezone", name),
        }
    }
}

fn write_meta(doc: &mut Doc) {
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
        doc.number("days", f64::from(epoch.days));
        doc.number("year", f64::from(epoch.year));
        doc.0.end_object();
    }
    doc.0.end_array();

    doc.object("daySplit");
    for epoch in &EPOCHS {
        doc.number(epoch.name, f64::from(epoch.days));
    }
    doc.number("total", EPOCHS.iter().map(|e| f64::from(e.days)).sum());
    doc.0.key("perLocation");
    doc.0.boolean(true);
    doc.0.end_object();

    doc.texts("shapes", &SHAPES);
    doc.texts("instantShapes", &INSTANT_SHAPES);

    doc.object("g2");
    doc.text("mode", "PARITY_STAGE=meta: this header alone");
    doc.text(
        "note",
        "Nothing else is in the document. It is the first stage of a new port: \
         it needs the numbers, the text and the JSON writer, and no astronomy.",
    );
    doc.0.end_object();

    doc.object("polar");
    doc.object("location");
    doc.location_fields(&POLAR);
    doc.0.end_object();
    doc.texts("windows", &POLAR_WINDOWS);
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

fn main() -> ExitCode {
    let stage = std::env::var("PARITY_STAGE").unwrap_or_default();
    if stage != "meta" {
        eprintln!("dump: PARITY_STAGE must be meta, got \"{stage}\"");
        return ExitCode::FAILURE;
    }
    let mut doc = Doc(JsonWriter::compact());
    doc.0.begin_object();
    write_meta(&mut doc);
    doc.0.end_object();
    let text = doc.0.finish() + "\n";
    if let Err(e) = std::io::stdout().write_all(text.as_bytes()) {
        eprintln!("dump: {e}");
        return ExitCode::FAILURE;
    }
    ExitCode::SUCCESS
}

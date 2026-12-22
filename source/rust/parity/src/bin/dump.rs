//! The Rust half of the parity harness: writes the document of `parity/dump.src.ts` to stdout, for
//! the stages this port has reached.

use std::collections::BTreeMap;
use std::io::Write;
use std::process::ExitCode;
use std::sync::Mutex;

use panchang::astronomy::ayanamsa::compute_ayanamsa;
use panchang::astronomy::ephemeris::Ephemeris;
use panchang::astronomy::moon::get_sidereal_moon_longitude;
use panchang::astronomy::moonrise::{get_moonrise, get_moonset};
use panchang::astronomy::sun::get_sidereal_sun_longitude;
use panchang::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use panchang::jsnum::iso_string;
use panchang::json::Json;
use panchang::json_writer::{JsonWriter, WriteJson};
use panchang::jyotish::argala::compute_argala;
use panchang::jyotish::arudha::compute_arudhas;
use panchang::jyotish::ashtakavarga::compute_ashtakavarga;
use panchang::jyotish::aspects::compute_aspects;
use panchang::jyotish::bhava::compute_bhava;
use panchang::jyotish::charts::{compute_navamsa, compute_rashi_chart};
use panchang::jyotish::dasha::{
    compute_ashtottari_dasha, compute_chara_dasha, compute_narayan_dasha,
    compute_narayan_dasha_variable, compute_vimshottari_dasha_from_birth,
    compute_vimshottari_pratyantar, compute_vimshottari_pratyantar_in, compute_yogini_dasha,
};
use panchang::jyotish::divisionals::compute_divisional_chart;
use panchang::jyotish::doshas::{
    compute_kaal_sarp, compute_mangal_compatibility, compute_mangal_dosha, compute_pitru_dosha,
};
use panchang::jyotish::karakas::{compute_jaimini8_karakas, compute_jaimini_karakas};
use panchang::jyotish::kp_sub_lord::{compute_kp_cuspal_sub_lords, compute_kp_significators};
use panchang::jyotish::lagna::{
    compute_bhava_lagna, compute_ghati_lagna, compute_hora_lagna, compute_lagna,
    compute_sripati_lagna, compute_sripati_lagna_with_cusps,
};
use panchang::jyotish::matching::compute_ashtakoot;
use panchang::jyotish::pathu_porutham::compute_pathu_porutham;
use panchang::jyotish::planets::compute_planetary_positions;
use panchang::jyotish::prashna::compute_prashna_chart;
use panchang::jyotish::sade_sati::compute_sade_sati;
use panchang::jyotish::shadbala::{compute_bhava_bala, compute_shadbala};
use panchang::jyotish::tithi_pravesha::compute_tithi_pravesha;
use panchang::jyotish::upagrahas::compute_upagrahas;
use panchang::jyotish::varshaphala::compute_varshaphala;
use panchang::jyotish::yogas::compute_yogas;
use panchang::testing::{for_each_in_parallel, read_test_data};
use panchang::types::{
    ArgalaOptions, AshtakavargaOptions, AshtakootOptions, AspectsOptions, AyanamsaType,
    BirthChartOptions, ComputeYogasOptions, Divisional, FestivalRegion, GeoLocation, GrahaName,
    HouseSystem, InstantPanchangOptions, JsDate, Language, MasaSystem, NatalMoon, NodeAspects,
    NodeType, PanchangError, PanchangOptions, PanchangSection, Timezone, YogaType,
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

struct ChartEvent {
    name: &'static str,
    ms: i64,
    latitude: f64,
    longitude: f64,
}

impl ChartEvent {
    fn geo(&self) -> GeoLocation {
        GeoLocation {
            latitude: self.latitude,
            longitude: self.longitude,
            elevation: None,
        }
    }
}

const fn event(name: &'static str, ms: i64, latitude: f64, longitude: f64) -> ChartEvent {
    ChartEvent {
        name,
        ms,
        latitude,
        longitude,
    }
}

const CHART_EVENTS: [ChartEvent; 5] = [
    event("e1-1912-pune", -1_816_115_870_000, 18.5204, 73.8567),
    event("e2-1976-newyork", 215_819_220_000, 40.7128, -74.0060),
    event("e3-1995-delhi", 808_464_600_000, 28.6139, 77.2090),
    event("e4-2039-sydney", 2_184_318_671_000, -33.8688, 151.2093),
    event("e5-2088-reykjavik", 3_738_506_733_000, 64.1466, -21.9426),
];

const DIVISIONALS: [Divisional; 6] = [
    Divisional::D2,
    Divisional::D3,
    Divisional::D7,
    Divisional::D10,
    Divisional::D12,
    Divisional::D30,
];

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

    fn value(&mut self, key: &str, value: &(impl WriteJson + ?Sized)) {
        self.0.key(key);
        value.write_json(&mut self.0);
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
        Stage::G3 => {
            doc.text(
                "mode",
                "PARITY_STAGE=g3: G2 plus the jyotish chart sections",
            );
            doc.texts("dailySections", &SECTIONS.map(PanchangSection::as_str));
            doc.0.key("instantFestivalsBlanked");
            doc.0.boolean(true);
            doc.texts(
                "omittedSections",
                &[
                    "yearly",
                    "muhurta",
                    "convert",
                    "constants",
                    "helpers",
                    "tables",
                ],
            );
            doc.text(
                "note",
                "Adds charts, chartPairs and matching to the G2 document. The festival \
                 exclusion is unchanged: festivals.ts / dayFestivals.ts are Stage G4 \
                 in g3 too. `constants` and `helpers` are omitted deliberately rather \
                 than by oversight: they are pure tables and enum totality, already \
                 covered leaf-for-leaf by go/internal/**/testdata goldens, so emitting \
                 them here would add 2 MB of document and no new information.",
            );
        }
    }
    doc.0.end_object();

    if let Stage::G3 = stage {
        doc.0.key("chartEvents");
        doc.0.begin_array();
        for event in &CHART_EVENTS {
            doc.0.begin_object();
            doc.text("name", event.name);
            doc.text("iso", &iso_string(event.ms));
            doc.object("loc");
            doc.number("latitude", event.latitude);
            doc.number("longitude", event.longitude);
            doc.0.end_object();
            doc.0.end_object();
        }
        doc.0.end_array();
    }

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
    for day in 0..POLAR_DAYS {
        let ms = start_ms + day * DAY_MS;
        doc.object(&format!("{name}|{}", iso_day(ms)));
        put(
            doc,
            "daily",
            session.daily_panchang(JsDate::from_ms(ms), &geo, &options),
        );
        let plain = InstantPanchangOptions::default();
        put_instant(doc, "instant", session, ms, &POLAR, &plain);
        put_rise_and_set(doc, &ephemeris, ms, &geo);
        doc.0.end_object();
    }
}

/// The TypeScript calls some functions outside its `safe`: there an error would end the dump.
fn write_chart(doc: &mut Doc, e: &Ephemeris, event: &ChartEvent) -> Result<(), PanchangError> {
    let (ms, at) = (event.ms, &event.geo());
    let (lahiri, en) = (AyanamsaType::Lahiri, Language::En);
    let defaults = &BirthChartOptions::default();

    let index = |i: i32| i.to_string().into();
    for (key, node_type) in [
        ("positionsMean", NodeType::Mean),
        ("positionsTrue", NodeType::True),
    ] {
        put(
            doc,
            key,
            compute_planetary_positions(e, ms, lahiri, &index, &index, node_type),
        );
    }

    put(doc, "lagna", compute_lagna(e, ms, at, lahiri, en));
    let hindi = compute_lagna(e, ms, at, lahiri, Language::Hi);
    put(doc, "lagnaHi", hindi);
    put(doc, "horaLagna", compute_hora_lagna(e, ms, at, lahiri, en));
    put(
        doc,
        "ghatiLagna",
        compute_ghati_lagna(e, ms, at, lahiri, en),
    );
    put(
        doc,
        "bhavaLagna",
        compute_bhava_lagna(e, ms, at, lahiri, en),
    );
    let sripati = compute_sripati_lagna(e, ms, at, lahiri, en);
    put(doc, "sripatiLagna", sripati);
    let sripati = compute_sripati_lagna_with_cusps(e, ms, at, lahiri, en);
    put(doc, "sripatiCusps", sripati);

    doc.object("bhava");
    for system in [
        HouseSystem::WholeSign,
        HouseSystem::Equal,
        HouseSystem::PlacidusKp,
    ] {
        let options = BirthChartOptions {
            house_system: Some(system),
            ..BirthChartOptions::default()
        };
        put(doc, system.as_str(), compute_bhava(e, ms, at, &options));
    }
    doc.0.end_object();

    let chart = &compute_rashi_chart(e, ms, at, defaults)?;
    let navamsa = &compute_navamsa(e, ms, at, defaults)?;
    doc.value("rashiChart", chart);
    doc.value("navamsa", navamsa);
    doc.object("divisionals");
    for divisional in DIVISIONALS {
        let varga = compute_divisional_chart(e, ms, at, divisional, defaults);
        put(doc, divisional.as_str(), varga);
    }
    doc.0.end_object();

    put(doc, "shadbala", compute_shadbala(e, ms, at, defaults));
    put(doc, "bhavaBala", compute_bhava_bala(e, ms, at, defaults));

    for (key, reductions) in [("ashtakavarga", false), ("ashtakavargaReduced", true)] {
        let options = AshtakavargaOptions { reductions };
        doc.value(key, &compute_ashtakavarga(chart, options));
    }

    let plain = ComputeYogasOptions::default();
    let with_navamsa = ComputeYogasOptions {
        navamsa: Some(navamsa),
        ..plain
    };
    let raja = ComputeYogasOptions {
        types: &[YogaType::Raja],
        ..plain
    };
    put(doc, "yogas", compute_yogas(chart, &plain));
    put(doc, "yogasWithNavamsa", compute_yogas(chart, &with_navamsa));
    put(doc, "yogasRaja", compute_yogas(chart, &raja));

    let vimshottari = compute_vimshottari_dasha_from_birth(e, ms, lahiri, PIN_MS)?;
    doc.value("vimshottari", &vimshottari);
    let maha = &vimshottari.maha_dashas[0];
    let antar = &maha.antar_dashas[0];
    let pratyantar = compute_vimshottari_pratyantar(antar)?;
    doc.value("vimshottariPratyantar", &pratyantar);
    let pratyantar = compute_vimshottari_pratyantar_in(maha, antar)?;
    doc.value("vimshottariPratyantarIn", &pratyantar);

    let moon = get_sidereal_moon_longitude(e, ms, lahiri)?;
    doc.value("ashtottari", &compute_ashtottari_dasha(ms, moon, PIN_MS)?);
    doc.value("yogini", &compute_yogini_dasha(ms, moon, PIN_MS)?);
    let chara = compute_chara_dasha(e, ms, at, lahiri, PIN_MS)?;
    doc.value("chara", &chara);
    let narayan = compute_narayan_dasha(e, ms, at, lahiri, PIN_MS)?;
    doc.value("narayanFixed", &narayan);
    let narayan = compute_narayan_dasha_variable(e, ms, at, lahiri, PIN_MS)?;
    doc.value("narayanVariable", &narayan);

    put(doc, "karakas7", compute_jaimini_karakas(chart));
    put(doc, "karakas8", compute_jaimini8_karakas(chart));

    put(doc, "upagrahas", compute_upagrahas(e, ms, at, defaults));
    put(doc, "arudhas", compute_arudhas(chart, en));
    for (key, include_trikonargala) in [("argala", false), ("argalaTrikona", true)] {
        let options = ArgalaOptions {
            include_trikonargala,
        };
        doc.value(key, &compute_argala(chart, options));
    }
    for (key, node_aspects) in [
        ("aspects7", NodeAspects::SevenOnly),
        ("aspects59", NodeAspects::FiveAndNine),
    ] {
        doc.value(
            key,
            &compute_aspects(chart, &AspectsOptions { node_aspects }),
        );
    }

    put(doc, "mangal", compute_mangal_dosha(chart));
    put(doc, "kaalSarp", compute_kaal_sarp(chart));
    put(doc, "pitru", compute_pitru_dosha(chart));
    let moon_rashi = chart.by_planet[&GrahaName::Moon].rashi.index;
    let sade_sati = compute_sade_sati(e, moon_rashi, PIN_MS, lahiri);
    put(doc, "sadeSati", sade_sati);

    for (key, age) in [("varshaphalaAge30", 30), ("varshaphalaAge5", 5)] {
        put(doc, key, compute_varshaphala(e, ms, age, at, defaults));
    }
    for (key, age) in [("tithiPraveshaAge30", 30), ("tithiPraveshaAge5", 5)] {
        put(doc, key, compute_tithi_pravesha(e, ms, age, at, defaults));
    }

    let cuspal = compute_kp_cuspal_sub_lords(e, ms, at, defaults);
    put(doc, "kpCuspalSubLords", cuspal);
    put(doc, "kpSignificators", compute_kp_significators(chart));
    let prashna = compute_prashna_chart(e, ms, at, defaults);
    put(doc, "prashnaChart", prashna);

    let sun = get_sidereal_sun_longitude(e, ms, lahiri)?;
    doc.number("siderealSun", sun);
    doc.number("siderealMoon", moon);
    doc.object("ayanamsa");
    for ayanamsa in AyanamsaType::ALL {
        doc.number(ayanamsa.as_str(), compute_ayanamsa(ms, *ayanamsa)?);
    }
    doc.0.end_object();
    put_rise_and_set(doc, e, ms, at);
    Ok(())
}

fn put_rise_and_set(doc: &mut Doc, ephemeris: &Ephemeris, ms: i64, geo: &GeoLocation) {
    let date = JsDate::from_ms;
    let limit = DEFAULT_LIMIT_DAYS;
    let sunrise = compute_sunrise(ephemeris, ms, geo, limit);
    put(doc, "sunrise", sunrise.map(date));
    let sunset = compute_sunset(ephemeris, ms, geo, limit);
    put(doc, "sunset", sunset.map(date));
    let moonrise = get_moonrise(ephemeris, ms, geo, limit);
    put(doc, "moonrise", moonrise.map(|found| found.map(date)));
    let moonset = get_moonset(ephemeris, ms, geo, limit);
    put(doc, "moonset", moonset.map(|found| found.map(date)));
}

/// Each event with the next one, and the last with the first.
fn write_chart_pairs(doc: &mut Doc, ephemeris: &Ephemeris) -> Result<(), PanchangError> {
    for (i, a) in CHART_EVENTS.iter().enumerate() {
        let b = &CHART_EVENTS[(i + 1) % CHART_EVENTS.len()];
        let chart = |event: &ChartEvent| {
            let options = BirthChartOptions::default();
            compute_rashi_chart(ephemeris, event.ms, &event.geo(), &options)
        };
        put(
            doc,
            &format!("{}|{}", a.name, b.name),
            compute_mangal_compatibility(&chart(a)?, &chart(b)?),
        );
    }
    Ok(())
}

/// The pairs of the test data, then two with the optional fields, which none of those has.
fn matching_pairs() -> Vec<(String, NatalMoon, NatalMoon)> {
    let text = read_test_data("charts/ashtakoot-pairs.json");
    let data = Json::parse(&text).expect("the pairs are JSON");
    let moon = |json: &Json| NatalMoon {
        rashi: json.get("rashi").whole() as i32,
        nakshatra: json.get("nakshatra").whole() as i32,
        ..NatalMoon::default()
    };
    let mut pairs: Vec<(String, NatalMoon, NatalMoon)> = data
        .get("pairs")
        .items()
        .iter()
        .map(|pair| {
            let label = pair.get("label").str().to_string();
            (label, moon(pair.get("boy")), moon(pair.get("girl")))
        })
        .collect();
    let full = |rashi, nakshatra, lagna, navamsa, pada| NatalMoon {
        rashi,
        nakshatra,
        lagna_rashi: Some(lagna),
        navamsa_rashi: Some(navamsa),
        nakshatra_pada: Some(pada),
    };
    pairs.push((
        "synthetic-1-full-natal-moon".to_string(),
        full(0, 0, 0, 0, 1),
        full(6, 13, 6, 6, 4),
    ));
    pairs.push((
        "synthetic-2-shared-lords".to_string(),
        full(2, 6, 5, 8, 2),
        full(5, 12, 2, 11, 3),
    ));
    pairs
}

fn write_matching(doc: &mut Doc) {
    for (label, boy, girl) in &matching_pairs() {
        doc.object(label);
        for (key, gana_cancellation) in [("ashtakoot", false), ("ashtakootGana", true)] {
            let options = AshtakootOptions { gana_cancellation };
            put(doc, key, compute_ashtakoot(boy, girl, options));
        }
        put(doc, "pathuPorutham", compute_pathu_porutham(boy, girl));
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
    G3,
}

fn main() -> ExitCode {
    let stage = match std::env::var("PARITY_STAGE").unwrap_or_default().as_str() {
        "meta" => Stage::Meta,
        "g2" => Stage::G2,
        "g3" => Stage::G3,
        other => {
            eprintln!("dump: PARITY_STAGE must be meta, g2 or g3, got \"{other}\"");
            return ExitCode::FAILURE;
        }
    };
    let mut doc = Doc(JsonWriter::compact());
    doc.0.begin_object();
    write_meta(&mut doc, stage);
    doc.0.end_object();
    let mut text = doc.0.finish();
    if !matches!(stage, Stage::Meta) {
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
        if let Stage::G3 = stage {
            let ephemeris = Ephemeris::new();
            text += ",\"charts\":";
            text += &object_of(&CHART_EVENTS, |doc, event| {
                doc.object(event.name);
                write_chart(doc, &ephemeris, event).expect("a chart that can be cast");
                doc.0.end_object();
            });
            text += ",\"chartPairs\":";
            text += &object_of(&[()], |doc, ()| {
                write_chart_pairs(doc, &ephemeris).expect("charts that can be cast");
            });
            text += ",\"matching\":";
            text += &object_of(&[()], |doc, ()| write_matching(doc));
        }
        text.push('}');
    }
    text.push('\n');
    if let Err(e) = std::io::stdout().write_all(text.as_bytes()) {
        eprintln!("dump: {e}");
        return ExitCode::FAILURE;
    }
    ExitCode::SUCCESS
}

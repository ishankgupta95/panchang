//! The Rust half of the parity harness: writes the document of `parity/dump.src.ts` to stdout, for
//! the stages this port has reached.

use std::collections::BTreeMap;
use std::io::Write;
use std::path::Path;
use std::process::ExitCode;
use std::sync::Mutex;

use panchang::astronomy::ayanamsa::compute_ayanamsa;
use panchang::astronomy::ephemeris::Ephemeris;
use panchang::astronomy::moon::get_sidereal_moon_longitude;
use panchang::astronomy::moon_phase::compute_moon_phases_for_year;
use panchang::astronomy::moonrise::{get_moonrise, get_moonset};
use panchang::astronomy::sun::get_sidereal_sun_longitude;
use panchang::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use panchang::calendar::build_eclipses_table::build_eclipses_table;
use panchang::calendar::build_festivals_table::build_festivals_table;
use panchang::calendar::build_moon_phases_table::build_moon_phases_table;
use panchang::calendar::convert::{
    convert_gregorian_to_hindu, convert_hindu_to_gregorian, get_hindu_new_year, get_kali_yuga_year,
};
use panchang::calendar::yearly::{
    compute_eclipses_for_year, compute_ekadashi_dates_for_year, compute_festivals_for_year,
    compute_sankrantis_for_year,
};
use panchang::core::panchaka::{classify_panchaka, compute_panchaka, is_panchaka_dosha};
use panchang::core::samvat::compute_samvat;
use panchang::jsnum::{iso_string, utc_ms};
use panchang::json::Json;
use panchang::json_writer::{JsonWriter, WriteJson};
use panchang::jyotish::argala::compute_argala;
use panchang::jyotish::arudha::compute_arudhas;
use panchang::jyotish::ashtakavarga::compute_ashtakavarga;
use panchang::jyotish::aspects::compute_aspects;
use panchang::jyotish::bhava::compute_bhava;
use panchang::jyotish::chandra_balam::compute_chandra_balam;
use panchang::jyotish::charts::{compute_navamsa, compute_rashi_chart};
use panchang::jyotish::dasha::{
    compute_ashtottari_dasha, compute_chara_dasha, compute_narayan_dasha,
    compute_narayan_dasha_variable, compute_vimshottari_dasha_from_birth,
    compute_vimshottari_pratyantar, compute_vimshottari_pratyantar_in, compute_yogini_dasha,
    ASHTOTTARI_ORDER, ASHTOTTARI_YEARS, CHARA_RASHI_YEARS, YOGINI_ORDER, YOGINI_PLANET,
    YOGINI_YEARS,
};
use panchang::jyotish::dignity::compute_dignity;
use panchang::jyotish::divisionals::compute_divisional_chart;
use panchang::jyotish::doshas::{
    compute_kaal_sarp, compute_mangal_compatibility, compute_mangal_dosha, compute_pitru_dosha,
};
use panchang::jyotish::karakas::{compute_jaimini8_karakas, compute_jaimini_karakas};
use panchang::jyotish::kp_sub_lord::{
    compute_kp_cuspal_sub_lords, compute_kp_significators, compute_kp_sub_lord,
};
use panchang::jyotish::lagna::{
    compute_bhava_lagna, compute_ghati_lagna, compute_hora_lagna, compute_lagna,
    compute_sripati_lagna, compute_sripati_lagna_with_cusps,
};
use panchang::jyotish::matching::compute_ashtakoot;
use panchang::jyotish::pathu_porutham::compute_pathu_porutham;
use panchang::jyotish::planets::{compute_planetary_positions, GRAHA_ABBR};
use panchang::jyotish::prashna::compute_prashna_chart;
use panchang::jyotish::sade_sati::compute_sade_sati;
use panchang::jyotish::sahams_tables::ALL_SAHAM_NAMES;
use panchang::jyotish::shadbala::{compute_bhava_bala, compute_shadbala};
use panchang::jyotish::tarabala::compute_tarabala;
use panchang::jyotish::tithi_pravesha::compute_tithi_pravesha;
use panchang::jyotish::upagrahas::compute_upagrahas;
use panchang::jyotish::varshaphala::compute_varshaphala;
use panchang::jyotish::yogas::compute_yogas;
use panchang::muhurta::build_muhurta_table::build_muhurta_table;
use panchang::muhurta::engine::{compute_auspicious_dates_in_range, score_muhurta};
use panchang::muhurta::rules::{StockMuhurtaRule, STOCK_MUHURTA_RULES, VIVAH_RULE};
use panchang::muhurta::vara_tithi_yogas::compute_vara_tithi_yogas;
use panchang::testing::{for_each_in_parallel, iso_ms, read_test_data, Sha256};
use panchang::types::{
    ArgalaOptions, AshtakavargaOptions, AshtakootOptions, AspectsOptions, AyanamsaType,
    BirthChartOptions, BuildEclipsesTableOptions, BuildFestivalsTableOptions,
    BuildMoonPhasesTableOptions, BuildMuhurtaTableOptions, ComputeYogasOptions, ConvertOptions,
    Divisional, FestivalRegion, GeoLocation, GrahaName, HinduDateCoords, HouseSystem,
    InstantPanchangOptions, JsDate, Language, MasaSystem, MuhurtaRule, MuhurtaScoreOptions,
    NatalMoon, NodeAspects, NodeType, PanchangError, PanchangOptions, PanchangSection, Timezone,
    YearlyListingOptions, YogaType,
};
use panchang::utils::cancel::NEVER;
use panchang::utils::timezone::format_in_zone;
use panchang::utils::zones::Zones;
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
    year: i32,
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

    doc.0.key("g2");
    if let Stage::Full = stage {
        doc.0.null();
    } else {
        doc.0.begin_object();
    }
    match stage {
        Stage::Full => {}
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
    if !matches!(stage, Stage::Full) {
        doc.0.end_object();
    }

    if let Stage::G3 | Stage::Full = stage {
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

/// The options of a shape, in the order of [`SHAPES`]. Only the stage full has every section.
fn shapes(timezone: &Timezone, full: bool) -> [PanchangOptions; 5] {
    let mut plain = PanchangOptions::new(timezone.clone());
    plain.sections = (!full).then(|| SECTIONS.to_vec());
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

/// The time zone data and the caches of all threads, and whether the stage is full.
struct Shared {
    session: Session,
    ephemeris: Ephemeris,
    zones: Zones,
    full: bool,
}

fn write_daily(doc: &mut Doc, shared: &Shared, location: &Location, epoch: &Epoch) {
    let shapes = shapes(&location.timezone(), shared.full);
    for day in 0..epoch.days {
        let ms = epoch.start_ms + day * DAY_MS;
        for (name, options) in SHAPES.iter().zip(&shapes) {
            put(
                doc,
                &format!("{}|{}|{}|{name}", location.name, epoch.name, iso_day(ms)),
                shared
                    .session
                    .daily_panchang(JsDate::from_ms(ms), &location.geo(), options),
            );
        }
    }
}

/// `getInstantPanchang` has no `sections` option, so its festivals are blanked afterwards, but not in
/// the stage full.
fn put_instant(
    doc: &mut Doc,
    key: &str,
    shared: &Shared,
    ms: i64,
    location: &Location,
    options: &InstantPanchangOptions,
) {
    let mut result = shared
        .session
        .instant_panchang(JsDate::from_ms(ms), &location.geo(), options);
    if let (Ok(Some(value)), false) = (&mut result, shared.full) {
        value.festivals.clear();
    }
    put(doc, key, result);
}

fn write_instant(doc: &mut Doc, shared: &Shared, location: &Location, epoch: &Epoch) {
    let start = epoch.start_ms;
    for ms in [
        start + 17 * 60_000,
        start + 6 * 3_600_000 + 41 * 60_000 + 23_456,
        start + 37 * DAY_MS + 12 * 3_600_000,
        start + 53 * DAY_MS + DAY_MS - 1,
    ] {
        for (name, options) in INSTANT_SHAPES.iter().zip(&instant_shapes()) {
            let key = format!("{}|{}|{}|{name}", location.name, epoch.name, iso_string(ms));
            put_instant(doc, &key, shared, ms, location, options);
        }
    }
}

fn write_polar(doc: &mut Doc, shared: &Shared, name: &str, start_ms: i64) {
    let ephemeris = Ephemeris::new();
    let geo = POLAR.geo();
    let [options, ..] = shapes(&POLAR.timezone(), shared.full);
    for day in 0..POLAR_DAYS {
        let ms = start_ms + day * DAY_MS;
        doc.object(&format!("{name}|{}", iso_day(ms)));
        put(
            doc,
            "daily",
            shared
                .session
                .daily_panchang(JsDate::from_ms(ms), &geo, &options),
        );
        let plain = InstantPanchangOptions::default();
        put_instant(doc, "instant", shared, ms, &POLAR, &plain);
        put_rise_and_set(doc, &ephemeris, ms, &geo);
        if shared.full {
            let options = ConvertOptions::new(POLAR.timezone());
            let hindu = convert_gregorian_to_hindu(&ephemeris, &shared.zones, ms, &geo, &options);
            put(doc, "convert", hindu);
        }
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

fn write_yearly(doc: &mut Doc, shared: &Shared, location: &Location, epoch: &Epoch) {
    let (e, zones, year) = (&shared.ephemeris, &shared.zones, epoch.year);
    let at = &location.geo();
    let options = &YearlyListingOptions::new(location.timezone());
    doc.object(&format!("{}|{year}", location.name));
    let festivals = compute_festivals_for_year(e, zones, year, at, options, NEVER);
    put(doc, "festivals", festivals);
    let ekadashi = compute_ekadashi_dates_for_year(e, zones, year, at, options, NEVER);
    put(doc, "ekadashi", ekadashi);
    let sankrantis = compute_sankrantis_for_year(e, zones, year, at, options, NEVER);
    put(doc, "sankrantis", sankrantis);
    let timezone = &options.timezone;
    let eclipses = compute_eclipses_for_year(e, zones, year, at, timezone, NEVER);
    put(doc, "eclipses", eclipses);
    let moon_phases = compute_moon_phases_for_year(e, year, timezone, zones);
    put(doc, "moonPhases", moon_phases);
    doc.0.end_object();
}

/// From 1 January 2025.
const MUHURTA_DAYS: i64 = 60;

fn write_scores(doc: &mut Doc, shared: &Shared, id: &str, rule: &StockMuhurtaRule) {
    let (at, rule) = (LOCATIONS[0].geo(), MuhurtaRule::from(rule));
    let options = MuhurtaScoreOptions::new(330);
    for day in 0..MUHURTA_DAYS {
        let ms = EPOCHS[1].start_ms + day * DAY_MS;
        let score = score_muhurta(&shared.ephemeris, &shared.zones, ms, &at, &rule, &options);
        put(doc, &format!("{id}|{}", iso_day(ms)), score);
    }
}

fn write_vivah_days(doc: &mut Doc, shared: &Shared, key: &str, include_failures: bool) {
    let start = EPOCHS[1].start_ms;
    let end = start + (MUHURTA_DAYS - 1) * DAY_MS;
    let options = MuhurtaScoreOptions {
        include_failures,
        ..MuhurtaScoreOptions::new(330)
    };
    let days = compute_auspicious_dates_in_range(
        &shared.ephemeris,
        &shared.zones,
        &MuhurtaRule::from(&VIVAH_RULE),
        start,
        end,
        &LOCATIONS[0].geo(),
        &options,
        NEVER,
    );
    put(doc, key, days);
}

/// Every 15th day in the Hindu calendar, and `back` from there: null where there was no way there.
fn write_conversions(doc: &mut Doc, shared: &Shared, l: &Location, epoch: &Epoch, back: bool) {
    let (e, zones, at) = (&shared.ephemeris, &shared.zones, l.geo());
    let options = ConvertOptions::new(l.timezone());
    for day in (0..epoch.days).step_by(15) {
        let ms = epoch.start_ms + day * DAY_MS;
        let key = format!("{}|{}", l.name, iso_day(ms));
        let hindu = convert_gregorian_to_hindu(e, zones, ms, &at, &options);
        if !back {
            put(doc, &key, hindu);
        } else if let Ok(hindu) = hindu {
            let coords = HinduDateCoords::from(&hindu);
            let dates = convert_hindu_to_gregorian(e, zones, &coords, &at, &options);
            put(doc, &key, dates);
        } else {
            doc.0.key(&key);
            doc.0.null();
        }
    }
}

/// The names the TypeScript still knows for three regions. The ports do not have them.
const LEGACY_REGIONS: [(&str, FestivalRegion); 3] = [
    ("tamil", FestivalRegion::TamilNadu),
    ("bengal", FestivalRegion::WestBengal),
    ("north-india", FestivalRegion::All),
];

fn write_new_years(doc: &mut Doc, shared: &Shared, location: &Location, epoch: &Epoch) {
    let (e, zones, at) = (&shared.ephemeris, &shared.zones, location.geo());
    let options = ConvertOptions::new(location.timezone());
    let regions = FestivalRegion::ALL.iter().map(|r| (r.as_str(), *r));
    for (name, region) in regions.chain(LEGACY_REGIONS) {
        let key = format!("{}|{}|{name}", location.name, epoch.year);
        let date = get_hindu_new_year(e, zones, epoch.year, region, &at, &options);
        put(doc, &key, date);
    }
}

fn write_samvat(doc: &mut Doc, e: &Ephemeris, epoch: &Epoch) {
    for (month, day) in [(0, 1), (2, 15), (2, 25), (3, 5), (11, 31)] {
        let ms = utc_ms(epoch.year, month, day);
        doc.object(&format!("{}|{}", epoch.year, iso_day(ms)));
        put(doc, "samvat", compute_samvat(e, ms));
        put(doc, "kaliYuga", get_kali_yuga_year(e, ms));
        doc.0.end_object();
    }
}

/// An object with the names of `keys`.
fn put_by_name<K: AsRef<str>, V: WriteJson>(doc: &mut Doc, key: &str, keys: &[K], values: &[V]) {
    assert_eq!(keys.len(), values.len());
    doc.object(key);
    for (name, value) in keys.iter().zip(values) {
        doc.value(name.as_ref(), value);
    }
    doc.0.end_object();
}

fn write_constants(doc: &mut Doc) {
    put_by_name(doc, "GRAHA_ABBR", GrahaName::ALL, &GRAHA_ABBR);
    doc.value("ASHTOTTARI_ORDER", &ASHTOTTARI_ORDER);
    put_by_name(
        doc,
        "ASHTOTTARI_YEARS",
        &ASHTOTTARI_ORDER,
        &ASHTOTTARI_YEARS,
    );
    doc.value("YOGINI_ORDER", &YOGINI_ORDER);
    put_by_name(doc, "YOGINI_YEARS", &YOGINI_ORDER, &YOGINI_YEARS);
    put_by_name(doc, "YOGINI_PLANET", &YOGINI_ORDER, &YOGINI_PLANET);
    doc.value("CHARA_RASHI_YEARS", &CHARA_RASHI_YEARS);
    // Sets in the TypeScript, which JSON shows as objects with nothing in them.
    for set in ["VISHAMA_PADA_RASHIS", "SAMA_PADA_RASHIS"] {
        doc.object(set);
        doc.0.end_object();
    }
    doc.value("ALL_SAHAM_NAMES", &ALL_SAHAM_NAMES);

    doc.object("STOCK_MUHURTA_RULES");
    for (id, rule) in STOCK_MUHURTA_RULES {
        doc.object(id);
        doc.text("occasion", rule.occasion);
        doc.text("name", rule.name);
        for (key, indices) in [
            ("auspiciousTithis", rule.auspicious_tithis),
            ("inauspiciousTithis", rule.inauspicious_tithis),
            ("auspiciousNakshatras", rule.auspicious_nakshatras),
            ("auspiciousVaras", rule.auspicious_varas),
            ("inauspiciousVaras", rule.inauspicious_varas),
        ] {
            if let Some(indices) = indices {
                doc.value(key, indices);
            }
        }
        for (key, flag) in [
            ("excludeAdhikaMasa", rule.exclude_adhika_masa),
            ("excludeEclipse", rule.exclude_eclipse),
            ("excludeKharmas", rule.exclude_kharmas),
            ("excludeChaturmas", rule.exclude_chaturmas),
            ("excludeAmavasya", rule.exclude_amavasya),
        ] {
            if let Some(flag) = flag {
                doc.value(key, &flag);
            }
        }
        for (key, list) in [
            ("excludeSolarMonths", rule.exclude_solar_months),
            ("excludeLunarMonths", rule.exclude_lunar_months),
        ] {
            if let Some(list) = list {
                doc.value(key, list);
            }
        }
        for (key, flag) in [
            ("excludePitruPaksha", rule.exclude_pitru_paksha),
            ("excludeCombustion", rule.exclude_combustion),
        ] {
            if let Some(flag) = flag {
                doc.value(key, &flag);
            }
        }
        if let Some(window) = &rule.window {
            doc.object("window");
            for (key, list) in [
                ("nakshatras", window.nakshatras),
                ("tithis", window.tithis),
                ("varas", window.varas),
                ("excludeYogas", window.exclude_yogas),
            ] {
                if let Some(list) = list {
                    doc.value(key, list);
                }
            }
            for (key, flag) in [
                ("excludeVishti", window.exclude_vishti),
                ("excludeFixedKaranas", window.exclude_fixed_karanas),
                ("excludeGandanta", window.exclude_gandanta),
            ] {
                if let Some(flag) = flag {
                    doc.value(key, &flag);
                }
            }
            for (key, number) in [
                ("daylightShare", window.daylight_share),
                ("latestStartHours", window.latest_start_hours),
            ] {
                if let Some(number) = number {
                    doc.value(key, &number);
                }
            }
            doc.0.end_object();
        }
        doc.0.end_object();
    }
    doc.0.end_object();
}

const FORMAT_CASES: [(&str, i32); 10] = [
    ("2025-01-14T01:39:44.172Z", 330),
    ("2025-01-14T01:39:44.172Z", 0),
    ("2025-01-14T01:39:44.172Z", -300),
    ("2025-01-14T01:39:44.172Z", -270),
    ("2025-06-30T23:59:59.999Z", 840),
    ("2025-06-30T23:59:59.999Z", -720),
    ("1912-06-01T00:00:00.000Z", 330),
    ("0999-03-04T12:34:56.789Z", 60),
    ("0099-12-31T23:00:00.000Z", -60),
    ("2088-06-01T00:00:00.000Z", 345),
];

/// `0, step, step + step, …` below 360, added up as the TypeScript does.
fn degrees(step: f64) -> impl Iterator<Item = f64> {
    let next = move |x: &f64| Some(x + step);
    std::iter::successors(Some(0.0), next).take_while(|x| *x < 360.0)
}

fn write_helpers(doc: &mut Doc) {
    doc.object("formatInZone");
    for (iso, offset) in FORMAT_CASES {
        let text = format_in_zone(iso_ms(iso), offset);
        put(doc, &format!("{iso}|{offset}"), text);
    }
    doc.0.end_object();

    doc.object("varaTithiYogas");
    for (vara, tithi) in pairs(7, 30) {
        let yogas = compute_vara_tithi_yogas(vara, tithi);
        put(doc, &format!("{vara}|{tithi}"), yogas);
    }
    doc.0.end_object();

    let sub_lords: Result<Vec<_>, _> = degrees(0.37).map(compute_kp_sub_lord).collect();
    put(doc, "kpSubLord", sub_lords);

    doc.object("panchaka");
    for (i, x) in degrees(1.13).enumerate() {
        // `toFixed(2)`: the sums are nowhere near a half of a hundredth.
        let key = format!("{}.{:02}", i * 113 / 100, i * 113 % 100);
        doc.value(&key, &compute_panchaka(x));
    }
    for vara in 0..7 {
        let of_vara = classify_panchaka(vara).expect("a weekday");
        doc.object(&format!("classify|{vara}"));
        doc.text("type", of_vara.as_str());
        doc.value("isDosha", &is_panchaka_dosha(of_vara));
        doc.0.end_object();
    }
    doc.0.end_object();

    doc.object("dignity");
    for graha in GrahaName::ALL {
        for rashi in 0..12 {
            let dignity = compute_dignity(*graha, rashi);
            put(doc, &format!("{graha}|{rashi}"), dignity);
        }
    }
    doc.0.end_object();

    doc.object("chandraBalam");
    for (janma, transit) in pairs(12, 12) {
        for language in Language::ALL {
            let balam = compute_chandra_balam(janma, transit, *language);
            put(doc, &format!("{janma}|{transit}|{language}"), balam);
        }
    }
    doc.0.end_object();

    doc.object("tarabala");
    for (janma, transit) in pairs(27, 27) {
        for language in Language::ALL {
            let balam = compute_tarabala(janma, transit, *language);
            put(doc, &format!("{janma}|{transit}|{language}"), balam);
        }
    }
    doc.0.end_object();
}

/// All pairs of numbers below the two limits, the second moving first.
fn pairs(a: i32, b: i32) -> impl Iterator<Item = (i32, i32)> {
    (0..a).flat_map(move |i| (0..b).map(move |j| (i, j)))
}

/// The text of a table of eclipses without the digits of its two kinds of fraction.
fn mask_eclipse_floats(json: &str) -> String {
    let mut masked = String::with_capacity(json.len());
    for line in json.split_inclusive('\n') {
        let key = ["\"obscuration\": ", "\"magnitude\": "];
        let key = key.iter().find(|key| line.trim_start().starts_with(*key));
        match key.map(|key| line.find(key).unwrap() + key.len()) {
            Some(end) => {
                masked += &line[..end];
                masked += "<float>";
                masked += if line.ends_with(",\n") { ",\n" } else { "\n" };
            }
            None => masked += line,
        }
    }
    masked
}

/// Writes the four files of a year, and their digests into the document.
fn write_tables(doc: &mut Doc, shared: &Shared, dir: &Path, year: i32) {
    let (e, zones, at) = (&shared.ephemeris, &shared.zones, LOCATIONS[0].geo());
    let place = || "Pune".to_string();
    let stamp = || PINNED_GENERATED_AT.to_string();
    let festivals = BuildFestivalsTableOptions {
        reference_location: place(),
        generated_at: stamp(),
        ..BuildFestivalsTableOptions::new(at, 330, year, year)
    };
    let eclipses = BuildEclipsesTableOptions {
        reference_location: place(),
        generated_at: stamp(),
        ..BuildEclipsesTableOptions::new(at, 330, year, year)
    };
    let moon_phases = BuildMoonPhasesTableOptions {
        reference_location: place(),
        generated_at: stamp(),
        ..BuildMoonPhasesTableOptions::new(330, year, year)
    };
    let vivah = MuhurtaRule::from(&VIVAH_RULE);
    let muhurta = BuildMuhurtaTableOptions {
        reference_location: place(),
        generated_at: stamp(),
        ..BuildMuhurtaTableOptions::new(vivah, at, 330, year, year)
    };
    let festivals = build_festivals_table(e, zones, &festivals, NEVER);
    let eclipses = build_eclipses_table(e, zones, &eclipses, NEVER);
    let moon_phases = build_moon_phases_table(e, zones, &moon_phases);
    let muhurta = build_muhurta_table(e, zones, &muhurta, NEVER);
    for (name, json) in [
        ("festivals", festivals.map(|file| file.to_json())),
        ("eclipses", eclipses.map(|file| file.to_json())),
        ("moonPhases", moon_phases.map(|file| file.to_json())),
        ("muhurta", muhurta.map(|file| file.to_json())),
    ] {
        let json = json.expect("a table that can be built");
        let file = format!("{name}-{year}.json");
        std::fs::write(dir.join(&file), &json).expect("a folder that can be written to");
        let mut digest = Sha256::default();
        if name == "eclipses" {
            digest.update(mask_eclipse_floats(&json).as_bytes());
            doc.text(&format!("{file}|floats-masked"), &digest.hex());
        } else {
            digest.update(json.as_bytes());
            doc.text(&file, &digest.hex());
        }
    }
}

/// What only the stage full has after the charts.
fn full_sections(shared: &Shared, runs: &[(&Location, &Epoch)]) -> String {
    let e = &shared.ephemeris;
    let mut text = ",\"muhurta\":{\"scores\":".to_string();
    text += &object_of(STOCK_MUHURTA_RULES, |doc, (id, rule)| {
        write_scores(doc, shared, id, rule);
    });
    text += ",";
    let ranges = [("vivahPasses", false), ("vivahAll", true)];
    text += &members_of(&ranges, |doc, (key, failures)| {
        write_vivah_days(doc, shared, key, *failures);
    });
    text += "},\"convert\":{\"gregorianToHindu\":";
    text += &object_of(runs, |doc, (l, epoch)| {
        write_conversions(doc, shared, l, epoch, false);
    });
    text += ",\"roundTrip\":";
    text += &object_of(runs, |doc, (l, epoch)| {
        write_conversions(doc, shared, l, epoch, true);
    });
    text += ",\"hinduNewYear\":";
    let two: Vec<_> = { runs.iter() }
        .filter(|(l, _)| [LOCATIONS[0].name, LOCATIONS[2].name].contains(&l.name))
        .collect();
    text += &object_of(&two, |doc, (l, epoch)| {
        write_new_years(doc, shared, l, epoch);
    });
    text += ",\"samvat\":";
    text += &object_of(&EPOCHS, |doc, epoch| write_samvat(doc, e, epoch));
    text += "},\"constants\":";
    text += &object_of(&[()], |doc, ()| write_constants(doc));
    text += ",\"helpers\":";
    text += &object_of(&[()], |doc, ()| write_helpers(doc));

    let variable = |name: &str| std::env::var(name).expect("PARITY_OUT and PARITY_LABEL");
    let dir =
        Path::new(&variable("PARITY_OUT")).join(format!("tables-{}", variable("PARITY_LABEL")));
    std::fs::create_dir_all(&dir).expect("a folder for the tables");
    text += ",\"tables\":";
    text += &object_of(&EPOCHS, |doc, epoch| {
        write_tables(doc, shared, &dir, epoch.year);
    });
    text
}

/// An object whose members the jobs write, a run of them each. All threads use one session, as a
/// program would.
fn object_of<J: Sync>(jobs: &[J], write: impl Fn(&mut Doc, &J) + Sync) -> String {
    format!("{{{}}}", members_of(jobs, write))
}

fn members_of<J: Sync>(jobs: &[J], write: impl Fn(&mut Doc, &J) + Sync) -> String {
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
    parts.join(",")
}

#[derive(Clone, Copy)]
enum Stage {
    Meta,
    G2,
    G3,
    Full,
}

fn main() -> ExitCode {
    let stage = match std::env::var("PARITY_STAGE").unwrap_or_default().as_str() {
        "meta" => Stage::Meta,
        "g2" => Stage::G2,
        "g3" => Stage::G3,
        "full" => Stage::Full,
        other => {
            eprintln!("dump: PARITY_STAGE must be meta, g2, g3 or full, got \"{other}\"");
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
        let shared = &Shared {
            session: Session::new(),
            ephemeris: Ephemeris::new(),
            zones: Zones::system(),
            full: matches!(stage, Stage::Full),
        };
        let epochs: Vec<(&Location, &Epoch)> = LOCATIONS
            .iter()
            .flat_map(|location| EPOCHS.iter().map(move |epoch| (location, epoch)))
            .collect();
        text += ",\"daily\":";
        text += &object_of(&epochs, |doc, (l, e)| write_daily(doc, shared, l, e));
        text += ",\"instant\":";
        text += &object_of(&epochs, |doc, (l, e)| write_instant(doc, shared, l, e));
        if shared.full {
            text += ",\"yearly\":";
            text += &object_of(&epochs, |doc, (l, e)| write_yearly(doc, shared, l, e));
        }
        text += ",\"polar\":";
        text += &object_of(&POLAR_WINDOWS, |doc, (name, start_ms)| {
            write_polar(doc, shared, name, *start_ms);
        });
        if let Stage::G3 | Stage::Full = stage {
            let ephemeris = &shared.ephemeris;
            text += ",\"charts\":";
            text += &object_of(&CHART_EVENTS, |doc, event| {
                doc.object(event.name);
                write_chart(doc, ephemeris, event).expect("a chart that can be cast");
                doc.0.end_object();
            });
            text += ",\"chartPairs\":";
            text += &object_of(&[()], |doc, ()| {
                write_chart_pairs(doc, ephemeris).expect("charts that can be cast");
            });
            text += ",\"matching\":";
            text += &object_of(&[()], |doc, ()| write_matching(doc));
        }
        if shared.full {
            text += &full_sections(shared, &epochs);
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

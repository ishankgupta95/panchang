//! The arguments of one call. The forms are described in `parity/api.src.ts`. What is not understood is a
//! panic, never a default: an option this file does not know would otherwise be dropped in silence.

use std::cell::Cell;
use std::rc::Rc;

use panchang::types::*;

use crate::json::Json;
use crate::{Kept, Replayer};

/// The member of an enum a text stands for.
macro_rules! member {
    ($type:ident, $value:expr) => {{
        let text = crate::args::text($value);
        let found = $type::ALL.iter().find(|m| m.as_str() == text);
        *found.unwrap_or_else(|| panic!("no {} is {text}", stringify!($type)))
    }};
}
pub(crate) use member;

pub fn text(value: &Json) -> &str {
    match value {
        Json::String(text) => text,
        other => panic!("not a text: {other:?}"),
    }
}

pub fn number(value: &Json) -> f64 {
    match value {
        Json::Number(n) => *n,
        other => panic!("not a number: {other:?}"),
    }
}

pub fn whole(value: &Json) -> i32 {
    let n = number(value);
    assert!(n.fract() == 0.0 && n.abs() < 1e9, "not a whole number: {n}");
    n as i32
}

fn flag(value: &Json) -> bool {
    match value {
        Json::Bool(b) => *b,
        other => panic!("not a boolean: {other:?}"),
    }
}

fn list<T>(value: &Json, one: impl Fn(&Json) -> T) -> Vec<T> {
    match value {
        Json::Array(items) => items.iter().map(one).collect(),
        other => panic!("not a list: {other:?}"),
    }
}

/// The keys of an object that are not null.
fn entries(value: &Json) -> impl Iterator<Item = (&str, &Json)> {
    let Json::Object(entries) = value else {
        panic!("not an object: {value:?}")
    };
    let entries = entries.iter().map(|(key, value)| (key.as_str(), value));
    entries.filter(|(_, value)| **value != Json::Null)
}

fn field<'a>(value: &'a Json, key: &str) -> &'a Json {
    let found = value.field(key);
    found.unwrap_or_else(|| panic!("no {key} in {value:?}"))
}

fn unknown(what: &str, key: &str) -> ! {
    panic!("{what} has no {key}")
}

/// `{"$date": "2026-01-14T06:00:00.000Z"}`
fn date(value: &Json) -> JsDate {
    let text = text(field(value, "$date"));
    let part = |from: usize, to: usize| -> i64 { text[from..to].parse().unwrap() };
    let day = JsDate::utc(part(0, 4) as i32, part(5, 7) as i32 - 1, part(8, 10) as i32);
    let seconds = part(11, 13) * 3600 + part(14, 16) * 60 + part(17, 19);
    let date = JsDate::from_ms(day.ms() + seconds * 1000 + part(20, 23));
    assert_eq!(date.to_string(), text);
    date
}

fn location(value: &Json) -> GeoLocation {
    let mut out = GeoLocation::new(f64::NAN, f64::NAN);
    for (key, value) in entries(value) {
        match key {
            "latitude" => out.latitude = number(value),
            "longitude" => out.longitude = number(value),
            "elevation" => out.elevation = Some(number(value)),
            _ => unknown("a location", key),
        }
    }
    out
}

fn zone(value: &Json) -> Timezone {
    match value {
        Json::String(name) => Timezone::from(name.as_str()),
        minutes => Timezone::from(whole(minutes)),
    }
}

fn languages(value: &Json) -> Vec<Language> {
    list(value, |v| member!(Language, v))
}

/// The arguments of one call by position. One that is never read is an error: see [`Args::finish`].
pub struct Args<'r, 'a> {
    pub replay: &'r Replayer<'a>,
    raw: &'a [Json],
    read: Cell<u32>,
}

impl<'r, 'a> Args<'r, 'a> {
    pub fn new(replay: &'r Replayer<'a>, raw: &'a [Json]) -> Args<'r, 'a> {
        Args {
            replay,
            raw,
            read: Cell::new(0),
        }
    }

    pub fn finish(&self) {
        let all = (1 << self.raw.len()) - 1;
        assert_eq!(self.read.get() & all, all, "an argument was never read");
    }

    /// `None` when it was left out.
    pub fn get(&self, i: usize) -> Option<&'a Json> {
        self.read.set(self.read.get() | 1 << i);
        self.raw.get(i).filter(|value| **value != Json::Null)
    }

    pub fn need(&self, i: usize) -> &'a Json {
        self.get(i)
            .unwrap_or_else(|| panic!("argument {i} is missing"))
    }

    /// The object of options at a place, or no entries when it was left out.
    fn options(&self, i: usize) -> impl Iterator<Item = (&'a str, &'a Json)> {
        self.get(i).into_iter().flat_map(entries)
    }

    pub fn date(&self, i: usize) -> JsDate {
        date(self.need(i))
    }

    pub fn int(&self, i: usize) -> i32 {
        whole(self.need(i))
    }

    pub fn float(&self, i: usize) -> f64 {
        number(self.need(i))
    }

    pub fn location(&self, i: usize) -> GeoLocation {
        location(self.need(i))
    }

    pub fn ayanamsa(&self, i: usize) -> AyanamsaType {
        self.get(i)
            .map_or(AyanamsaType::Lahiri, |v| member!(AyanamsaType, v))
    }

    pub fn language(&self, i: usize) -> Language {
        self.get(i).map_or(Language::En, |v| member!(Language, v))
    }

    fn kept(&self, value: &Json) -> Rc<Kept> {
        self.replay.kept(text(field(value, "$result")))
    }

    /// The result of an earlier call.
    pub fn result(&self, i: usize) -> Rc<Kept> {
        self.kept(self.need(i))
    }

    /// The steps into an earlier result, such as `["mahaDashas", 2]`.
    pub fn path(&self, i: usize) -> &'a [Json] {
        match field(self.need(i), "path") {
            Json::Array(steps) => steps,
            other => panic!("not a path: {other:?}"),
        }
    }

    fn longitude_of(&self, value: &'a Json) -> Box<dyn Fn(JsDate) -> f64 + 'a> {
        let (kind, arg) = entries(value).next().unwrap();
        let session = self.replay.session;
        let shift = |date| panchang::ayanamsa(date, AyanamsaType::Lahiri).unwrap();
        match kind {
            "$siderealMoon" => {
                let ayanamsa = member!(AyanamsaType, arg);
                Box::new(move |date| session.sidereal_moon_longitude(date, ayanamsa).unwrap())
            }
            "$tropicalMoon" => {
                let d = number(arg);
                Box::new(move |date| {
                    let moon = session.sidereal_moon_longitude(date, AyanamsaType::Lahiri);
                    moon.unwrap() + shift(date) + d
                })
            }
            "$tropicalSun" => {
                let d = number(arg);
                Box::new(move |date| {
                    let sun = session.sidereal_sun_longitude(date, AyanamsaType::Lahiri);
                    sun.unwrap() + shift(date) + d
                })
            }
            _ => unknown("a longitude", kind),
        }
    }

    pub fn moon(&self, i: usize) -> Box<dyn Fn(JsDate) -> f64 + 'a> {
        self.longitude_of(self.need(i))
    }

    /// The Moon's and the Sun's.
    #[allow(clippy::type_complexity)]
    pub fn longitudes(&self, i: usize) -> Option<[Box<dyn Fn(JsDate) -> f64 + 'a>; 2]> {
        let given = self.get(i)?;
        Some(["tropicalMoon", "tropicalSun"].map(|key| self.longitude_of(field(given, key))))
    }

    /// `{"$name": prefix}`, a function that puts the prefix before its argument.
    pub fn prefix(&self, i: usize) -> Option<&'a str> {
        self.get(i).map(|value| text(field(value, "$name")))
    }

    pub fn birth_options(&self, i: usize) -> BirthChartOptions {
        let mut out = BirthChartOptions::default();
        for (key, value) in self.options(i) {
            match key {
                "ayanamsa" => out.ayanamsa = Some(member!(AyanamsaType, value)),
                "language" => out.language = member!(Language, value),
                "houseSystem" => out.house_system = Some(member!(HouseSystem, value)),
                "nodeType" => out.node_type = member!(NodeType, value),
                _ => unknown("BirthChartOptions", key),
            }
        }
        out
    }

    pub fn instant_options(&self, i: usize) -> InstantPanchangOptions {
        let mut out = InstantPanchangOptions::default();
        for (key, value) in self.options(i) {
            match key {
                "ayanamsa" => out.ayanamsa = member!(AyanamsaType, value),
                "language" => out.language = member!(Language, value),
                "computeEndTimes" => out.compute_end_times = flag(value),
                "masaSystem" => out.masa_system = member!(MasaSystem, value),
                "janmaRashi" => out.janma_rashi = Some(whole(value)),
                "janmaNakshatra" => out.janma_nakshatra = Some(whole(value)),
                "region" => out.region = member!(FestivalRegion, value),
                _ => unknown("InstantPanchangOptions", key),
            }
        }
        out
    }

    pub fn day_options(&self, i: usize) -> PanchangOptions {
        let mut out = PanchangOptions::new(zone(field(self.need(i), "timezone")));
        for (key, value) in self.options(i) {
            match key {
                "timezone" => {}
                "ayanamsa" => out.ayanamsa = member!(AyanamsaType, value),
                "language" => out.language = member!(Language, value),
                "computeEndTimes" => out.compute_end_times = flag(value),
                "masaSystem" => out.masa_system = member!(MasaSystem, value),
                "janmaRashi" => out.janma_rashi = Some(whole(value)),
                "janmaNakshatra" => out.janma_nakshatra = Some(whole(value)),
                "region" => out.region = member!(FestivalRegion, value),
                "sections" => {
                    out.sections = Some(list(value, |v| member!(PanchangSection, v)));
                }
                _ => unknown("PanchangOptions", key),
            }
        }
        out
    }

    /// The options of the functions that take only a time zone.
    pub fn zone_option(&self, i: usize) -> Timezone {
        let [("timezone", value)] = self.options(i).collect::<Vec<_>>()[..] else {
            panic!("more than a time zone")
        };
        zone(value)
    }

    pub fn listing_options(&self, i: usize) -> YearlyListingOptions {
        let mut out = YearlyListingOptions::new(zone(field(self.need(i), "timezone")));
        for (key, value) in self.options(i) {
            match key {
                "timezone" => {}
                "ayanamsa" => out.ayanamsa = member!(AyanamsaType, value),
                "language" => out.language = member!(Language, value),
                "masaSystem" => out.masa_system = member!(MasaSystem, value),
                "region" => out.region = region(value),
                _ => unknown("YearlyListingOptions", key),
            }
        }
        out
    }

    pub fn convert_options(&self, i: usize) -> ConvertOptions {
        let mut out = ConvertOptions::new(zone(field(self.need(i), "timezone")));
        for (key, value) in self.options(i) {
            match key {
                "timezone" => {}
                "ayanamsa" => out.ayanamsa = member!(AyanamsaType, value),
                "language" => out.language = member!(Language, value),
                "masaSystem" => out.masa_system = member!(MasaSystem, value),
                _ => unknown("ConvertOptions", key),
            }
        }
        out
    }

    pub fn score_options(&self, i: usize) -> MuhurtaScoreOptions {
        let mut out = MuhurtaScoreOptions::new(zone(field(self.need(i), "timezone")));
        for (key, value) in self.options(i) {
            match key {
                "timezone" => {}
                "ayanamsa" => out.ayanamsa = member!(AyanamsaType, value),
                "language" => out.language = member!(Language, value),
                "masaSystem" => out.masa_system = member!(MasaSystem, value),
                "includeFailures" => out.include_failures = flag(value),
                _ => unknown("MuhurtaScoreOptions", key),
            }
        }
        out
    }

    /// The value of the only option of a function, when it is given.
    pub fn only_option(&self, i: usize, name: &str) -> Option<&'a Json> {
        let mut found = None;
        for (key, value) in self.options(i) {
            assert_eq!(key, name, "an option that is not known");
            found = Some(value);
        }
        found
    }

    pub fn flag_option(&self, i: usize, name: &str) -> bool {
        self.only_option(i, name).is_some_and(flag)
    }

    /// Whether the years are variable, and the as-of date.
    pub fn narayan_options(&self, i: usize) -> (bool, JsDate) {
        let (mut variable, mut as_of) = (false, None);
        for (key, value) in self.options(i) {
            match (key, value) {
                ("asOfDate", _) => as_of = Some(date(value)),
                ("duration", Json::String(d)) if d == "variable" => variable = true,
                ("duration", Json::String(d)) if d == "fixed" => {}
                _ => unknown("the options of computeNarayanDasha", key),
            }
        }
        (variable, as_of.expect("no as-of date"))
    }

    /// The types, the kept navamsa and the aspects of the nodes.
    pub fn yoga_options(&self, i: usize) -> (Vec<YogaType>, Option<Rc<Kept>>, Option<NodeAspects>) {
        let mut out = (Vec::new(), None, None);
        for (key, value) in self.options(i) {
            match key {
                "types" => out.0 = list(value, |v| member!(YogaType, v)),
                "navamsa" => out.1 = Some(self.kept(value)),
                "nodeAspects" => out.2 = Some(member!(NodeAspects, value)),
                _ => unknown("ComputeYogasOptions", key),
            }
        }
        out
    }

    pub fn natal_moon(&self, i: usize) -> NatalMoon {
        let mut out = NatalMoon {
            rashi: -1,
            nakshatra: -1,
            lagna_rashi: None,
            navamsa_rashi: None,
            nakshatra_pada: None,
        };
        for (key, value) in self.options(i) {
            match key {
                "rashi" => out.rashi = whole(value),
                "nakshatra" => out.nakshatra = whole(value),
                "lagnaRashi" => out.lagna_rashi = Some(whole(value)),
                "navamsaRashi" => out.navamsa_rashi = Some(whole(value)),
                "nakshatraPada" => out.nakshatra_pada = Some(whole(value)),
                _ => unknown("NatalMoon", key),
            }
        }
        out
    }

    pub fn hindu_date(&self, i: usize) -> HinduDateCoords {
        let mut out = HinduDateCoords {
            vikram_samvat: 0,
            masa_index: -1,
            paksha: Paksha::Shukla,
            paksha_tithi: 0,
            adhika_only: false,
        };
        for (key, value) in self.options(i) {
            match key {
                "vikramSamvat" => out.vikram_samvat = whole(value),
                "masaIndex" => out.masa_index = whole(value),
                "paksha" => out.paksha = member!(Paksha, value),
                "pakshaTithi" => out.paksha_tithi = whole(value),
                "adhikaOnly" => out.adhika_only = flag(value),
                _ => unknown("HinduDateCoords", key),
            }
        }
        out
    }

    pub fn rule(&self, i: usize) -> MuhurtaRule {
        rule(self.need(i))
    }

    pub fn region(&self, i: usize) -> FestivalRegion {
        region(self.need(i))
    }

    pub fn festivals_options(&self, i: usize) -> BuildFestivalsTableOptions {
        let given = self.need(i);
        let int = |key| whole(field(given, key));
        let mut out = BuildFestivalsTableOptions::new(
            location(field(given, "location")),
            int("timezoneOffsetMinutes"),
            int("startYear"),
            int("endYear"),
        );
        for (key, value) in entries(given) {
            match key {
                "location" | "timezoneOffsetMinutes" | "startYear" | "endYear" => {}
                "languages" => out.languages = languages(value),
                "ayanamsa" => out.ayanamsa = member!(AyanamsaType, value),
                "masaSystem" => out.masa_system = member!(MasaSystem, value),
                "region" => out.region = member!(FestivalRegion, value),
                "referenceLocation" => out.reference_location = text(value).into(),
                "generatedAt" => out.generated_at = text(value).into(),
                "note" => out.note = Some(text(value).into()),
                _ => unknown("BuildFestivalsTableOptions", key),
            }
        }
        out
    }

    pub fn eclipses_options(&self, i: usize) -> BuildEclipsesTableOptions {
        let given = self.need(i);
        let int = |key| whole(field(given, key));
        let mut out = BuildEclipsesTableOptions::new(
            location(field(given, "location")),
            int("timezoneOffsetMinutes"),
            int("startYear"),
            int("endYear"),
        );
        for (key, value) in entries(given) {
            match key {
                "location" | "timezoneOffsetMinutes" | "startYear" | "endYear" => {}
                "languages" => out.languages = languages(value),
                "visibleOnly" => out.visible_only = flag(value),
                "referenceLocation" => out.reference_location = text(value).into(),
                "generatedAt" => out.generated_at = text(value).into(),
                "note" => out.note = Some(text(value).into()),
                _ => unknown("BuildEclipsesTableOptions", key),
            }
        }
        out
    }

    pub fn phases_options(&self, i: usize) -> BuildMoonPhasesTableOptions {
        let given = self.need(i);
        let int = |key| whole(field(given, key));
        let mut out = BuildMoonPhasesTableOptions::new(
            int("timezoneOffsetMinutes"),
            int("startYear"),
            int("endYear"),
        );
        for (key, value) in entries(given) {
            match key {
                "timezoneOffsetMinutes" | "startYear" | "endYear" => {}
                "languages" => out.languages = languages(value),
                "referenceLocation" => out.reference_location = text(value).into(),
                "generatedAt" => out.generated_at = text(value).into(),
                "note" => out.note = Some(text(value).into()),
                _ => unknown("BuildMoonPhasesTableOptions", key),
            }
        }
        out
    }

    pub fn muhurta_options(&self, i: usize) -> BuildMuhurtaTableOptions {
        let given = self.need(i);
        let int = |key| whole(field(given, key));
        let mut out = BuildMuhurtaTableOptions::new(
            rule(field(given, "rule")),
            location(field(given, "location")),
            int("timezoneOffsetMinutes"),
            int("startYear"),
            int("endYear"),
        );
        for (key, value) in entries(given) {
            match key {
                "rule" | "location" | "timezoneOffsetMinutes" | "startYear" | "endYear" => {}
                "includeFailures" => out.include_failures = flag(value),
                "ayanamsa" => out.ayanamsa = member!(AyanamsaType, value),
                "masaSystem" => out.masa_system = member!(MasaSystem, value),
                "language" => out.language = member!(Language, value),
                "referenceLocation" => out.reference_location = text(value).into(),
                "generatedAt" => out.generated_at = text(value).into(),
                "note" => out.note = Some(text(value).into()),
                _ => unknown("BuildMuhurtaTableOptions", key),
            }
        }
        out
    }
}

/// The three names from before the states had their own are not ported.
fn region(value: &Json) -> FestivalRegion {
    match text(value) {
        "tamil" => FestivalRegion::TamilNadu,
        "bengal" => FestivalRegion::WestBengal,
        "north-india" => FestivalRegion::All,
        _ => member!(FestivalRegion, value),
    }
}

fn rule(value: &Json) -> MuhurtaRule {
    if let Some(occasion) = value.field("$stockRule") {
        return panchang::stock_muhurta_rule(text(occasion)).expect("no such stock rule");
    }
    let mut out = MuhurtaRule::new(text(field(value, "occasion")).to_string());
    let ints = |value| list(value, whole);
    for (key, value) in entries(value) {
        match key {
            "occasion" => {}
            "name" => out.name = Some(text(value).to_string().into()),
            "auspiciousTithis" => out.auspicious_tithis = ints(value),
            "inauspiciousTithis" => out.inauspicious_tithis = ints(value),
            "auspiciousNakshatras" => out.auspicious_nakshatras = ints(value),
            "inauspiciousNakshatras" => out.inauspicious_nakshatras = ints(value),
            "auspiciousVaras" => out.auspicious_varas = ints(value),
            "inauspiciousVaras" => out.inauspicious_varas = ints(value),
            "auspiciousYogas" => out.auspicious_yogas = ints(value),
            "inauspiciousYogas" => out.inauspicious_yogas = ints(value),
            "bhadra" => out.bhadra = Some(member!(BhadraMode, value)),
            "excludeEkadashi" => out.exclude_ekadashi = flag(value),
            "requirePaksha" => out.require_paksha = Some(member!(Paksha, value)),
            "excludeAdhikaMasa" => out.exclude_adhika_masa = flag(value),
            "excludeEclipse" => out.exclude_eclipse = flag(value),
            "excludeGandaMula" => out.exclude_ganda_mula = flag(value),
            "excludePanchaka" => out.exclude_panchaka = flag(value),
            "excludeKharmas" => out.exclude_kharmas = flag(value),
            "excludeChaturmas" => out.exclude_chaturmas = flag(value),
            "excludeAmavasya" => out.exclude_amavasya = flag(value),
            "excludeSolarMonths" => out.exclude_solar_months = ints(value),
            "excludeLunarMonths" => out.exclude_lunar_months = ints(value),
            "excludePitruPaksha" => out.exclude_pitru_paksha = flag(value),
            "excludeCombustion" => out.exclude_combustion = flag(value),
            "window" => out.window = Some(window_rule(value)),
            "varaTithiYogas" => out.vara_tithi_yogas = flag(value),
            _ => unknown("MuhurtaRule", key),
        }
    }
    out
}

fn window_rule(value: &Json) -> MuhurtaWindowRule {
    let mut out = MuhurtaWindowRule::default();
    let ints = |value| list(value, whole);
    for (key, value) in entries(value) {
        match key {
            "nakshatras" => out.nakshatras = Some(ints(value)),
            "tithis" => out.tithis = Some(ints(value)),
            "varas" => out.varas = Some(ints(value)),
            "excludeYogas" => out.exclude_yogas = ints(value),
            "excludeVishti" => out.exclude_vishti = flag(value),
            "excludeFixedKaranas" => out.exclude_fixed_karanas = flag(value),
            "excludeGandanta" => out.exclude_gandanta = flag(value),
            "daylightShare" => out.daylight_share = Some(number(value)),
            "latestStartHours" => out.latest_start_hours = Some(number(value)),
            _ => unknown("MuhurtaWindowRule", key),
        }
    }
    out
}

use std::cell::RefCell;

use super::anandadi_yoga::compute_anandadi_yoga;
use super::bhadra::compute_bhadra_kaal;
use super::chandramasa::{compute_chandra_masa, is_next_masa_adhika, lost_masa_index};
use super::choghadiya::compute_choghadiya;
use super::day_festivals::{compute_day_festivals, DayFestivalInputs};
use super::do_ghati::compute_do_ghati;
use super::dur_muhurta::compute_dur_muhurta;
use super::festivals::{compute_festivals, FestivalComputeContext, MonthOfDay};
use super::ganda_mula::compute_ganda_mula;
use super::gowri::compute_gowri_panchangam;
use super::hora::compute_hora;
use super::inauspicious::{compute_gulika_kalam, compute_rahu_kalam, compute_yamaganda};
use super::karana::{compute_karana_from_longitudes, get_karana_index, get_karana_index_at_time};
use super::masa::compute_masa;
use super::muhurta::{
    brahma_muhurta_for_night, compute_abhijit_muhurta, compute_amrit_kala_windows,
    compute_godhuli_muhurta, compute_madhyahna, compute_nishita_muhurta, compute_pratah_sandhya,
    compute_sayahna_sandhya, compute_vijaya_muhurta,
};
use super::nakshatra::{compute_nakshatra_from_longitude, get_nakshatra_index_at_time};
use super::panchaka::{
    classify_panchaka, compute_panchaka, find_panchaka_onset, is_panchaka_dosha,
};
use super::panchaka_rahita::compute_panchaka_rahita;
use super::rashi::{compute_chandra_rashi, compute_surya_nakshatra};
use super::samvat::compute_samvat;
use super::special_yogas::compute_special_yogas;
use super::tithi::{
    compute_tithi_from_longitudes, get_tithi_index_at_time, get_tithi_index_from_lons,
};
use super::vara::compute_vara;
use super::varjyam::compute_varjyam_windows;
use super::yoga::{compute_yoga_from_longitudes, get_yoga_index, get_yoga_index_at_time};
use crate::astronomy::ayanamsa::compute_ayanamsa;
use crate::astronomy::cache::{LongitudeCache, LongitudeCacheMode};
use crate::astronomy::eclipse::get_eclipse_during_day;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moonrise::{get_moonrise, get_moonset};
use crate::astronomy::new_moon::{bounding_new_moons, NewMoonCache};
use crate::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use crate::i18n::resolver::*;
use crate::jsnum;
use crate::json_writer::json_object;
use crate::jyotish::chandra_balam::compute_chandra_balam;
use crate::jyotish::tarabala::compute_tarabala;
use crate::types::unlocalized::{UnlocalizedBhadraInfo, UnlocalizedInfo, UtcWindow};
use crate::types::*;
use crate::utils::constants::{
    nakshatra_of, rashi_of, KARANA_SEARCH_HOURS, KARANA_SPAN, MAX_DAILY_KARANAS,
    MAX_DAILY_NAKSHATRAS, MAX_DAILY_TITHIS, MAX_DAILY_YOGAS, NAKSHATRA_SEARCH_HOURS,
    NAKSHATRA_SPAN, TITHI_SEARCH_HOURS, TITHI_SPAN, YOGA_SEARCH_HOURS, YOGA_SPAN,
};
use crate::utils::search::{
    find_daily_elements, find_transition_time, DailyElement, DailySearch, ElementAngle,
    STANDARD_PRECISION,
};
use crate::utils::timezone::{
    format_in_zone, get_local_midnight_utc, resolve_utc_offset, utc_to_local_display,
};
use crate::utils::validation::{validate_date, validate_location, Years};
use crate::utils::zones::Zones;

const HOUR_MS: i64 = 3_600_000;
const DAY_MS: i64 = 86_400_000;

type Longitude<'a> = &'a dyn Fn(i64) -> f64;

/// The four angas over time, and the angles that bound them.
///
/// INTERPOLATE_ALWAYS: both entry points run [`LongitudeCache`] in `Interpolated` mode unconditionally,
/// never picking it from `sections` / `compute_end_times`: the modes disagree in the last bits, so the
/// published numbers would otherwise depend on which sections were asked for. The angles here must stay
/// in lockstep with the matching `get_*_index_at_time`, which floors `normalize360(angle) / span`.
struct Angas<'a> {
    get_moon: Longitude<'a>,
    get_sun: Longitude<'a>,
    lang: Language,
}

impl Angas<'_> {
    fn tithi(&self, moon: f64, sun: f64) -> TithiInfo {
        let index = get_tithi_index_from_lons(moon, sun);
        let name = resolve_tithi_name(index, self.lang);
        compute_tithi_from_longitudes(moon, sun, name, resolve_paksha_name(index, self.lang))
    }

    fn nakshatra(&self, moon: f64) -> NakshatraInfo {
        let name = resolve_nakshatra_name(nakshatra_of(moon), self.lang);
        compute_nakshatra_from_longitude(moon, name)
    }

    fn yoga(&self, moon: f64, sun: f64) -> YogaInfo {
        let name = resolve_yoga_name(get_yoga_index(moon, sun), self.lang);
        compute_yoga_from_longitudes(moon, sun, name)
    }

    fn karana(&self, moon: f64, sun: f64) -> KaranaInfo {
        let name = resolve_karana_name(get_karana_index(moon, sun), self.lang);
        compute_karana_from_longitudes(moon, sun, name)
    }

    fn tithi_index_at(&self, ms: i64) -> i32 {
        get_tithi_index_at_time(ms, self.get_moon, self.get_sun)
    }

    fn nakshatra_index_at(&self, ms: i64) -> i32 {
        get_nakshatra_index_at_time(ms, self.get_moon)
    }

    fn yoga_index_at(&self, ms: i64) -> i32 {
        get_yoga_index_at_time(ms, self.get_moon, self.get_sun)
    }

    fn karana_index_at(&self, ms: i64) -> i32 {
        get_karana_index_at_time(ms, self.get_moon, self.get_sun)
    }

    fn moon_less_sun(&self, ms: i64) -> f64 {
        (self.get_moon)(ms) - (self.get_sun)(ms)
    }

    fn sun_and_moon(&self, ms: i64) -> f64 {
        (self.get_sun)(ms) + (self.get_moon)(ms)
    }
}

fn is_polar_rise_set(e: &PanchangError) -> bool {
    matches!(
        e.code(),
        PanchangErrorCode::NoSunrise | PanchangErrorCode::NoSunset
    )
}

/// The last sunrise at or before `ms`, looked for from 26 h earlier; the first one after it when those
/// 26 h have none.
fn sunrise_before(
    ephemeris: &Ephemeris,
    ms: i64,
    location: &GeoLocation,
) -> Result<i64, PanchangError> {
    let from = |ms: i64| compute_sunrise(ephemeris, ms, location, DEFAULT_LIMIT_DAYS);
    let mut sunrise = from(ms - 26 * HOUR_MS)?;
    loop {
        let next = from(sunrise + HOUR_MS)?;
        if next > ms {
            return Ok(sunrise);
        }
        sunrise = next;
    }
}

fn vara_index_at_instant(
    ephemeris: &Ephemeris,
    ms: i64,
    location: &GeoLocation,
    offset_minutes: i32,
    lang: Language,
) -> Result<i32, PanchangError> {
    let civil_day = || JsDate::from_ms(utc_to_local_display(ms, offset_minutes)).utc_day();
    match sunrise_before(ephemeris, ms, location) {
        Ok(sunrise) if sunrise > ms => Ok(civil_day()),
        Ok(sunrise) => {
            let local_sunrise = utc_to_local_display(sunrise, offset_minutes);
            let names = &get_translations(lang).vara_names;
            Ok(compute_vara(local_sunrise, local_sunrise, names).index)
        }
        Err(e) if is_polar_rise_set(&e) => Ok(civil_day()),
        Err(e) => Err(e),
    }
}

/// The TypeScript also takes segments without a start or an end. A day's special yogas are always
/// evaluated over segments that were searched for, which have both.
fn segments_overlap<A, B>(a: &DailyElement<A>, b: &DailyElement<B>) -> bool {
    a.start_ms < b.end_ms && b.start_ms < a.end_ms
}

/// Pairs are evaluated only where the segments overlap; a cross product would fabricate yogas.
fn compute_special_yogas_over_day(
    vara_index: i32,
    tithis: &[DailyElement<TithiInfo>],
    nakshatras: &[DailyElement<NakshatraInfo>],
    surya_nakshatra_index: i32,
    name_resolver: &dyn Fn(SpecialYogaType) -> Text,
) -> Result<Vec<SpecialYogaInfo>, PanchangError> {
    let mut out: Vec<SpecialYogaInfo> = Vec::new();
    for tithi in tithis {
        for nakshatra in nakshatras {
            if !segments_overlap(tithi, nakshatra) {
                continue;
            }
            let found = compute_special_yogas(
                vara_index,
                tithi.element.index,
                nakshatra.element.index,
                surya_nakshatra_index,
                name_resolver,
            )?;
            for yoga in found {
                if !out.iter().any(|seen| seen.r#type == yoga.r#type) {
                    out.push(yoga);
                }
            }
        }
    }
    Ok(out)
}

/// The type is fixed by the vara the Moon ENTERED the span on, hence the onset lookup.
fn build_panchaka_info(
    reference_ms: i64,
    sidereal_moon_now: f64,
    get_moon: Longitude<'_>,
    vara_index_at: impl Fn(i64) -> Result<i32, PanchangError>,
    lang: Language,
) -> Result<PanchakaInfo, PanchangError> {
    if !compute_panchaka(sidereal_moon_now) {
        return Ok(PanchakaInfo::Inactive);
    }
    let Some(onset) = find_panchaka_onset(reference_ms, get_moon)? else {
        return Ok(PanchakaInfo::Inactive);
    };

    let onset_vara = vara_index_at(onset)?;
    let r#type = classify_panchaka(onset_vara)?;
    Ok(PanchakaInfo::Active {
        r#type,
        name: resolve_panchaka_type_name(r#type, lang),
        is_dosha: is_panchaka_dosha(r#type),
        onset_vara,
    })
}

/// The Panchang elements active at a single UTC instant, not over a sunrise-to-sunrise day.
///
/// `None` when the last sunrise at or before the instant, which gives the vara, cannot be settled: none
/// falls in the 26 h before it, or the last one is not followed by another within two days (polar night
/// or polar day).
pub fn get_instant_panchang(
    ephemeris: &Ephemeris,
    ms: i64,
    location: &GeoLocation,
    options: &InstantPanchangOptions,
) -> Result<Option<InstantPanchangResult>, PanchangError> {
    validate_date(ms, Years::Supported)?;
    validate_location(location)?;

    let lang = options.language;

    let cache = LongitudeCache::new(
        ephemeris,
        options.ayanamsa,
        LongitudeCacheMode::Interpolated,
    );
    let get_moon = |ms: i64| cache.get_moon(ms);
    let get_sun = |ms: i64| cache.get_sun(ms);
    let angas = Angas {
        get_moon: &get_moon,
        get_sun: &get_sun,
        lang,
    };

    let sidereal_moon = get_moon(ms);
    let sidereal_sun = get_sun(ms);
    let ayanamsa = compute_ayanamsa(ms, options.ayanamsa)?;

    let mut tithi = angas.tithi(sidereal_moon, sidereal_sun);
    let mut nakshatra = angas.nakshatra(sidereal_moon);
    let mut yoga = angas.yoga(sidereal_moon, sidereal_sun);
    let mut karana = angas.karana(sidereal_moon, sidereal_sun);

    let lmt_offset_minutes = jsnum::round(location.longitude * 4.0) as i32;
    let sunrise = match sunrise_before(ephemeris, ms, location) {
        Ok(sunrise) if sunrise > ms => return Ok(None),
        Ok(sunrise) => sunrise,
        Err(e) if is_polar_rise_set(&e) => return Ok(None),
        Err(e) => return Err(e),
    };
    let local_sunrise = utc_to_local_display(sunrise, lmt_offset_minutes);
    let vara = compute_vara(
        local_sunrise,
        local_sunrise,
        &get_translations(lang).vara_names,
    );
    let get_bounds = |ms: i64| bounding_new_moons(ephemeris, ms);
    let chandramasa = compute_chandra_masa(
        sidereal_sun,
        sidereal_moon,
        &|index, is_adhika| resolve_chandra_masa_name(index, lang, is_adhika),
        options.masa_system,
        ms,
        &get_sun,
        &get_bounds,
    )?;
    let samvat = compute_samvat(ephemeris, ms)?;
    let chandra_rashi = compute_chandra_rashi(sidereal_moon, |i| resolve_masa_name(i, lang));
    let surya_nakshatra =
        compute_surya_nakshatra(sidereal_sun, |i| resolve_nakshatra_name(i, lang));

    if options.compute_end_times {
        let end = |hours: i64,
                   index: i32,
                   index_at: &dyn Fn(i64) -> i32,
                   angle_at: Longitude<'_>,
                   span_deg: f64| {
            let angle = ElementAngle { angle_at, span_deg };
            let until = ms + hours * HOUR_MS;
            find_transition_time(ms, until, index, index_at, STANDARD_PRECISION, Some(&angle))
                .map(|end| Some(JsDate::from_ms(end)))
        };
        let moon_less_sun = |ms: i64| angas.moon_less_sun(ms);
        let sun_and_moon = |ms: i64| angas.sun_and_moon(ms);
        let tithi_at = |ms: i64| angas.tithi_index_at(ms);
        let nakshatra_at = |ms: i64| angas.nakshatra_index_at(ms);
        let yoga_at = |ms: i64| angas.yoga_index_at(ms);
        let karana_at = |ms: i64| angas.karana_index_at(ms);
        tithi.end_time = end(36, tithi.index, &tithi_at, &moon_less_sun, TITHI_SPAN)?;
        nakshatra.end_time = end(
            36,
            nakshatra.index,
            &nakshatra_at,
            &get_moon,
            NAKSHATRA_SPAN,
        )?;
        yoga.end_time = end(36, yoga.index, &yoga_at, &sun_and_moon, YOGA_SPAN)?;
        karana.end_time = end(18, karana.index, &karana_at, &moon_less_sun, KARANA_SPAN)?;
    }

    let nakshatra_index = nakshatra_of(sidereal_moon);
    let special_yogas = compute_special_yogas(
        vara.index,
        tithi.index,
        nakshatra_index,
        surya_nakshatra.index,
        &|r#type| resolve_special_yoga_name(r#type, lang),
    )?;
    let solar_masa_index = rashi_of(sidereal_sun) % 12;
    let festivals = compute_festivals(
        &FestivalComputeContext {
            tithi_index: tithi.index,
            nakshatra_index,
            chandra_masa_index: chandramasa.amanta_index,
            vara_masa_index: Some(if options.region == FestivalRegion::Nepal {
                (solar_masa_index + 1) % 12
            } else {
                chandramasa.index
            }),
            is_adhika: chandramasa.is_adhika,
            lost_masa_index: Some(&|| lost_masa_index(ms, &get_sun, &get_bounds)),
            is_next_masa_adhika: Some(&|| is_next_masa_adhika(ms, &get_sun, &get_bounds)),
            vara_index: vara.index,
            solar_masa_index,
            region: Some(options.region),
            ..FestivalComputeContext::default()
        },
        &|key| resolve_festival_name(key, lang),
        &|index| resolve_masa_name(index, lang),
    )?;

    let chandra_balam = match options.janma_rashi {
        Some(janma) => Some(compute_chandra_balam(janma, chandra_rashi.index, lang)?),
        None => None,
    };
    let tarabala = match options.janma_nakshatra {
        Some(janma) => Some(compute_tarabala(janma, nakshatra_index, lang)?),
        None => None,
    };
    let ganda_mula = compute_ganda_mula(nakshatra_index, lang)?;
    let anandadi_yoga = compute_anandadi_yoga(vara.index, nakshatra_index, lang)?;

    let vara_at = |ms| vara_index_at_instant(ephemeris, ms, location, lmt_offset_minutes, lang);
    let panchaka_info = build_panchaka_info(ms, sidereal_moon, &get_moon, vara_at, lang)?;

    Ok(Some(InstantPanchangResult {
        timestamp: JsDate::from_ms(ms),
        location: *location,
        ayanamsa,
        sun: SunPosition {
            sidereal_longitude: sidereal_sun,
            nakshatra: surya_nakshatra,
        },
        moon: MoonPosition {
            sidereal_longitude: sidereal_moon,
            rashi: chandra_rashi,
        },
        angas: InstantAngas {
            tithi,
            nakshatra,
            yoga,
            karana,
            vara,
        },
        calendar: CalendarLabels {
            chandramasa,
            samvat,
        },
        inauspicious: InstantInauspicious {
            panchaka: compute_panchaka(sidereal_moon),
            panchaka_info,
            ganda_mula,
        },
        special_yogas,
        anandadi_yoga,
        festivals,
        chandra_balam,
        tarabala,
    }))
}

/// The full Hindu Panchang for one local sunrise → next sunrise day.
///
/// `ms` is any instant in the local calendar day wanted; the time is ignored.
///
/// `None` when the Hindu day cannot be formed: the local calendar day holds no sunrise (polar night or
/// polar day, including the day each ends, or a fixed offset far from the location's solar time), or no
/// sunset and next sunrise follow within two days (the last day before polar night or polar day).
pub fn get_daily_panchang(
    ephemeris: &Ephemeris,
    zones: &Zones,
    ms: i64,
    location: &GeoLocation,
    options: &PanchangOptions,
) -> Result<Option<DailyPanchangResult>, PanchangError> {
    let cache = LongitudeCache::new(
        ephemeris,
        options.ayanamsa,
        LongitudeCacheMode::Interpolated,
    );
    match start_day(ephemeris, zones, &cache, ms, location, options)? {
        Some(start) => finish_day(ephemeris, &cache, start, location, options).map(Some),
        None => Ok(None),
    }
}

/// The part of a day the festival walks and the calendar converters read.
#[derive(Clone, Debug, PartialEq)]
pub struct DayLabels {
    pub date: JsDate,
    /// The tithi at sunrise, as `angas.tithis[0]` names and numbers it.
    pub tithi: TithiInfo,
    pub vara: VaraInfo,
    pub chandramasa: ChandraMasaInfo,
    pub samvat: SamvatInfo,
    /// `festivals` of the same call, eclipse first.
    pub festivals: Vec<FestivalInfo>,
}

json_object!(DayLabels {
    "date": date,
    "tithi": tithi,
    "vara": vara,
    "chandramasa": chandramasa,
    "samvat": samvat,
    "festivals": festivals,
});

/// What [`get_daily_panchang`] puts in the fields [`DayLabels`] names, for the same arguments, with the
/// same `None` and the same errors. It runs the same code and returns once the festival list is complete:
/// everything after that point (the day periods, muhurtas, inauspicious windows, anga spans and local
/// strings) is never built, and none of it feeds a label.
pub fn get_daily_labels(
    ephemeris: &Ephemeris,
    zones: &Zones,
    ms: i64,
    location: &GeoLocation,
    options: &PanchangOptions,
) -> Result<Option<DayLabels>, PanchangError> {
    let cache = LongitudeCache::new(
        ephemeris,
        options.ayanamsa,
        LongitudeCacheMode::Interpolated,
    );
    let start = start_day(ephemeris, zones, &cache, ms, location, options)?;
    Ok(start.map(|start| DayLabels {
        date: start.date,
        tithi: start.tithi,
        vara: start.vara,
        chandramasa: start.chandramasa,
        samvat: start.samvat,
        festivals: start.festivals,
    }))
}

/// `computeDay` of the TypeScript up to where it returns the labels: all that the rest of it reads.
struct DayStart {
    date: JsDate,
    offset_minutes: i32,
    local_midnight: i64,
    sunrise: i64,
    sunset: i64,
    next_sunrise: i64,
    sidereal_moon: f64,
    sidereal_sun: f64,
    ayanamsa: f64,
    tithi: TithiInfo,
    nakshatra: NakshatraInfo,
    yoga: YogaInfo,
    karana: KaranaInfo,
    vara: VaraInfo,
    masa: MasaInfo,
    chandramasa: ChandraMasaInfo,
    samvat: SamvatInfo,
    chandra_rashi: RashiInfo,
    surya_nakshatra: NakshatraIndexInfo,
    moonrise: Option<i64>,
    bhadra: Option<UnlocalizedBhadraInfo>,
    ganda_mula: GandaMulaInfo,
    anandadi_yoga: AnandadiYogaInfo,
    festivals: Vec<FestivalInfo>,
    eclipse: Option<EclipseInfo>,
    chandra_balam: Option<ChandraBalamInfo>,
    tarabala: Option<TarabalaInfo>,
}

/// Whether a section is asked for. No list is all of them, an empty one none.
fn wants(options: &PanchangOptions, section: PanchangSection) -> bool {
    match &options.sections {
        Some(sections) => sections.contains(&section),
        None => true,
    }
}

fn start_day(
    ephemeris: &Ephemeris,
    zones: &Zones,
    cache: &LongitudeCache<'_>,
    ms: i64,
    location: &GeoLocation,
    options: &PanchangOptions,
) -> Result<Option<DayStart>, PanchangError> {
    validate_date(ms, Years::Supported)?;
    validate_location(location)?;
    let offset_minutes = resolve_utc_offset(&options.timezone, ms, zones)?;
    let lang = options.language;

    let want_festivals = wants(options, PanchangSection::Festivals);
    let need_bhadra = wants(options, PanchangSection::LunarWindows) || want_festivals;

    let get_moon = |ms: i64| cache.get_moon(ms);
    let get_sun = |ms: i64| cache.get_sun(ms);
    let new_moons = RefCell::new(NewMoonCache::default());
    let get_bounds = |ms: i64| new_moons.borrow_mut().bounding(ephemeris, ms);
    let angas = Angas {
        get_moon: &get_moon,
        get_sun: &get_sun,
        lang,
    };

    let local_midnight = get_local_midnight_utc(ms, offset_minutes);
    let rises_and_sets = || {
        let sunrise = compute_sunrise(ephemeris, local_midnight, location, DEFAULT_LIMIT_DAYS)?;
        if sunrise >= local_midnight + DAY_MS {
            return Ok(None);
        }
        let sunset = compute_sunset(ephemeris, sunrise, location, DEFAULT_LIMIT_DAYS)?;
        let next_sunrise = compute_sunrise(ephemeris, sunset, location, DEFAULT_LIMIT_DAYS)?;
        Ok(Some((sunrise, sunset, next_sunrise)))
    };
    let (sunrise, sunset, next_sunrise) = match rises_and_sets() {
        Ok(Some(instants)) => instants,
        Ok(None) => return Ok(None),
        Err(e) if is_polar_rise_set(&e) => return Ok(None),
        Err(e) => return Err(e),
    };

    let sidereal_moon = get_moon(sunrise);
    let sidereal_sun = get_sun(sunrise);
    let ayanamsa = compute_ayanamsa(sunrise, options.ayanamsa)?;

    let tithi = angas.tithi(sidereal_moon, sidereal_sun);
    let nakshatra = angas.nakshatra(sidereal_moon);
    let yoga = angas.yoga(sidereal_moon, sidereal_sun);
    let karana = angas.karana(sidereal_moon, sidereal_sun);
    let sunrise_local = utc_to_local_display(sunrise, offset_minutes);
    let vara = compute_vara(
        sunrise_local,
        sunrise_local,
        &get_translations(lang).vara_names,
    );
    let masa = compute_masa(sidereal_sun, |index| resolve_masa_name(index, lang));
    let chandra_masa_at = |ms: i64, sun: f64, moon: f64| {
        let name = |index, is_adhika| resolve_chandra_masa_name(index, lang, is_adhika);
        let system = options.masa_system;
        compute_chandra_masa(sun, moon, &name, system, ms, &get_sun, &get_bounds)
    };
    let chandramasa = chandra_masa_at(sunrise, sidereal_sun, sidereal_moon)?;
    let samvat = compute_samvat(ephemeris, sunrise)?;
    let chandra_rashi = compute_chandra_rashi(sidereal_moon, |i| resolve_masa_name(i, lang));
    let surya_nakshatra =
        compute_surya_nakshatra(sidereal_sun, |i| resolve_nakshatra_name(i, lang));
    let moonrise_search = if wants(options, PanchangSection::MoonTimes) || want_festivals {
        get_moonrise(ephemeris, local_midnight, location, DEFAULT_LIMIT_DAYS)?
    } else {
        None
    };
    let moonrise = moonrise_search.filter(|&ms| ms < local_midnight + DAY_MS);

    let bhadra = if need_bhadra {
        let name = |location| resolve_bhadra_location_name(location, lang);
        compute_bhadra_kaal(sunrise, next_sunrise, &get_moon, &get_sun, &name)
    } else {
        None
    };

    let ganda_mula = compute_ganda_mula(nakshatra.index, lang)?;

    let anandadi_yoga = compute_anandadi_yoga(vara.index, nakshatra.index, lang)?;

    let mut festivals = if want_festivals {
        compute_day_festivals(
            ephemeris,
            &DayFestivalInputs {
                sunrise,
                sunset,
                next_sunrise,
                location,
                offset_minutes,
                tithi_index_at_sunrise: tithi.index,
                sidereal_moon_at_sunrise: sidereal_moon,
                sidereal_sun_at_sunrise: sidereal_sun,
                vara_index: vara.index,
                chandramasa: &chandramasa,
                next_day_masa: &|| {
                    let sun = get_sun(next_sunrise);
                    let next = chandra_masa_at(next_sunrise, sun, get_moon(next_sunrise))?;
                    Ok(MonthOfDay {
                        index: next.amanta_index,
                        is_adhika: next.is_adhika,
                    })
                },
                lost_masa_index: &|| lost_masa_index(sunrise, &get_sun, &get_bounds),
                is_next_masa_adhika: &|| is_next_masa_adhika(sunrise, &get_sun, &get_bounds),
                lang,
                region: options.region,
                moonrise: moonrise_search,
                bhadra: bhadra.as_ref().map(|b| UtcWindow {
                    start: b.start,
                    end: b.end,
                }),
                get_moon: &get_moon,
                get_sun: &get_sun,
            },
        )?
    } else {
        Vec::new()
    };

    let eclipse = if wants(options, PanchangSection::Eclipse) {
        let longitudes = SyzygyLongitudes {
            tropical_moon: &|date| cache.get_tropical_moon(date.ms()),
            tropical_sun: &|date| cache.get_tropical_sun(date.ms()),
        };
        let longitudes = Some(longitudes);
        get_eclipse_during_day(ephemeris, sunrise, next_sunrise, location, lang, longitudes)?
    } else {
        None
    };
    if let Some(eclipse) = &eclipse {
        let key = match eclipse.kind {
            EclipseKind::Solar => "surya_grahan",
            EclipseKind::Lunar => "chandra_grahan",
        };
        let entry = FestivalInfo {
            key: key.into(),
            name: resolve_festival_name(key, lang),
            r#type: FestivalType::Eclipse,
            description: Some(eclipse.description.clone()),
        };
        festivals.insert(0, entry);
    }
    // Before the labels exit, so both paths reject a stray bad `janma_rashi` alike.
    let chandra_balam = match options.janma_rashi {
        Some(janma) => Some(compute_chandra_balam(janma, chandra_rashi.index, lang)?),
        None => None,
    };
    let tarabala = match options.janma_nakshatra {
        Some(janma) => Some(compute_tarabala(janma, nakshatra_of(sidereal_moon), lang)?),
        None => None,
    };
    Ok(Some(DayStart {
        date: JsDate::from_ms(ms),
        offset_minutes,
        local_midnight,
        sunrise,
        sunset,
        next_sunrise,
        sidereal_moon,
        sidereal_sun,
        ayanamsa,
        tithi,
        nakshatra,
        yoga,
        karana,
        vara,
        masa,
        chandramasa,
        samvat,
        chandra_rashi,
        surya_nakshatra,
        moonrise,
        bhadra,
        ganda_mula,
        anandadi_yoga,
        festivals,
        eclipse,
        chandra_balam,
        tarabala,
    }))
}

/// When an anga of a day starts and ends. Both are `None` when the end times were not asked for.
struct AngaTimes {
    start_time: Option<JsDate>,
    end_time: Option<JsDate>,
    is_active_at_sunrise: bool,
    start_time_local: Option<String>,
    end_time_local: Option<String>,
}

/// Each of a day's anga with its times, as `into` puts them together. Without `found` there is only the
/// one at sunrise, with no times.
fn daily_angas<T: Clone, D>(
    at_sunrise: T,
    found: Option<Vec<DailyElement<T>>>,
    local: &dyn Fn(i64) -> Result<String, PanchangError>,
    into: impl Fn(T, AngaTimes) -> D,
) -> Result<Vec<D>, PanchangError> {
    let Some(found) = found else {
        let no_times = AngaTimes {
            start_time: None,
            end_time: None,
            is_active_at_sunrise: true,
            start_time_local: None,
            end_time_local: None,
        };
        return Ok(vec![into(at_sunrise, no_times)]);
    };
    found
        .into_iter()
        .map(|e| {
            let times = AngaTimes {
                start_time: Some(JsDate::from_ms(e.start_ms)),
                end_time: Some(JsDate::from_ms(e.end_ms)),
                is_active_at_sunrise: e.is_active_at_sunrise,
                start_time_local: Some(local(e.start_ms)?),
                end_time_local: Some(local(e.end_ms)?),
            };
            Ok(into(e.element, times))
        })
        .collect()
}

/// Slots with their local times, a day's and a night's.
fn localize_slots<S, T>(
    info: UnlocalizedInfo<S>,
    into: impl Fn(S) -> Result<T, PanchangError>,
) -> Result<(Vec<T>, Vec<T>), PanchangError> {
    let day = info.day.into_iter().map(&into).collect::<Result<_, _>>()?;
    let night = info
        .night
        .into_iter()
        .map(&into)
        .collect::<Result<_, _>>()?;
    Ok((day, night))
}

fn finish_day(
    ephemeris: &Ephemeris,
    cache: &LongitudeCache<'_>,
    start: DayStart,
    location: &GeoLocation,
    options: &PanchangOptions,
) -> Result<DailyPanchangResult, PanchangError> {
    let DayStart {
        offset_minutes,
        local_midnight,
        sunrise,
        sunset,
        next_sunrise,
        sidereal_moon,
        sidereal_sun,
        vara,
        moonrise,
        surya_nakshatra,
        ..
    } = start;
    let lang = options.language;
    let t = get_translations(lang);
    let want_lunar_windows = wants(options, PanchangSection::LunarWindows);

    let get_moon = |ms: i64| cache.get_moon(ms);
    let get_sun = |ms: i64| cache.get_sun(ms);
    let angas = Angas {
        get_moon: &get_moon,
        get_sun: &get_sun,
        lang,
    };

    let brahma = brahma_muhurta_for_night(sunrise, next_sunrise - sunset);
    let quality_name = |quality| resolve_quality_name(quality, lang);
    let choghadiya = compute_choghadiya(
        sunrise,
        sunset,
        next_sunrise,
        vara.index,
        &|index| t.choghadiya_names[index as usize].into(),
        &quality_name,
    );
    let hora = compute_hora(sunrise, sunset, next_sunrise, vara.index, &|index| {
        t.graha_names[index as usize].into()
    });
    let gowri = compute_gowri_panchangam(
        sunrise,
        sunset,
        next_sunrise,
        vara.index,
        &|index| t.gowri_names[index as usize].into(),
        &quality_name,
    )?;
    let moonset = if wants(options, PanchangSection::MoonTimes) {
        let from = moonrise.unwrap_or(local_midnight);
        get_moonset(ephemeris, from, location, DEFAULT_LIMIT_DAYS)?
            .filter(|&ms| moonrise.is_some() || ms < local_midnight + DAY_MS)
    } else {
        None
    };
    let vara_at = |ms| vara_index_at_instant(ephemeris, ms, location, offset_minutes, lang);
    let panchaka_info = build_panchaka_info(sunrise, sidereal_moon, &get_moon, vara_at, lang)?;
    let panchaka_rahita = if want_lunar_windows {
        compute_panchaka_rahita(sunrise, next_sunrise, &get_moon)?
    } else {
        Vec::new()
    };
    let do_ghati = compute_do_ghati(
        sunrise,
        sunset,
        next_sunrise,
        &|index| t.do_ghati_names[index as usize].into(),
        &quality_name,
    )?;

    let dur_muhurta = compute_dur_muhurta(sunrise, sunset, next_sunrise, vara.index);

    let varjyam = if want_lunar_windows {
        compute_varjyam_windows(sunrise, next_sunrise, &get_moon)?
    } else {
        Vec::new()
    };

    let search = |search_window_hours: f64, max_per_day: usize| DailySearch {
        sunrise_ms: sunrise,
        next_sunrise_ms: next_sunrise,
        search_window_hours,
        precision: STANDARD_PRECISION,
        max_per_day,
    };
    let moon_less_sun = |ms: i64| angas.moon_less_sun(ms);
    let sun_and_moon = |ms: i64| angas.sun_and_moon(ms);
    let angle = |angle_at, span_deg| ElementAngle { angle_at, span_deg };
    let yoga_tithis = find_daily_elements(
        &search(TITHI_SEARCH_HOURS, MAX_DAILY_TITHIS),
        start.tithi.clone(),
        |tithi| tithi.index,
        &|ms| angas.tithi_index_at(ms),
        |ms| angas.tithi(get_moon(ms), get_sun(ms)),
        Some(&angle(&moon_less_sun, TITHI_SPAN)),
    )?;
    let yoga_nakshatras = find_daily_elements(
        &search(NAKSHATRA_SEARCH_HOURS, MAX_DAILY_NAKSHATRAS),
        start.nakshatra.clone(),
        |nakshatra| nakshatra.index,
        &|ms| angas.nakshatra_index_at(ms),
        |ms| angas.nakshatra(get_moon(ms)),
        Some(&angle(&get_moon, NAKSHATRA_SPAN)),
    )?;
    let special_yogas = compute_special_yogas_over_day(
        vara.index,
        &yoga_tithis,
        &yoga_nakshatras,
        surya_nakshatra.index,
        &|r#type| resolve_special_yoga_name(r#type, lang),
    )?;
    let (tithis, nakshatras, yogas, karanas) = if options.compute_end_times {
        let yogas = find_daily_elements(
            &search(YOGA_SEARCH_HOURS, MAX_DAILY_YOGAS),
            start.yoga.clone(),
            |yoga| yoga.index,
            &|ms| angas.yoga_index_at(ms),
            |ms| angas.yoga(get_moon(ms), get_sun(ms)),
            Some(&angle(&sun_and_moon, YOGA_SPAN)),
        )?;
        let karanas = find_daily_elements(
            &search(KARANA_SEARCH_HOURS, MAX_DAILY_KARANAS),
            start.karana.clone(),
            |karana| karana.index,
            &|ms| angas.karana_index_at(ms),
            |ms| angas.karana(get_moon(ms), get_sun(ms)),
            Some(&angle(&moon_less_sun, KARANA_SPAN)),
        )?;
        (
            Some(yoga_tithis),
            Some(yoga_nakshatras),
            Some(yogas),
            Some(karanas),
        )
    } else {
        (None, None, None, None)
    };

    let rahu_kalam = compute_rahu_kalam(sunrise, sunset, vara.index)?;
    let gulika_kalam = compute_gulika_kalam(sunrise, sunset, vara.index)?;
    let yamaganda = compute_yamaganda(sunrise, sunset, vara.index)?;
    let abhijit = compute_abhijit_muhurta(sunrise, sunset, Some(vara.index))?;
    let vijaya = compute_vijaya_muhurta(sunrise, sunset)?;
    let godhuli = compute_godhuli_muhurta(sunset)?;
    let nishita = compute_nishita_muhurta(sunset, next_sunrise)?;
    let amrit_kala = compute_amrit_kala_windows(sunrise, next_sunrise, &get_moon)?;
    let madhyahna = compute_madhyahna(sunrise, sunset)?;
    let pratah_sandhya = compute_pratah_sandhya(sunrise, sunset, next_sunrise)?;
    let sayahna_sandhya = compute_sayahna_sandhya(sunset, next_sunrise)?;

    let local_ms = |ms: i64| format_in_zone(ms, offset_minutes);
    let local = |d: JsDate| local_ms(d.ms());
    let local_or_null = |d: Option<JsDate>| d.map(local).transpose();
    let with_local = |w: UtcWindow| {
        Ok(TimePeriod {
            start_local: local(w.start)?,
            end_local: local(w.end)?,
            start: w.start,
            end: w.end,
        })
    };
    let all_with_local = |windows: Vec<UtcWindow>| {
        let localized = windows.into_iter().map(with_local);
        localized.collect::<Result<Vec<_>, PanchangError>>()
    };

    let day_minutes = jsnum::round((sunset - sunrise) as f64 / 60_000.0);
    let night_minutes = jsnum::round((next_sunrise - sunset) as f64 / 60_000.0);
    let moonrise = moonrise.map(JsDate::from_ms);
    let moonset = moonset.map(JsDate::from_ms);

    let angas = DailyAngas {
        tithis: daily_angas(start.tithi, tithis, &local_ms, |tithi, times| {
            DailyTithiInfo {
                index: tithi.index,
                name: tithi.name,
                paksha: tithi.paksha,
                number: tithi.number,
                completion_percentage: tithi.completion_percentage,
                end_time: times.end_time,
                start_time: times.start_time,
                is_active_at_sunrise: times.is_active_at_sunrise,
                start_time_local: times.start_time_local,
                end_time_local: times.end_time_local,
            }
        })?,
        nakshatras: daily_angas(
            start.nakshatra,
            nakshatras,
            &local_ms,
            |nakshatra, times| DailyNakshatraInfo {
                index: nakshatra.index,
                name: nakshatra.name,
                pada: nakshatra.pada,
                degrees_in_nakshatra: nakshatra.degrees_in_nakshatra,
                completion_percentage: nakshatra.completion_percentage,
                end_time: times.end_time,
                start_time: times.start_time,
                is_active_at_sunrise: times.is_active_at_sunrise,
                start_time_local: times.start_time_local,
                end_time_local: times.end_time_local,
            },
        )?,
        yogas: daily_angas(start.yoga, yogas, &local_ms, |yoga, times| DailyYogaInfo {
            index: yoga.index,
            name: yoga.name,
            completion_percentage: yoga.completion_percentage,
            end_time: times.end_time,
            start_time: times.start_time,
            is_active_at_sunrise: times.is_active_at_sunrise,
            start_time_local: times.start_time_local,
            end_time_local: times.end_time_local,
        })?,
        karanas: daily_angas(start.karana, karanas, &local_ms, |karana, times| {
            DailyKaranaInfo {
                index: karana.index,
                name: karana.name,
                r#type: karana.r#type,
                completion_percentage: karana.completion_percentage,
                end_time: times.end_time,
                start_time: times.start_time,
                is_active_at_sunrise: times.is_active_at_sunrise,
                start_time_local: times.start_time_local,
                end_time_local: times.end_time_local,
            }
        })?,
        vara,
    };

    let (do_ghati_day, do_ghati_night) = localize_slots(do_ghati, |s| {
        Ok(DoGhatiSlot {
            start_local: local(s.start)?,
            end_local: local(s.end)?,
            start: s.start,
            end: s.end,
            index: s.index,
            name: s.name,
            quality: s.quality,
            quality_name: s.quality_name,
        })
    })?;
    let (choghadiya_day, choghadiya_night) = localize_slots(choghadiya, |s| {
        Ok(ChoghadiyaSlot {
            start_local: local(s.start)?,
            end_local: local(s.end)?,
            start: s.start,
            end: s.end,
            index: s.index,
            name: s.name,
            quality: s.quality,
            quality_name: s.quality_name,
        })
    })?;
    let (hora_day, hora_night) = localize_slots(hora, |s| {
        Ok(HoraSlot {
            start_local: local(s.start)?,
            end_local: local(s.end)?,
            start: s.start,
            end: s.end,
            planet_index: s.planet_index,
            planet: s.planet,
        })
    })?;
    let (gowri_day, gowri_night) = localize_slots(gowri, |s| {
        Ok(GowriSlot {
            start_local: local(s.start)?,
            end_local: local(s.end)?,
            start: s.start,
            end: s.end,
            index: s.index,
            name: s.name,
            quality: s.quality,
            quality_name: s.quality_name,
        })
    })?;

    let bhadra = match start.bhadra {
        Some(b) => Some(BhadraInfo {
            start_local: local(b.start)?,
            end_local: local(b.end)?,
            start: b.start,
            end: b.end,
            location: b.location,
            location_name: b.location_name,
            vasa: b
                .vasa
                .into_iter()
                .map(|s| {
                    Ok(BhadraVasaSegment {
                        start_local: local(s.start)?,
                        end_local: local(s.end)?,
                        start: s.start,
                        end: s.end,
                        location: s.location,
                        location_name: s.location_name,
                    })
                })
                .collect::<Result<_, PanchangError>>()?,
            is_active: b.is_active,
        }),
        None => None,
    };

    let eclipse = match start.eclipse {
        Some(e) => Some(DailyEclipseInfo {
            start_local: local(e.start)?,
            peak_local: local(e.peak)?,
            end_local: local(e.end)?,
            sutak_start_local: local_or_null(e.sutak_start)?,
            sutak_end_local: local_or_null(e.sutak_end)?,
            kind: e.kind,
            subtype: e.subtype,
            start: e.start,
            peak: e.peak,
            end: e.end,
            visible_from_location: e.visible_from_location,
            obscuration: e.obscuration,
            magnitude: e.magnitude,
            sutak_start: e.sutak_start,
            sutak_end: e.sutak_end,
            description: e.description,
        }),
        None => None,
    };

    Ok(DailyPanchangResult {
        date: start.date,
        location: *location,
        timezone: ResolvedTimezone {
            offset_minutes,
            zone: match &options.timezone {
                Timezone::Offset(_) => None,
                Timezone::Name(name) => Some(name.clone()),
            },
        },
        ayanamsa: start.ayanamsa,
        sun: DailySun {
            rise: JsDate::from_ms(sunrise),
            set: JsDate::from_ms(sunset),
            next_rise: JsDate::from_ms(next_sunrise),
            rise_local: local_ms(sunrise)?,
            set_local: local_ms(sunset)?,
            next_rise_local: local_ms(next_sunrise)?,
            day_duration_minutes: day_minutes,
            night_duration_minutes: night_minutes,
            dinamana_minutes: day_minutes,
            ratrimana_minutes: night_minutes,
            sidereal_longitude: sidereal_sun,
            nakshatra: surya_nakshatra,
        },
        moon: DailyMoon {
            rise: moonrise,
            set: moonset,
            rise_local: local_or_null(moonrise)?,
            set_local: local_or_null(moonset)?,
            sidereal_longitude: sidereal_moon,
            rashi: start.chandra_rashi,
        },
        angas,
        calendar: DailyCalendarLabels {
            masa: start.masa,
            chandramasa: start.chandramasa,
            samvat: start.samvat,
        },
        muhurtas: MuhurtaWindows {
            abhijit: abhijit.map(with_local).transpose()?,
            brahma: with_local(brahma)?,
            vijaya: with_local(vijaya)?,
            godhuli: with_local(godhuli)?,
            nishita: with_local(nishita)?,
            amrit_kala: all_with_local(amrit_kala)?,
            madhyahna: with_local(madhyahna)?,
            pratah_sandhya: with_local(pratah_sandhya)?,
            sayahna_sandhya: with_local(sayahna_sandhya)?,
            do_ghati: DoGhatiInfo {
                day: do_ghati_day,
                night: do_ghati_night,
            },
        },
        inauspicious: InauspiciousWindows {
            rahu_kalam: with_local(rahu_kalam)?,
            gulika_kalam: with_local(gulika_kalam)?,
            yamaganda: with_local(yamaganda)?,
            dur_muhurta: dur_muhurta
                .into_iter()
                .map(|w| {
                    Ok(DurMuhurtaPeriod {
                        start_local: local(w.start)?,
                        end_local: local(w.end)?,
                        start: w.start,
                        end: w.end,
                        segment: w.segment,
                    })
                })
                .collect::<Result<_, PanchangError>>()?,
            varjyam: all_with_local(varjyam)?,
            bhadra,
            ganda_mula: start.ganda_mula,
            panchaka: compute_panchaka(sidereal_moon),
            panchaka_info,
            panchaka_rahita: all_with_local(panchaka_rahita)?,
        },
        periods: DayPeriods {
            choghadiya: ChoghadiyaInfo {
                day: choghadiya_day,
                night: choghadiya_night,
            },
            hora: HoraInfo {
                day: hora_day,
                night: hora_night,
            },
            gowri: GowriInfo {
                day: gowri_day,
                night: gowri_night,
            },
        },
        special_yogas,
        anandadi_yoga: start.anandadi_yoga,
        festivals: start.festivals,
        eclipse,
        chandra_balam: start.chandra_balam,
        tarabala: start.tarabala,
    })
}

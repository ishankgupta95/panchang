use std::collections::BTreeMap;

use super::charts::{house_from, placed, rashi_chart_from_basis};
use super::doshas::rashi_lord_name;
use super::lagna::compute_lagna;
use super::natal_basis::compute_natal_basis;
use super::sahams_tables::{SahamFormula, SahamOperand, SAHAM_FORMULAS};
use super::shadbala::shadbala_for_chart;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::horizon::is_sun_above_horizon;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::i18n::resolver::resolve_masa_name;
use crate::jsnum;
use crate::types::{
    AyanamsaType, BirthChart, BirthChartOptions, GeoLocation, GrahaName, JsDate, Language,
    MunthaInfo, PanchangError, PanchangErrorCode, SahamName, SahamPosition, ShadbalaResult,
    VarshaphalaChart,
};
use crate::utils::angle::normalize360;
use crate::utils::validation::{validate_date, validate_location, Years};

const DAY_MS: f64 = 86_400_000.0;

const SIDEREAL_YEAR_DAYS: f64 = 365.25636;

const SUN_DEG_PER_DAY: f64 = 360.0 / SIDEREAL_YEAR_DAYS;

/// Varshaphala (Tajik annual horoscope) for one solar-return year: varsha lagna,
/// Muntha, year lord and the 27 Sahams of Neelakantha's *Tajika Neelakanthi*.
///
/// `year_age` is the 1-indexed solar-return year, and `location` the one for the varsha cusps, natal by
/// classical convention. `INVALID_DATE` for a solar return after 2100, and `NO_SUNRISE` or `NO_SUNSET` where
/// the Sun does not rise or set.
pub fn compute_varshaphala(
    ephemeris: &Ephemeris,
    natal_birth: i64,
    year_age: i32,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<VarshaphalaChart, PanchangError> {
    validate_date(natal_birth, Years::Supported)?;
    validate_location(location)?;
    if year_age < 1 {
        return Err(PanchangError::new(
            format!(
                "Varshaphala yearAge must be a positive integer (1 = first solar return); got {year_age}"
            ),
            PanchangErrorCode::InvalidInput,
        ));
    }

    let ayanamsa_type = options.ayanamsa.unwrap_or(AyanamsaType::Lahiri);
    let lang = options.language;

    let natal_sun = get_sidereal_sun_longitude(ephemeris, natal_birth, ayanamsa_type)?;
    let solar_return_instant =
        find_solar_return(ephemeris, natal_birth, year_age, natal_sun, ayanamsa_type)?;

    let basis = compute_natal_basis(ephemeris, solar_return_instant, location, options)?;
    let varsha_chart = rashi_chart_from_basis(ephemeris, &basis, options)?;
    let is_day = is_day_birth(ephemeris, solar_return_instant, location);

    let natal_lagna = compute_lagna(ephemeris, natal_birth, location, ayanamsa_type, lang)?;
    let varsha_lagna_rashi = varsha_chart.lagna.rashi.index;
    let muntha = build_muntha(natal_lagna.rashi.index, year_age, varsha_lagna_rashi)?;
    let shadbala = shadbala_for_chart(ephemeris, &varsha_chart, &basis)?;
    let year_lord = pick_year_lord(&varsha_chart, muntha.lord, is_day, &shadbala)?;

    let sahams = compute_sahams(&varsha_chart, is_day, lang)?;

    Ok(VarshaphalaChart {
        solar_return_instant: JsDate::from_ms(solar_return_instant),
        varsha_lagna: varsha_chart.lagna,
        muntha,
        year_lord,
        sahams,
        is_day_birth: is_day,
        planets: varsha_chart.planets,
        bhava: varsha_chart.bhava,
    })
}

/// The instant a running total in milliseconds stands for: a `Date` cuts off the fraction, which the total
/// keeps. `INVALID_DATE` past the range of JavaScript's `Date`.
pub(super) fn instant(t: f64) -> Result<i64, PanchangError> {
    jsnum::time_clip(t).ok_or_else(|| {
        PanchangError::new("Invalid Date: Invalid Date", PanchangErrorCode::InvalidDate)
    })
}

/// Also used by `tithi_pravesha`.
pub(super) fn find_solar_return(
    ephemeris: &Ephemeris,
    natal_birth: i64,
    year_age: i32,
    natal_sun: f64,
    ayanamsa_type: AyanamsaType,
) -> Result<i64, PanchangError> {
    let mut t = natal_birth as f64 + f64::from(year_age) * SIDEREAL_YEAR_DAYS * DAY_MS;

    const TOL_DEG: f64 = 0.0001;
    for _ in 0..25 {
        let lon = get_sidereal_sun_longitude(ephemeris, instant(t)?, ayanamsa_type)?;
        let delta = (lon - natal_sun + 540.0) % 360.0 - 180.0;
        if delta.abs() < TOL_DEG {
            break;
        }
        t -= (delta / SUN_DEG_PER_DAY) * DAY_MS;
    }

    instant(jsnum::round(t))
}

/// Apparent *centre*, deliberately not the refracted upper limb used by `compute_sunrise` and
/// `compute_sunset`.
fn is_day_birth(ephemeris: &Ephemeris, ms: i64, location: &GeoLocation) -> bool {
    is_sun_above_horizon(ephemeris, ms, location)
}

fn build_muntha(
    natal_lagna_rashi: i32,
    year_age: i32,
    varsha_lagna_rashi: i32,
) -> Result<MunthaInfo, PanchangError> {
    let muntha_rashi = (natal_lagna_rashi + year_age % 12) % 12;
    Ok(MunthaInfo {
        rashi: muntha_rashi,
        lord: rashi_lord_name(muntha_rashi)?,
        house: house_from(varsha_lagna_rashi, muntha_rashi),
    })
}

/// Triraashi Pati: element index `rashi % 4` = fire, earth, air, water (B.V. Raman, *Annual Horoscope*
/// Ch. 2). `rashi` is in 0..12.
pub(super) fn triraashi_pati(rashi: i32, is_day: bool) -> GrahaName {
    use GrahaName::{Jupiter, Mars, Mercury, Moon, Saturn, Sun, Venus};
    let lords = if is_day {
        [Sun, Venus, Saturn, Venus]
    } else {
        [Jupiter, Moon, Mercury, Mars]
    };
    lords[(rashi % 4) as usize]
}

/// The strongest of the four candidates. On equal strength the earlier one stands.
fn pick_year_lord(
    varsha_chart: &BirthChart,
    muntha_lord: GrahaName,
    is_day: bool,
    shadbala: &ShadbalaResult,
) -> Result<GrahaName, PanchangError> {
    let lagna_rashi = varsha_chart.lagna.rashi.index;
    let lagna_lord = rashi_lord_name(lagna_rashi)?;

    let sun_rashi_lord = rashi_lord_name(placed(varsha_chart, GrahaName::Sun)?.rashi.index)?;

    let triraashi = triraashi_pati(lagna_rashi, is_day);

    let mut best = lagna_lord;
    for candidate in [muntha_lord, sun_rashi_lord, triraashi] {
        if shadbala[&candidate].total > shadbala[&best].total {
            best = candidate;
        }
    }
    Ok(best)
}

fn resolve_operand(
    op: SahamOperand,
    varsha_chart: &BirthChart,
    punya: Option<f64>,
) -> Result<f64, PanchangError> {
    let longitude_of = |graha| Ok(placed(varsha_chart, graha)?.longitude);
    let lagna_rashi = varsha_chart.lagna.rashi.index;
    match op {
        SahamOperand::Sun => longitude_of(GrahaName::Sun),
        SahamOperand::Moon => longitude_of(GrahaName::Moon),
        SahamOperand::Mars => longitude_of(GrahaName::Mars),
        SahamOperand::Mercury => longitude_of(GrahaName::Mercury),
        SahamOperand::Jupiter => longitude_of(GrahaName::Jupiter),
        SahamOperand::Venus => longitude_of(GrahaName::Venus),
        SahamOperand::Saturn => longitude_of(GrahaName::Saturn),
        SahamOperand::Asc => Ok(varsha_chart.lagna.sidereal_longitude),
        SahamOperand::AscLord => longitude_of(rashi_lord_name(lagna_rashi)?),
        SahamOperand::House11Cusp => Ok(f64::from((lagna_rashi + 10) % 12 * 30)),
        SahamOperand::Punya => punya.ok_or_else(|| {
            PanchangError::new(
                "Saham operand Punya referenced before Punya was computed",
                PanchangErrorCode::SahamDependencyError,
            )
        }),
    }
}

/// Tajika completion rule (*Tajika Neelakanthi*): after `X − Y + Z`, add one rashi if Z is not met
/// walking the zodiac from Y toward X. The check uses the *effective* X/Y, after any night swap.
pub(super) fn evaluate_saham(
    formula: &SahamFormula,
    is_day: bool,
    varsha_chart: &BirthChart,
    punya: Option<f64>,
) -> Result<f64, PanchangError> {
    let (x_op, y_op) = if formula.swap && !is_day {
        (formula.y, formula.x)
    } else {
        (formula.x, formula.y)
    };
    let x = resolve_operand(x_op, varsha_chart, punya)?;
    let y = resolve_operand(y_op, varsha_chart, punya)?;
    let z = resolve_operand(formula.z, varsha_chart, punya)?;
    let z_in_arc_y_to_x = normalize360(z - y) <= normalize360(x - y);
    let completion = if z_in_arc_y_to_x { 0.0 } else { 30.0 };
    Ok(normalize360(x - y + z + completion))
}

fn compute_sahams(
    varsha_chart: &BirthChart,
    is_day: bool,
    lang: Language,
) -> Result<BTreeMap<SahamName, SahamPosition>, PanchangError> {
    let lagna_rashi = varsha_chart.lagna.rashi.index;
    let mut punya = None;
    let mut out = BTreeMap::new();
    for formula in &SAHAM_FORMULAS {
        let longitude = evaluate_saham(formula, is_day, varsha_chart, punya)?;
        if formula.name == SahamName::Punya {
            punya = Some(longitude);
        }
        let rashi = (longitude / 30.0).floor() as i32;
        let position = SahamPosition {
            longitude,
            rashi,
            rashi_name: resolve_masa_name(rashi, lang),
            house: house_from(lagna_rashi, rashi),
        };
        out.insert(formula.name, position);
    }
    Ok(out)
}

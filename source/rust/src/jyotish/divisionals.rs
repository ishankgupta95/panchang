use super::charts::{navamsa_longitude, varga_chart};
use super::natal_basis::{compute_natal_basis, NatalBasis};
use crate::astronomy::ephemeris::Ephemeris;
use crate::types::{BirthChartOptions, Divisional, DivisionalChart, GeoLocation, PanchangError};
use crate::utils::angle::normalize360;

/// A divisional (varga) chart per the BPHS Ch. 6 rules, whole-sign anchored to its own divisional lagna.
pub fn compute_divisional_chart(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    divisional: Divisional,
    options: &BirthChartOptions,
) -> Result<DivisionalChart, PanchangError> {
    let basis = compute_natal_basis(ephemeris, birth_date, location, options)?;
    Ok(divisional_chart_from_basis(&basis, divisional))
}

pub fn divisional_chart_from_basis(basis: &NatalBasis, divisional: Divisional) -> DivisionalChart {
    varga_chart(basis, divisional, varga_rule(divisional))
}

/// Where a varga puts a sidereal longitude.
fn varga_rule(divisional: Divisional) -> fn(f64) -> f64 {
    match divisional {
        Divisional::D2 => hora_longitude,
        Divisional::D3 => drekkana_longitude,
        Divisional::D7 => saptamsa_longitude,
        Divisional::D9 => navamsa_longitude,
        Divisional::D10 => dasamsa_longitude,
        Divisional::D12 => dwadasamsa_longitude,
        Divisional::D30 => trimsamsa_longitude,
    }
}

/// The rashi a graha has in the varga's chart, without the chart.
pub(super) fn varga_rashi(divisional: Divisional, sidereal_lon: f64) -> i32 {
    (varga_rule(divisional)(sidereal_lon) / 30.0).floor() as i32
}

/// The rashi, 0 = Mesha, and the degrees in it.
fn split(sidereal_lon: f64) -> (i32, f64) {
    let rashi = (sidereal_lon / 30.0).floor() as i32;
    (rashi, sidereal_lon - f64::from(rashi) * 30.0)
}

pub(super) fn hora_longitude(sidereal_lon: f64) -> f64 {
    let (rashi, deg_in_rashi) = split(sidereal_lon);
    let is_odd_sign = rashi % 2 == 0; // Aries (0) is the 1st sign → odd
    let is_first_half = deg_in_rashi < 15.0;
    let goes_to_sun = is_odd_sign == is_first_half;
    let target_rashi = if goes_to_sun {
        4.0 // Leo
    } else {
        3.0 // Cancer
    };
    let deg_in_half = if is_first_half {
        deg_in_rashi
    } else {
        deg_in_rashi - 15.0
    };
    let deg_in_target_rashi = (deg_in_half / 15.0) * 30.0;
    normalize360(target_rashi * 30.0 + deg_in_target_rashi)
}

const DREKKANA_SPAN: f64 = 10.0;
const DREKKANA_OFFSETS: [i32; 3] = [0, 4, 8];

pub(super) fn drekkana_longitude(sidereal_lon: f64) -> f64 {
    let (rashi, deg_in_rashi) = split(sidereal_lon);
    let idx = ((deg_in_rashi / DREKKANA_SPAN).floor() as i32).min(2);
    let target_rashi = (rashi + DREKKANA_OFFSETS[idx as usize]) % 12;
    let deg_in_seg = deg_in_rashi - f64::from(idx) * DREKKANA_SPAN;
    let deg_in_target_rashi = (deg_in_seg / DREKKANA_SPAN) * 30.0;
    normalize360(f64::from(target_rashi) * 30.0 + deg_in_target_rashi)
}

const SAPTAMSA_SPAN: f64 = 30.0 / 7.0;

pub(super) fn saptamsa_longitude(sidereal_lon: f64) -> f64 {
    let (rashi, deg_in_rashi) = split(sidereal_lon);
    let idx = ((deg_in_rashi / SAPTAMSA_SPAN).floor() as i32).min(6);
    let start_offset = if rashi % 2 == 0 { 0 } else { 6 };
    let target_rashi = (rashi + start_offset + idx) % 12;
    let deg_in_seg = deg_in_rashi - f64::from(idx) * SAPTAMSA_SPAN;
    let deg_in_target_rashi = (deg_in_seg / SAPTAMSA_SPAN) * 30.0;
    normalize360(f64::from(target_rashi) * 30.0 + deg_in_target_rashi)
}

const DASAMSA_SPAN: f64 = 3.0;

pub(super) fn dasamsa_longitude(sidereal_lon: f64) -> f64 {
    let (rashi, deg_in_rashi) = split(sidereal_lon);
    let idx = ((deg_in_rashi / DASAMSA_SPAN).floor() as i32).min(9);
    let start_offset = if rashi % 2 == 0 { 0 } else { 8 };
    let target_rashi = (rashi + start_offset + idx) % 12;
    let deg_in_seg = deg_in_rashi - f64::from(idx) * DASAMSA_SPAN;
    let deg_in_target_rashi = (deg_in_seg / DASAMSA_SPAN) * 30.0;
    normalize360(f64::from(target_rashi) * 30.0 + deg_in_target_rashi)
}

const DWADASAMSA_SPAN: f64 = 30.0 / 12.0;

pub(super) fn dwadasamsa_longitude(sidereal_lon: f64) -> f64 {
    let (rashi, deg_in_rashi) = split(sidereal_lon);
    let idx = ((deg_in_rashi / DWADASAMSA_SPAN).floor() as i32).min(11);
    let target_rashi = (rashi + idx) % 12;
    let deg_in_seg = deg_in_rashi - f64::from(idx) * DWADASAMSA_SPAN;
    let deg_in_target_rashi = (deg_in_seg / DWADASAMSA_SPAN) * 30.0;
    normalize360(f64::from(target_rashi) * 30.0 + deg_in_target_rashi)
}

const TRIMSA_ODD_BOUNDARIES: [f64; 6] = [0.0, 5.0, 10.0, 18.0, 25.0, 30.0];
const TRIMSA_ODD_RASHIS: [i32; 5] = [
    0,  // 0-5°   → Mars     (Aries)
    10, // 5-10°  → Saturn   (Aquarius)
    8,  // 10-18° → Jupiter  (Sagittarius)
    2,  // 18-25° → Mercury  (Gemini)
    6,  // 25-30° → Venus    (Libra)
];
const TRIMSA_EVEN_BOUNDARIES: [f64; 6] = [0.0, 5.0, 12.0, 20.0, 25.0, 30.0];
const TRIMSA_EVEN_RASHIS: [i32; 5] = [
    1,  // 0-5°   → Venus    (Taurus)
    5,  // 5-12°  → Mercury  (Virgo)
    11, // 12-20° → Jupiter  (Pisces)
    9,  // 20-25° → Saturn   (Capricorn)
    7,  // 25-30° → Mars     (Scorpio)
];

pub(super) fn trimsamsa_longitude(sidereal_lon: f64) -> f64 {
    let (rashi, deg_in_rashi) = split(sidereal_lon);
    let is_odd = rashi % 2 == 0;
    let (boundaries, rashis) = if is_odd {
        (TRIMSA_ODD_BOUNDARIES, TRIMSA_ODD_RASHIS)
    } else {
        (TRIMSA_EVEN_BOUNDARIES, TRIMSA_EVEN_RASHIS)
    };
    let seg_idx = (0..5)
        .find(|&i| deg_in_rashi < boundaries[i + 1])
        .unwrap_or(4);
    let target_rashi = rashis[seg_idx];
    let seg_start = boundaries[seg_idx];
    let seg_width = boundaries[seg_idx + 1] - seg_start;
    let deg_in_seg = deg_in_rashi - seg_start;
    let deg_in_target_rashi = (deg_in_seg / seg_width) * 30.0;
    normalize360(f64::from(target_rashi) * 30.0 + deg_in_target_rashi)
}

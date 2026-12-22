use std::f64::consts::PI;

use crate::astronomy::ayanamsa::compute_ayanamsa;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::astronomy::sunrise::{compute_sunrise, DEFAULT_LIMIT_DAYS};
use crate::astronomy::topocentric::{greenwich_apparent_sidereal_degrees, true_obliquity_radians};
use crate::i18n::resolver::{resolve_masa_name, resolve_nakshatra_name};
use crate::types::{
    AyanamsaType, GeoLocation, LagnaInfo, Language, NakshatraIndexInfo, PanchangError, RashiInfo,
    SripatiLagnaInfo,
};
use crate::utils::angle::{deg_to_rad, normalize360};
use crate::utils::constants::{nakshatra_of, NAKSHATRA_PADA_SPAN, NAKSHATRA_SPAN};
use crate::utils::math;
use crate::utils::validation::{validate_date, validate_location, Years};

/// Lagna (ascendant): the sidereal ecliptic longitude rising on the eastern horizon. Meeus,
/// *Astronomical Algorithms* 2nd ed. eq. 13.6, less ayanamsa.
pub fn compute_lagna(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa_type: AyanamsaType,
    lang: Language,
) -> Result<LagnaInfo, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;

    let lst_deg = normalize360(
        greenwich_apparent_sidereal_degrees(ephemeris, birth_date) + location.longitude,
    );
    let theta = deg_to_rad(lst_deg);

    let epsilon = true_obliquity_radians(ephemeris, birth_date);
    let phi = deg_to_rad(location.latitude);

    let numerator = math::cos(theta);
    let denominator = -math::sin(epsilon) * math::tan(phi) - math::cos(epsilon) * math::sin(theta);
    let tropical_lagna = normalize360((math::atan2(numerator, denominator) * 180.0) / PI);

    let ayanamsa = compute_ayanamsa(birth_date, ayanamsa_type)?;
    // Already in [0, 360), so `build_lagna_info` keeps it as it is.
    Ok(build_lagna_info(
        normalize360(tropical_lagna - ayanamsa),
        lang,
    ))
}

pub fn find_sunrise_before(
    ephemeris: &Ephemeris,
    ms: i64,
    location: &GeoLocation,
) -> Result<i64, PanchangError> {
    let back30h = ms - 30 * 3_600_000;
    let mut candidate = compute_sunrise(ephemeris, back30h, location, DEFAULT_LIMIT_DAYS)?;
    for _ in 0..4 {
        let look_ahead = candidate + 22 * 3_600_000;
        let next = compute_sunrise(ephemeris, look_ahead, location, DEFAULT_LIMIT_DAYS)?;
        if next > ms {
            return Ok(candidate);
        }
        candidate = next;
    }
    Ok(candidate)
}

fn build_lagna_info(sidereal_longitude: f64, lang: Language) -> LagnaInfo {
    let sid = normalize360(sidereal_longitude);
    let rashi_index = (sid / 30.0).floor() as i32;
    let degree_in_rashi = sid - f64::from(rashi_index) * 30.0;
    let nak_idx = nakshatra_of(sid);
    let degrees_in_nakshatra = (sid - f64::from(nak_idx) * NAKSHATRA_SPAN).max(0.0);
    let pada = ((degrees_in_nakshatra / NAKSHATRA_PADA_SPAN).floor() as i32 + 1).min(4);
    LagnaInfo {
        sidereal_longitude: sid,
        rashi: RashiInfo {
            index: rashi_index,
            name: resolve_masa_name(rashi_index, lang),
        },
        degree_in_rashi,
        nakshatra: NakshatraIndexInfo {
            index: nak_idx,
            name: resolve_nakshatra_name(nak_idx, lang),
        },
        pada,
    }
}

/// Hora Lagna: 30 deg/hour (one rashi per hour) from sunrise, BPHS Ch. 4.
pub fn compute_hora_lagna(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa_type: AyanamsaType,
    lang: Language,
) -> Result<LagnaInfo, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;
    let sunrise = find_sunrise_before(ephemeris, birth_date, location)?;
    let sun_sid_at_sunrise = get_sidereal_sun_longitude(ephemeris, sunrise, ayanamsa_type)?;
    let hours_since_sunrise = (birth_date - sunrise) as f64 / 3_600_000.0;
    let hora_lon = sun_sid_at_sunrise + hours_since_sunrise * 30.0;
    Ok(build_lagna_info(hora_lon, lang))
}

/// Ghati Lagna: one rashi per ghatika (24 min) from sunrise, 75 deg/hour.
pub fn compute_ghati_lagna(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa_type: AyanamsaType,
    lang: Language,
) -> Result<LagnaInfo, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;
    let sunrise = find_sunrise_before(ephemeris, birth_date, location)?;
    let sun_sid_at_sunrise = get_sidereal_sun_longitude(ephemeris, sunrise, ayanamsa_type)?;
    let ghatikas_since_sunrise = (birth_date - sunrise) as f64 / (24.0 * 60.0 * 1000.0);
    let ghati_lon = sun_sid_at_sunrise + ghatikas_since_sunrise * 30.0;
    Ok(build_lagna_info(ghati_lon, lang))
}

/// Bhava Lagna: one rashi per 5 ghatikas (2 h) from sunrise, 15 deg/hour.
pub fn compute_bhava_lagna(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa_type: AyanamsaType,
    lang: Language,
) -> Result<LagnaInfo, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;
    let sunrise = find_sunrise_before(ephemeris, birth_date, location)?;
    let sun_sid_at_sunrise = get_sidereal_sun_longitude(ephemeris, sunrise, ayanamsa_type)?;
    let hours_since_sunrise = (birth_date - sunrise) as f64 / 3_600_000.0;
    let bhava_lon = sun_sid_at_sunrise + hours_since_sunrise * 15.0;
    Ok(build_lagna_info(bhava_lon, lang))
}

/// Sripati Lagna: cusp 1 of the Sripati Paddhati, which trisects each of the four ASC/IC/DSC/MC
/// quadrants into the 12 bhava madhyas (BPHS Ch. 5). The lagna itself:
/// [`compute_sripati_lagna_with_cusps`] is what the TypeScript does for `{ includeCusps: true }`.
pub fn compute_sripati_lagna(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa_type: AyanamsaType,
    lang: Language,
) -> Result<LagnaInfo, PanchangError> {
    compute_lagna(ephemeris, birth_date, location, ayanamsa_type, lang)
}

/// [`compute_sripati_lagna`] and the 12 bhava madhyas.
pub fn compute_sripati_lagna_with_cusps(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa_type: AyanamsaType,
    lang: Language,
) -> Result<SripatiLagnaInfo, PanchangError> {
    let lagna = compute_lagna(ephemeris, birth_date, location, ayanamsa_type, lang)?;

    let lst_deg = normalize360(
        greenwich_apparent_sidereal_degrees(ephemeris, birth_date) + location.longitude,
    );
    let theta = deg_to_rad(lst_deg);
    let epsilon = true_obliquity_radians(ephemeris, birth_date);
    let mc_tropical = normalize360(
        (math::atan2(math::sin(theta), math::cos(theta) * math::cos(epsilon)) * 180.0) / PI,
    );
    let ayanamsa = compute_ayanamsa(birth_date, ayanamsa_type)?;
    let mc_sidereal = normalize360(mc_tropical - ayanamsa);

    let cusps = sripati_cusps(lagna.sidereal_longitude, mc_sidereal).to_vec();
    Ok(SripatiLagnaInfo {
        sidereal_longitude: lagna.sidereal_longitude,
        rashi: lagna.rashi,
        degree_in_rashi: lagna.degree_in_rashi,
        nakshatra: lagna.nakshatra,
        pada: lagna.pada,
        cusps,
    })
}

fn sripati_cusps(asc_sidereal: f64, mc_sidereal: f64) -> [f64; 12] {
    let asc = normalize360(asc_sidereal);
    let mc = normalize360(mc_sidereal);
    let ic = normalize360(mc + 180.0);
    let dsc = normalize360(asc + 180.0);

    let arc_q1 = normalize360(ic - asc);
    let arc_q2 = normalize360(dsc - ic);
    let arc_q3 = normalize360(mc - dsc);
    let arc_q4 = normalize360(asc + 360.0 - mc);

    [
        asc,
        normalize360(asc + arc_q1 / 3.0),
        normalize360(asc + 2.0 * arc_q1 / 3.0),
        ic,
        normalize360(ic + arc_q2 / 3.0),
        normalize360(ic + 2.0 * arc_q2 / 3.0),
        dsc,
        normalize360(dsc + arc_q3 / 3.0),
        normalize360(dsc + 2.0 * arc_q3 / 3.0),
        mc,
        normalize360(mc + arc_q4 / 3.0),
        normalize360(mc + 2.0 * arc_q4 / 3.0),
    ]
}

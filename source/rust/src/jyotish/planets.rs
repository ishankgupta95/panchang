use std::f64::consts::PI;

use crate::astronomy::ayanamsa::{compute_ayanamsa, date_to_julian_day};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon::get_sidereal_moon_longitude;
use crate::astronomy::planet::{get_tropical_planet_longitude, PlanetBody};
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::core::nakshatra::compute_nakshatra_from_longitude;
use crate::types::{
    AyanamsaType, GrahaName, GrahaPosition, NodeType, PanchangError, PlanetaryPositions, RashiInfo,
    Text,
};
use crate::utils::angle::normalize360;
use crate::utils::constants::nakshatra_of;
use crate::utils::math;

/// Two-letter abbreviations for the 9 grahas, in the order of [`GrahaName`].
pub const GRAHA_ABBR: [&str; 9] = ["Su", "Mo", "Ma", "Me", "Ju", "Ve", "Sa", "Ra", "Ke"];

fn is_retrograde(ephemeris: &Ephemeris, body: PlanetBody, ms: i64) -> bool {
    let dt = 3_600_000;
    let lon0 = get_tropical_planet_longitude(ephemeris, body, ms - dt);
    let lon1 = get_tropical_planet_longitude(ephemeris, body, ms + dt);
    let mut delta = lon1 - lon0;
    if delta > 180.0 {
        delta -= 360.0;
    }
    if delta < -180.0 {
        delta += 360.0;
    }
    delta < 0.0
}

/// Meeus *Astronomical Algorithms* 2nd ed. eq. 47.7; the mean node is classical Vedic practice for
/// Rahu/Ketu.
fn get_mean_rahu_longitude_tropical(ms: i64) -> f64 {
    let t = (date_to_julian_day(ms) - 2451545.0) / 36525.0;
    normalize360(
        125.0445479 - 1934.1362891 * t + 0.0020754 * t * t + (t * t * t) / 467441.0
            - (t * t * t * t) / 60616000.0,
    )
}

/// Only the dominant Meeus Ch. 47 term; the next (−0.1500°·sin M) and smaller are neglected.
fn get_true_rahu_longitude_tropical(ms: i64) -> f64 {
    let t = (date_to_julian_day(ms) - 2451545.0) / 36525.0;
    let mean_node = 125.0445479 - 1934.1362891 * t + 0.0020754 * t * t + (t * t * t) / 467441.0
        - (t * t * t * t) / 60616000.0;

    let d = 297.8501921 + 445267.1114034 * t - 0.0018819 * t * t + (t * t * t) / 545868.0
        - (t * t * t * t) / 113065000.0;
    let f = 93.2720950 + 483202.0175233 * t - 0.0036539 * t * t - (t * t * t) / 3526000.0
        + (t * t * t * t) / 863310000.0;

    let arg_rad = ((2.0 * d - 2.0 * f) * PI) / 180.0;
    let correction = -1.4979 * math::sin(arg_rad);
    normalize360(mean_node + correction)
}

fn build_graha_position(
    planet: GrahaName,
    sidereal_lon: f64,
    is_retro: bool,
    nakshatra_name_fn: &dyn Fn(i32) -> Text,
    rashi_name_fn: &dyn Fn(i32) -> Text,
) -> GrahaPosition {
    let rashi_index = (sidereal_lon / 30.0).floor() as i32;
    let degree_in_rashi = sidereal_lon - f64::from(rashi_index) * 30.0;
    let nak_idx = nakshatra_of(sidereal_lon);
    GrahaPosition {
        planet,
        sidereal_longitude: sidereal_lon,
        rashi: RashiInfo {
            index: rashi_index,
            name: rashi_name_fn(rashi_index),
        },
        degree_in_rashi,
        nakshatra: compute_nakshatra_from_longitude(sidereal_lon, nakshatra_name_fn(nak_idx)),
        is_retrograde: is_retro,
    }
}

/// The nine sidereal longitudes [`compute_planetary_positions`] places, by the same expressions and in
/// the same order, without its retrograde probes. In the order of [`GrahaName`].
pub fn sidereal_graha_longitudes(
    ephemeris: &Ephemeris,
    ms: i64,
    ayanamsa_type: AyanamsaType,
    node_type: NodeType,
) -> Result<[f64; 9], PanchangError> {
    let ayanamsa = compute_ayanamsa(ms, ayanamsa_type)?;

    let to_sidereal = |tropical: f64| normalize360(tropical - ayanamsa);

    let sun_sid = get_sidereal_sun_longitude(ephemeris, ms, ayanamsa_type)?;
    let moon_sid = get_sidereal_moon_longitude(ephemeris, ms, ayanamsa_type)?;

    let mars_trop = get_tropical_planet_longitude(ephemeris, PlanetBody::Mars, ms);
    let merc_trop = get_tropical_planet_longitude(ephemeris, PlanetBody::Mercury, ms);
    let jup_trop = get_tropical_planet_longitude(ephemeris, PlanetBody::Jupiter, ms);
    let ven_trop = get_tropical_planet_longitude(ephemeris, PlanetBody::Venus, ms);
    let sat_trop = get_tropical_planet_longitude(ephemeris, PlanetBody::Saturn, ms);

    let rahu_trop = match node_type {
        NodeType::True => get_true_rahu_longitude_tropical(ms),
        NodeType::Mean => get_mean_rahu_longitude_tropical(ms),
    };
    let ketu_trop = normalize360(rahu_trop + 180.0);

    Ok([
        sun_sid,
        moon_sid,
        to_sidereal(mars_trop),
        to_sidereal(merc_trop),
        to_sidereal(jup_trop),
        to_sidereal(ven_trop),
        to_sidereal(sat_trop),
        to_sidereal(rahu_trop),
        to_sidereal(ketu_trop),
    ])
}

/// Geocentric sidereal positions for all 9 grahas. `INVALID_DATE` past the range of JavaScript's `Date`.
pub fn compute_planetary_positions(
    ephemeris: &Ephemeris,
    ms: i64,
    ayanamsa_type: AyanamsaType,
    nakshatra_name: &dyn Fn(i32) -> Text,
    rashi_name: &dyn Fn(i32) -> Text,
    node_type: NodeType,
) -> Result<PlanetaryPositions, PanchangError> {
    let [sun, moon, mars, mercury, jupiter, venus, saturn, rahu, ketu] =
        sidereal_graha_longitudes(ephemeris, ms, ayanamsa_type, node_type)?;

    let retro = |body| is_retrograde(ephemeris, body, ms);
    let g =
        |planet, sid, retro| build_graha_position(planet, sid, retro, nakshatra_name, rashi_name);

    Ok(PlanetaryPositions {
        sun: g(GrahaName::Sun, sun, false),
        moon: g(GrahaName::Moon, moon, false),
        mars: g(GrahaName::Mars, mars, retro(PlanetBody::Mars)),
        mercury: g(GrahaName::Mercury, mercury, retro(PlanetBody::Mercury)),
        jupiter: g(GrahaName::Jupiter, jupiter, retro(PlanetBody::Jupiter)),
        venus: g(GrahaName::Venus, venus, retro(PlanetBody::Venus)),
        saturn: g(GrahaName::Saturn, saturn, retro(PlanetBody::Saturn)),
        rahu: g(GrahaName::Rahu, rahu, true),
        ketu: g(GrahaName::Ketu, ketu, true),
    })
}

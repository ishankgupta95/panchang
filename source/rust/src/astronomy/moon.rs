use super::ayanamsa::compute_ayanamsa;
use super::delta_t::tt_days_since_j2000;
use super::elp::{
    moon_elp_distance, moon_elp_distance_coarse, moon_elp_distance_track, moon_elp_latitude,
    moon_elp_latitude_coarse, moon_elp_longitude,
};
use super::ephemeris::Ephemeris;
use super::frame::{elp_to_ecliptic_of_date, nutation, KM_PER_LIGHT_DAY};
use crate::types::{AyanamsaType, PanchangError};
use crate::utils::angle::normalize360;
use crate::utils::math;

const RAD_TO_DEG: f64 = 180.0 / std::f64::consts::PI;

/// True ecliptic and equinox of date, degrees. Light-time is applied; stellar aberration deliberately is
/// not, cancelling for a geocentric body.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct MoonPosition {
    pub longitude: f64,
    pub latitude: f64,
    /// Kilometres.
    pub distance: f64,
}

fn retarded_centuries(tt_days: f64) -> f64 {
    (tt_days - moon_elp_distance_coarse(tt_days / 36525.0) / KM_PER_LIGHT_DAY) / 36525.0
}

/// Degrees. Distance and latitude use the coarse series deliberately: they enter only via light-time and
/// the frame rotation.
pub fn get_tropical_moon_longitude(ephemeris: &Ephemeris, ms: i64) -> f64 {
    let tt_days = tt_days_since_j2000(ms);
    let t = retarded_centuries(tt_days);
    let [x, y, _] =
        elp_to_ecliptic_of_date(moon_elp_longitude(t), moon_elp_latitude_coarse(t), 1.0, t);
    let lon = math::atan2(y, x) * RAD_TO_DEG;
    normalize360(lon + nutation(ephemeris, tt_days / 36525.0).dpsi / 3600.0)
}

pub fn get_moon_position(ephemeris: &Ephemeris, ms: i64) -> MoonPosition {
    moon_position_with(ephemeris, ms, moon_elp_latitude, moon_elp_distance)
}

/// Full latitude, reduced distance: latitude error divides by an altitude rate that vanishes at a
/// grazing horizon crossing, distance only by a parallax ratio.
pub fn get_moon_position_for_track(ephemeris: &Ephemeris, ms: i64) -> MoonPosition {
    moon_position_with(ephemeris, ms, moon_elp_latitude, moon_elp_distance_track)
}

fn moon_position_with(
    ephemeris: &Ephemeris,
    ms: i64,
    latitude_at: fn(f64) -> f64,
    distance_at: fn(f64) -> f64,
) -> MoonPosition {
    let tt_days = tt_days_since_j2000(ms);
    let t = retarded_centuries(tt_days);
    let distance = distance_at(t);
    let [x, y, z] = elp_to_ecliptic_of_date(moon_elp_longitude(t), latitude_at(t), distance, t);
    MoonPosition {
        longitude: normalize360(
            math::atan2(y, x) * RAD_TO_DEG + nutation(ephemeris, tt_days / 36525.0).dpsi / 3600.0,
        ),
        latitude: math::asin(z / distance) * RAD_TO_DEG,
        distance,
    }
}

/// Sidereal longitude of the Moon at a UTC instant, degrees in [0, 360). `INVALID_DATE` past the range of
/// JavaScript's `Date`.
pub fn get_sidereal_moon_longitude(
    ephemeris: &Ephemeris,
    ms: i64,
    ayanamsa: AyanamsaType,
) -> Result<f64, PanchangError> {
    let ayanamsa = compute_ayanamsa(ms, ayanamsa)?;
    Ok(normalize360(
        get_tropical_moon_longitude(ephemeris, ms) - ayanamsa,
    ))
}

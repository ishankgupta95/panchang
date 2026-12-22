use super::ayanamsa::compute_ayanamsa;
use super::delta_t::tt_days_since_j2000;
use super::ephemeris::Ephemeris;
use super::frame::{nutation, AU_KM, KM_PER_LIGHT_DAY, VSOP_TO_FK5_ARCSEC, VSOP_TO_FK5_LAT_ARCSEC};
use super::vsop87::{
    earth_radius_coarse, heliocentric_latitude, heliocentric_longitude, heliocentric_radius,
    VsopBody,
};
use crate::types::{AyanamsaType, PanchangError};
use crate::utils::angle::normalize360;
use crate::utils::math;

const RAD_TO_DEG: f64 = 180.0 / std::f64::consts::PI;
const DEG_TO_RAD: f64 = std::f64::consts::PI / 180.0;

/// Apparent geocentric Sun, true ecliptic and equinox of date; degrees and AU.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SunPosition {
    pub longitude: f64,
    pub latitude: f64,
    pub distance: f64,
}

/// Degrees. VSOP87D is already published of-date, so there is no precession rotation; light-time enters
/// as a retardation of the Earth's epoch, standing in for aberration, so do not add a separate term.
pub fn get_tropical_sun_longitude(ephemeris: &Ephemeris, ms: i64) -> f64 {
    let tt_days = tt_days_since_j2000(ms);
    let retarded = tt_days - (earth_radius_coarse(tt_days) * AU_KM) / KM_PER_LIGHT_DAY;
    let lon = heliocentric_longitude(VsopBody::Earth, retarded) * RAD_TO_DEG + 180.0;
    normalize360(lon + (nutation(ephemeris, tt_days / 36525.0).dpsi + VSOP_TO_FK5_ARCSEC) / 3600.0)
}

pub fn get_sun_position(ephemeris: &Ephemeris, ms: i64) -> SunPosition {
    let tt_days = tt_days_since_j2000(ms);
    let retarded = tt_days - (earth_radius_coarse(tt_days) * AU_KM) / KM_PER_LIGHT_DAY;
    let lon = heliocentric_longitude(VsopBody::Earth, retarded) * RAD_TO_DEG + 180.0;
    let lat = -heliocentric_latitude(VsopBody::Earth, retarded) * RAD_TO_DEG;
    let dpsi = nutation(ephemeris, tt_days / 36525.0).dpsi;
    SunPosition {
        longitude: normalize360(lon + (dpsi + VSOP_TO_FK5_ARCSEC) / 3600.0),
        latitude: lat
            + (VSOP_TO_FK5_LAT_ARCSEC / 3600.0)
                * (math::cos(lon * DEG_TO_RAD) - math::sin(lon * DEG_TO_RAD)),
        distance: heliocentric_radius(VsopBody::Earth, retarded),
    }
}

/// Sidereal longitude of the Sun at a UTC instant, degrees in [0, 360). `INVALID_DATE` past the range of
/// JavaScript's `Date`.
pub fn get_sidereal_sun_longitude(
    ephemeris: &Ephemeris,
    ms: i64,
    ayanamsa: AyanamsaType,
) -> Result<f64, PanchangError> {
    let ayanamsa = compute_ayanamsa(ms, ayanamsa)?;
    Ok(normalize360(
        get_tropical_sun_longitude(ephemeris, ms) - ayanamsa,
    ))
}

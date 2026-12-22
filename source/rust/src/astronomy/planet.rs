//! Light-time is iterated with the Earth held at `t`; the final evaluation must then re-read the Earth
//! at the retarded epoch, since that is what supplies annual aberration, and no explicit aberration term
//! appears below.

use super::delta_t::tt_days_since_j2000;
use super::ephemeris::Ephemeris;
use super::frame::{nutation, AU_KM, KM_PER_LIGHT_DAY, VSOP_TO_FK5_ARCSEC};
use super::vsop87::{earth_rect, heliocentric_rect, VsopBody};
use crate::utils::angle::normalize360;
use crate::utils::math;

const RAD_TO_DEG: f64 = 180.0 / std::f64::consts::PI;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum PlanetBody {
    Mercury,
    Venus,
    Mars,
    Jupiter,
    Saturn,
}

impl PlanetBody {
    fn series(self) -> VsopBody {
        match self {
            PlanetBody::Mercury => VsopBody::Mercury,
            PlanetBody::Venus => VsopBody::Venus,
            PlanetBody::Mars => VsopBody::Mars,
            PlanetBody::Jupiter => VsopBody::Jupiter,
            PlanetBody::Saturn => VsopBody::Saturn,
        }
    }
}

/// Apparent geocentric position, true ecliptic and equinox of date; degrees and AU.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct PlanetPosition {
    pub longitude: f64,
    pub latitude: f64,
    pub distance: f64,
}

pub fn get_planet_position(ephemeris: &Ephemeris, body: PlanetBody, ms: i64) -> PlanetPosition {
    ephemeris
        .planets
        .get((body, ms), || planet_position(ephemeris, body, ms))
}

fn planet_position(ephemeris: &Ephemeris, body: PlanetBody, ms: i64) -> PlanetPosition {
    let tt_days = tt_days_since_j2000(ms);

    let series = body.series();
    let earth = earth_rect(ephemeris, tt_days);

    let mut light_days = 0.0;
    for _ in 0..2 {
        let planet = heliocentric_rect(series, tt_days - light_days);
        let dx = planet[0] - earth[0];
        let dy = planet[1] - earth[1];
        let dz = planet[2] - earth[2];
        light_days = ((dx * dx + dy * dy + dz * dz).sqrt() * AU_KM) / KM_PER_LIGHT_DAY;
    }

    let retarded = tt_days - light_days;
    let earth = earth_rect(ephemeris, retarded);
    let planet = heliocentric_rect(series, retarded);
    let x = planet[0] - earth[0];
    let y = planet[1] - earth[1];
    let z = planet[2] - earth[2];
    let distance = (x * x + y * y + z * z).sqrt();

    let dpsi = nutation(ephemeris, tt_days / 36525.0).dpsi;
    PlanetPosition {
        longitude: normalize360(
            math::atan2(y, x) * RAD_TO_DEG + (dpsi + VSOP_TO_FK5_ARCSEC) / 3600.0,
        ),
        latitude: math::asin(z / distance) * RAD_TO_DEG,
        distance,
    }
}

pub fn get_tropical_planet_longitude(ephemeris: &Ephemeris, body: PlanetBody, ms: i64) -> f64 {
    get_planet_position(ephemeris, body, ms).longitude
}

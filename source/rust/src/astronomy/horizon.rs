use super::delta_t::tt_days_since_j2000;
use super::ephemeris::Ephemeris;
use super::frame::AU_KM;
use super::moon::get_moon_position;
use super::sun::get_sun_position;
use super::topocentric::{
    altitude_degrees, ecliptic_to_equatorial, gast_degrees, observer_vector, refraction_degrees,
    ut_days,
};
use crate::types::GeoLocation;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum HorizonBody {
    Sun,
    Moon,
}

/// Refracted and topocentric: parallax is 9″ for the Sun but 57′ for the Moon, where it decides moonrise.
pub fn body_altitude_degrees(
    ephemeris: &Ephemeris,
    ms: i64,
    location: &GeoLocation,
    body: HorizonBody,
) -> f64 {
    let tt_days = tt_days_since_j2000(ms);
    let t = tt_days / 36525.0;

    let body = match body {
        HorizonBody::Sun => {
            let sun = get_sun_position(ephemeris, ms);
            ecliptic_to_equatorial(ephemeris, sun.longitude, sun.latitude, sun.distance, t)
        }
        HorizonBody::Moon => {
            let moon = get_moon_position(ephemeris, ms);
            let distance = moon.distance / AU_KM;
            ecliptic_to_equatorial(ephemeris, moon.longitude, moon.latitude, distance, t)
        }
    };

    let gast = gast_degrees(ephemeris, tt_days, ut_days(ms));
    let observer = observer_vector(
        location.latitude,
        location.longitude,
        location.elevation.unwrap_or(0.0),
        gast,
    );
    let topocentric = [
        body[0] - observer[0],
        body[1] - observer[1],
        body[2] - observer[2],
    ];

    let geometric = altitude_degrees(topocentric, location.latitude, location.longitude, gast);
    geometric + refraction_degrees(geometric)
}

pub fn sun_altitude_degrees(ephemeris: &Ephemeris, ms: i64, location: &GeoLocation) -> f64 {
    body_altitude_degrees(ephemeris, ms, location, HorizonBody::Sun)
}

pub fn is_sun_above_horizon(ephemeris: &Ephemeris, ms: i64, location: &GeoLocation) -> bool {
    sun_altitude_degrees(ephemeris, ms, location) > 0.0
}

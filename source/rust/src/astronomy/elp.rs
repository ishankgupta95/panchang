//! ELP2000-82B in ELP's own frame (mean dynamical ecliptic of date, longitude from the inertial J2000
//! origin), which `frame.rs` carries to the equinox of date; angles radians, distances km. Both loops
//! call `trig.rs`, not `f64::sin`, so results do not depend on the platform.

use super::series::elp2000_82b::{
    MOON_DISTANCE_COARSE_LINEAR, MOON_DISTANCE_COARSE_QUARTIC, MOON_DISTANCE_LINEAR,
    MOON_DISTANCE_QUARTIC, MOON_DISTANCE_TRACK_LINEAR, MOON_DISTANCE_TRACK_QUARTIC,
    MOON_LATITUDE_COARSE_LINEAR, MOON_LATITUDE_COARSE_QUARTIC, MOON_LATITUDE_LINEAR,
    MOON_LATITUDE_QUARTIC, MOON_LONGITUDE_LINEAR, MOON_LONGITUDE_QUARTIC, MOON_MEAN_LONGITUDE,
};
use super::trig::sin;

const ARCSEC_TO_RAD: f64 = std::f64::consts::PI / 648000.0;

fn sum_quartic(series: &[f64], t: f64) -> f64 {
    let mut sum = 0.0;
    for term in series.chunks_exact(6) {
        let phase = term[1] + t * (term[2] + t * (term[3] + t * (term[4] + t * term[5])));
        sum += term[0] * sin(phase);
    }
    sum
}

fn sum_linear(series: &[f64], t: f64) -> f64 {
    let t2 = t * t;
    let mut sum = 0.0;
    for term in series.chunks_exact(4) {
        let value = term[0] * sin(term[1] + t * term[2]);
        sum += if term[3] == 0.0 {
            value
        } else if term[3] == 1.0 {
            value * t
        } else {
            value * t2
        };
    }
    sum
}

/// The arcsecond periodic sum is added to W1, as `elp82b.f` does.
pub fn moon_elp_longitude(t: f64) -> f64 {
    let periodic = sum_quartic(&MOON_LONGITUDE_QUARTIC, t) + sum_linear(&MOON_LONGITUDE_LINEAR, t);
    let w = &MOON_MEAN_LONGITUDE;
    periodic * ARCSEC_TO_RAD + w[0] + t * (w[1] + t * (w[2] + t * (w[3] + t * w[4])))
}

pub fn moon_elp_latitude(t: f64) -> f64 {
    (sum_quartic(&MOON_LATITUDE_QUARTIC, t) + sum_linear(&MOON_LATITUDE_LINEAR, t)) * ARCSEC_TO_RAD
}

/// Enough for the frame rotation only.
pub fn moon_elp_latitude_coarse(t: f64) -> f64 {
    (sum_quartic(&MOON_LATITUDE_COARSE_QUARTIC, t) + sum_linear(&MOON_LATITUDE_COARSE_LINEAR, t))
        * ARCSEC_TO_RAD
}

pub fn moon_elp_distance(t: f64) -> f64 {
    sum_quartic(&MOON_DISTANCE_QUARTIC, t) + sum_linear(&MOON_DISTANCE_LINEAR, t)
}

pub fn moon_elp_distance_track(t: f64) -> f64 {
    sum_quartic(&MOON_DISTANCE_TRACK_QUARTIC, t) + sum_linear(&MOON_DISTANCE_TRACK_LINEAR, t)
}

/// Enough for the light-time retardation only.
pub fn moon_elp_distance_coarse(t: f64) -> f64 {
    sum_quartic(&MOON_DISTANCE_COARSE_QUARTIC, t) + sum_linear(&MOON_DISTANCE_COARSE_LINEAR, t)
}

//! VSOP87D, mean ecliptic and equinox of date; angles radians, radii AU. A series is a stride-4
//! `A, B, C, power`, term `A · τ^power · cos(B + C·τ)`; τ is Julian millennia of TT, unrescaled so `B`
//! and `C` match the catalogue.

use super::ephemeris::Ephemeris;
use super::series::vsop87d::{
    EAR_B, EAR_B_PRECISE, EAR_L, EAR_L_PRECISE, EAR_R, EAR_R_COARSE, JUP_B, JUP_L, JUP_R, MAR_B,
    MAR_L, MAR_R, MER_B, MER_L, MER_R, SAT_B, SAT_L, SAT_R, VEN_B, VEN_L, VEN_R,
};
use super::trig::cos;
use crate::utils::math;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum VsopBody {
    Earth,
    Mercury,
    Venus,
    Mars,
    Jupiter,
    Saturn,
}

/// Longitude, latitude and radius.
fn series(body: VsopBody) -> [&'static [f64]; 3] {
    match body {
        VsopBody::Earth => [&EAR_L, &EAR_B, &EAR_R],
        VsopBody::Mercury => [&MER_L, &MER_B, &MER_R],
        VsopBody::Venus => [&VEN_L, &VEN_B, &VEN_R],
        VsopBody::Mars => [&MAR_L, &MAR_B, &MAR_R],
        VsopBody::Jupiter => [&JUP_L, &JUP_B, &JUP_R],
        VsopBody::Saturn => [&SAT_L, &SAT_B, &SAT_R],
    }
}

pub fn evaluate_vsop(series: &[f64], tau: f64) -> f64 {
    let tau2 = tau * tau;
    let tau3 = tau2 * tau;
    let tau4 = tau3 * tau;
    let tau5 = tau4 * tau;
    let mut sum = 0.0;
    for term in series.chunks_exact(4) {
        let value = term[0] * cos(term[1] + term[2] * tau);
        // No series goes past the fifth power.
        sum += match term[3] as i32 {
            0 => value,
            1 => value * tau,
            2 => value * tau2,
            3 => value * tau3,
            4 => value * tau4,
            _ => value * tau5,
        };
    }
    sum
}

pub fn millennia(tt_days: f64) -> f64 {
    tt_days / 365250.0
}

pub fn heliocentric_longitude(body: VsopBody, tt_days: f64) -> f64 {
    evaluate_vsop(series(body)[0], millennia(tt_days))
}

pub fn heliocentric_latitude(body: VsopBody, tt_days: f64) -> f64 {
    evaluate_vsop(series(body)[1], millennia(tt_days))
}

pub fn heliocentric_radius(body: VsopBody, tt_days: f64) -> f64 {
    evaluate_vsop(series(body)[2], millennia(tt_days))
}

/// Four terms, for the Sun's light-time only.
pub fn earth_radius_coarse(tt_days: f64) -> f64 {
    evaluate_vsop(&EAR_R_COARSE, millennia(tt_days))
}

pub fn heliocentric_rect(body: VsopBody, tt_days: f64) -> [f64; 3] {
    rect(series(body), millennia(tt_days))
}

fn rect([longitude, latitude, radius]: [&[f64]; 3], tau: f64) -> [f64; 3] {
    let lon = evaluate_vsop(longitude, tau);
    let lat = evaluate_vsop(latitude, tau);
    let r = evaluate_vsop(radius, tau);
    let cos_lat = r * math::cos(lat);
    [
        cos_lat * math::cos(lon),
        cos_lat * math::sin(lon),
        r * math::sin(lat),
    ]
}

/// Reads [`EAR_L_PRECISE`] and [`EAR_B_PRECISE`], not the coarser angles `sun.rs` takes; the two must
/// not be unified, since a planet's direction is `planet − Earth` and an Earth angle error is
/// amplified by `r_E / Δ`.
pub fn earth_rect(ephemeris: &Ephemeris, tt_days: f64) -> [f64; 3] {
    ephemeris.earth.get(tt_days, || {
        rect([&EAR_L_PRECISE, &EAR_B_PRECISE, &EAR_R], millennia(tt_days))
    })
}

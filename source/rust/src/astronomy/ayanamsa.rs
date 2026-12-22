use crate::types::{AyanamsaType, PanchangError};
use crate::utils::validation::{validate_date, Years};

/// Precession offset in degrees, subtracted from a tropical longitude to get the sidereal one.
/// `INVALID_DATE` past the range of JavaScript's `Date`.
pub fn compute_ayanamsa(ms: i64, ayanamsa: AyanamsaType) -> Result<f64, PanchangError> {
    validate_date(ms, Years::Any)?;
    Ok(ayanamsa_at(ms, ayanamsa))
}

/// [`compute_ayanamsa`] for an instant already known to be valid.
pub(super) fn ayanamsa_at(ms: i64, ayanamsa: AyanamsaType) -> f64 {
    let t = julian_centuries_from_j2000(ms);
    match ayanamsa {
        AyanamsaType::Lahiri => lahiri_ayanamsa(t),
        AyanamsaType::Raman => raman_ayanamsa(t),
        AyanamsaType::Krishnamurti => kp_ayanamsa(t),
        AyanamsaType::TrueChitra => true_chitra_ayanamsa(t),
        AyanamsaType::Thirukanitham => thirukanitham_ayanamsa(t),
    }
}

/// Solved from the reference almanac's published ayanamsa across 1950-2050; the literature figure is
/// 38″ smaller.
const LAHIRI_J2000_DEG: f64 = 23.863801;

/// IAU general precession in longitude, arcsec, `t` in Julian centuries from J2000.
fn precession_arcsec(t: f64) -> f64 {
    5029.0966 * t + 1.112 * t * t - 0.000006 * t * t * t
}

/// Offset from Lahiri. From Swiss Ephemeris `SE_SIDM_KRISHNAMURTI`: the same epoch and precession as
/// Raman's, 1.349449° larger.
const KP_OFFSET: f64 = -0.103561;
/// Offset from Lahiri. Unverified: no outside source for this offset is known.
const THIRUKANITHAM_OFFSET: f64 = 0.018456;
/// Offset from Lahiri. Solved from Swiss Ephemeris `SE_SIDM_RAMAN` with nutation removed; the
/// literature value is 3.6′ smaller and wrong.
const RAMAN_OFFSET: f64 = -1.453010;

/// Mean longitude of date of Spica (Chitra) minus 180°, so the star stays at 0° Tula. Fitted to its
/// Hipparcos place and proper motion, within 0.002″ from 1900 to 2100; no nutation or aberration, like
/// the other systems.
fn true_chitra_ayanamsa(t: f64) -> f64 {
    23.841357 + (5024.5239 * t + 1.107 * t * t) / 3600.0
}

fn thirukanitham_ayanamsa(t: f64) -> f64 {
    LAHIRI_J2000_DEG + THIRUKANITHAM_OFFSET + precession_arcsec(t) / 3600.0
}

fn lahiri_ayanamsa(t: f64) -> f64 {
    LAHIRI_J2000_DEG + precession_arcsec(t) / 3600.0
}

fn raman_ayanamsa(t: f64) -> f64 {
    LAHIRI_J2000_DEG + RAMAN_OFFSET + precession_arcsec(t) / 3600.0
}

fn kp_ayanamsa(t: f64) -> f64 {
    LAHIRI_J2000_DEG + KP_OFFSET + precession_arcsec(t) / 3600.0
}

fn julian_centuries_from_j2000(ms: i64) -> f64 {
    let jd = date_to_julian_day(ms);
    (jd - 2451545.0) / 36525.0
}

pub fn date_to_julian_day(ms: i64) -> f64 {
    ms as f64 / 86_400_000.0 + 2440587.5
}

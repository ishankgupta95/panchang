use super::delta_t::{tt_days_since_j2000, J2000_MS};
use super::ephemeris::Ephemeris;
use super::frame::{mean_obliquity_arcsec, nutation, ARCSEC_TO_RAD, AU_KM};
use crate::utils::math;

const DEG_TO_RAD: f64 = std::f64::consts::PI / 180.0;
const RAD_TO_DEG: f64 = 180.0 / std::f64::consts::PI;

pub const EARTH_EQUATORIAL_RADIUS_KM: f64 = 6378.1366;
/// Polar / equatorial radius ratio, WGS84.
const EARTH_FLATTENING: f64 = 0.996647180302104;
pub const EARTH_FLATTENING_SQUARED: f64 = EARTH_FLATTENING * EARTH_FLATTENING;

pub const SUN_RADIUS_AU: f64 = 695700.0 / AU_KM;
pub const MOON_RADIUS_KM: f64 = 1738.1;

/// 34′ is the almanac convention that *defines* rise and set, not a measurement.
pub const REFRACTION_NEAR_HORIZON_DEG: f64 = 34.0 / 60.0;

/// `ut_days` drives rotation (UT1), `tt_days` precession (TT).
pub fn gast_degrees(ephemeris: &Ephemeris, tt_days: f64, ut_days: f64) -> f64 {
    let theta =
        360.0 * (((0.7790572732640 + 0.00273781191135448 * ut_days) % 1.0 + (ut_days % 1.0)) % 1.0);

    let t = tt_days / 36525.0;
    let nutation = nutation(ephemeris, t);
    let true_obliquity = (mean_obliquity_arcsec(t) + nutation.deps) * ARCSEC_TO_RAD;
    let eqeq = nutation.dpsi * math::cos(true_obliquity);
    let precession = 0.014506
        + (4612.156534
            + (1.3915817 + (-0.00000044 + (-0.000029956 + -0.0000000368 * t) * t) * t) * t)
            * t;

    let gast = (theta + (eqeq + precession) / 3600.0) % 360.0;
    if gast < 0.0 {
        gast + 360.0
    } else {
        gast
    }
}

/// AU, equatorial of date; `latitude_deg` is geodetic.
pub fn observer_vector(
    latitude_deg: f64,
    longitude_deg: f64,
    elevation_m: f64,
    gast_deg: f64,
) -> [f64; 3] {
    let phi = latitude_deg * DEG_TO_RAD;
    let sin_phi = math::sin(phi);
    let cos_phi = math::cos(phi);
    let c = 1.0 / math::hypot(cos_phi, EARTH_FLATTENING * sin_phi, 0.0);
    let s = EARTH_FLATTENING_SQUARED * c;
    let height_km = elevation_m / 1000.0;
    let ach = EARTH_EQUATORIAL_RADIUS_KM * c + height_km;
    let ash = EARTH_EQUATORIAL_RADIUS_KM * s + height_km;
    let local = (gast_deg + longitude_deg) * DEG_TO_RAD;
    [
        (ach * cos_phi * math::cos(local)) / AU_KM,
        (ach * cos_phi * math::sin(local)) / AU_KM,
        (ash * sin_phi) / AU_KM,
    ]
}

pub fn ecliptic_to_equatorial(
    ephemeris: &Ephemeris,
    lon_deg: f64,
    lat_deg: f64,
    distance: f64,
    t: f64,
) -> [f64; 3] {
    let eps = (mean_obliquity_arcsec(t) + nutation(ephemeris, t).deps) * ARCSEC_TO_RAD;
    let lon = lon_deg * DEG_TO_RAD;
    let lat = lat_deg * DEG_TO_RAD;
    let cos_lat = math::cos(lat);
    let x = distance * cos_lat * math::cos(lon);
    let y = distance * cos_lat * math::sin(lon);
    let z = distance * math::sin(lat);
    let cos_eps = math::cos(eps);
    let sin_eps = math::sin(eps);
    [x, cos_eps * y - sin_eps * z, sin_eps * y + cos_eps * z]
}

/// Unrefracted, degrees; `vec` must already be topocentric.
pub fn altitude_degrees(
    vec: [f64; 3],
    latitude_deg: f64,
    longitude_deg: f64,
    gast_deg: f64,
) -> f64 {
    let phi = latitude_deg * DEG_TO_RAD;
    let local = (gast_deg + longitude_deg) * DEG_TO_RAD;
    let cos_phi = math::cos(phi);
    let zx = cos_phi * math::cos(local);
    let zy = cos_phi * math::sin(local);
    let zz = math::sin(phi);
    let length = math::hypot(vec[0], vec[1], vec[2]);
    if length == 0.0 {
        return 0.0;
    }
    let dot = (vec[0] * zx + vec[1] * zy + vec[2] * zz) / length;
    // `clamp` keeps a NaN, as `Math.max` and `Math.min` do and `f64::max` and `f64::min` do not.
    math::asin(dot.clamp(-1.0, 1.0)) * RAD_TO_DEG
}

pub fn greenwich_apparent_sidereal_degrees(ephemeris: &Ephemeris, ms: i64) -> f64 {
    gast_degrees(ephemeris, tt_days_since_j2000(ms), ut_days(ms))
}

/// Days of UTC since 2000-01-01 12:00.
pub(super) fn ut_days(ms: i64) -> f64 {
    (ms as f64 - J2000_MS as f64) / 86_400_000.0
}

/// Mean obliquity plus nutation: the ecliptic's tilt to the equator
/// [`greenwich_apparent_sidereal_degrees`] refers to.
pub fn true_obliquity_radians(ephemeris: &Ephemeris, ms: i64) -> f64 {
    let t = tt_days_since_j2000(ms) / 36525.0;
    (mean_obliquity_arcsec(t) + nutation(ephemeris, t).deps) * ARCSEC_TO_RAD
}

/// Saemundsson refraction, degrees (Meeus ch. 16). The −1° clamp guards a pole near −5.11°; the fade
/// below it keeps refraction monotonic, as the rise/set search needs.
pub fn refraction_degrees(geometric_altitude_deg: f64) -> f64 {
    if !(-90.0..=90.0).contains(&geometric_altitude_deg) && !geometric_altitude_deg.is_nan() {
        return 0.0;
    }
    let low = geometric_altitude_deg < -1.0;
    let clamped = if low { -1.0 } else { geometric_altitude_deg };
    let mut refraction = 1.02 / math::tan((clamped + 10.3 / (clamped + 5.11)) * DEG_TO_RAD) / 60.0;
    if low {
        refraction *= (geometric_altitude_deg + 90.0) / 89.0;
    }
    refraction
}

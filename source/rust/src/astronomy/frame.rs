//! VSOP87D is published of-date, so the solar path applies no precession; ELP's longitude is referred
//! to the moving ecliptic from a fixed J2000 origin.

use super::ephemeris::Ephemeris;
use super::series::nutation_iau2000::{
    NUTATION_EPS, NUTATION_EPS_ARGS, NUTATION_MAX_MULTIPLIER, NUTATION_PSI, NUTATION_PSI_ARGS,
};
use super::trig::{cos, sin};
use crate::utils::math;

pub const ARCSEC_TO_RAD: f64 = std::f64::consts::PI / 648000.0;
const TURN_ARCSEC: f64 = 1_296_000.0;

/// Km per day; retardation is applied in days of TT.
pub const KM_PER_LIGHT_DAY: f64 = 299_792.458 * 86_400.0;
/// Km, IAU 2012 definition.
pub const AU_KM: f64 = 149_597_870.7;

/// Arcseconds. Must equal [`mean_obliquity_arcsec`]'s constant term, or the chain out of the J2000
/// ecliptic and back leaves a spurious tilt.
const EPS0_ARCSEC: f64 = 84381.406;

/// Arcseconds. IAU 2006 (Hilton et al. 2006); `t` in Julian centuries of TT.
pub fn mean_obliquity_arcsec(t: f64) -> f64 {
    EPS0_ARCSEC
        + (-46.836769
            + (-0.0001831 + (0.00200340 + (-0.000000576 + -0.0000000434 * t) * t) * t) * t)
            * t
}

/// Radians, IERS Conventions 2003, in the table 5.3a/5.3b column order `NUTATION_*_ARGS` indexes into.
/// Reduced modulo a turn *before* conversion: whole turns eat a double's digits.
fn fundamental_arguments(t: f64) -> [f64; 14] {
    [
        ((485868.249036
            + (1717915923.2178 + (31.8792 + (0.051635 + -0.00024470 * t) * t) * t) * t)
            % TURN_ARCSEC)
            * ARCSEC_TO_RAD,
        ((1287104.79305 + (129596581.0481 + (-0.5532 + (0.000136 + -0.00001149 * t) * t) * t) * t)
            % TURN_ARCSEC)
            * ARCSEC_TO_RAD,
        ((335779.526232
            + (1739527262.8478 + (-12.7512 + (-0.001037 + 0.00000417 * t) * t) * t) * t)
            % TURN_ARCSEC)
            * ARCSEC_TO_RAD,
        ((1072260.70369
            + (1602961601.2090 + (-6.3706 + (0.006593 + -0.00003169 * t) * t) * t) * t)
            % TURN_ARCSEC)
            * ARCSEC_TO_RAD,
        ((450160.398036 + (-6962890.5431 + (7.4722 + (0.007702 + -0.00005939 * t) * t) * t) * t)
            % TURN_ARCSEC)
            * ARCSEC_TO_RAD,
        4.402608842 + 2608.7903141574 * t,
        3.176146697 + 1021.3285546211 * t,
        1.753470314 + 628.3075849991 * t,
        6.203480913 + 334.0612426700 * t,
        0.599546497 + 52.9690962641 * t,
        0.874016757 + 21.3299104960 * t,
        5.481293872 + 7.4781598567 * t,
        5.311886287 + 3.8133035638 * t,
        (0.02438175 + 0.00000538691 * t) * t,
    ]
}

#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Nutation {
    /// In longitude, arcseconds.
    pub dpsi: f64,
    /// In obliquity, arcseconds.
    pub deps: f64,
}

const MULTIPLE_COUNT: usize = NUTATION_MAX_MULTIPLIER + 1;

/// `sin(k·aᵢ)` and `cos(k·aᵢ)` as `[argument][|k|]`; only non-negative `k` is stored.
struct Multiples {
    sin: [[f64; MULTIPLE_COUNT]; 14],
    cos: [[f64; MULTIPLE_COUNT]; 14],
}

fn multiple_tables(arguments: &[f64; 14]) -> Multiples {
    let mut tables = Multiples {
        sin: [[0.0; MULTIPLE_COUNT]; 14],
        cos: [[1.0; MULTIPLE_COUNT]; 14],
    };
    for (a, &argument) in arguments.iter().enumerate() {
        let sin1 = sin(argument);
        let cos1 = cos(argument);
        let mut sin_k = sin1;
        let mut cos_k = cos1;
        for k in 1..MULTIPLE_COUNT {
            tables.sin[a][k] = sin_k;
            tables.cos[a][k] = cos_k;
            let next_sin = sin_k * cos1 + cos_k * sin1;
            cos_k = cos_k * cos1 - sin_k * sin1;
            sin_k = next_sin;
        }
    }
    tables
}

/// Arcseconds; every argument is an integer combination of the 14 fundamentals.
fn sum_nutation(coefficients: &[f64], multipliers: &[i8], multiples: &Multiples, t: f64) -> f64 {
    let mut total = 0.0;
    for (term, row) in coefficients
        .chunks_exact(3)
        .zip(multipliers.chunks_exact(14))
    {
        let mut arg_sin = 0.0;
        let mut arg_cos = 1.0;
        for (k, &multiplier) in row.iter().enumerate() {
            if multiplier == 0 {
                continue;
            }
            let index = usize::from(multiplier.unsigned_abs());
            let term_cos = multiples.cos[k][index];
            let term_sin = if multiplier < 0 {
                -multiples.sin[k][index]
            } else {
                multiples.sin[k][index]
            };
            let next_sin = arg_sin * term_cos + arg_cos * term_sin;
            arg_cos = arg_cos * term_cos - arg_sin * term_sin;
            arg_sin = next_sin;
        }
        let value = term[0] * arg_sin + term[1] * arg_cos;
        total += if term[2] == 0.0 { value } else { value * t };
    }
    total
}

/// Arcseconds, truncated IAU 2000A. Memoized on *exact* equality of `t` (never bucketed), so a result
/// can never depend on call order.
pub fn nutation(ephemeris: &Ephemeris, t: f64) -> Nutation {
    ephemeris.nutation.get(t, || {
        let multiples = multiple_tables(&fundamental_arguments(t));
        Nutation {
            dpsi: sum_nutation(&NUTATION_PSI, &NUTATION_PSI_ARGS, &multiples, t),
            deps: sum_nutation(&NUTATION_EPS, &NUTATION_EPS_ARGS, &multiples, t),
        }
    })
}

// `elp82b.f`'s closing precession matrix, verbatim from the subroutine.
const ELP_P0: f64 = 0.10180391e-4;
const ELP_P1: f64 = 0.47020439e-6;
const ELP_P2: f64 = -0.5417367e-9;
const ELP_P3: f64 = -0.2507948e-11;
const ELP_P4: f64 = 0.463486e-14;
const ELP_Q0: f64 = -0.113469002e-3;
const ELP_Q1: f64 = 0.12372674e-6;
const ELP_Q2: f64 = 0.1265417e-8;
const ELP_Q3: f64 = -0.1371808e-11;
const ELP_Q4: f64 = -0.320334e-14;

/// A pure rotation: the length of the result equals `dist`, so a longitude-only caller may pass any
/// radius. `lon` is radians from the inertial J2000 origin; `t`, Julian centuries of TT.
pub fn elp_to_ecliptic_of_date(lon: f64, lat: f64, dist: f64, t: f64) -> [f64; 3] {
    let cl = dist * math::cos(lat);
    let x0 = cl * math::cos(lon);
    let y0 = cl * math::sin(lon);
    let z0 = dist * math::sin(lat);

    let mut pw = (ELP_P0 + (ELP_P1 + (ELP_P2 + (ELP_P3 + ELP_P4 * t) * t) * t) * t) * t;
    let mut qw = (ELP_Q0 + (ELP_Q1 + (ELP_Q2 + (ELP_Q3 + ELP_Q4 * t) * t) * t) * t) * t;
    let ra = 2.0 * (1.0 - pw * pw - qw * qw).sqrt();
    let pwqw = 2.0 * pw * qw;
    let pw2 = 1.0 - 2.0 * pw * pw;
    let qw2 = 1.0 - 2.0 * qw * qw;
    pw *= ra;
    qw *= ra;
    let mut x = pw2 * x0 + pwqw * y0 + pw * z0;
    let mut y = pwqw * x0 + qw2 * y0 - qw * z0;
    let mut z = -pw * x0 + qw * y0 + (pw2 + qw2 - 1.0) * z0;

    let c = math::cos(EPS0_ARCSEC * ARCSEC_TO_RAD);
    let s = math::sin(EPS0_ARCSEC * ARCSEC_TO_RAD);
    let ty = c * y - s * z;
    z = s * y + c * z;
    y = ty;

    let zeta = (2306.083227
        + (0.2988499 + (0.01801828 + (-0.000005971 + -0.0000003173 * t) * t) * t) * t)
        * t;
    let z_a = (2306.077181
        + (1.0927348 + (0.01826837 + (-0.000028596 + -0.0000002904 * t) * t) * t) * t)
        * t;
    let theta = (2004.191903
        + (-0.4294934 + (-0.04182264 + (-0.000007089 + -0.0000001274 * t) * t) * t) * t)
        * t;

    let c = math::cos(zeta * ARCSEC_TO_RAD);
    let s = math::sin(zeta * ARCSEC_TO_RAD);
    let tx = c * x - s * y;
    y = s * x + c * y;
    x = tx;

    let c = math::cos(theta * ARCSEC_TO_RAD);
    let s = math::sin(theta * ARCSEC_TO_RAD);
    let tx = c * x - s * z;
    z = s * x + c * z;
    x = tx;

    let c = math::cos(z_a * ARCSEC_TO_RAD);
    let s = math::sin(z_a * ARCSEC_TO_RAD);
    let tx = c * x - s * y;
    y = s * x + c * y;
    x = tx;

    let eps = mean_obliquity_arcsec(t) * ARCSEC_TO_RAD;
    let c = math::cos(eps);
    let s = math::sin(eps);
    [x, c * y + s * z, -s * y + c * z]
}

/// Arcseconds. VSOP dynamical frame → FK5, Bretagnon & Francou (1988).
pub const VSOP_TO_FK5_ARCSEC: f64 = -0.09033;
pub const VSOP_TO_FK5_LAT_ARCSEC: f64 = 0.03916;

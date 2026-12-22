use std::f64::consts::PI;

use super::lagna::compute_lagna;
use crate::astronomy::ayanamsa::compute_ayanamsa;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::topocentric::{greenwich_apparent_sidereal_degrees, true_obliquity_radians};
use crate::i18n::resolver::resolve_masa_name;
use crate::jsnum::to_fixed;
use crate::types::{
    AyanamsaType, BhavaChart, BirthChartOptions, GeoLocation, HouseInfo, HouseSystem, LagnaInfo,
    Language, PanchangError, PanchangErrorCode, RashiInfo,
};
use crate::utils::angle::{deg_to_rad, normalize360, rad_to_deg};
use crate::utils::math;
use crate::utils::validation::{validate_date, validate_location, Years};

const TWO_PI: f64 = 2.0 * PI;
/// The fixed-point step slows toward the polar circle: 60 steps settle every cusp to |φ| ≈ 66.2°, and up
/// to 93 are needed just below 90° - ε, where every cusp still exists. Beyond the circle the old cap
/// stands, so no error there changes.
const PLACIDUS_MAX_STEPS: i32 = 60;
const PLACIDUS_MAX_STEPS_BELOW_POLAR_CIRCLE: i32 = 200;

/// The 12 house cusps (bhavas): whole-sign (default), equal, Placidus.
///
/// `CIRCUMPOLAR` when a Placidus intermediate cusp is circumpolar and `PLACIDUS_DIVERGED` when its
/// iteration does not settle; both happen only beyond the polar circles (|φ| > 90° - ε, about 66.56°),
/// where whole-sign and equal still work.
pub fn compute_bhava(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<BhavaChart, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;
    // The lagna alone, resolved as `compute_natal_basis` resolves it: the cusps never read the planets,
    // and the lagna raises every error the planets would, first.
    let ayanamsa_type = options.ayanamsa.unwrap_or(AyanamsaType::Lahiri);
    let lang = options.language;
    let lagna = compute_lagna(ephemeris, birth_date, location, ayanamsa_type, lang)?;
    bhava_from_basis(
        ephemeris,
        birth_date,
        location,
        ayanamsa_type,
        lang,
        &lagna,
        options.house_system.unwrap_or(HouseSystem::WholeSign),
    )
}

/// The parts of a `NatalBasis` are given one by one: [`compute_bhava`] has no planets to make one from.
pub fn bhava_from_basis(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa_type: AyanamsaType,
    lang: Language,
    lagna: &LagnaInfo,
    system: HouseSystem,
) -> Result<BhavaChart, PanchangError> {
    let asc_sidereal = lagna.sidereal_longitude;

    let lst_deg = normalize360(
        greenwich_apparent_sidereal_degrees(ephemeris, birth_date) + location.longitude,
    );
    let epsilon_rad = true_obliquity_radians(ephemeris, birth_date);
    let mc_tropical = compute_mc_tropical(lst_deg, epsilon_rad);
    let ayanamsa = compute_ayanamsa(birth_date, ayanamsa_type)?;
    let mc_sidereal = normalize360(mc_tropical - ayanamsa);

    let cusp_longitudes = build_cusps(
        system,
        asc_sidereal,
        mc_tropical,
        ayanamsa,
        lst_deg,
        location.latitude,
        epsilon_rad,
    )?;

    let houses = (1..)
        .zip(cusp_longitudes)
        .map(|(house, lon)| {
            let rashi_index = (lon / 30.0).floor() as i32;
            HouseInfo {
                house,
                cusp_longitude: lon,
                rashi: RashiInfo {
                    index: rashi_index,
                    name: resolve_masa_name(rashi_index, lang),
                },
                degree_in_rashi: lon - f64::from(rashi_index) * 30.0,
            }
        })
        .collect();

    Ok(BhavaChart {
        system,
        houses,
        ascendant_longitude: asc_sidereal,
        mc_longitude: mc_sidereal,
    })
}

fn build_cusps(
    system: HouseSystem,
    asc_sidereal: f64,
    mc_tropical: f64,
    ayanamsa: f64,
    lst_deg: f64,
    latitude_deg: f64,
    epsilon_rad: f64,
) -> Result<[f64; 12], PanchangError> {
    match system {
        HouseSystem::WholeSign => {
            let asc_rashi_start = (asc_sidereal / 30.0).floor() * 30.0;
            Ok(std::array::from_fn(|i| {
                normalize360(asc_rashi_start + i as f64 * 30.0)
            }))
        }
        HouseSystem::Equal => Ok(std::array::from_fn(|i| {
            normalize360(asc_sidereal + i as f64 * 30.0)
        })),
        HouseSystem::PlacidusKp => {
            placidus_cusps(mc_tropical, ayanamsa, lst_deg, latitude_deg, epsilon_rad)
        }
    }
}

fn compute_mc_tropical(lst_deg: f64, epsilon_rad: f64) -> f64 {
    let theta = deg_to_rad(lst_deg);
    let mc = math::atan2(math::sin(theta), math::cos(theta) * math::cos(epsilon_rad));
    normalize360(rad_to_deg(mc))
}

fn placidus_cusps(
    mc_tropical: f64,
    ayanamsa: f64,
    lst_deg: f64,
    latitude_deg: f64,
    epsilon_rad: f64,
) -> Result<[f64; 12], PanchangError> {
    let theta_rad = deg_to_rad(lst_deg);
    let phi_rad = deg_to_rad(latitude_deg);

    let asc_tropical = compute_asc_tropical(theta_rad, phi_rad, epsilon_rad);

    // In this order: the first cusp that fails gives the error.
    let solve =
        |cusp, guess| solve_placidus(cusp, theta_rad, phi_rad, epsilon_rad, normalize360(guess));
    let cusp11 = solve(PlacidusCusp::Eleventh, mc_tropical + 30.0)?;
    let cusp12 = solve(PlacidusCusp::Twelfth, mc_tropical + 60.0)?;
    let cusp2 = solve(PlacidusCusp::Second, asc_tropical + 30.0)?;
    let cusp3 = solve(PlacidusCusp::Third, asc_tropical + 60.0)?;

    let trop = [
        asc_tropical,
        cusp2,
        cusp3,
        normalize360(mc_tropical + 180.0),
        normalize360(cusp11 + 180.0),
        normalize360(cusp12 + 180.0),
        normalize360(asc_tropical + 180.0),
        normalize360(cusp2 + 180.0),
        normalize360(cusp3 + 180.0),
        mc_tropical,
        cusp11,
        cusp12,
    ];

    Ok(trop.map(|t| normalize360(t - ayanamsa)))
}

fn compute_asc_tropical(theta_rad: f64, phi_rad: f64, epsilon_rad: f64) -> f64 {
    let num = math::cos(theta_rad);
    let den = -math::sin(epsilon_rad) * math::tan(phi_rad)
        - math::cos(epsilon_rad) * math::sin(theta_rad);
    normalize360(rad_to_deg(math::atan2(num, den)))
}

/// The cusps that are solved for; the others are opposite one of them, or an angle.
#[derive(Clone, Copy)]
enum PlacidusCusp {
    Second = 2,
    Third = 3,
    Eleventh = 11,
    Twelfth = 12,
}

fn solve_placidus(
    cusp: PlacidusCusp,
    theta_rad: f64,
    phi_rad: f64,
    epsilon_rad: f64,
    initial_guess_deg: f64,
) -> Result<f64, PanchangError> {
    let mut lambda_rad = deg_to_rad(initial_guess_deg);
    let tan_phi = math::tan(phi_rad);
    let sin_eps = math::sin(epsilon_rad);
    let cos_eps = math::cos(epsilon_rad);
    let tol_rad = deg_to_rad(1e-7);
    let max_steps = if (tan_phi * math::tan(epsilon_rad)).abs() < 1.0 {
        PLACIDUS_MAX_STEPS_BELOW_POLAR_CIRCLE
    } else {
        PLACIDUS_MAX_STEPS
    };

    for _ in 0..max_steps {
        let sin_lambda = math::sin(lambda_rad);
        let cos_lambda = math::cos(lambda_rad);
        let alpha = math::atan2(sin_lambda * cos_eps, cos_lambda);
        let delta = math::asin(sin_lambda * sin_eps);

        let cos_arg = -tan_phi * math::tan(delta);
        if cos_arg <= -1.0 || cos_arg >= 1.0 {
            return Err(PanchangError::new(
                format!(
                    "Placidus cusp {} undefined at latitude {}° (circumpolar). Use 'whole-sign' or 'equal'.",
                    cusp as i32,
                    to_fixed(rad_to_deg(phi_rad), 2)
                ),
                PanchangErrorCode::Circumpolar,
            ));
        }
        let sda = math::acos(cos_arg);
        let sna = PI - sda;

        let target_alpha = match cusp {
            PlacidusCusp::Eleventh => theta_rad + sda / 3.0,
            PlacidusCusp::Twelfth => theta_rad + 2.0 * sda / 3.0,
            PlacidusCusp::Second => theta_rad + sda + sna / 3.0,
            PlacidusCusp::Third => theta_rad + sda + 2.0 * sna / 3.0,
        };

        let mut d_alpha = target_alpha - alpha;
        d_alpha = ((d_alpha + PI) % TWO_PI + TWO_PI) % TWO_PI - PI;

        lambda_rad += d_alpha;
        if d_alpha.abs() < tol_rad {
            return Ok(normalize360(rad_to_deg(lambda_rad)));
        }
    }
    Err(PanchangError::new(
        format!("Placidus cusp {} did not converge", cusp as i32),
        PanchangErrorCode::PlacidusDiverged,
    ))
}

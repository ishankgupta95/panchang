use std::collections::BTreeMap;

use super::bhava::bhava_from_basis;
use super::natal_basis::{compute_natal_basis, graha_list, NatalBasis};
use crate::astronomy::ephemeris::Ephemeris;
use crate::i18n::resolver::resolve_masa_name;
use crate::types::{
    BirthChart, BirthChartOptions, Divisional, DivisionalChart, GeoLocation, GrahaName,
    HouseSystem, PanchangError, PanchangErrorCode, PlanetPlacement, RashiInfo,
};
use crate::utils::angle::normalize360;

/// Natal D1 (Rashi) chart: sidereal lagna, bhava cusps, 9 grahas. Whole-sign houses by default.
pub fn compute_rashi_chart(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<BirthChart, PanchangError> {
    let basis = compute_natal_basis(ephemeris, birth_date, location, options)?;
    rashi_chart_from_basis(ephemeris, &basis, options)
}

pub fn rashi_chart_from_basis(
    ephemeris: &Ephemeris,
    basis: &NatalBasis,
    options: &BirthChartOptions,
) -> Result<BirthChart, PanchangError> {
    let bhava = bhava_from_basis(
        ephemeris,
        basis.birth_date,
        &basis.location,
        basis.ayanamsa_type,
        basis.lang,
        &basis.lagna,
        options.house_system.unwrap_or(HouseSystem::WholeSign),
    )?;
    let cusps: Vec<f64> = bhava.houses.iter().map(|h| h.cusp_longitude).collect();

    let planets: Vec<PlanetPlacement> = graha_list(basis)
        .into_iter()
        .map(|pos| PlanetPlacement {
            planet: pos.planet,
            longitude: pos.sidereal_longitude,
            rashi: pos.rashi.clone(),
            degree_in_rashi: pos.degree_in_rashi,
            house: house_of_longitude(pos.sidereal_longitude, &cusps),
            is_retrograde: pos.is_retrograde,
        })
        .collect();

    Ok(BirthChart {
        divisional: "D1".into(),
        lagna: basis.lagna.clone(),
        bhava,
        by_planet: index_planets(&planets),
        planets,
    })
}

pub fn index_planets(planets: &[PlanetPlacement]) -> BTreeMap<GrahaName, PlanetPlacement> {
    planets.iter().map(|p| (p.planet, p.clone())).collect()
}

/// The placement of a graha, which a chart made by hand can lack. The TypeScript ends with a `TypeError`.
pub(super) fn placed(
    chart: &BirthChart,
    planet: GrahaName,
) -> Result<&PlanetPlacement, PanchangError> {
    { chart.by_planet.get(&planet) }.ok_or_else(|| {
        PanchangError::new(
            format!("the chart has no {planet}"),
            PanchangErrorCode::InvalidInput,
        )
    })
}

/// Which house `rashi` is when `from` is the first. Worked out wide, as a chart made by hand can have any
/// index.
pub(super) fn house_from(from: i32, rashi: i32) -> i32 {
    ((i64::from(rashi) - i64::from(from) + 12) % 12 + 1) as i32
}

/// D9 (Navamsa) chart: nine 3°20' arcs per rashi, whole-sign houses from the navamsa lagna.
pub fn compute_navamsa(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<DivisionalChart, PanchangError> {
    let basis = compute_natal_basis(ephemeris, birth_date, location, options)?;
    Ok(navamsa_from_basis(&basis))
}

pub fn navamsa_from_basis(basis: &NatalBasis) -> DivisionalChart {
    varga_chart(basis, Divisional::D9, navamsa_longitude)
}

/// The varga whose rule is `transform`. The TypeScript writes this out in `navamsaFromBasis` and again in
/// `divisionalChartFromBasis`.
pub(super) fn varga_chart(
    basis: &NatalBasis,
    divisional: Divisional,
    transform: fn(f64) -> f64,
) -> DivisionalChart {
    let lang = basis.lang;
    let lagna_lon = transform(basis.lagna.sidereal_longitude);
    let lagna_rashi = (lagna_lon / 30.0).floor() as i32;

    let planets = graha_list(basis)
        .into_iter()
        .map(|pos| {
            let lon = transform(pos.sidereal_longitude);
            let rashi = (lon / 30.0).floor() as i32;
            PlanetPlacement {
                planet: pos.planet,
                longitude: lon,
                rashi: RashiInfo {
                    index: rashi,
                    name: resolve_masa_name(rashi, lang),
                },
                degree_in_rashi: lon - f64::from(rashi) * 30.0,
                house: ((rashi - lagna_rashi + 12) % 12) + 1,
                is_retrograde: pos.is_retrograde,
            }
        })
        .collect();

    DivisionalChart {
        divisional,
        lagna_rashi: RashiInfo {
            index: lagna_rashi,
            name: resolve_masa_name(lagna_rashi, lang),
        },
        planets,
    }
}

const NAV_SPAN: f64 = 30.0 / 9.0;

pub(super) fn navamsa_longitude(sidereal_lon: f64) -> f64 {
    let rashi = (sidereal_lon / 30.0).floor() as i32;
    let deg_in_rashi = sidereal_lon - f64::from(rashi) * 30.0;
    let nav_idx_in_rashi = ((deg_in_rashi / NAV_SPAN).floor() as i32).min(8);
    let start_offset = match rashi % 3 {
        0 => 0,
        1 => 8,
        _ => 4,
    };
    let nav_rashi = (rashi + start_offset + nav_idx_in_rashi) % 12;
    let deg_in_nav_rashi = ((deg_in_rashi % NAV_SPAN) * 30.0) / NAV_SPAN;
    normalize360(f64::from(nav_rashi) * 30.0 + deg_in_nav_rashi)
}

fn house_of_longitude(lambda: f64, cusps: &[f64]) -> i32 {
    for i in 0..12 {
        let start = cusps[i];
        let end = cusps[(i + 1) % 12];
        let inside = if start <= end {
            lambda >= start && lambda < end
        } else {
            lambda >= start || lambda < end
        };
        if inside {
            return i as i32 + 1;
        }
    }
    1
}

use std::collections::BTreeMap;

use super::bhava::compute_bhava;
use super::charts::house_from;
use super::dasha::{DASHA_ORDER, DASHA_YEARS, NAKSHATRA_LORD};
use super::doshas::rashi_lord_name;
use crate::astronomy::ephemeris::Ephemeris;
use crate::types::{
    AyanamsaType, BirthChart, BirthChartOptions, DashaLord, GeoLocation, GrahaName, HouseSystem,
    KpCuspalSubLords, KpSignificators, KpSubLordInfo, PanchangError, PanchangErrorCode,
};
use crate::utils::angle::normalize360;
use crate::utils::constants::{nakshatra_of, NAKSHATRA_SPAN};
use crate::utils::validation::{validate_date, validate_location, Years};

const fn dasha_lord_to_graha(lord: DashaLord) -> GrahaName {
    match lord {
        DashaLord::Ketu => GrahaName::Ketu,
        DashaLord::Venus => GrahaName::Venus,
        DashaLord::Sun => GrahaName::Sun,
        DashaLord::Moon => GrahaName::Moon,
        DashaLord::Mars => GrahaName::Mars,
        DashaLord::Rahu => GrahaName::Rahu,
        DashaLord::Jupiter => GrahaName::Jupiter,
        DashaLord::Saturn => GrahaName::Saturn,
        DashaLord::Mercury => GrahaName::Mercury,
    }
}

pub(super) fn sub_width(lord: DashaLord) -> f64 {
    (DASHA_YEARS[lord as usize] / 120.0) * NAKSHATRA_SPAN
}

fn sub_lord_at_offset(deg_in_nak: f64, star_lord: DashaLord) -> DashaLord {
    let star_lord_idx = star_lord as usize;
    let mut cum = 0.0;
    for i in 0..9 {
        let lord = DASHA_ORDER[(star_lord_idx + i) % 9];
        cum += sub_width(lord);
        if deg_in_nak < cum {
            return lord;
        }
    }
    DASHA_ORDER[(star_lord_idx + 8) % 9]
}

/// KP-Paddhati sub-lord of a sidereal longitude: the nakshatra split into 9
/// sub-portions proportional to the Vimshottari dasha years, starting from the
/// nakshatra's own lord. A non-finite longitude has no KP reading and gives `INVALID_INPUT`, where the
/// TypeScript gives a result without lords.
pub fn compute_kp_sub_lord(sidereal_longitude: f64) -> Result<KpSubLordInfo, PanchangError> {
    if !sidereal_longitude.is_finite() {
        return Err(PanchangError::new(
            "siderealLongitude must be finite",
            PanchangErrorCode::InvalidInput,
        ));
    }
    let lon = normalize360(sidereal_longitude);
    let rashi = (lon / 30.0).floor() as i32;
    let nak_idx = nakshatra_of(lon);
    let deg_in_nak = lon - f64::from(nak_idx) * NAKSHATRA_SPAN;

    let star_lord = NAKSHATRA_LORD[nak_idx as usize];
    Ok(KpSubLordInfo {
        longitude: lon,
        rashi,
        nakshatra: nak_idx,
        sign_lord: rashi_lord_name(rashi)?,
        star_lord,
        sub_lord: sub_lord_at_offset(deg_in_nak, star_lord),
    })
}

/// KP cuspal sub-lords for the 12 Placidus-KP cusps; the house system is forced to
/// `PlacidusKp` over any caller value, and the ayanamsa defaults to `Krishnamurti`.
pub fn compute_kp_cuspal_sub_lords(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<KpCuspalSubLords, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;

    let kp_options = BirthChartOptions {
        ayanamsa: options.ayanamsa.or(Some(AyanamsaType::Krishnamurti)),
        house_system: Some(HouseSystem::PlacidusKp),
        ..*options
    };
    let bhava = compute_bhava(ephemeris, birth_date, location, &kp_options)?;

    let sub_lords = { bhava.houses.iter() }.map(|h| compute_kp_sub_lord(h.cusp_longitude));
    Ok(KpCuspalSubLords {
        cusps: sub_lords.collect::<Result<_, _>>()?,
    })
}

/// The 4-fold KP significators, keyed both by planet and by house. A planet longitude outside [0, 360) is
/// wrapped into it; a non-finite one gives that planet no star lord. `INVALID_INPUT` for a chart with a
/// house that is not one of the 12.
pub fn compute_kp_significators(chart: &BirthChart) -> Result<KpSignificators, PanchangError> {
    // By graha.
    let mut planet_house: [Option<i32>; 9] = [None; 9];
    let mut planet_star_lord: [Option<GrahaName>; 9] = [None; 9];
    for p in &chart.planets {
        planet_house[p.planet as usize] = Some(p.house);
        planet_star_lord[p.planet as usize] = p.longitude.is_finite().then(|| {
            let nak_idx = nakshatra_of(normalize360(p.longitude));
            dasha_lord_to_graha(NAKSHATRA_LORD[nak_idx as usize])
        });
    }

    // Rahu and Ketu own none.
    let mut planet_owned_houses: [Vec<i32>; 9] = Default::default();
    for rashi in 0..12 {
        let owner = rashi_lord_name(rashi)?;
        planet_owned_houses[owner as usize].push(house_from(chart.lagna.rashi.index, rashi));
    }

    let mut by_planet = BTreeMap::new();
    let mut by_house: BTreeMap<i32, Vec<GrahaName>> = (1..=12).map(|h| (h, Vec::new())).collect();
    for &planet in GrahaName::ALL {
        let mut houses = Vec::new();
        for graha in [Some(planet), planet_star_lord[planet as usize]] {
            let Some(graha) = graha else { continue };
            houses.extend(planet_house[graha as usize]);
            houses.extend(&planet_owned_houses[graha as usize]);
        }
        houses.sort_unstable();
        houses.dedup();

        for house in &houses {
            let signified_by = by_house.get_mut(house).ok_or_else(|| {
                PanchangError::new(
                    format!("a house must be integer in [1, 12], got {house}"),
                    PanchangErrorCode::InvalidInput,
                )
            })?;
            signified_by.push(planet);
        }
        by_planet.insert(planet, houses);
    }

    Ok(KpSignificators {
        by_planet,
        by_house,
    })
}

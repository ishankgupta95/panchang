use super::lagna::compute_lagna;
use super::planets::compute_planetary_positions;
use crate::astronomy::ephemeris::Ephemeris;
use crate::i18n::resolver::{resolve_masa_name, resolve_nakshatra_name};
use crate::types::{
    AyanamsaType, BirthChartOptions, GeoLocation, GrahaPosition, LagnaInfo, Language, NodeType,
    PanchangError, PlanetaryPositions,
};
use crate::utils::validation::{validate_date, validate_location, Years};

/// What every chart of one birth starts from.
#[derive(Clone, Debug, PartialEq)]
pub struct NatalBasis {
    pub birth_date: i64,
    pub location: GeoLocation,
    pub ayanamsa_type: AyanamsaType,
    pub lang: Language,
    pub node_type: NodeType,
    pub lagna: LagnaInfo,
    pub positions: PlanetaryPositions,
}

pub fn compute_natal_basis(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<NatalBasis, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;

    let ayanamsa_type = options.ayanamsa.unwrap_or(AyanamsaType::Lahiri);
    let lang = options.language;
    let node_type = options.node_type;

    Ok(NatalBasis {
        birth_date,
        location: *location,
        ayanamsa_type,
        lang,
        node_type,
        lagna: compute_lagna(ephemeris, birth_date, location, ayanamsa_type, lang)?,
        positions: compute_planetary_positions(
            ephemeris,
            birth_date,
            ayanamsa_type,
            &|idx| resolve_nakshatra_name(idx, lang),
            &|idx| resolve_masa_name(idx, lang),
            node_type,
        )?,
    })
}

/// Sun to Ketu; each position has its own name.
pub fn graha_list(basis: &NatalBasis) -> [&GrahaPosition; 9] {
    let p = &basis.positions;
    [
        &p.sun, &p.moon, &p.mars, &p.mercury, &p.jupiter, &p.venus, &p.saturn, &p.rahu, &p.ketu,
    ]
}

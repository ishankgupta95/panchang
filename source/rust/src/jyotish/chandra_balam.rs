use crate::i18n::resolver::get_translations;
use crate::types::{
    ChandraBalamInfo, ChandraBalamQuality, Language, PanchangError, PanchangErrorCode,
};

/// Shubha houses from janma rashi; the rest are Ashubha.
const STRONG_HOUSES: [i32; 6] = [1, 3, 6, 7, 10, 11];

/// The transit Moon's favorability from the native's janma rashi; both rashi indices are 0 = Mesha … 11 =
/// Meena, and any other is an error.
pub fn compute_chandra_balam(
    janma_rashi_index: i32,
    transit_moon_rashi_index: i32,
    lang: Language,
) -> Result<ChandraBalamInfo, PanchangError> {
    for (name, index) in [
        ("janmaRashiIndex", janma_rashi_index),
        ("transitMoonRashiIndex", transit_moon_rashi_index),
    ] {
        if !(0..=11).contains(&index) {
            return Err(PanchangError::new(
                format!("{name} must be integer in [0, 11], got {index}"),
                PanchangErrorCode::InvalidInput,
            ));
        }
    }

    let house = ((transit_moon_rashi_index - janma_rashi_index + 12) % 12) + 1;
    let names = &get_translations(lang).chandra_balam_names;
    let (quality, english_name, name) = if STRONG_HOUSES.contains(&house) {
        (ChandraBalamQuality::Strong, "Shubha", names.shubha)
    } else {
        (ChandraBalamQuality::Weak, "Ashubha", names.ashubha)
    };

    Ok(ChandraBalamInfo {
        house,
        quality,
        english_name: english_name.into(),
        name: name.into(),
    })
}

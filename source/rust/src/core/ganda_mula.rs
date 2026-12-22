use crate::i18n::resolver::resolve_nakshatra_name;
use crate::types::{GandaMulaInfo, GandaMulaSeverity, Language, PanchangError};
use crate::utils::validation::assert_nakshatra_index;

/// The 6 "root" (gaṇḍānta-mūla) nakshatras classed inauspicious for new beginnings (Muhurta-chintamani
/// Ch. 4 / BPHS Ch. 71).
fn ganda_mula_severity(nakshatra_index: i32) -> Option<GandaMulaSeverity> {
    match nakshatra_index {
        0 => Some(GandaMulaSeverity::Mild),    // Ashwini
        8 => Some(GandaMulaSeverity::Mild),    // Ashlesha
        9 => Some(GandaMulaSeverity::Mild),    // Magha
        17 => Some(GandaMulaSeverity::Severe), // Jyeshtha
        18 => Some(GandaMulaSeverity::Severe), // Mula
        26 => Some(GandaMulaSeverity::Mild),   // Revati
        _ => None,
    }
}

/// Whether the Moon sits in a Ganda Mula nakshatra, with its severity.
pub fn compute_ganda_mula(
    current_nakshatra_index: i32,
    lang: Language,
) -> Result<GandaMulaInfo, PanchangError> {
    assert_nakshatra_index(current_nakshatra_index, "currentNakshatraIndex")?;

    Ok(match ganda_mula_severity(current_nakshatra_index) {
        None => GandaMulaInfo::Inactive,
        Some(severity) => GandaMulaInfo::Active {
            nakshatra_name: resolve_nakshatra_name(current_nakshatra_index, lang),
            severity,
        },
    })
}

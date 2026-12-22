use crate::types::{PanchakaType, PanchangError};
use crate::utils::search::solve_angle_crossing;
use crate::utils::validation::{assert_vara_index, validate_date, Years};

/// Panchaka begins at Dhanishtha's 3rd pada.
const PANCHAKA_START_DEG: f64 = 300.0;

/// Panchaka: the Moon in the last five nakshatras, Dhanishtha's 3rd pada to the 360° wrap.
pub fn compute_panchaka(sidereal_moon: f64) -> bool {
    sidereal_moon >= PANCHAKA_START_DEG
}

/// No source names a Panchaka for Wednesday or Thursday, hence `Samanya` there.
const PANCHAKA_TYPE_BY_ONSET_VARA: [PanchakaType; 7] = [
    PanchakaType::Roga,
    PanchakaType::Raja,
    PanchakaType::Agni,
    PanchakaType::Samanya,
    PanchakaType::Samanya,
    PanchakaType::Chora,
    PanchakaType::Mrityu,
];

/// Classify a Panchaka spell from the vara of the Hindu day it began on, 0 = Sunday.
pub fn classify_panchaka(onset_vara_index: i32) -> Result<PanchakaType, PanchangError> {
    assert_vara_index(onset_vara_index, "onsetVaraIndex")?;
    Ok(PANCHAKA_TYPE_BY_ONSET_VARA[onset_vara_index as usize])
}

/// Whether a Panchaka type carries a dosha: false only for `Samanya`.
pub fn is_panchaka_dosha(r#type: PanchakaType) -> bool {
    r#type != PanchakaType::Samanya
}

/// The instant the running Panchaka spell began; `None` when it was not active at `reference_ms`.
pub fn find_panchaka_onset(
    reference_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
) -> Result<Option<i64>, PanchangError> {
    validate_date(reference_ms, Years::Any)?;
    if !compute_panchaka(get_moon(reference_ms)) {
        return Ok(None);
    }

    let lo_ms = reference_ms - 7 * 86_400_000;
    if compute_panchaka(get_moon(lo_ms)) {
        return Ok(None);
    }

    Ok(solve_angle_crossing(
        lo_ms as f64,
        reference_ms as f64,
        PANCHAKA_START_DEG,
        get_moon,
        &|ms| !compute_panchaka(get_moon(ms)),
    ))
}

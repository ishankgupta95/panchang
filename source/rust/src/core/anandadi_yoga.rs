use crate::i18n::resolver::resolve_anandadi_yoga_name;
use crate::types::{AnandadiYogaInfo, Language, PanchangError};
use crate::utils::constants::{ANANDADI_QUALITY, ANANDADI_TABLE};
use crate::utils::validation::{assert_nakshatra_index, assert_vara_index};

/// Anandadi Yoga: the 28-name weekday × nakshatra cycle of Muhurta-chintamani Ch. 4, reduced to 27
/// nakshatras in [`ANANDADI_TABLE`] by eliding Abhijit.
pub fn compute_anandadi_yoga(
    vara_index: i32,
    nakshatra_index: i32,
    lang: Language,
) -> Result<AnandadiYogaInfo, PanchangError> {
    assert_vara_index(vara_index, "vara index")?;
    assert_nakshatra_index(nakshatra_index, "nakshatra index")?;

    let index = ANANDADI_TABLE[vara_index as usize][nakshatra_index as usize];
    Ok(AnandadiYogaInfo {
        index,
        name: resolve_anandadi_yoga_name(index, lang),
        quality: ANANDADI_QUALITY[index as usize],
    })
}

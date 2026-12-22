use crate::i18n::resolver::get_translations;
use crate::types::{Language, PanchangError, TarabalaInfo, TarabalaQuality};
use crate::utils::constants::TOTAL_NAKSHATRAS;
use crate::utils::validation::assert_nakshatra_index;

const TARA_ENGLISH_NAMES: [&str; 9] = [
    "Janma",
    "Sampat",
    "Vipat",
    "Kshema",
    "Pratyari",
    "Sadhaka",
    "Vadha",
    "Mitra",
    "Ati-Mitra",
];

/// Vipat, Pratyari and Vadha: the inauspicious taras of the Smarta listing.
const INAUSPICIOUS_TARAS: [i32; 3] = [2, 4, 6];

/// The transit Moon's tara relative to the native's janma nakshatra. Both indices are 0 = Ashwini … 26 =
/// Revati, and any other is an error.
pub fn compute_tarabala(
    janma_nakshatra_index: i32,
    transit_nakshatra_index: i32,
    lang: Language,
) -> Result<TarabalaInfo, PanchangError> {
    assert_nakshatra_index(janma_nakshatra_index, "janmaNakshatraIndex")?;
    assert_nakshatra_index(transit_nakshatra_index, "transitNakshatraIndex")?;

    let tara_index = (transit_nakshatra_index - janma_nakshatra_index + TOTAL_NAKSHATRAS) % 9;
    let names = &get_translations(lang).tarabala_names;
    let names = [
        names.janma,
        names.sampat,
        names.vipat,
        names.kshema,
        names.pratyari,
        names.sadhaka,
        names.vadha,
        names.mitra,
        names.ati_mitra,
    ];
    let quality = if INAUSPICIOUS_TARAS.contains(&tara_index) {
        TarabalaQuality::Inauspicious
    } else {
        TarabalaQuality::Auspicious
    };

    Ok(TarabalaInfo {
        tara_index,
        english_name: TARA_ENGLISH_NAMES[tara_index as usize].into(),
        name: names[tara_index as usize].into(),
        quality,
    })
}

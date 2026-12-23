//! Tables from Ernst Wilhelm's *Muhurta Yogas: Combinations of Vara, Tithi & Nakshatra*, indexed by
//! tithi number within the paksha (1..15). A few cells form an auspicious *and* an inauspicious yoga at
//! once; Wilhelm leaves that unresolved, so both are reported.

use crate::types::{PanchangError, VaraTithiYoga, VaraTithiYogaPolarity, VaraTithiYogaType};
use crate::utils::validation::{assert_tithi_index, assert_vara_index};

type VaraTable = [&'static [i32]; 7];

#[rustfmt::skip]
const AUSPICIOUS: [(VaraTithiYogaType, VaraTable); 2] = [
    (VaraTithiYogaType::Siddha, [&[], &[], &[3, 8, 13], &[2, 7, 12], &[5, 10, 15], &[1, 6, 11], &[4, 9, 14]]),
    (VaraTithiYogaType::Amrita, [&[1, 6, 11], &[2, 7, 12], &[1, 6, 11], &[3, 8, 13], &[4, 9, 14], &[2, 7, 12], &[5, 10, 15]]),
];

#[rustfmt::skip]
const INAUSPICIOUS: [(VaraTithiYogaType, VaraTable); 5] = [
    (VaraTithiYogaType::Dagdha, [&[12], &[11], &[5], &[2, 3], &[6], &[8], &[9]]),
    (VaraTithiYogaType::Visha, [&[4], &[6], &[7], &[2], &[8], &[9], &[7]]),
    (VaraTithiYogaType::Hutasana, [&[12], &[6], &[7], &[8], &[9], &[10], &[11]]),
    (VaraTithiYogaType::Krakacha, [&[12], &[11], &[10], &[9], &[8], &[7], &[6]]),
    (VaraTithiYogaType::Samvartaka, [&[7], &[], &[], &[1], &[], &[], &[]]),
];

/// Every Vara x Tithi yoga formed by a weekday and a tithi, auspicious first. `vara_index` is 0 = Sunday
/// … 6 = Saturday, `tithi_index` 0..29 (0 = Shukla Pratipada … 29 = Amavasya).
pub fn compute_vara_tithi_yogas(
    vara_index: i32,
    tithi_index: i32,
) -> Result<Vec<VaraTithiYoga>, PanchangError> {
    assert_vara_index(vara_index, "vara index")?;
    assert_tithi_index(tithi_index, "tithi index")?;

    let tithi_number = tithi_index % 15 + 1;
    let mut out = Vec::new();
    for (tables, polarity) in [
        (&AUSPICIOUS[..], VaraTithiYogaPolarity::Auspicious),
        (&INAUSPICIOUS[..], VaraTithiYogaPolarity::Inauspicious),
    ] {
        for (r#type, table) in tables {
            if table[vara_index as usize].contains(&tithi_number) {
                let r#type = *r#type;
                out.push(VaraTithiYoga { r#type, polarity });
            }
        }
    }
    Ok(out)
}

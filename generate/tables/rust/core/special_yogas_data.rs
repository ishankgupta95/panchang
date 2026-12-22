//! GENERATED FILE: do not edit. Written from `source/ts/src/core/specialYogasData.ts` by
//! `bash generate/tables/tables.sh`.

/// Amrit Siddhi Yoga: one qualifying Moon-nakshatra per vara (Kalamrita / Muhurta Parijata).
#[rustfmt::skip]
pub static AMRIT_SIDDHI_TABLE: &[(i32, i32)] = &[
    (0, 12), (1, 4), (2, 0), (3, 16), (4, 7), (5, 26), (6, 3),
];

/// Recovered from the reference almanac's published windows; where secondary almanacs give Ashlesha for Sunday, the reference almanac's Ashwini stands.
#[rustfmt::skip]
pub static SARVARTHA_SIDDHI_TABLE: &[(i32, &[i32])] = &[
    (0, &[0, 7, 11, 12, 18, 20, 25]), (1, &[3, 4, 7, 16, 21]), (2, &[0, 2, 8, 25]),
    (3, &[2, 3, 4, 12, 16]), (4, &[0, 6, 7, 16, 26]), (5, &[0, 6, 16, 21, 26]),
    (6, &[3, 14, 21]),
];

/// Bhadra tithis (Dvitiya, Saptami, Dwadashi), numbered within the paksha.
pub static PUSHKAR_BHADRA_TITHIS: &[i32] = &[2, 7, 12];

pub static PUSHKAR_VARAS: &[i32] = &[0, 2, 6];

/// The "dwi-paada" nakshatras, quarters split across two rashis (Muhurta-chintamani Ch. 6).
pub static DWIPUSHKAR_NAKSHATRAS: &[i32] = &[4, 13, 22];

/// The "tri-paada" nakshatras, quarters split across three rashis (Muhurta-chintamani Ch. 6).
pub static TRIPUSHKAR_NAKSHATRAS: &[i32] = &[2, 6, 11, 15, 20, 24];

/// Muhurta-chintamani 6.32, keyed on the within-paksha tithi number (1-15), not the global index; either paksha. Regional sixth rows not adopted.
#[rustfmt::skip]
pub static JWALAMUKHI_TABLE: &[(i32, &[i32])] = &[
    (1, &[18]), (5, &[1]), (8, &[2]), (9, &[3]), (10, &[8]),
];

/// 1-based Moon-from-Sun distance in the 28-scheme, Abhijit counted as the 22nd: NOT the weekday × nakshatra subset commentaries describe.
pub static AADAL_DISTANCES: &[i32] = &[2, 7, 9, 14, 16, 21, 23, 28];

pub static VIDAAL_DISTANCES: &[i32] = &[3, 6, 10, 13, 17, 20, 24, 27];

/// 1-based distance in the 27-scheme (Abhijit NOT counted, unlike Aadal/Vidaal); no weekday filter, per the reference almanac, unlike Ravi Pushya.
pub static RAVI_DISTANCES: &[i32] = &[4, 6, 9, 10, 13, 20];

/// 27-scheme index → 1-based 28-scheme position, Abhijit inserted as 22.
pub const fn to28(nak27: i32) -> i32 {
    if nak27 < 21 {
        nak27 + 1
    } else {
        nak27 + 2
    }
}

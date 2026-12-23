use crate::types::ChoghadiyaQuality::{self, Auspicious, Inauspicious};

pub const TITHI_SPAN: f64 = 12.0;
pub const NAKSHATRA_SPAN: f64 = 360.0 / 27.0;
pub const NAKSHATRA_PADA_SPAN: f64 = NAKSHATRA_SPAN / 4.0;
pub const YOGA_SPAN: f64 = 360.0 / 27.0;
pub const KARANA_SPAN: f64 = 6.0;
pub const RASHI_SPAN: f64 = 30.0;

/// Nakshatra index (0 = Ashwini … 26 = Revati). Expects a longitude in [0, 360).
pub fn nakshatra_of(sidereal_longitude: f64) -> i32 {
    (sidereal_longitude / NAKSHATRA_SPAN).floor() as i32
}

/// Rashi index (0 = Mesha … 11 = Meena) for a sidereal longitude in [0, 360).
pub fn rashi_of(sidereal_longitude: f64) -> i32 {
    (sidereal_longitude / RASHI_SPAN).floor() as i32
}

pub const RAHU_KALAM_SLOTS: [i32; 7] = [7, 1, 6, 4, 5, 3, 2];
pub const YAMAGANDA_SLOTS: [i32; 7] = [4, 3, 2, 1, 0, 6, 5];
pub const GULIKA_SLOTS: [i32; 7] = [6, 5, 4, 3, 2, 1, 0];

pub const ENGLISH_DAY_NAMES: [&str; 7] = [
    "Sunday",
    "Monday",
    "Tuesday",
    "Wednesday",
    "Thursday",
    "Friday",
    "Saturday",
];

pub const TOTAL_TITHIS: i32 = 30;
pub const TOTAL_NAKSHATRAS: i32 = 27;
#[allow(dead_code)] // only the tests use it
pub const TOTAL_YOGAS: i32 = 27;
#[allow(dead_code)] // only the tests use it
pub const TOTAL_KARANAS: i32 = 60;

pub const MAX_DAILY_TITHIS: usize = 3;
pub const MAX_DAILY_NAKSHATRAS: usize = 3;
pub const MAX_DAILY_YOGAS: usize = 3;
pub const MAX_DAILY_KARANAS: usize = 5;

pub const TITHI_SEARCH_HOURS: f64 = 36.0;
pub const NAKSHATRA_SEARCH_HOURS: f64 = 36.0;
pub const YOGA_SEARCH_HOURS: f64 = 36.0;
pub const KARANA_SEARCH_HOURS: f64 = 18.0;

pub const VARJYAM_OFFSET_GHATIKAS: [i32; 27] = [
    50, // 0 Ashwini
    24, // 1 Bharani
    30, // 2 Krittika
    40, // 3 Rohini
    14, // 4 Mrigashira
    21, // 5 Ardra
    30, // 6 Punarvasu
    20, // 7 Pushya
    32, // 8 Ashlesha
    30, // 9 Magha
    20, // 10 Purva Phalguni
    18, // 11 Uttara Phalguni
    21, // 12 Hasta
    20, // 13 Chitra
    14, // 14 Swati
    14, // 15 Vishakha
    10, // 16 Anuradha
    14, // 17 Jyeshtha
    56, // 18 Mula
    24, // 19 Purva Ashadha
    20, // 20 Uttara Ashadha
    10, // 21 Shravana
    10, // 22 Dhanishta
    18, // 23 Shatabhisha
    16, // 24 Purva Bhadrapada
    24, // 25 Uttara Bhadrapada
    30, // 26 Revati
];

/// `VARJYAM_SECOND_OFFSET_GHATIKAS[nakshatra]`: only Mula has a second spell.
pub const fn varjyam_second_offset_ghatikas(nakshatra: i32) -> Option<i32> {
    match nakshatra {
        18 => Some(20), // Mula
        _ => None,
    }
}

const fn build_anandadi_table() -> [[i32; 27]; 7] {
    let mut rows = [[0; 27]; 7];
    let mut v = 0;
    while v < 7 {
        let mut n27 = 0;
        while n27 < 27 {
            let n28 = if n27 < 21 { n27 } else { n27 + 1 };
            rows[v][n27] = (n28 as i32 - 4 * v as i32 + 28) % 28;
            n27 += 1;
        }
        v += 1;
    }
    rows
}

pub const ANANDADI_TABLE: [[i32; 27]; 7] = build_anandadi_table();

/// Quality per Anandadi yoga, 0..27 in canonical name order, following the reference almanac.
pub const ANANDADI_QUALITY: [ChoghadiyaQuality; 28] = [
    Auspicious,   // 0 Ananda
    Inauspicious, // 1 Kaladanda
    Inauspicious, // 2 Dhumra
    Auspicious,   // 3 Prajapati
    Auspicious,   // 4 Saumya
    Inauspicious, // 5 Dhwanksha
    Auspicious,   // 6 Dhwaja
    Auspicious,   // 7 Shrivatsa
    Inauspicious, // 8 Vajra
    Inauspicious, // 9 Mudgara
    Auspicious,   // 10 Chhatra
    Auspicious,   // 11 Maitra
    Auspicious,   // 12 Manasa
    Auspicious,   // 13 Padma
    Inauspicious, // 14 Lumba
    Inauspicious, // 15 Utpaata
    Inauspicious, // 16 Mrityu
    Inauspicious, // 17 Kana
    Auspicious,   // 18 Siddhi
    Auspicious,   // 19 Shubha
    Auspicious,   // 20 Amrita
    Inauspicious, // 21 Musala
    Inauspicious, // 22 Gada
    Auspicious,   // 23 Matanga
    Inauspicious, // 24 Raksha
    Auspicious,   // 25 Charma
    Auspicious,   // 26 Sthira
    Auspicious,   // 27 Vardhamana
];

#[allow(dead_code)] // only the tests use it
pub const TOTAL_ANANDADI_YOGAS: i32 = 28;

#[cfg(test)]
mod tests {
    use super::*;
    use crate::json::Json;
    use crate::testing::read_golden;

    #[test]
    fn every_constant_is_that_of_the_typescript() {
        let golden = read_golden("utils/utils-golden.json");
        for (name, got) in [
            ("TITHI_SPAN", TITHI_SPAN),
            ("NAKSHATRA_SPAN", NAKSHATRA_SPAN),
            ("NAKSHATRA_PADA_SPAN", NAKSHATRA_PADA_SPAN),
            ("YOGA_SPAN", YOGA_SPAN),
            ("KARANA_SPAN", KARANA_SPAN),
            ("RASHI_SPAN", RASHI_SPAN),
        ] {
            let want = golden.get("constants").get(name).num();
            assert_eq!(got.to_bits(), want.to_bits(), "{name}");
        }
        type IndexOf = fn(f64) -> i32;
        for (name, f) in [
            ("nakshatraOf", nakshatra_of as IndexOf),
            ("rashiOf", rashi_of),
        ] {
            for case in golden.get(name).items() {
                let (x, want) = (case.items()[0].num(), case.items()[1].num());
                assert_eq!(f64::from(f(x)), want, "{name}({x})");
            }
        }
        let numbers =
            |json: &Json| -> Vec<i32> { json.items().iter().map(|n| n.num() as i32).collect() };
        for (name, got) in [
            ("varjyamOffsets", &VARJYAM_OFFSET_GHATIKAS[..]),
            ("rahuKalamSlots", &RAHU_KALAM_SLOTS),
            ("yamagandaSlots", &YAMAGANDA_SLOTS),
            ("gulikaSlots", &GULIKA_SLOTS),
        ] {
            assert_eq!(got, numbers(golden.get(name)), "{name}");
        }
        let table: Vec<_> = golden
            .get("anandadiTable")
            .items()
            .iter()
            .map(numbers)
            .collect();
        assert_eq!(ANANDADI_TABLE.map(Vec::from).to_vec(), table);
        let quality = golden.get("anandadiQuality").items().iter().map(Json::str);
        assert!(ANANDADI_QUALITY.iter().map(|q| q.as_str()).eq(quality));
        assert_eq!(varjyam_second_offset_ghatikas(17), None);
        assert_eq!(varjyam_second_offset_ghatikas(18), Some(20));
    }
}

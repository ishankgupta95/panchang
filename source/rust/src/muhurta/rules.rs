//! GENERATED FILE: do not edit. Written from `source/ts/src/muhurta/rules/index.ts` by
//! `bash generate/tables/tables.sh`.
//!
//! Lists drawn from Muhurta-chintamani Chs. 4, 9, 16; Muhurta-darpana; BPHS Ch. 28;
//! K.S. Charak's *Predictive Astrology* Ch. 23; the tithi x vara combinations live in
//! `varaTithiYogas.ts`. Tithi 0..14 Shukla, 15..29 Krishna; vara 0 = Sunday … 6 = Saturday.

use crate::types::BhadraMode;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct StockMuhurtaRule {
    pub occasion: &'static str,
    pub name: &'static str,
    pub auspicious_tithis: Option<&'static [i32]>,
    pub inauspicious_tithis: Option<&'static [i32]>,
    pub auspicious_nakshatras: Option<&'static [i32]>,
    pub inauspicious_nakshatras: Option<&'static [i32]>,
    pub auspicious_varas: Option<&'static [i32]>,
    pub inauspicious_varas: Option<&'static [i32]>,
    pub bhadra: BhadraMode,
    pub exclude_ekadashi: Option<bool>,
    pub exclude_adhika_masa: Option<bool>,
    pub exclude_eclipse: Option<bool>,
    pub exclude_kharmas: Option<bool>,
    pub exclude_chaturmas: Option<bool>,
    pub exclude_amavasya: Option<bool>,
    pub exclude_solar_months: Option<&'static [i32]>,
    pub exclude_lunar_months: Option<&'static [i32]>,
    pub exclude_ganda_mula: Option<bool>,
}

/// `excludeGandaMula` is deliberately unset: Magha, Mula and Revati are Ganda Mula *and*
/// canonical vivah nakshatras, rejected only at *pada* granularity, which this model cannot resolve.
///
/// The months are the North Indian custom, as the reference almanac prints it: no wedding in Kharmas, in Chaturmas,
/// or with the Sun in Karka even before Chaturmas opens. Tamil custom allows Panguni (Meena) and Aavani (Simha), and
/// avoids Aadi, Purattasi and Margazhi: spread this rule with both flags off and `excludeSolarMonths: [3, 5, 8]`.
/// The combustion of Venus and Jupiter, which almanacs also avoid, is not checked.
#[rustfmt::skip]
pub static VIVAH_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "vivah",
    name: "Vivah (wedding)",
    auspicious_tithis: Some(&[1, 2, 4, 6, 10, 12, 16, 17, 19, 21, 25, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[3, 4, 9, 11, 12, 14, 16, 18, 20, 25, 26]),
    inauspicious_nakshatras: Some(&[1, 2, 8, 15, 17]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: Some(&[0, 2, 6]),
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: Some(true),
    exclude_eclipse: Some(true),
    exclude_kharmas: Some(true),
    exclude_chaturmas: Some(true),
    exclude_amavasya: Some(true),
    exclude_solar_months: Some(&[3]),
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

/// The reference almanac chooses housewarming days by the lunar month, not by Kharmas or Chaturmas: only Vaishakha,
/// Jyeshtha, Kartika, Margashirsha, Magha and Phalguna (amanta). Set `excludeKharmas` and `excludeChaturmas` too for
/// the stricter custom. The combustion of Venus and Jupiter is not checked.
#[rustfmt::skip]
pub static GRIHA_PRAVESH_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "grihaPravesh",
    name: "Griha Pravesh (housewarming)",
    auspicious_tithis: Some(&[1, 2, 4, 6, 9, 10, 12, 16, 17, 19, 21, 24, 25, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 14, 29]),
    auspicious_nakshatras: Some(&[3, 4, 11, 13, 16, 20, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5, 6]),
    inauspicious_varas: Some(&[0, 2]),
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: Some(true),
    exclude_eclipse: Some(true),
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: Some(true),
    exclude_solar_months: None,
    exclude_lunar_months: Some(&[0, 3, 4, 5, 6, 9]),
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static NAMAKARANA_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "namakarana",
    name: "Namakarana (naming ceremony)",
    auspicious_tithis: Some(&[0, 1, 4, 5, 6, 9, 10, 12, 15, 16, 19, 20, 21, 24, 25, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 16, 20, 21, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static VIDYARAMBH_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "vidyarambh",
    name: "Vidyarambh (commencement of education)",
    auspicious_tithis: Some(&[
        0, 1, 2, 4, 5, 6, 9, 10, 11, 12, 15, 16, 17, 19, 20, 21, 24, 25, 26, 27,
    ]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[3, 6, 7, 11, 12, 14, 16, 20, 21, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: Some(&[0, 2, 6]),
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

/// The classical "shopping" muhurta, also used for gold and property.
#[rustfmt::skip]
pub static VAHAN_KHARIDI_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "vahanKharidi",
    name: "Vahan Kharidi (vehicle purchase)",
    auspicious_tithis: Some(&[0, 2, 4, 5, 7, 9, 10, 12, 15, 17, 19, 20, 22, 24, 25, 27, 14]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 29]),
    auspicious_nakshatras: Some(&[3, 4, 6, 7, 16, 12, 13, 14, 21, 22, 23, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[0, 1, 3, 4, 5]),
    inauspicious_varas: Some(&[2, 6]),
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static ANNAPRASHAN_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "annaprashan",
    name: "Annaprashan (first solid food)",
    auspicious_tithis: Some(&[
        1, 2, 4, 5, 6, 9, 10, 11, 12, 16, 17, 19, 20, 21, 24, 25, 26, 27,
    ]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[3, 6, 7, 11, 12, 14, 16, 20, 21, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

/// Several nakshatras on the classical Chudakarana list are Ganda Mula, so `excludeGandaMula` is unset.
#[rustfmt::skip]
pub static MUNDAN_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "mundan",
    name: "Mundan (first hair-cutting)",
    auspicious_tithis: Some(&[
        1, 2, 4, 5, 6, 9, 10, 11, 12, 16, 17, 19, 20, 21, 24, 25, 26, 27,
    ]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[0, 4, 6, 7, 12, 13, 14, 17, 21, 22, 23, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: Some(&[2, 6]),
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static UPANAYANAM_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "upanayanam",
    name: "Upanayanam (sacred thread ceremony)",
    auspicious_tithis: Some(&[1, 2, 4, 5, 6, 9, 11, 12, 16, 17, 19, 20, 21, 24, 26, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[3, 4, 7, 11, 12, 16, 20, 21, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: Some(true),
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static KARNAVEDHA_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "karnavedha",
    name: "Karnavedha (ear piercing)",
    auspicious_tithis: Some(&[1, 5, 6, 9, 10, 11, 12, 16, 20, 21, 24, 25, 26, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 29]),
    auspicious_nakshatras: Some(&[4, 7, 11, 12, 16, 20, 21, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static AKSHARABHYASAM_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "aksharabhyasam",
    name: "Aksharabhyasam (introduction to letters)",
    auspicious_tithis: Some(&[4, 5, 9, 10, 11, 12, 19, 20, 24, 25, 26, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 29]),
    auspicious_nakshatras: Some(&[3, 6, 7, 11, 12, 14, 16, 20, 21, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

/// Unlike vivah this keeps `excludeGandaMula`, so Revati is omitted rather than left unreachable.
#[rustfmt::skip]
pub static SEEMANTHAM_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "seemantham",
    name: "Seemantham (Vedic baby shower)",
    auspicious_tithis: Some(&[1, 2, 4, 5, 6, 9, 11, 12, 16, 17, 19, 20, 21, 24, 26, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[3, 4, 6, 11, 12, 14, 16, 20, 21, 25]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: Some(true),
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: Some(true),
};

#[rustfmt::skip]
pub static SHOP_OPENING_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "shopOpening",
    name: "Shop / business opening",
    auspicious_tithis: Some(&[0, 1, 4, 5, 9, 10, 12, 15, 16, 19, 20, 24, 25, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 29]),
    auspicious_nakshatras: Some(&[3, 6, 7, 11, 12, 16, 20, 21, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: Some(&[0, 2, 6]),
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: None,
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static TRAVEL_START_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "travelStart",
    name: "Travel start (Yatra)",
    auspicious_tithis: Some(&[1, 2, 4, 5, 6, 9, 11, 12, 16, 17, 19, 20, 21, 24, 26, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[3, 6, 7, 11, 12, 16, 20, 21, 25, 26]),
    inauspicious_nakshatras: None,
    auspicious_varas: None,
    inauspicious_varas: Some(&[2, 6]),
    bhadra: BhadraMode::Penalize,
    exclude_ekadashi: Some(true),
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_ganda_mula: None,
};

#[rustfmt::skip]
pub static STOCK_MUHURTA_RULES: &[(&str, &StockMuhurtaRule)] = &[
    ("vivah", &VIVAH_RULE), ("grihaPravesh", &GRIHA_PRAVESH_RULE),
    ("namakarana", &NAMAKARANA_RULE), ("vidyarambh", &VIDYARAMBH_RULE),
    ("vahanKharidi", &VAHAN_KHARIDI_RULE), ("annaprashan", &ANNAPRASHAN_RULE),
    ("mundan", &MUNDAN_RULE), ("upanayanam", &UPANAYANAM_RULE),
    ("karnavedha", &KARNAVEDHA_RULE), ("aksharabhyasam", &AKSHARABHYASAM_RULE),
    ("seemantham", &SEEMANTHAM_RULE), ("shopOpening", &SHOP_OPENING_RULE),
    ("travelStart", &TRAVEL_START_RULE),
];

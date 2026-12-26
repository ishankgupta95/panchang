//! GENERATED FILE: do not edit. Written from `source/ts/src/muhurta/rules/index.ts` by
//! `bash generate/tables/tables.sh`.
//!
//! Lists drawn from Muhurta-chintamani Chs. 4, 9, 16; Muhurta-darpana; BPHS Ch. 28;
//! K.S. Charak's *Predictive Astrology* Ch. 23; the tithi x vara combinations live in
//! `varaTithiYogas.ts`. Tithi 0..14 Shukla, 15..29 Krishna; vara 0 = Sunday … 6 = Saturday.

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct StockWindowRule {
    pub nakshatras: Option<&'static [i32]>,
    pub tithis: Option<&'static [i32]>,
    pub varas: Option<&'static [i32]>,
    pub exclude_yogas: Option<&'static [i32]>,
    pub exclude_vishti: Option<bool>,
    pub exclude_fixed_karanas: Option<bool>,
    pub exclude_gandanta: Option<bool>,
    pub daylight_share: Option<f64>,
    pub latest_start_hours: Option<f64>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct StockMuhurtaRule {
    pub occasion: &'static str,
    pub name: &'static str,
    pub auspicious_tithis: Option<&'static [i32]>,
    pub inauspicious_tithis: Option<&'static [i32]>,
    pub auspicious_nakshatras: Option<&'static [i32]>,
    pub auspicious_varas: Option<&'static [i32]>,
    pub inauspicious_varas: Option<&'static [i32]>,
    pub exclude_adhika_masa: Option<bool>,
    pub exclude_eclipse: Option<bool>,
    pub exclude_kharmas: Option<bool>,
    pub exclude_chaturmas: Option<bool>,
    pub exclude_amavasya: Option<bool>,
    pub exclude_solar_months: Option<&'static [i32]>,
    pub exclude_lunar_months: Option<&'static [i32]>,
    pub exclude_pitru_paksha: Option<bool>,
    pub exclude_combustion: Option<bool>,
    pub window: Option<StockWindowRule>,
}

/// The windows are those the reference almanac prints: any weekday and any tithi, while one of the eleven nakshatras
/// runs, outside the nine bad yogas, Bhadra, the fixed karanas and gandanta. The tithi and weekday lists, which it gives
/// as advice, only rank the days.
///
/// The months are the North Indian custom: no wedding in Kharmas, in Chaturmas, or with the Sun in Karka even before
/// Chaturmas opens. Tamil custom allows Panguni (Meena) and Aavani (Simha), and avoids Aadi, Purattasi and Margazhi:
/// spread this rule with both flags off and `excludeSolarMonths: [3, 5, 8]`.
#[rustfmt::skip]
pub static VIVAH_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "vivah",
    name: "Vivah (wedding)",
    auspicious_tithis: Some(&[1, 2, 4, 6, 10, 12, 16, 17, 19, 21, 25, 27]),
    inauspicious_tithis: Some(&[3, 8, 13, 18, 23, 28, 7, 22, 14, 29]),
    auspicious_nakshatras: Some(&[3, 4, 9, 11, 12, 14, 16, 18, 20, 25, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: Some(&[0, 2, 6]),
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: Some(true),
    exclude_chaturmas: Some(true),
    exclude_amavasya: None,
    exclude_solar_months: Some(&[3]),
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: Some(true),
    window: Some(StockWindowRule {
        nakshatras: Some(&[3, 4, 9, 11, 12, 14, 16, 18, 20, 25, 26]),
        tithis: None,
        varas: None,
        exclude_yogas: Some(&[0, 5, 8, 9, 12, 14, 16, 18, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: Some(true),
        exclude_gandanta: Some(true),
        daylight_share: None,
        latest_start_hours: None,
    }),
};

/// The windows are those the reference almanac prints, which do not avoid Bhadra. It chooses housewarming days by the
/// lunar month, not by Kharmas or Chaturmas: only Vaishakha, Jyeshtha, Kartika, Margashirsha, Magha and Phalguna
/// (amanta). Set `excludeKharmas` and `excludeChaturmas` too for the stricter custom.
#[rustfmt::skip]
pub static GRIHA_PRAVESH_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "grihaPravesh",
    name: "Griha Pravesh (housewarming)",
    auspicious_tithis: Some(&[1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[3, 4, 11, 13, 16, 20, 25, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5, 6]),
    inauspicious_varas: Some(&[0, 2]),
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: Some(true),
    exclude_solar_months: None,
    exclude_lunar_months: Some(&[0, 3, 4, 5, 6, 9]),
    exclude_pitru_paksha: None,
    exclude_combustion: Some(true),
    window: Some(StockWindowRule {
        nakshatras: Some(&[3, 4, 11, 13, 16, 20, 25, 26]),
        tithis: Some(&[1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25]),
        varas: Some(&[1, 3, 4, 5, 6]),
        exclude_yogas: None,
        exclude_vishti: None,
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: None,
        latest_start_hours: None,
    }),
};

/// On the eleventh or twelfth day after the birth no muhurta is needed. No month bars it, nor does combustion.
#[rustfmt::skip]
pub static NAMAKARANA_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "namakarana",
    name: "Namakarana (naming ceremony)",
    auspicious_tithis: Some(&[
        0, 1, 2, 4, 6, 9, 10, 11, 12, 15, 16, 17, 19, 21, 24, 25, 26, 27,
    ]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    exclude_adhika_masa: None,
    exclude_eclipse: Some(true),
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
        tithis: Some(&[0, 1, 2, 4, 6, 9, 10, 11, 12, 15, 16, 17, 19, 21, 24, 25, 26, 27]),
        varas: Some(&[1, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// Vijayadashami, inside Chaturmas, is the best-known day for it, so no month is barred.
#[rustfmt::skip]
pub static VIDYARAMBH_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "vidyarambh",
    name: "Vidyarambh (commencement of education)",
    auspicious_tithis: Some(&[1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
    auspicious_varas: Some(&[0, 3, 4, 5]),
    inauspicious_varas: Some(&[1, 2, 6]),
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
        tithis: Some(&[1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26]),
        varas: Some(&[0, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// The classical "shopping" muhurta, also used for gold and property. The windows are those the reference almanac
/// prints: Kharmas, Chaturmas, Bhadra and combustion do not bar them, and none may open later than 15 hours after sunrise.
#[rustfmt::skip]
pub static VAHAN_KHARIDI_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "vahanKharidi",
    name: "Vahan Kharidi (vehicle purchase)",
    auspicious_tithis: Some(&[2, 4, 5, 7, 9, 10, 12, 14, 15, 17, 19, 20, 22, 24, 25, 27]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[3, 4, 6, 7, 16, 12, 13, 14, 21, 22, 23, 26]),
    auspicious_varas: Some(&[0, 1, 3, 4, 5]),
    inauspicious_varas: Some(&[2, 6]),
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: Some(true),
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[3, 4, 6, 7, 16, 12, 13, 14, 21, 22, 23, 26]),
        tithis: Some(&[2, 4, 5, 7, 9, 10, 12, 14, 15, 17, 19, 20, 22, 24, 25, 27]),
        varas: Some(&[0, 1, 3, 4, 5]),
        exclude_yogas: None,
        exclude_vishti: None,
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: None,
        latest_start_hours: Some(15.0),
    }),
};

/// Tied to the child's age, so no month bars it, nor does combustion.
#[rustfmt::skip]
pub static ANNAPRASHAN_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "annaprashan",
    name: "Annaprashan (first solid food)",
    auspicious_tithis: Some(&[1, 2, 4, 6, 9, 12, 14, 16, 17, 19, 21]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
        tithis: Some(&[1, 2, 4, 6, 9, 12, 14, 16, 17, 19, 21]),
        varas: Some(&[1, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// Uttarayana without Meena, and by day. Some almanacs do print days in Meena: `excludeSolarMonths: [3, 4, 5, 6, 7, 8]`.
#[rustfmt::skip]
pub static MUNDAN_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "mundan",
    name: "Mundan (first hair-cutting)",
    auspicious_tithis: Some(&[1, 2, 4, 6, 9, 10, 12, 16, 17, 19, 21, 24, 25, 27]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 4, 6, 7, 12, 13, 14, 17, 21, 22, 23, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: Some(&[2, 6]),
    exclude_adhika_masa: Some(true),
    exclude_eclipse: Some(true),
    exclude_kharmas: None,
    exclude_chaturmas: Some(true),
    exclude_amavasya: None,
    exclude_solar_months: Some(&[3, 4, 5, 6, 7, 8, 11]),
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: Some(true),
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 4, 6, 7, 12, 13, 14, 17, 21, 22, 23, 26]),
        tithis: Some(&[1, 2, 4, 6, 9, 10, 12, 16, 17, 19, 21, 24, 25, 27]),
        varas: Some(&[1, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// Uttarayana, in the first two thirds of the day. The texts count Meena among its best months; for the custom that
/// leaves it out as Kharmas, spread this rule with `excludeKharmas`.
#[rustfmt::skip]
pub static UPANAYANAM_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "upanayanam",
    name: "Upanayanam (sacred thread ceremony)",
    auspicious_tithis: Some(&[1, 2, 4, 9, 10, 11, 16, 17, 19]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
    auspicious_varas: Some(&[3, 4, 5]),
    inauspicious_varas: Some(&[2, 6]),
    exclude_adhika_masa: Some(true),
    exclude_eclipse: Some(true),
    exclude_kharmas: None,
    exclude_chaturmas: Some(true),
    exclude_amavasya: None,
    exclude_solar_months: Some(&[3, 4, 5, 6, 7, 8]),
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: Some(true),
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
        tithis: Some(&[1, 2, 4, 9, 10, 11, 16, 17, 19]),
        varas: Some(&[0, 1, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(0.6666666666666666),
        latest_start_hours: None,
    }),
};

#[rustfmt::skip]
pub static KARNAVEDHA_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "karnavedha",
    name: "Karnavedha (ear piercing)",
    auspicious_tithis: Some(&[
        0, 1, 2, 4, 5, 6, 7, 9, 10, 11, 12, 15, 16, 17, 19, 20, 21, 22, 24, 25, 26, 27, 14,
    ]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 4, 6, 7, 12, 13, 16, 21, 22, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: Some(true),
    exclude_chaturmas: Some(true),
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 4, 6, 7, 12, 13, 16, 21, 22, 26]),
        tithis: Some(&[
            0, 1, 2, 4, 5, 6, 7, 9, 10, 11, 12, 15, 16, 17, 19, 20, 21, 22, 24, 25, 26, 27, 14,
        ]),
        varas: Some(&[1, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// Uttarayana of the fifth year. Vijayadashami, which many families use, is outside it: `vidyarambhRule` keeps it.
#[rustfmt::skip]
pub static AKSHARABHYASAM_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "aksharabhyasam",
    name: "Aksharabhyasam (introduction to letters)",
    auspicious_tithis: Some(&[1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: None,
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: Some(&[3, 4, 5, 6, 7, 8]),
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 13, 14, 16, 20, 21, 22, 23, 25, 26]),
        tithis: Some(&[1, 2, 4, 5, 9, 10, 11, 16, 17, 19, 20, 24, 25, 26]),
        varas: Some(&[1, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// Tied to the month of pregnancy, so no month bars it, nor does combustion.
#[rustfmt::skip]
pub static SEEMANTHAM_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "seemantham",
    name: "Seemantham (Vedic baby shower)",
    auspicious_tithis: Some(&[0, 1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25, 27]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[3, 4, 6, 7, 11, 12, 14, 16, 18, 20, 21, 25]),
    auspicious_varas: Some(&[0, 2, 4]),
    inauspicious_varas: None,
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[3, 4, 6, 7, 11, 12, 14, 16, 18, 20, 21, 25]),
        tithis: Some(&[0, 1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25, 27]),
        varas: Some(&[0, 2, 4]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// Almanacs agree on leaving out the Rikta tithis, Amavasya, Tuesday and Adhika months, and not on the rest.
#[rustfmt::skip]
pub static SHOP_OPENING_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "shopOpening",
    name: "Shop / business opening",
    auspicious_tithis: Some(&[0, 1, 4, 5, 9, 10, 12, 15, 16, 19, 20, 24, 25, 27]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[3, 6, 7, 11, 12, 13, 16, 20, 21, 25, 26]),
    auspicious_varas: Some(&[1, 3, 4, 5]),
    inauspicious_varas: Some(&[0, 2, 6]),
    exclude_adhika_masa: Some(true),
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[3, 6, 7, 11, 12, 13, 16, 20, 21, 25, 26]),
        tithis: Some(&[
            0, 1, 2, 4, 5, 6, 7, 9, 10, 11, 12, 15, 16, 17, 19, 20, 21, 22, 24, 25, 26, 27, 14,
        ]),
        varas: Some(&[0, 1, 3, 4, 5, 6]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: Some(1.0),
        latest_start_hours: None,
    }),
};

/// Ordinary travel, at any hour: no month bars it.
#[rustfmt::skip]
pub static TRAVEL_START_RULE: StockMuhurtaRule = StockMuhurtaRule {
    occasion: "travelStart",
    name: "Travel start (Yatra)",
    auspicious_tithis: Some(&[
        1, 2, 4, 5, 6, 9, 10, 11, 12, 16, 17, 19, 20, 21, 24, 25, 26, 27,
    ]),
    inauspicious_tithis: None,
    auspicious_nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 16, 20, 21, 22, 25, 26]),
    auspicious_varas: None,
    inauspicious_varas: Some(&[2, 6]),
    exclude_adhika_masa: None,
    exclude_eclipse: None,
    exclude_kharmas: None,
    exclude_chaturmas: None,
    exclude_amavasya: None,
    exclude_solar_months: None,
    exclude_lunar_months: None,
    exclude_pitru_paksha: None,
    exclude_combustion: None,
    window: Some(StockWindowRule {
        nakshatras: Some(&[0, 3, 4, 6, 7, 11, 12, 16, 20, 21, 22, 25, 26]),
        tithis: Some(&[1, 2, 4, 5, 6, 9, 10, 11, 12, 16, 17, 19, 20, 21, 24, 25, 26, 27]),
        varas: Some(&[0, 1, 3, 4, 5]),
        exclude_yogas: Some(&[16, 26]),
        exclude_vishti: Some(true),
        exclude_fixed_karanas: None,
        exclude_gandanta: None,
        daylight_share: None,
        latest_start_hours: None,
    }),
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

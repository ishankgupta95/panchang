//! GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/sahamsTables.ts` by
//! `bash generate/tables/tables.sh`.
//!
//! Tajik Sahams. Day/night swaps pin Neelakantha's *Tajika Neelakanthi* (1587);
//! rows absent from the shorter published tables follow Sanjay Rath, *Crux of
//! Vedic Astrology* (Tajik appendix).

/// Tajik Sahams. Day/night swaps pin Neelakantha's *Tajika Neelakanthi* (1587);
/// rows absent from the shorter published tables follow Sanjay Rath, *Crux of
/// Vedic Astrology* (Tajik appendix).
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum SahamName {
    Punya,
    Vidya,
    Yasas,
    Mitra,
    Karma,
    Vivaha,
    Putra,
    Roga,
    Marana,
    Rajya,
    Raja,
    Bandhu,
    Dharma,
    Gnati,
    Apamrityu,
    Bhratri,
    Matri,
    Pitri,
    Sama,
    Bandhana,
    Karyasiddhi,
    Vyapara,
    Sastra,
    Asha,
    Labha,
    Susha,
    Tapas,
}

impl SahamName {
    pub const ALL: [SahamName; 27] = [
        SahamName::Punya,
        SahamName::Vidya,
        SahamName::Yasas,
        SahamName::Mitra,
        SahamName::Karma,
        SahamName::Vivaha,
        SahamName::Putra,
        SahamName::Roga,
        SahamName::Marana,
        SahamName::Rajya,
        SahamName::Raja,
        SahamName::Bandhu,
        SahamName::Dharma,
        SahamName::Gnati,
        SahamName::Apamrityu,
        SahamName::Bhratri,
        SahamName::Matri,
        SahamName::Pitri,
        SahamName::Sama,
        SahamName::Bandhana,
        SahamName::Karyasiddhi,
        SahamName::Vyapara,
        SahamName::Sastra,
        SahamName::Asha,
        SahamName::Labha,
        SahamName::Susha,
        SahamName::Tapas,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            SahamName::Punya => "Punya",
            SahamName::Vidya => "Vidya",
            SahamName::Yasas => "Yasas",
            SahamName::Mitra => "Mitra",
            SahamName::Karma => "Karma",
            SahamName::Vivaha => "Vivaha",
            SahamName::Putra => "Putra",
            SahamName::Roga => "Roga",
            SahamName::Marana => "Marana",
            SahamName::Rajya => "Rajya",
            SahamName::Raja => "Raja",
            SahamName::Bandhu => "Bandhu",
            SahamName::Dharma => "Dharma",
            SahamName::Gnati => "Gnati",
            SahamName::Apamrityu => "Apamrityu",
            SahamName::Bhratri => "Bhratri",
            SahamName::Matri => "Matri",
            SahamName::Pitri => "Pitri",
            SahamName::Sama => "Sama",
            SahamName::Bandhana => "Bandhana",
            SahamName::Karyasiddhi => "Karyasiddhi",
            SahamName::Vyapara => "Vyapara",
            SahamName::Sastra => "Sastra",
            SahamName::Asha => "Asha",
            SahamName::Labha => "Labha",
            SahamName::Susha => "Susha",
            SahamName::Tapas => "Tapas",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum SahamOperand {
    Sun,
    Moon,
    Mars,
    Mercury,
    Jupiter,
    Venus,
    Saturn,
    Asc,
    AscLord,
    House11Cusp,
    Punya,
}

impl SahamOperand {
    pub const ALL: [SahamOperand; 11] = [
        SahamOperand::Sun,
        SahamOperand::Moon,
        SahamOperand::Mars,
        SahamOperand::Mercury,
        SahamOperand::Jupiter,
        SahamOperand::Venus,
        SahamOperand::Saturn,
        SahamOperand::Asc,
        SahamOperand::AscLord,
        SahamOperand::House11Cusp,
        SahamOperand::Punya,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            SahamOperand::Sun => "Sun",
            SahamOperand::Moon => "Moon",
            SahamOperand::Mars => "Mars",
            SahamOperand::Mercury => "Mercury",
            SahamOperand::Jupiter => "Jupiter",
            SahamOperand::Venus => "Venus",
            SahamOperand::Saturn => "Saturn",
            SahamOperand::Asc => "Asc",
            SahamOperand::AscLord => "AscLord",
            SahamOperand::House11Cusp => "House11Cusp",
            SahamOperand::Punya => "Punya",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SahamFormula {
    pub name: SahamName,
    /// Operands of `(x − y + z) mod 360°`.
    pub x: SahamOperand,
    pub y: SahamOperand,
    pub z: SahamOperand,
    /// Swap x and y for night birth.
    pub swap: bool,
}

/// Order matters: rows referencing `Punya` must follow Punya's row.
#[rustfmt::skip]
pub static SAHAM_FORMULAS: [SahamFormula; 27] = [
    SahamFormula {
        name: SahamName::Punya,
        x: SahamOperand::Moon,
        y: SahamOperand::Sun,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Vidya,
        x: SahamOperand::Sun,
        y: SahamOperand::Moon,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Yasas,
        x: SahamOperand::Jupiter,
        y: SahamOperand::Punya,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Mitra,
        x: SahamOperand::Jupiter,
        y: SahamOperand::Punya,
        z: SahamOperand::Venus,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Karma,
        x: SahamOperand::Mars,
        y: SahamOperand::Mercury,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Vivaha,
        x: SahamOperand::Venus,
        y: SahamOperand::Saturn,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Putra,
        x: SahamOperand::Jupiter,
        y: SahamOperand::Moon,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Roga,
        x: SahamOperand::Saturn,
        y: SahamOperand::Moon,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Marana,
        x: SahamOperand::Saturn,
        y: SahamOperand::Moon,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Rajya,
        x: SahamOperand::Saturn,
        y: SahamOperand::Sun,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Raja,
        x: SahamOperand::Sun,
        y: SahamOperand::Mars,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Bandhu,
        x: SahamOperand::Mercury,
        y: SahamOperand::Moon,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Dharma,
        x: SahamOperand::Sun,
        y: SahamOperand::Jupiter,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Gnati,
        x: SahamOperand::Mars,
        y: SahamOperand::Moon,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Apamrityu,
        x: SahamOperand::Mars,
        y: SahamOperand::Saturn,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Bhratri,
        x: SahamOperand::Jupiter,
        y: SahamOperand::Saturn,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Matri,
        x: SahamOperand::Moon,
        y: SahamOperand::Venus,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Pitri,
        x: SahamOperand::Saturn,
        y: SahamOperand::Sun,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Sama,
        x: SahamOperand::Sun,
        y: SahamOperand::Saturn,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Bandhana,
        x: SahamOperand::Saturn,
        y: SahamOperand::Mars,
        z: SahamOperand::Mercury,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Karyasiddhi,
        x: SahamOperand::Saturn,
        y: SahamOperand::Sun,
        z: SahamOperand::AscLord,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Vyapara,
        x: SahamOperand::Mars,
        y: SahamOperand::Saturn,
        z: SahamOperand::AscLord,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Sastra,
        x: SahamOperand::Jupiter,
        y: SahamOperand::Saturn,
        z: SahamOperand::Mercury,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Asha,
        x: SahamOperand::Mercury,
        y: SahamOperand::Saturn,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Labha,
        x: SahamOperand::House11Cusp,
        y: SahamOperand::AscLord,
        z: SahamOperand::Asc,
        swap: false,
    },
    SahamFormula {
        name: SahamName::Susha,
        x: SahamOperand::Saturn,
        y: SahamOperand::Punya,
        z: SahamOperand::Asc,
        swap: true,
    },
    SahamFormula {
        name: SahamName::Tapas,
        x: SahamOperand::Sun,
        y: SahamOperand::Saturn,
        z: SahamOperand::Mercury,
        swap: false,
    },
];

#[rustfmt::skip]
pub static ALL_SAHAM_NAMES: [SahamName; 27] = [
    SahamName::Punya, SahamName::Vidya, SahamName::Yasas, SahamName::Mitra,
    SahamName::Karma, SahamName::Vivaha, SahamName::Putra, SahamName::Roga,
    SahamName::Marana, SahamName::Rajya, SahamName::Raja, SahamName::Bandhu,
    SahamName::Dharma, SahamName::Gnati, SahamName::Apamrityu, SahamName::Bhratri,
    SahamName::Matri, SahamName::Pitri, SahamName::Sama, SahamName::Bandhana,
    SahamName::Karyasiddhi, SahamName::Vyapara, SahamName::Sastra, SahamName::Asha,
    SahamName::Labha, SahamName::Susha, SahamName::Tapas,
];

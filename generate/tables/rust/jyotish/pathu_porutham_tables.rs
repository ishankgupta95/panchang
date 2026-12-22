//! GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/pathuPoruthamTables.ts` by
//! `bash generate/tables/tables.sh`.
//!
//! Pathu Porutham lookup tables. Sources: *Jathaka Tatva* (Tamil), AstroVed, the reference almanac's Tamil porutham panel.

/// The ladder starts at the FEET (Ashwini is Pada) and peaks at Sira; inverting it
/// is not a relabeling: the peak-vs-valley doubling differs, so verdicts flip.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Rajju {
    Pada,
    Kati,
    Nabhi,
    Kantha,
    Sira,
}

impl Rajju {
    pub const ALL: [Rajju; 5] = [
        Rajju::Pada,
        Rajju::Kati,
        Rajju::Nabhi,
        Rajju::Kantha,
        Rajju::Sira,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            Rajju::Pada => "Pada",
            Rajju::Kati => "Kati",
            Rajju::Nabhi => "Nabhi",
            Rajju::Kantha => "Kantha",
            Rajju::Sira => "Sira",
        }
    }
}

#[rustfmt::skip]
pub static NAKSHATRA_RAJJU: [Rajju; 27] = [
    Rajju::Pada, Rajju::Kati, Rajju::Nabhi, Rajju::Kantha, Rajju::Sira, Rajju::Kantha,
    Rajju::Nabhi, Rajju::Kati, Rajju::Pada, Rajju::Pada, Rajju::Kati, Rajju::Nabhi,
    Rajju::Kantha, Rajju::Sira, Rajju::Kantha, Rajju::Nabhi, Rajju::Kati, Rajju::Pada,
    Rajju::Pada, Rajju::Kati, Rajju::Nabhi, Rajju::Kantha, Rajju::Sira, Rajju::Kantha,
    Rajju::Nabhi, Rajju::Kati, Rajju::Pada,
];

/// Per Jataka Parijata, which is not mirror-symmetric: do not "fix" it to sum to 17.
#[rustfmt::skip]
pub static VEDHA_PAIRS: [[i32; 2]; 13] = [
    [0, 17], [1, 16], [2, 15], [3, 14], [4, 22], [5, 21], [6, 20], [7, 19], [8, 18],
    [9, 26], [10, 25], [11, 24], [12, 23],
];

/// Auspicious Mahendra distances (girl → boy, 1-indexed) per AstroVed.
pub static MAHENDRA_AUSPICIOUS_DISTANCES: [i32; 8] = [4, 7, 10, 13, 16, 19, 22, 25];

/// Auspicious Dina remainders (distance mod 9): 2 Sampat, 4 Kshema, 6 Sadhana, 8 Mitra, 0 Param Mitra.
pub static DINA_AUSPICIOUS_REMAINDERS: [i32; 5] = [0, 2, 4, 6, 8];

/// Rashi Porutham doshic distances, ordered (d_boy_to_girl, d_girl_to_boy), 1-indexed: 6/8 Shashtashtaka and 2/12.
pub static RASHI_DOSHIC_DISTANCES: [[i32; 2]; 4] = [[2, 12], [12, 2], [6, 8], [8, 6]];

pub fn vedha_of(nak_idx: i32) -> Option<i32> {
    for [a, b] in VEDHA_PAIRS {
        if a == nak_idx {
            return Some(b);
        }
        if b == nak_idx {
            return Some(a);
        }
    }
    None
}

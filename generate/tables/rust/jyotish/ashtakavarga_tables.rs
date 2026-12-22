//! GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/ashtakavargaTables.ts` by
//! `bash generate/tables/tables.sh`.

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum AshtakavargaReceiver {
    Sun,
    Moon,
    Mars,
    Mercury,
    Jupiter,
    Venus,
    Saturn,
}

impl AshtakavargaReceiver {
    pub const ALL: [AshtakavargaReceiver; 7] = [
        AshtakavargaReceiver::Sun,
        AshtakavargaReceiver::Moon,
        AshtakavargaReceiver::Mars,
        AshtakavargaReceiver::Mercury,
        AshtakavargaReceiver::Jupiter,
        AshtakavargaReceiver::Venus,
        AshtakavargaReceiver::Saturn,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            AshtakavargaReceiver::Sun => "Sun",
            AshtakavargaReceiver::Moon => "Moon",
            AshtakavargaReceiver::Mars => "Mars",
            AshtakavargaReceiver::Mercury => "Mercury",
            AshtakavargaReceiver::Jupiter => "Jupiter",
            AshtakavargaReceiver::Venus => "Venus",
            AshtakavargaReceiver::Saturn => "Saturn",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum AshtakavargaContributor {
    Sun,
    Moon,
    Mars,
    Mercury,
    Jupiter,
    Venus,
    Saturn,
    Lagna,
}

impl AshtakavargaContributor {
    pub const ALL: [AshtakavargaContributor; 8] = [
        AshtakavargaContributor::Sun,
        AshtakavargaContributor::Moon,
        AshtakavargaContributor::Mars,
        AshtakavargaContributor::Mercury,
        AshtakavargaContributor::Jupiter,
        AshtakavargaContributor::Venus,
        AshtakavargaContributor::Saturn,
        AshtakavargaContributor::Lagna,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            AshtakavargaContributor::Sun => "Sun",
            AshtakavargaContributor::Moon => "Moon",
            AshtakavargaContributor::Mars => "Mars",
            AshtakavargaContributor::Mercury => "Mercury",
            AshtakavargaContributor::Jupiter => "Jupiter",
            AshtakavargaContributor::Venus => "Venus",
            AshtakavargaContributor::Saturn => "Saturn",
            AshtakavargaContributor::Lagna => "Lagna",
        }
    }
}

#[rustfmt::skip]
pub static ASHTAKAVARGA_CONTRIBUTORS: [AshtakavargaContributor; 8] = [
    AshtakavargaContributor::Sun, AshtakavargaContributor::Moon,
    AshtakavargaContributor::Mars, AshtakavargaContributor::Mercury,
    AshtakavargaContributor::Jupiter, AshtakavargaContributor::Venus,
    AshtakavargaContributor::Saturn, AshtakavargaContributor::Lagna,
];

#[rustfmt::skip]
pub static ASHTAKAVARGA_RECEIVERS: [AshtakavargaReceiver; 7] = [
    AshtakavargaReceiver::Sun, AshtakavargaReceiver::Moon, AshtakavargaReceiver::Mars,
    AshtakavargaReceiver::Mercury, AshtakavargaReceiver::Jupiter,
    AshtakavargaReceiver::Venus, AshtakavargaReceiver::Saturn,
];

/// `[receiver][contributor]` → 1-based offsets from the contributor's rashi at which
/// it donates a bindu (BPHS Ch. 66 Santhanam, Phaladeepika Ch. 31). Mars under Sun
/// includes the 9th, giving Sun 48 and the canonical 337 checksum; omit it and the
/// totals become 47/336.
#[rustfmt::skip]
pub static BENEFIC_OFFSETS: [[&[i32]; 8]; 7] = [
    [
        &[1, 2, 4, 7, 8, 9, 10, 11], &[3, 6, 10, 11], &[1, 2, 4, 7, 8, 9, 10, 11],
        &[3, 5, 6, 9, 10, 11, 12], &[5, 6, 9, 11], &[6, 7, 12], &[1, 2, 4, 7, 8, 9, 10, 11],
        &[3, 4, 6, 10, 11, 12],
    ],
    [
        &[3, 6, 7, 8, 10, 11], &[1, 3, 6, 7, 10, 11], &[2, 3, 5, 6, 9, 10, 11],
        &[1, 3, 4, 5, 7, 8, 10, 11], &[1, 4, 7, 8, 10, 11, 12], &[3, 4, 5, 7, 9, 10, 11],
        &[3, 5, 6, 11], &[3, 6, 10, 11],
    ],
    [
        &[3, 5, 6, 10, 11], &[3, 6, 11], &[1, 2, 4, 7, 8, 10, 11], &[3, 5, 6, 11],
        &[6, 10, 11, 12], &[6, 8, 11, 12], &[1, 4, 7, 8, 9, 10, 11], &[1, 3, 6, 10, 11],
    ],
    [
        &[5, 6, 9, 11, 12], &[2, 4, 6, 8, 10, 11], &[1, 2, 4, 7, 8, 9, 10, 11],
        &[1, 3, 5, 6, 9, 10, 11, 12], &[6, 8, 11, 12], &[1, 2, 3, 4, 5, 8, 9, 11],
        &[1, 2, 4, 7, 8, 9, 10, 11], &[1, 2, 4, 6, 8, 10, 11],
    ],
    [
        &[1, 2, 3, 4, 7, 8, 9, 10, 11], &[2, 5, 7, 9, 11], &[1, 2, 4, 7, 8, 10, 11],
        &[1, 2, 4, 5, 6, 9, 10, 11], &[1, 2, 3, 4, 7, 8, 10, 11], &[2, 5, 6, 9, 10, 11],
        &[3, 5, 6, 12], &[1, 2, 4, 5, 6, 7, 9, 10, 11],
    ],
    [
        &[8, 11, 12], &[1, 2, 3, 4, 5, 8, 9, 11, 12], &[3, 5, 6, 9, 11, 12], &[3, 5, 6, 9, 11],
        &[5, 8, 9, 10, 11], &[1, 2, 3, 4, 5, 8, 9, 10, 11], &[3, 4, 5, 8, 9, 10, 11],
        &[1, 2, 3, 4, 5, 8, 9, 11],
    ],
    [
        &[1, 2, 4, 7, 8, 10, 11], &[3, 6, 11], &[3, 5, 6, 10, 11, 12], &[6, 8, 9, 10, 11, 12],
        &[5, 6, 11, 12], &[6, 11, 12], &[3, 5, 6, 11], &[1, 3, 4, 6, 10, 11],
    ],
];

/// Grid totals: invariants of the table, whatever the placements.
pub static BHINNASHTAKA_TOTAL: [i32; 7] = [48, 49, 39, 54, 56, 52, 39];

pub const SARVASHTAKA_TOTAL: i32 = 337;

/// Rashi pairs sharing one ruler; Cancer and Leo are absent, their rulers own no second sign.
pub static EKADHIPATYA_PAIRS: [[i32; 2]; 5] = [[0, 7], [1, 6], [2, 5], [8, 11], [9, 10]];

pub static TRIKONA_TRIADS: [[i32; 3]; 4] = [[0, 4, 8], [1, 5, 9], [2, 6, 10], [3, 7, 11]];

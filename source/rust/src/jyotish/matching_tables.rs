//! GENERATED FILE: do not edit. Written from `source/ts/src/jyotish/matchingTables.ts` by
//! `bash generate/tables/tables.sh`.
//!
//! Sources: BPHS ch. 7, Muhurta-chintamani, Brihat Samhita. Graha indices:
//! 0 Sun, 1 Moon, 2 Mars, 3 Mercury, 4 Jupiter, 5 Venus, 6 Saturn.

/// Sources: BPHS ch. 7, Muhurta-chintamani, Brihat Samhita. Graha indices:
/// 0 Sun, 1 Moon, 2 Mars, 3 Mercury, 4 Jupiter, 5 Venus, 6 Saturn.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Varna {
    Brahmin,
    Kshatriya,
    Vaishya,
    Shudra,
}

impl Varna {
    pub const ALL: [Varna; 4] = [
        Varna::Brahmin,
        Varna::Kshatriya,
        Varna::Vaishya,
        Varna::Shudra,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            Varna::Brahmin => "brahmin",
            Varna::Kshatriya => "kshatriya",
            Varna::Vaishya => "vaishya",
            Varna::Shudra => "shudra",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Vashya {
    Quadruped,
    Human,
    Water,
    Wild,
    Insect,
}

impl Vashya {
    pub const ALL: [Vashya; 5] = [
        Vashya::Quadruped,
        Vashya::Human,
        Vashya::Water,
        Vashya::Wild,
        Vashya::Insect,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            Vashya::Quadruped => "quadruped",
            Vashya::Human => "human",
            Vashya::Water => "water",
            Vashya::Wild => "wild",
            Vashya::Insect => "insect",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum YoniAnimal {
    Horse,
    Elephant,
    Sheep,
    Snake,
    Dog,
    Cat,
    Rat,
    Cow,
    Buffalo,
    Tiger,
    Deer,
    Monkey,
    Mongoose,
    Lion,
}

impl YoniAnimal {
    pub const ALL: [YoniAnimal; 14] = [
        YoniAnimal::Horse,
        YoniAnimal::Elephant,
        YoniAnimal::Sheep,
        YoniAnimal::Snake,
        YoniAnimal::Dog,
        YoniAnimal::Cat,
        YoniAnimal::Rat,
        YoniAnimal::Cow,
        YoniAnimal::Buffalo,
        YoniAnimal::Tiger,
        YoniAnimal::Deer,
        YoniAnimal::Monkey,
        YoniAnimal::Mongoose,
        YoniAnimal::Lion,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            YoniAnimal::Horse => "horse",
            YoniAnimal::Elephant => "elephant",
            YoniAnimal::Sheep => "sheep",
            YoniAnimal::Snake => "snake",
            YoniAnimal::Dog => "dog",
            YoniAnimal::Cat => "cat",
            YoniAnimal::Rat => "rat",
            YoniAnimal::Cow => "cow",
            YoniAnimal::Buffalo => "buffalo",
            YoniAnimal::Tiger => "tiger",
            YoniAnimal::Deer => "deer",
            YoniAnimal::Monkey => "monkey",
            YoniAnimal::Mongoose => "mongoose",
            YoniAnimal::Lion => "lion",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Gana {
    Deva,
    Manushya,
    Rakshasa,
}

impl Gana {
    pub const ALL: [Gana; 3] = [Gana::Deva, Gana::Manushya, Gana::Rakshasa];

    pub const fn as_str(self) -> &'static str {
        match self {
            Gana::Deva => "deva",
            Gana::Manushya => "manushya",
            Gana::Rakshasa => "rakshasa",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Nadi {
    Adi,
    Madhya,
    Antya,
}

impl Nadi {
    pub const ALL: [Nadi; 3] = [Nadi::Adi, Nadi::Madhya, Nadi::Antya];

    pub const fn as_str(self) -> &'static str {
        match self {
            Nadi::Adi => "adi",
            Nadi::Madhya => "madhya",
            Nadi::Antya => "antya",
        }
    }
}

pub static VARNA_RANK: [i32; 4] = [4, 3, 2, 1];

#[rustfmt::skip]
pub static RASHI_VARNA: [Varna; 12] = [
    Varna::Kshatriya, Varna::Vaishya, Varna::Shudra, Varna::Brahmin, Varna::Kshatriya,
    Varna::Vaishya, Varna::Shudra, Varna::Brahmin, Varna::Kshatriya, Varna::Vaishya,
    Varna::Shudra, Varna::Brahmin,
];

/// Dominant vashya per rashi; the classical half-sign nuance is not modelled.
#[rustfmt::skip]
pub static RASHI_VASHYA: [Vashya; 12] = [
    Vashya::Quadruped, Vashya::Quadruped, Vashya::Human, Vashya::Water, Vashya::Wild,
    Vashya::Human, Vashya::Human, Vashya::Insect, Vashya::Human, Vashya::Quadruped,
    Vashya::Human, Vashya::Water,
];

#[rustfmt::skip]
pub static VASHYA_SCORE: [[f64; 5]; 5] = [
    [2.0, 0.0, 1.0, 0.0, 1.0], [0.0, 2.0, 0.5, 0.0, 0.5], [1.0, 0.5, 2.0, 0.0, 0.5],
    [0.0, 0.0, 0.0, 2.0, 0.0], [0.5, 0.5, 0.5, 0.0, 2.0],
];

#[rustfmt::skip]
pub static NAKSHATRA_YONI: [YoniAnimal; 27] = [
    YoniAnimal::Horse, YoniAnimal::Elephant, YoniAnimal::Sheep, YoniAnimal::Snake,
    YoniAnimal::Snake, YoniAnimal::Dog, YoniAnimal::Cat, YoniAnimal::Sheep, YoniAnimal::Cat,
    YoniAnimal::Rat, YoniAnimal::Rat, YoniAnimal::Cow, YoniAnimal::Buffalo,
    YoniAnimal::Tiger, YoniAnimal::Buffalo, YoniAnimal::Tiger, YoniAnimal::Deer,
    YoniAnimal::Deer, YoniAnimal::Dog, YoniAnimal::Monkey, YoniAnimal::Mongoose,
    YoniAnimal::Monkey, YoniAnimal::Lion, YoniAnimal::Horse, YoniAnimal::Lion,
    YoniAnimal::Cow, YoniAnimal::Elephant,
];

/// Ashtakoot Yoni koota, boy row by girl column in `yoniIndex` order; symmetric. 4 same
/// animal, 3 friendly, 2 neutral, 1 unfriendly, 0 the seven mahavaira pairs, the only
/// cells Muhurta Chintamani (vivaha 25-26) fixes itself. The rest is the Yoni chakra of
/// Mahidhar Sharma's Hindi tika on that text as carried by Frawley and the Jagannatha
/// Hora port PyJHora, whose table this equals except horse-deer 3 and tiger-lion 2,
/// which follow the printed chakra.
#[rustfmt::skip]
pub static YONI_SCORE: [[i32; 14]; 14] = [
    [4, 2, 2, 3, 2, 2, 2, 1, 0, 1, 3, 3, 2, 1], [2, 4, 3, 3, 2, 2, 2, 2, 3, 1, 2, 3, 2, 0],
    [2, 3, 4, 2, 1, 2, 1, 3, 3, 1, 2, 0, 3, 1], [3, 3, 2, 4, 2, 1, 1, 1, 1, 2, 2, 2, 0, 2],
    [2, 2, 1, 2, 4, 2, 1, 2, 2, 1, 0, 2, 1, 1], [2, 2, 2, 1, 2, 4, 0, 2, 2, 1, 3, 3, 2, 1],
    [2, 2, 1, 1, 1, 0, 4, 2, 2, 2, 2, 2, 1, 2], [1, 2, 3, 1, 2, 2, 2, 4, 3, 0, 3, 2, 2, 1],
    [0, 3, 3, 1, 2, 2, 2, 3, 4, 1, 2, 2, 2, 1], [1, 1, 1, 2, 1, 1, 2, 0, 1, 4, 1, 1, 2, 2],
    [3, 2, 2, 2, 0, 3, 2, 3, 2, 1, 4, 2, 2, 1], [3, 3, 0, 2, 2, 3, 2, 2, 2, 1, 2, 4, 3, 2],
    [2, 2, 3, 0, 1, 2, 1, 2, 2, 2, 2, 3, 4, 2], [1, 0, 1, 2, 1, 1, 2, 1, 1, 2, 1, 2, 2, 4],
];

pub static RASHI_LORD: [i32; 12] = [2, 5, 3, 1, 0, 3, 5, 2, 4, 6, 6, 4];

/// Naisargika Maitri per BPHS ch. 4: 1 = Mitra, 0 = Sama, -1 = Shatru. The
/// diagonal is unused: a shared rashi-lord scores full marks by convention.
#[rustfmt::skip]
pub static NAISARGIKA_MAITRI: [[i32; 7]; 7] = [
    [0, 1, 1, 0, 1, -1, -1], [1, 0, 0, 1, 0, 0, 0], [1, 1, 0, -1, 1, 0, 0],
    [1, -1, 0, 0, 0, 1, 0], [1, 1, 1, -1, 0, -1, 0], [-1, -1, 0, 1, 0, 0, 1],
    [-1, -1, -1, 1, 0, 1, 0],
];

pub static GRAHA_MAITRI_SCORE: [[f64; 3]; 3] = [[0.0, 1.0, 0.5], [1.0, 3.0, 4.0], [0.5, 4.0, 5.0]];

#[rustfmt::skip]
pub static NAKSHATRA_GANA: [Gana; 27] = [
    Gana::Deva, Gana::Manushya, Gana::Rakshasa, Gana::Manushya, Gana::Deva, Gana::Manushya,
    Gana::Deva, Gana::Deva, Gana::Rakshasa, Gana::Rakshasa, Gana::Manushya, Gana::Manushya,
    Gana::Deva, Gana::Rakshasa, Gana::Deva, Gana::Rakshasa, Gana::Deva, Gana::Rakshasa,
    Gana::Rakshasa, Gana::Manushya, Gana::Manushya, Gana::Deva, Gana::Rakshasa,
    Gana::Rakshasa, Gana::Manushya, Gana::Manushya, Gana::Deva,
];

pub static GANA_SCORE: [[i32; 3]; 3] = [[6, 5, 1], [5, 6, 0], [1, 0, 6]];

#[rustfmt::skip]
pub static NAKSHATRA_NADI: [Nadi; 27] = [
    Nadi::Adi, Nadi::Madhya, Nadi::Antya, Nadi::Antya, Nadi::Madhya, Nadi::Adi, Nadi::Adi,
    Nadi::Madhya, Nadi::Antya, Nadi::Antya, Nadi::Madhya, Nadi::Adi, Nadi::Adi,
    Nadi::Madhya, Nadi::Antya, Nadi::Antya, Nadi::Madhya, Nadi::Adi, Nadi::Adi,
    Nadi::Madhya, Nadi::Antya, Nadi::Antya, Nadi::Madhya, Nadi::Adi, Nadi::Adi,
    Nadi::Madhya, Nadi::Antya,
];

/// Inauspicious-tara remainders (1-indexed): 3=Vipat, 5=Pratyari, 7=Vadha.
pub static INAUSPICIOUS_TARA_REMAINDERS: [i32; 3] = [3, 5, 7];

/// Bhakoot pairs that score 0, ordered (d_boy_to_girl, d_girl_to_boy).
#[rustfmt::skip]
pub static BHAKOOT_DOSHIC_DISTANCES: [[i32; 2]; 6] = [
    [2, 12], [12, 2], [5, 9], [9, 5], [6, 8], [8, 6],
];

pub const fn vashya_index(v: Vashya) -> usize {
    v as usize
}

pub const fn yoni_index(v: YoniAnimal) -> usize {
    v as usize
}

pub const fn maitri_idx(v: i32) -> usize {
    (v + 1) as usize
}

pub const fn gana_idx(v: Gana) -> usize {
    v as usize
}

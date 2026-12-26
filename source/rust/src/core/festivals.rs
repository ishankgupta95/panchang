use std::cell::{Cell, RefCell};

use crate::types::string_enum;
use crate::types::unlocalized::UtcWindow;
use crate::types::FestivalRegion::{self, *};
use crate::types::{FestivalInfo, FestivalType, PanchangError, Text};

string_enum! {
    /// The part of the day a rule samples.
    pub enum FestivalDateRule {
        Sunrise = "sunrise",
        Madhyahna = "madhyahna",
        Aparahna = "aparahna",
        AparahnaFull = "aparahna-full",
        Pradosha = "pradosha",
        Nishita = "nishita",
        JanmashtamiNishita = "janmashtami-nishita",
        Chandrodaya = "chandrodaya",
    }
}

/// How the day is chosen when a [`DayGeometry`] is supplied; `date_rule` is the sample test used without
/// one. Windows: madhyahna is the third fifth of the daytime, pradosha the first fifth of the night,
/// nishita the 8th of 15 night muhurtas, arunodaya the 96 minutes before sunrise. A sunrise rule with no
/// `select` takes the first of two udaya days.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum TithiSelection {
    /// Every day whose sunrise holds the tithi, vriddhi days included (Phagli, pending a regional
    /// capture).
    UdayaEach,
    /// The later of two udaya days (Tritiya vratas joined with Chaturthi, Rath Yatra's Dwitiya with
    /// Tritiya).
    UdayaLast,
    /// The first udaya day with 3 muhurtas of the tithi after sunrise, else the day the tithi begins.
    Trimuhurta,
    /// The day whose window holds more of the tithi, the earlier on a tie; no overlap falls back to udaya.
    Madhyahna,
    Pradosha,
    Daytime,
    /// The last day whose window touches the tithi (Rama Navami rejects Ashtami-viddha Navami).
    MadhyahnaLast,
    /// The first full aparahna, else the larger overlap; none, udaya. Then `udaya_nakshatra` may move it a
    /// day.
    Aparahna,
    /// One full nishita wins, two full the later, else the larger overlap; none, the civil day it begins.
    Nishita,
    /// The first day whose arunodaya touches the tithi, else the day it begins.
    Arunodaya,
    /// The first day whose midday follows the tithi's start.
    MiddayStart,
    /// The first day whose aparahna starts after the tithi does (the Savitri vratas join the tithi before).
    AparahnaStart,
    /// The first day whose sunset less 2 muhurtas follows the tithi's start.
    NavamiStart,
    /// The Holika Dahan ladder on Phalguna Purnima: pradosha free of Bhadra, else Bhadra-puchha.
    Holika,
    /// The first udaya day, unless that is the tenth from the Amavasya's and the tithi had begun by sunset on
    /// the ninth: then the ninth (Saddula Bathukamma, fitted to the dates kept; no source states it).
    UdayaByNinth,
    /// The last udaya day if it has 6 muhurtas of the tithi after sunrise, else the day before it. When
    /// `upakarma_barred` rejects that day, the `fallback_nakshatra` day of the same paksha, by 3 muhurtas.
    Upakarma,
}

/// `Skip` and `ShiftToNija` are deliberately identical: one Nija per masa index per year.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum AdhikaBehaviour {
    Skip,
    ShiftToNija,
    ObserveInBoth,
    /// Ties the rule to the month after its own: when that one has an adhika month in front, the rule
    /// falls in it instead.
    BeforeNextNija,
}

/// Keyed by exactly one of: masa+tithi, solarMasa+nakshatra, masa+nakshatra, masa+vara.
#[derive(Clone, Copy, Debug)]
struct FestivalRule {
    key: &'static str,
    r#type: FestivalType,
    masa: Option<i32>,
    tithi: Option<i32>,
    solar_masa: Option<i32>,
    nakshatra: Option<i32>,
    vara: Option<i32>,
    date_rule: FestivalDateRule,
    bhadra_exclude: bool,
    adhika_behaviour: AdhikaBehaviour,
    /// Naming only. Diwali is "Kartika Amavasya" Purnimanta, "Ashwin" Amanta.
    purnimanta_naming: bool,
    /// Allow-list; `None` is pan-Indian. `All` marks a listed rule universal.
    regions: Option<&'static [FestivalRegion]>,
    tithi_range: Option<(i32, i32)>,
    /// Kshaya anchor: `false` gives it to the day that holds it, `true` drops it.
    excludes_kshaya: bool,
    /// Confine the anchor to Shukla paksha, judged on the sunrise tithi.
    shukla_only: bool,
    /// The later day wins when the anchor pervades the kala on two consecutive days.
    prefers_last: bool,
    /// Kala the anchor NAKSHATRA must pervade. Sama Upakarma is aparahna.
    nakshatra_date_rule: FestivalDateRule,
    /// Second choice, used only when the anchor is absent from the rest of the paksha or `upakarma_barred`
    /// rejects its day. Touching no sunrise, it takes the day that contains it.
    fallback_nakshatra: Option<i32>,
    /// Day choice with a day geometry.
    select: Option<TithiSelection>,
    /// Regions whose almanac ignores `select` and takes the first udaya day.
    udaya_regions: &'static [FestivalRegion],
    /// The festival falls `anchor_offset` days after the day chosen for `anchor_tithi` (default `tithi`).
    anchor_tithi: Option<i32>,
    anchor_offset: i32,
    /// A later udaya day holding this nakshatra at sunrise and in the kala takes over from a day without
    /// it.
    udaya_nakshatra: Option<i32>,
    /// The `vara` falls in the 7 days ending on this tithi's udaya day.
    vara_before_tithi: Option<i32>,
    /// masa+vara only: judge the month in the caller's masa system (Nepal: the solar month), not always
    /// amanta.
    follows_masa_system: bool,
}

const fn rule(key: &'static str, r#type: FestivalType) -> FestivalRule {
    FestivalRule {
        key,
        r#type,
        masa: None,
        tithi: None,
        solar_masa: None,
        nakshatra: None,
        vara: None,
        date_rule: FestivalDateRule::Sunrise,
        bhadra_exclude: false,
        adhika_behaviour: AdhikaBehaviour::Skip,
        purnimanta_naming: false,
        regions: None,
        tithi_range: None,
        excludes_kshaya: false,
        shukla_only: false,
        prefers_last: false,
        nakshatra_date_rule: FestivalDateRule::Sunrise,
        fallback_nakshatra: None,
        select: None,
        udaya_regions: &[],
        anchor_tithi: None,
        anchor_offset: 0,
        udaya_nakshatra: None,
        vara_before_tithi: None,
        follows_masa_system: false,
    }
}

const fn major(key: &'static str) -> FestivalRule {
    rule(key, FestivalType::Major)
}

const fn minor(key: &'static str) -> FestivalRule {
    rule(key, FestivalType::Minor)
}

/// The keys of the TypeScript's object literals.
impl FestivalRule {
    const fn tithi(mut self, masa: i32, tithi: i32) -> FestivalRule {
        self.masa = Some(masa);
        self.tithi = Some(tithi);
        self
    }

    const fn vara(mut self, masa: i32, vara: i32) -> FestivalRule {
        self.masa = Some(masa);
        self.vara = Some(vara);
        self
    }

    const fn nakshatra(mut self, masa: i32, nakshatra: i32) -> FestivalRule {
        self.masa = Some(masa);
        self.nakshatra = Some(nakshatra);
        self
    }

    const fn solar_nakshatra(mut self, solar_masa: i32, nakshatra: i32) -> FestivalRule {
        self.solar_masa = Some(solar_masa);
        self.nakshatra = Some(nakshatra);
        self
    }

    const fn tithi_range(mut self, first: i32, last: i32) -> FestivalRule {
        self.tithi_range = Some((first, last));
        self
    }

    const fn date_rule(mut self, value: FestivalDateRule) -> FestivalRule {
        self.date_rule = value;
        self
    }

    const fn adhika_behaviour(mut self, value: AdhikaBehaviour) -> FestivalRule {
        self.adhika_behaviour = value;
        self
    }

    const fn regions(mut self, value: &'static [FestivalRegion]) -> FestivalRule {
        self.regions = Some(value);
        self
    }

    const fn nakshatra_date_rule(mut self, value: FestivalDateRule) -> FestivalRule {
        self.nakshatra_date_rule = value;
        self
    }

    const fn fallback_nakshatra(mut self, value: i32) -> FestivalRule {
        self.fallback_nakshatra = Some(value);
        self
    }

    const fn select(mut self, value: TithiSelection) -> FestivalRule {
        self.select = Some(value);
        self
    }

    const fn udaya_regions(mut self, value: &'static [FestivalRegion]) -> FestivalRule {
        self.udaya_regions = value;
        self
    }

    const fn anchor_tithi(mut self, value: i32) -> FestivalRule {
        self.anchor_tithi = Some(value);
        self
    }

    const fn anchor_offset(mut self, value: i32) -> FestivalRule {
        self.anchor_offset = value;
        self
    }

    const fn udaya_nakshatra(mut self, value: i32) -> FestivalRule {
        self.udaya_nakshatra = Some(value);
        self
    }

    const fn vara_before_tithi(mut self, value: i32) -> FestivalRule {
        self.vara_before_tithi = Some(value);
        self
    }

    const fn bhadra_exclude(mut self) -> FestivalRule {
        self.bhadra_exclude = true;
        self
    }

    const fn purnimanta_naming(mut self) -> FestivalRule {
        self.purnimanta_naming = true;
        self
    }

    const fn excludes_kshaya(mut self) -> FestivalRule {
        self.excludes_kshaya = true;
        self
    }

    const fn shukla_only(mut self) -> FestivalRule {
        self.shukla_only = true;
        self
    }

    const fn prefers_last(mut self) -> FestivalRule {
        self.prefers_last = true;
        self
    }

    const fn follows_masa_system(mut self) -> FestivalRule {
        self.follows_masa_system = true;
        self
    }
}

/// The TypeScript's rules also have a `type`, which nothing reads.
struct SankrantiRegionalRule {
    key: &'static str,
    regions: &'static [FestivalRegion],
}

fn sankranti_regional(rashi: i32) -> &'static [SankrantiRegionalRule] {
    match rashi {
        3 => &[
            SankrantiRegionalRule {
                key: "dakshinayana",
                regions: &[All],
            },
            SankrantiRegionalRule {
                key: "harela",
                regions: &[Uttarakhand],
            },
        ],
        4 => &[SankrantiRegionalRule {
            key: "singh_sankranti",
            regions: &[Odisha, Bihar, Jharkhand, Nepal],
        }],
        5 => &[SankrantiRegionalRule {
            key: "sair",
            regions: &[HimachalPradesh],
        }],
        9 => &[
            SankrantiRegionalRule {
                key: "makar_sankranti",
                regions: &[All],
            },
            SankrantiRegionalRule {
                key: "pongal",
                regions: &[TamilNadu],
            },
            SankrantiRegionalRule {
                key: "uttarayan",
                regions: &[Gujarat],
            },
            SankrantiRegionalRule {
                key: "magh_bihu",
                regions: &[Assam],
            },
            SankrantiRegionalRule {
                key: "ayyappa_makara_jyothi",
                regions: &[Kerala],
            },
        ],
        _ => &[],
    }
}

/// Those that keep the sunset rule of Tamil Nadu's calendar: a transit after sunset is the next day's.
fn sunset_sankranti_regional(rashi: i32) -> &'static [SankrantiRegionalRule] {
    match rashi {
        0 => &[
            SankrantiRegionalRule {
                key: "puthandu",
                regions: &[TamilNadu],
            },
            SankrantiRegionalRule {
                key: "bohag_bihu",
                regions: &[Assam],
            },
        ],
        6 => &[SankrantiRegionalRule {
            key: "kati_bihu",
            regions: &[Assam],
        }],
        _ => &[],
    }
}

const LOHRI_REGIONS: &[FestivalRegion] = &[Punjab, Haryana, HimachalPradesh];

/// Raja Parba: the days before, of and after Mithuna Sankranti; no 4th day.
const RAJA_REGIONS: &[FestivalRegion] = &[Odisha];

/// Karthigai Deepam replaces that day's Masik Karthigai; elsewhere the day stays Masik Karthigai.
const KARTHIGAI_DEEPAM_REGIONS: &[FestivalRegion] = &[TamilNadu];

/// Chandra masa (Amanta) 0=Chaitra … 11=Phalguna; tithi 0=Shukla Pratipada … 14=Purnima … 15=Krishna
/// Pratipada … 29=Amavasya; nakshatra 0=Ashwini … 26=Revati; solar masa 0=Mesha … 11=Meena.
static FESTIVAL_REGISTRY: [FestivalRule; 55] = [
    major("ugadi").tithi(0, 0),
    major("rama_navami")
        .tithi(0, 8)
        .date_rule(FestivalDateRule::Madhyahna)
        .adhika_behaviour(AdhikaBehaviour::ShiftToNija)
        .select(TithiSelection::MadhyahnaLast),
    major("hanuman_jayanti").tithi(0, 14),
    major("akshaya_tritiya")
        .tithi(1, 2)
        .date_rule(FestivalDateRule::Madhyahna)
        .select(TithiSelection::Trimuhurta),
    major("parashurama_jayanti")
        .tithi(1, 2)
        .date_rule(FestivalDateRule::Madhyahna)
        .select(TithiSelection::Pradosha),
    major("guru_purnima").tithi(3, 14),
    minor("nag_panchami")
        .tithi(4, 4)
        .select(TithiSelection::Trimuhurta),
    major("raksha_bandhan")
        .tithi(4, 14)
        .bhadra_exclude()
        .select(TithiSelection::Trimuhurta),
    major("krishna_janmashtami")
        .tithi(4, 22)
        .date_rule(FestivalDateRule::JanmashtamiNishita)
        .adhika_behaviour(AdhikaBehaviour::ShiftToNija),
    major("ganesh_chaturthi")
        .tithi(5, 3)
        .date_rule(FestivalDateRule::Madhyahna)
        .select(TithiSelection::Madhyahna),
    major("anant_chaturdashi").tithi(5, 13),
    major("navaratri").tithi(6, 0),
    major("durga_ashtami").tithi(6, 7),
    major("maha_navami")
        .tithi(6, 8)
        .select(TithiSelection::NavamiStart)
        .udaya_regions(&[Kerala]),
    major("dussehra")
        .tithi(6, 9)
        .date_rule(FestivalDateRule::AparahnaFull)
        .select(TithiSelection::Aparahna)
        .udaya_nakshatra(21)
        .udaya_regions(&[Kerala]),
    major("sharad_purnima")
        .tithi(6, 14)
        .select(TithiSelection::Nishita),
    major("karva_chauth")
        .tithi(6, 18)
        .date_rule(FestivalDateRule::Chandrodaya)
        .purnimanta_naming(),
    major("dhanteras")
        .tithi(6, 27)
        .date_rule(FestivalDateRule::Pradosha)
        .purnimanta_naming()
        .select(TithiSelection::Pradosha),
    major("narak_chaturdashi")
        .tithi(6, 28)
        .purnimanta_naming()
        .select(TithiSelection::Arunodaya),
    major("diwali")
        .tithi(6, 29)
        .date_rule(FestivalDateRule::Pradosha)
        .purnimanta_naming()
        .select(TithiSelection::Pradosha),
    minor("kartika_purnima").tithi(7, 14),
    major("vasant_panchami")
        .tithi(10, 4)
        .date_rule(FestivalDateRule::Madhyahna)
        .select(TithiSelection::MiddayStart),
    major("maha_shivaratri")
        .tithi(10, 28)
        .date_rule(FestivalDateRule::Nishita)
        .select(TithiSelection::Nishita),
    major("holika_dahan")
        .tithi(11, 14)
        .select(TithiSelection::Holika),
    major("holi")
        .tithi(11, 14)
        .select(TithiSelection::Holika)
        .anchor_offset(1),
    major("mahalaya_amavasya")
        .tithi(5, 29)
        .date_rule(FestivalDateRule::Aparahna)
        .select(TithiSelection::Aparahna),
    major("chhath_nahay_khay")
        .tithi(7, 3)
        .anchor_tithi(5)
        .anchor_offset(-2),
    major("chhath_kharna")
        .tithi(7, 4)
        .anchor_tithi(5)
        .anchor_offset(-1),
    major("chhath_sandhya_arghya").tithi(7, 5),
    major("chhath_usha_arghya")
        .tithi(7, 6)
        .anchor_tithi(5)
        .anchor_offset(1),
    major("vat_savitri_amavasya")
        .tithi(1, 29)
        .date_rule(FestivalDateRule::Aparahna)
        .prefers_last()
        .select(TithiSelection::AparahnaStart),
    major("vat_savitri_purnima")
        .tithi(2, 14)
        .select(TithiSelection::AparahnaStart),
    major("yajur_upakarma")
        .tithi(4, 14)
        .select(TithiSelection::Upakarma)
        .fallback_nakshatra(12),
    minor("shravan_somvar")
        .vara(4, 1)
        .adhika_behaviour(AdhikaBehaviour::ObserveInBoth)
        .follows_masa_system(),
    minor("mangala_gauri")
        .vara(4, 2)
        .adhika_behaviour(AdhikaBehaviour::ObserveInBoth)
        .follows_masa_system(),
    minor("kartik_somvar")
        .vara(7, 1)
        .adhika_behaviour(AdhikaBehaviour::ObserveInBoth)
        .follows_masa_system(),
    minor("magha_shanivar")
        .vara(10, 6)
        .adhika_behaviour(AdhikaBehaviour::ObserveInBoth)
        .follows_masa_system(),
    major("onam")
        .solar_nakshatra(4, 21)
        .adhika_behaviour(AdhikaBehaviour::ObserveInBoth),
    major("rig_upakarma")
        .nakshatra(4, 21)
        .shukla_only()
        .fallback_nakshatra(12),
    major("sama_upakarma")
        .nakshatra(5, 12)
        .shukla_only()
        .nakshatra_date_rule(FestivalDateRule::Aparahna),
    major("gudi_padwa").tithi(0, 0).regions(&[Maharashtra, Goa]),
    major("gangaur")
        .tithi(0, 2)
        .regions(&[Rajasthan])
        .select(TithiSelection::UdayaLast),
    major("karaga").tithi(0, 14).regions(&[Karnataka]),
    minor("bonalu")
        .vara(3, 0)
        .adhika_behaviour(AdhikaBehaviour::ObserveInBoth)
        .regions(&[Telangana]),
    major("hariyali_teej")
        .tithi(4, 2)
        .regions(&[Rajasthan, UttarPradesh, Bihar, Haryana, MadhyaPradesh])
        .select(TithiSelection::UdayaLast),
    major("kajari_teej")
        .tithi(4, 17)
        .regions(&[Rajasthan, UttarPradesh, MadhyaPradesh])
        .select(TithiSelection::UdayaLast),
    major("hartalika_teej")
        .tithi(5, 2)
        .regions(&[Rajasthan, UttarPradesh, Bihar, Maharashtra, MadhyaPradesh])
        .select(TithiSelection::UdayaLast),
    major("govardhan_puja")
        .tithi(7, 0)
        .regions(&[
            UttarPradesh,
            Bihar,
            Haryana,
            Rajasthan,
            Gujarat,
            MadhyaPradesh,
            Punjab,
            Jharkhand,
        ])
        .select(TithiSelection::Daytime),
    major("bhai_dooj")
        .tithi(7, 1)
        .regions(&[
            UttarPradesh,
            Bihar,
            Haryana,
            Maharashtra,
            Gujarat,
            Rajasthan,
            MadhyaPradesh,
            WestBengal,
            Jharkhand,
            Nepal,
        ])
        .select(TithiSelection::Aparahna),
    minor("phagli")
        .tithi(11, 14)
        .regions(&[HimachalPradesh])
        .excludes_kshaya()
        .select(TithiSelection::UdayaEach),
    major("jagannath_rath_yatra")
        .tithi(3, 1)
        .select(TithiSelection::UdayaLast),
    major("varamahalakshmi")
        .vara(4, 5)
        .regions(&[Karnataka, AndhraPradesh, Telangana, TamilNadu])
        .tithi_range(7, 13)
        .vara_before_tithi(14),
    major("bathukamma_start")
        .tithi(5, 29)
        .adhika_behaviour(AdhikaBehaviour::BeforeNextNija)
        .regions(&[Telangana]),
    major("bathukamma_saddula")
        .tithi(6, 7)
        .select(TithiSelection::UdayaByNinth)
        .regions(&[Telangana]),
    major("ayudha_puja").tithi(6, 8).regions(&[
        TamilNadu,
        Karnataka,
        AndhraPradesh,
        Telangana,
        Kerala,
    ]),
];

/// Named by (amanta masa, paksha): paksha 0 = Shukla (tithi 10), 1 = Krishna (tithi 25). Almanacs file the
/// Krishna names under the purnimanta month, one later: amanta Chaitra Krishna is purnimanta Vaishakha Krishna.
const EKADASHI_NAMES: [[&str; 2]; 12] = [
    ["kamada", "varuthini"],
    ["mohini", "apara"],
    ["nirjala", "yogini"],
    ["devshayani", "kamika"],
    ["putrada", "aja"], // Putrada = Pavitra
    ["parivartini", "indira"],
    ["pashankusha", "rama"],
    ["prabodhini", "utpanna"],
    ["mokshada", "saphala"],
    ["pausha_putrada", "shattila"],
    ["jaya", "vijaya"],
    ["amalaki", "papamochani"],
];

const ADHIKA_EKADASHI_NAMES: [&str; 2] = ["padmini", "parama"];

/// Named Pradosha by vara; sources disagree on paksha, so vara alone names it.
const PRADOSHA_NAMES: [&str; 7] = [
    "ravi_pradosha",
    "som_pradosha",
    "bhauma_pradosha",
    "saumya_pradosha",
    "guru_pradosha",
    "bhrigu_pradosha",
    "shani_pradosha",
];

/// One Hindu day, epoch milliseconds.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct KalaDay {
    pub sunrise: i64,
    pub sunset: i64,
    pub next_sunrise: i64,
}

/// The days around today and the instants the tithi-selection rules measure kala windows against.
pub struct DayGeometry<'a> {
    pub today: KalaDay,
    /// Hindu day `k` days from today (`day(0)` is `today`); `None` past a polar gap.
    pub day: &'a dyn Fn(i32) -> Result<Option<KalaDay>, PanchangError>,
    pub tithi_at: &'a dyn Fn(i64) -> i32,
    pub nakshatra_at: &'a dyn Fn(i64) -> i32,
    /// The instant, to 1 s, at which the Moon-Sun elongation reaches `deg` for the crossing nearest
    /// `near_ms`. Bracketed on a fixed 6 h grid, so every day that asks gets the same instant.
    pub elongation_reaches: &'a dyn Fn(i32, i64) -> i64,
    /// Local civil day number of an instant (days since 1970-01-01 local).
    pub local_day: &'a dyn Fn(i64) -> i64,
}

/// `Partial<Record<FestivalDateRule, number>>`: an index at some of the kalas.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct ByRule([Option<i32>; 8]);

impl ByRule {
    pub fn of(entries: &[(FestivalDateRule, i32)]) -> ByRule {
        let mut out = ByRule::default();
        for &(rule, value) in entries {
            out.set(rule, value);
        }
        out
    }

    pub fn get(&self, rule: FestivalDateRule) -> Option<i32> {
        self.0[rule as usize]
    }

    pub fn set(&mut self, rule: FestivalDateRule, value: i32) {
        self.0[rule as usize] = Some(value);
    }
}

/// The samples at the start and at the end of each kala of another day.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct KalaSamples {
    pub start: ByRule,
    pub end: ByRule,
}

impl KalaSamples {
    fn has(&self, rule: FestivalDateRule, value: i32) -> bool {
        self.start.get(rule) == Some(value) || self.end.get(rule) == Some(value)
    }
}

/// An amanta month.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct MonthOfDay {
    pub index: i32,
    pub is_adhika: bool,
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct JanmashtamiNishita {
    pub ashtami_at_nishita: bool,
    pub rohini_at_nishita: bool,
    /// Tomorrow is the udaya-Ashtami day and its nishita has Ashtami or Rohini.
    pub next_day_claims: bool,
    /// Yesterday was an udaya-Ashtami day that already claimed (vriddha).
    pub prev_day_claimed: bool,
    /// Udaya Ashtami that touches neither last night's nishita nor tonight's: no other day can claim it.
    pub ashtami_between_nishitas: bool,
}

/// Index fields are taken at sunrise. A `None` is a key the TypeScript leaves out.
#[derive(Clone, Default)]
pub struct FestivalComputeContext<'a> {
    pub tithi_index: i32,
    pub nakshatra_index: i32,
    /// Krittika's day: the first day it holds a sunset, else the day it holds a sunrise. Absent: Krittika
    /// at sunrise.
    pub masik_karthigai_today: Option<bool>,
    /// Of the Masik Karthigai days in Tamil Karthigai (Sun in Vrischika at sunset), the one nearest that
    /// month's full moon. Lazy.
    pub karthigai_deepam_today: Option<&'a dyn Fn() -> bool>,
    /// Nakshatra at each kala's opening and closing instant, mirroring the tithi ladder.
    pub nakshatra_by_rule: ByRule,
    pub nakshatra_by_rule_start: ByRule,
    /// Nakshatra at YESTERDAY's sunrise, for the vriddha guard.
    pub prior_day_nakshatra_index: Option<i32>,
    /// Nakshatra at TOMORROW's sunrise: a solar-month nakshatra touching neither sunrise is kshaya today.
    pub next_day_nakshatra_index: Option<i32>,
    /// Solar masa at YESTERDAY's sunrise, so a vriddha pair straddling the month start keeps its in-month
    /// day.
    pub prior_day_solar_masa_index: Option<i32>,
    /// Another transit of the nakshatra gets a day later in today's solar month. Lazy: only a solar-month
    /// rule asks.
    pub nakshatra_later_in_solar_month: Option<&'a dyn Fn(i32) -> bool>,
    /// Nakshatras on a sunrise in the rest of this paksha. Lazy: only `fallback_nakshatra` asks.
    pub remaining_paksha_sunrise_nakshatras: Option<&'a dyn Fn() -> Vec<i32>>,
    /// Tithi at TOMORROW's kala samples. Lazy: only a `prefers_last` rule asks.
    pub next_day_tithi_by_rule: Option<&'a dyn Fn() -> KalaSamples>,
    /// Nakshatra at TOMORROW's kala samples, for the later-day dedupe. Lazy.
    pub next_day_nakshatra_by_rule: Option<&'a dyn Fn() -> KalaSamples>,
    /// Nakshatra at YESTERDAY's kala samples, for a transit that falls between two kalas. Lazy.
    pub prior_day_nakshatra_by_rule: Option<&'a dyn Fn() -> KalaSamples>,
    /// Tithis current at neither sunrise. Empty at the location-free call site in `panchang.rs`.
    pub kshaya_tithi_indices: Vec<i32>,
    /// Amanta masa at the NEXT sunrise. Read only for a kshaya Shukla Pratipada.
    pub next_day_masa_index: Option<i32>,
    pub next_day_is_adhika: Option<bool>,
    /// Lazy amanta masa at the NEXT sunrise, for a span that opens a month after today's sunrise.
    pub next_day_masa: Option<&'a dyn Fn() -> Result<MonthOfDay, PanchangError>>,
    /// Lazy: the amanta month today's lunation swallows (kshaya), or `None`.
    pub lost_masa_index: Option<&'a dyn Fn() -> Result<Option<i32>, PanchangError>>,
    /// Lazy: whether the lunation after today's is adhika. Absent: it is not.
    pub is_next_masa_adhika: Option<&'a dyn Fn() -> Result<bool, PanchangError>>,
    /// Lazy: Simha Sankranti, or an umbral lunar eclipse seen here, begins on this day before the middle of
    /// its night. Absent: never.
    pub upakarma_barred: Option<&'a dyn Fn(&KalaDay) -> Selected>,
    /// Absent (the instant path), every rule falls back to its `date_rule` samples.
    pub day_geometry: Option<&'a DayGeometry<'a>>,
    /// Amanta.
    pub chandra_masa_index: i32,
    /// Month for `follows_masa_system` rules: the caller's masa system, or the Nepali solar month. Absent:
    /// amanta.
    pub vara_masa_index: Option<i32>,
    pub amanta_masa_name: Option<Text>,
    pub purnimanta_masa_name: Option<Text>,
    pub is_adhika: bool,
    pub vara_index: i32,
    pub solar_masa_index: i32,
    /// Missing entries fall back to `tithi_index`.
    pub tithi_by_rule: ByRule,
    /// Kala START tithi; `tithi_by_rule` holds the end.
    pub tithi_by_rule_start: ByRule,
    pub prior_day_tithi_by_rule: ByRule,
    pub prior_day_tithi_by_rule_start: ByRule,
    /// Absent, `JanmashtamiNishita` degrades to plain nishita prevalence.
    pub janmashtami_nishita: Option<JanmashtamiNishita>,
    /// The sign the Sun enters between the middle of last night and of tonight; Makara goes by the sunsets.
    /// In Odisha the cut is 22:00 local mean time, Makara included.
    pub sankranti_rashi: Option<i32>,
    /// The sign it enters between yesterday's sunset and today's.
    pub sunset_sankranti_rashi: Option<i32>,
    pub next_day_sankranti_rashi: Option<i32>,
    /// The key of the day of Raja Parba this is, by Odisha's own Mithuna Sankranti.
    pub raja_parba_day: Option<&'static str>,
    pub vaisakhi_today: bool,
    pub vishu_today: bool,
    pub pohela_boishakh_today: bool,
    /// Dashami still active at arunodaya (~96 min before sunrise).
    pub ekadashi_dashami_viddha: bool,
    pub vaishnava_dwadashi_today: bool,
    /// The whole Ekadashi tithi falls between two sunrises.
    pub ekadashi_kshaya_today: bool,
    /// Day after a kshaya Ekadashi: the Vaishnava ("Gauna") fast.
    pub ekadashi_gauna_today: bool,
    pub ekadashi_vriddha_dwadashi_today: bool,
    pub ekadashi_vriddha_dwadashi_tomorrow: bool,
    /// Trisprisha: no sunrise inside Dwadashi, so the fast advances to day 1.
    pub ekadashi_trisprisha_today: bool,
    pub ekadashi_trisprisha_yesterday: bool,
    /// Ekadashi at today's AND tomorrow's sunrise: the fast is tomorrow, unless
    /// `ekadashi_vriddha_trisprisha`.
    pub ekadashi_vriddha_first_day: bool,
    /// Vriddha day 1 whose Dwadashi touches no sunrise: the Smarta fast is today, the Vaishnava tomorrow.
    pub ekadashi_vriddha_trisprisha: bool,
    pub bhadra: Option<UtcWindow>,
    /// Already offset-adjusted for local display.
    pub format_clock: Option<&'a dyn Fn(i64) -> String>,
    /// Absent: `All`.
    pub region: Option<FestivalRegion>,
}

type KalaWindow = fn(&KalaDay) -> (i64, i64);

const ARUNODAYA_MS: i64 = 96 * 60_000;

/// `Math.trunc(from + (span * num) / den)`.
fn part(from: i64, span: i64, num: i64, den: i64) -> i64 {
    (from as f64 + (span * num) as f64 / den as f64) as i64
}

/// Pradosha is three night muhurtas, nishita the 8th of fifteen.
mod kala {
    use super::{part, KalaDay, ARUNODAYA_MS};

    fn of_day(d: &KalaDay, first: i64, last: i64) -> (i64, i64) {
        let daytime = d.sunset - d.sunrise;
        (
            part(d.sunrise, daytime, first, 5),
            part(d.sunrise, daytime, last, 5),
        )
    }

    pub fn madhyahna(d: &KalaDay) -> (i64, i64) {
        of_day(d, 2, 3)
    }

    pub fn aparahna(d: &KalaDay) -> (i64, i64) {
        of_day(d, 3, 4)
    }

    pub fn pradosha(d: &KalaDay) -> (i64, i64) {
        (d.sunset, part(d.sunset, d.next_sunrise - d.sunset, 1, 5))
    }

    pub fn nishita(d: &KalaDay) -> (i64, i64) {
        let night = d.next_sunrise - d.sunset;
        (part(d.sunset, night, 7, 15), part(d.sunset, night, 8, 15))
    }

    pub fn daytime(d: &KalaDay) -> (i64, i64) {
        (d.sunrise, d.sunset)
    }

    pub fn arunodaya(d: &KalaDay) -> (i64, i64) {
        (d.sunrise - ARUNODAYA_MS, d.sunrise)
    }
}

#[derive(Clone, Copy)]
struct TithiSpan {
    start: i64,
    end: i64,
}

/// A `Map` of one call. It holds a handful of entries, so it is searched from end to end.
pub(super) struct Few<K, V>(RefCell<Vec<(K, V)>>);

impl<K: Copy + PartialEq, V: Copy> Few<K, V> {
    pub(super) fn new() -> Few<K, V> {
        Few(RefCell::new(Vec::new()))
    }

    pub(super) fn get(&self, key: K) -> Option<V> {
        let entries = self.0.borrow();
        entries.iter().find(|(k, _)| *k == key).map(|(_, v)| *v)
    }

    pub(super) fn set(&self, key: K, value: V) -> V {
        self.0.borrow_mut().push((key, value));
        value
    }
}

fn overlap(w: KalaWindow, d: Option<&KalaDay>, sp: TithiSpan) -> i64 {
    let Some(d) = d else { return 0 };
    let (a, b) = w(d);
    (b.min(sp.end) - a.max(sp.start)).max(0)
}

fn full(w: KalaWindow, d: Option<&KalaDay>, sp: TithiSpan) -> bool {
    d.is_some_and(|d| {
        let (a, b) = w(d);
        sp.start <= a && b <= sp.end
    })
}

fn udaya_in(d: Option<&KalaDay>, sp: TithiSpan) -> bool {
    d.is_some_and(|d| sp.start <= d.sunrise && d.sunrise < sp.end)
}

fn starts_in(d: Option<&KalaDay>, sp: TithiSpan) -> bool {
    d.is_some_and(|d| d.sunrise <= sp.start && sp.start < d.next_sunrise)
}

pub type Selected = Result<bool, PanchangError>;

/// Day choice for the tithi rules, measured on the anchor tithi's span against today's and its neighbours'
/// windows.
struct TithiSelector<'a> {
    ctx: &'a FestivalComputeContext<'a>,
    g: &'a DayGeometry<'a>,
    sunrise_tithis: Few<i32, Option<i32>>,
    spans: Few<i32, TithiSpan>,
    holika_memo: Cell<Option<Option<i32>>>,
}

impl<'a> TithiSelector<'a> {
    fn new(ctx: &'a FestivalComputeContext<'a>, g: &'a DayGeometry<'a>) -> TithiSelector<'a> {
        TithiSelector {
            ctx,
            g,
            sunrise_tithis: Few::new(),
            spans: Few::new(),
            holika_memo: Cell::new(None),
        }
    }

    fn day(&self, k: i32) -> Result<Option<KalaDay>, PanchangError> {
        (self.g.day)(k)
    }

    fn sunrise_tithi(&self, k: i32) -> Result<Option<i32>, PanchangError> {
        if let Some(known) = self.sunrise_tithis.get(k) {
            return Ok(known);
        }
        let tithi = self.day(k)?.map(|d| (self.g.tithi_at)(d.sunrise));
        Ok(self.sunrise_tithis.set(k, tithi))
    }

    fn span_of(&self, tithi: i32) -> TithiSpan {
        self.spans.get(tithi).unwrap_or_else(|| {
            let near = self.g.today.sunrise;
            let start = (self.g.elongation_reaches)(tithi * 12, near);
            let end = (self.g.elongation_reaches)(((tithi + 1) % 30) * 12, near);
            self.spans.set(tithi, TithiSpan { start, end })
        })
    }

    /// Today's sunrise tithi less `tithi`, in [-15, 14].
    fn offset(&self, tithi: i32) -> i32 {
        ((self.ctx.tithi_index - tithi + 45) % 30) - 15
    }

    /// Day `k` is the first whose sunrise the span holds, else the day holding the whole span.
    fn udaya_first_at(&self, sp: TithiSpan, k: i32) -> Selected {
        let d = self.day(k)?;
        Ok(if udaya_in(d.as_ref(), sp) {
            !udaya_in(self.day(k - 1)?.as_ref(), sp)
        } else {
            starts_in(d.as_ref(), sp) && !udaya_in(self.day(k + 1)?.as_ref(), sp)
        })
    }

    /// Sunrise samples at day `k`: the tithi at its sunrise, or a kshaya tithi that day holds.
    fn udaya_at(&self, tithi: i32, k: i32, last: bool) -> Selected {
        let Some(t) = self.sunrise_tithi(k)? else {
            return Ok(false);
        };
        if t == tithi {
            let neighbour = if last { k + 1 } else { k - 1 };
            return Ok(self.sunrise_tithi(neighbour)? != Some(tithi));
        }
        Ok(self
            .sunrise_tithi(k + 1)?
            .is_some_and(|next| (tithi - t + 30) % 30 == 1 && (next - tithi + 30) % 30 == 1))
    }

    fn max_overlap(&self, tithi: i32, w: KalaWindow, fallback: bool) -> Selected {
        let sp = self.span_of(tithi);
        let today = Some(&self.g.today);
        let yesterday = self.day(-1)?;
        let tomorrow = self.day(1)?;
        let o0 = overlap(w, today, sp);
        let o_prev = overlap(w, yesterday.as_ref(), sp);
        let o_next = overlap(w, tomorrow.as_ref(), sp);
        if o0 > 0 {
            let f0 = full(w, today, sp);
            let beats_prev = !(f0 && full(w, yesterday.as_ref(), sp)) && o0 > o_prev;
            let beats_next = (f0 && full(w, tomorrow.as_ref(), sp)) || o0 >= o_next;
            return Ok(beats_prev && beats_next);
        }
        Ok(fallback && o_prev == 0 && o_next == 0 && self.udaya_first_at(sp, 0)?)
    }

    fn last_overlap(&self, tithi: i32, w: KalaWindow) -> Selected {
        let sp = self.span_of(tithi);
        let o_next = overlap(w, self.day(1)?.as_ref(), sp);
        if overlap(w, Some(&self.g.today), sp) > 0 {
            return Ok(o_next == 0);
        }
        Ok(o_next == 0
            && overlap(w, self.day(-1)?.as_ref(), sp) == 0
            && self.udaya_first_at(sp, 0)?)
    }

    /// Day `k`'s claim: the first full aparahna, else the larger overlap (earlier on a tie), else udaya.
    fn aparahna_ladder(&self, sp: TithiSpan, k: i32) -> Selected {
        let w: KalaWindow = kala::aparahna;
        let d = self.day(k)?;
        let prev = self.day(k - 1)?;
        let next = self.day(k + 1)?;
        if d.is_none() {
            return Ok(false);
        }
        if full(w, d.as_ref(), sp) {
            return Ok(!full(w, prev.as_ref(), sp));
        }
        if full(w, prev.as_ref(), sp) || full(w, next.as_ref(), sp) {
            return Ok(false);
        }
        let o = overlap(w, d.as_ref(), sp);
        let o_prev = overlap(w, prev.as_ref(), sp);
        let o_next = overlap(w, next.as_ref(), sp);
        if o > 0 {
            return Ok(o > o_prev && o >= o_next);
        }
        Ok(o_prev == 0 && o_next == 0 && self.udaya_first_at(sp, k)?)
    }

    /// Vijayadashami: a next day with Dashami and the nakshatra at sunrise, and the nakshatra in its
    /// aparahna, takes over from a ladder day whose aparahna lacks the nakshatra (Nirnaya Sindhu: udaye
    /// dasami kimcit ... sravanarksam yada kale sa tithir vijayabhidha).
    fn vijaya(&self, tithi: i32, nakshatra: Option<i32>) -> Selected {
        let sp = self.span_of(tithi);
        let Some(nakshatra) = nakshatra else {
            return self.aparahna_ladder(sp, 0);
        };
        let at = |ms: i64| (self.g.nakshatra_at)(ms) == nakshatra;
        let has = |d: &KalaDay| {
            let (a, b) = kala::aparahna(d);
            at(a) || at(b)
        };
        let moves = |k: i32| -> Selected {
            let d = self.day(k)?;
            let next = self.day(k + 1)?;
            let (Some(d), Some(next)) = (d, next) else {
                return Ok(false);
            };
            Ok(udaya_in(Some(&next), sp) && at(next.sunrise) && !has(&d) && has(&next))
        };
        if self.aparahna_ladder(sp, 0)? {
            return Ok(!moves(0)?);
        }
        Ok(self.aparahna_ladder(sp, -1)? && moves(-1)?)
    }

    fn nishita_ladder(&self, tithi: i32) -> Selected {
        let sp = self.span_of(tithi);
        let w: KalaWindow = kala::nishita;
        let today = Some(&self.g.today);
        let yesterday = self.day(-1)?;
        let tomorrow = self.day(1)?;
        if full(w, today, sp) {
            return Ok(!full(w, tomorrow.as_ref(), sp));
        }
        if full(w, yesterday.as_ref(), sp) || full(w, tomorrow.as_ref(), sp) {
            return Ok(false);
        }
        let o0 = overlap(w, today, sp);
        let o_prev = overlap(w, yesterday.as_ref(), sp);
        let o_next = overlap(w, tomorrow.as_ref(), sp);
        if o0 > 0 {
            return Ok(o0 > o_prev && o0 >= o_next);
        }
        let local_day = self.g.local_day;
        Ok(o_prev == 0 && o_next == 0 && local_day(sp.start) == local_day(self.g.today.sunrise))
    }

    fn arunodaya_first(&self, tithi: i32) -> Selected {
        let sp = self.span_of(tithi);
        let w: KalaWindow = kala::arunodaya;
        let today = Some(&self.g.today);
        let o_prev = overlap(w, self.day(-1)?.as_ref(), sp);
        if overlap(w, today, sp) > 0 {
            return Ok(o_prev == 0);
        }
        Ok(o_prev == 0 && overlap(w, self.day(1)?.as_ref(), sp) == 0 && starts_in(today, sp))
    }

    fn trimuhurta(&self, tithi: i32) -> Selected {
        let sp = self.span_of(tithi);
        let today = &self.g.today;
        let lasts = |d: &KalaDay| (sp.end - d.sunrise) * 15 >= (d.sunset - d.sunrise) * 3;
        if udaya_in(Some(today), sp) {
            return Ok(!udaya_in(self.day(-1)?.as_ref(), sp) && lasts(today));
        }
        if !starts_in(Some(today), sp) {
            return Ok(false);
        }
        let tomorrow = self.day(1)?;
        Ok(!tomorrow.is_some_and(|d| udaya_in(Some(&d), sp) && lasts(&d)))
    }

    /// Day `k` is the last whose sunrise has `target`, if it still holds that many of the daytime's 15
    /// muhurtas later, else the day before that one. Touching no sunrise, the day that contains it.
    fn last_udaya_for(
        &self,
        muhurtas: i64,
        index_at: &dyn Fn(i64) -> i32,
        (target, size): (i32, i32),
        k: i32,
    ) -> Selected {
        let (Some(d), Some(next)) = (self.day(k)?, self.day(k + 1)?) else {
            return Ok(false);
        };
        let lasts =
            |x: &KalaDay| index_at(part(x.sunrise, x.sunset - x.sunrise, muhurtas, 15)) == target;
        let here = index_at(d.sunrise);
        let after = index_at(next.sunrise);
        if after != target {
            return Ok(if here == target {
                lasts(&d)
            } else {
                here == (target + size - 1) % size && after == (target + 1) % size
            });
        }
        let second = self.day(k + 2)?;
        Ok(second.is_some_and(|second| index_at(second.sunrise) != target && !lasts(&next)))
    }

    /// The month is judged first: the rest looks up to 15 days ahead.
    fn upakarma(&self, rule: &FestivalRule, tithi: i32) -> Selected {
        let ctx = self.ctx;
        if Some(ctx.chandra_masa_index) != rule.masa || ctx.is_adhika || ctx.tithi_index > tithi {
            return Ok(false);
        }
        let is_day = |k| self.last_udaya_for(6, self.g.tithi_at, (tithi, 30), k);
        let barred = |k| match self.day(k)? {
            Some(d) => ctx.is_upakarma_barred(&d),
            None => Ok(false),
        };
        if is_day(0)? {
            return Ok(!barred(0)?);
        }
        let Some(fallback) = rule.fallback_nakshatra else {
            return Ok(false);
        };
        if !self.last_udaya_for(3, self.g.nakshatra_at, (fallback, 27), 0)? {
            return Ok(false);
        }
        for k in 1..=15 {
            if is_day(k)? {
                return barred(k);
            }
        }
        Ok(false)
    }

    /// Cut at sunrise + num/den of the daytime: the first day whose cut follows the tithi's start.
    fn starts_before(&self, tithi: i32, num: i64, den: i64) -> Selected {
        let sp = self.span_of(tithi);
        let cut = |d: &KalaDay| part(d.sunrise, d.sunset - d.sunrise, num, den);
        if sp.start >= cut(&self.g.today) {
            return Ok(false);
        }
        let yesterday = self.day(-1)?;
        Ok(yesterday.map_or(true, |d| sp.start >= cut(&d)))
    }

    /// Day `k` is the ninth from the Amavasya's udaya day, the eve of the tithi's, and saw the tithi begin by
    /// sunset.
    fn is_ninth_day(&self, tithi: i32, k: i32) -> Selected {
        let Some(d) = self.day(k)? else {
            return Ok(false);
        };
        Ok(self.span_of(tithi).start <= d.sunset
            && self.udaya_at(tithi, k + 1, false)?
            && self.udaya_at(29, k - 8, false)?)
    }

    /// Holika Dahan's day relative to today: Nirnaya Sindhu's pradosha, Bhadra and prahara ladder.
    fn holika_day(&self) -> Result<Option<i32>, PanchangError> {
        if let Some(known) = self.holika_memo.get() {
            return Ok(known);
        }
        let found = self.find_holika_day()?;
        self.holika_memo.set(Some(found));
        Ok(found)
    }

    fn find_holika_day(&self) -> Result<Option<i32>, PanchangError> {
        let sunrise = self.g.today.sunrise;
        let sp = self.span_of(14);
        let mut k0 = None;
        for k in -3..=2 {
            if starts_in(self.day(k)?.as_ref(), sp) {
                k0 = Some(k);
                break;
            }
        }
        let Some(k0) = k0 else { return Ok(None) };
        let bhadra_end = (self.g.elongation_reaches)(174, sunrise);
        let w: KalaWindow = kala::pradosha;
        let bhadra_free = |d: Option<&KalaDay>| {
            d.is_some_and(|d| {
                let (a, b) = w(d);
                a.max(bhadra_end) < b.min(sp.end)
            })
        };
        let first = self.day(k0)?;
        let second = self.day(k0 + 1)?;
        let hit = overlap(w, first.as_ref(), sp) > 0;
        let hit_next = overlap(w, second.as_ref(), sp) > 0;
        if hit && hit_next {
            let moves = !bhadra_free(first.as_ref()) && bhadra_free(second.as_ref());
            return Ok(Some(if moves { k0 + 1 } else { k0 }));
        }
        let (h, d) = match (hit, first, second) {
            (true, Some(d), _) => (k0, d),
            (false, _, Some(d)) if hit_next => (k0 + 1, d),
            // The tithi starts in the first day, so there is one.
            (_, Some(d), _) if sp.start < d.sunset => return Ok(Some(k0)),
            _ => return Ok(Some(k0 + 1)),
        };
        let next = self.day(h + 1)?;
        if let Some(next) = next {
            let midnight = part(d.sunset, d.next_sunrise - d.sunset, 1, 2);
            if !bhadra_free(Some(&d)) && bhadra_end >= midnight {
                let remaining = sp.end - next.sunrise;
                let daytime = next.sunset - next.sunrise;
                let pratipada_longer =
                    || (self.g.elongation_reaches)(192, sunrise) - sp.end > sp.end - sp.start;
                if remaining * 8 >= daytime * 7
                    || (remaining * 4 >= daytime * 3 && pratipada_longer())
                {
                    return Ok(Some(h + 1));
                }
            }
        }
        Ok(Some(h))
    }

    fn near(&self, tithi: i32, lo: i32, hi: i32) -> bool {
        let o = self.offset(tithi);
        o >= lo && o <= hi
    }

    /// Whether today is the rule's day; masa and adhika are the caller's.
    fn selects(&self, rule: &FestivalRule, tithi: i32) -> Selected {
        use TithiSelection as S;
        let k = -rule.anchor_offset;
        let near = |lo, hi| self.near(tithi, lo, hi);
        let select = match self.ctx.region {
            Some(region) if rule.udaya_regions.contains(&region) => None,
            _ => rule.select,
        };
        Ok(match select {
            None => near(-k - 2, -k + 2) && self.udaya_at(tithi, k, false)?,
            Some(S::UdayaLast) => near(-1, 0) && self.udaya_at(tithi, 0, true)?,
            Some(S::Trimuhurta) => near(-1, 0) && self.trimuhurta(tithi)?,
            Some(S::Madhyahna) => near(-1, 0) && self.max_overlap(tithi, kala::madhyahna, true)?,
            Some(S::Pradosha) => near(-1, 0) && self.max_overlap(tithi, kala::pradosha, true)?,
            Some(S::Daytime) => near(-1, 0) && self.max_overlap(tithi, kala::daytime, true)?,
            Some(S::MadhyahnaLast) => near(-1, 0) && self.last_overlap(tithi, kala::madhyahna)?,
            Some(S::Aparahna) => near(-1, 0) && self.vijaya(tithi, rule.udaya_nakshatra)?,
            Some(S::Nishita) => near(-2, 0) && self.nishita_ladder(tithi)?,
            Some(S::Arunodaya) => near(-1, 1) && self.arunodaya_first(tithi)?,
            Some(S::MiddayStart) => near(-1, 0) && self.starts_before(tithi, 1, 2)?,
            Some(S::AparahnaStart) => near(-1, 0) && self.starts_before(tithi, 3, 5)?,
            Some(S::NavamiStart) => near(-1, 0) && self.starts_before(tithi, 13, 15)?,
            Some(S::Holika) => near(-1, 2) && self.holika_day()? == Some(k),
            Some(S::UdayaByNinth) => {
                near(-2, 0)
                    && if self.udaya_at(tithi, 0, false)? {
                        !self.is_ninth_day(tithi, -1)?
                    } else {
                        self.is_ninth_day(tithi, 0)?
                    }
            }
            Some(S::Upakarma) => self.upakarma(rule, tithi)?,
            Some(S::UdayaEach) => self.ctx.tithi_index == tithi,
        })
    }

    /// Masa of a span that opens the next month after today's sunrise.
    fn next_month(&self) -> Result<MonthOfDay, PanchangError> {
        let ctx = self.ctx;
        match ctx.next_day_masa {
            Some(next_day_masa) => next_day_masa(),
            None => Ok(MonthOfDay {
                index: ctx.next_day_masa_index.unwrap_or(ctx.chandra_masa_index),
                is_adhika: ctx.next_day_is_adhika.unwrap_or(ctx.is_adhika),
            }),
        }
    }

    /// Masik Shivaratri and Pradosh vrat: one day per span; a Trayodashi touching no pradosha has none.
    fn shivaratri(&self) -> Selected {
        Ok(self.near(28, -2, 0) && self.nishita_ladder(28)?)
    }

    fn vinayaka(&self) -> Selected {
        Ok(self.near(3, -1, 0) && self.max_overlap(3, kala::madhyahna, true)?)
    }

    fn pradosh(&self, tithi: i32) -> Selected {
        Ok(self.near(tithi, -1, 0) && self.max_overlap(tithi, kala::pradosha, false)?)
    }

    /// The Friday (or any `vara`) in the 7 days that end on the tithi's udaya day.
    fn vara_before(&self, tithi: i32) -> Selected {
        if !self.near(tithi, -9, 0) {
            return Ok(false);
        }
        for k in 0..7 {
            if self.udaya_at(tithi, k, false)? {
                return Ok(true);
            }
        }
        Ok(false)
    }
}

fn ekadashi_name_key(masa_index: i32, paksha: usize, is_adhika: bool) -> String {
    if is_adhika {
        return format!("ekadashi_{}", ADHIKA_EKADASHI_NAMES[paksha]);
    }
    match EKADASHI_NAMES.get(masa_index as usize) {
        Some(names) => format!("ekadashi_{}", names[paksha]),
        None => "ekadashi".into(),
    }
}

/// The list being built.
struct Results<'a> {
    list: Vec<FestivalInfo>,
    name_resolver: &'a dyn Fn(&str) -> Text,
}

impl Results<'_> {
    fn push(&mut self, key: &'static str, r#type: FestivalType, description: Option<Text>) {
        self.list.push(FestivalInfo {
            key: key.into(),
            name: (self.name_resolver)(key),
            r#type,
            description,
        });
    }
}

/// The tests that read the context's samples.
impl FestivalComputeContext<'_> {
    /// The nakshatra begins and ends between today's sunrise and tomorrow's.
    fn is_kshaya_nakshatra(&self, n: i32) -> bool {
        self.nakshatra_index == (n + 26) % 27 && self.next_day_nakshatra_index == Some((n + 1) % 27)
    }

    fn nakshatra_prevails(&self, rule: &FestivalRule, nakshatra: i32) -> bool {
        let date_rule = rule.nakshatra_date_rule;
        if date_rule == FestivalDateRule::Sunrise {
            return self.nakshatra_index == nakshatra
                && self.prior_day_nakshatra_index != Some(nakshatra);
        }
        let prevails_today = self.nakshatra_by_rule_start.get(date_rule) == Some(nakshatra)
            || self.nakshatra_by_rule.get(date_rule) == Some(nakshatra);
        if !prevails_today {
            // A transit that falls between two kalas keeps the day whose sunrise holds it.
            return self.nakshatra_index == nakshatra
                && self
                    .prior_day_nakshatra_by_rule
                    .is_some_and(|prior| !prior().has(date_rule, nakshatra));
        }
        !self
            .next_day_nakshatra_by_rule
            .is_some_and(|next| next().has(date_rule, nakshatra))
    }

    fn is_upakarma_barred(&self, d: &KalaDay) -> Result<bool, PanchangError> {
        self.upakarma_barred.map_or(Ok(false), |barred| barred(d))
    }

    /// `upakarma_barred` rejects the first day from today whose sunrise has the nakshatra.
    fn nakshatra_day_barred(&self, nakshatra: i32) -> Result<bool, PanchangError> {
        let Some(g) = self.day_geometry else {
            return Ok(false);
        };
        for k in 0..=15 {
            let Some(d) = (g.day)(k)? else {
                return Ok(false);
            };
            if (g.nakshatra_at)(d.sunrise) == nakshatra {
                return self.is_upakarma_barred(&d);
            }
        }
        Ok(false)
    }

    fn tithi_for_rule(&self, rule: FestivalDateRule) -> i32 {
        match rule {
            FestivalDateRule::Sunrise => self.tithi_index,
            _ => self.tithi_by_rule.get(rule).unwrap_or(self.tithi_index),
        }
    }

    fn tithi_for_rule_start(&self, rule: FestivalDateRule) -> Option<i32> {
        match rule {
            FestivalDateRule::Sunrise => Some(self.tithi_index),
            _ => self.tithi_by_rule_start.get(rule),
        }
    }

    fn prior_day_tithi_for_rule(&self, rule: FestivalDateRule) -> Option<i32> {
        match rule {
            FestivalDateRule::Sunrise => None,
            _ => self.prior_day_tithi_by_rule.get(rule),
        }
    }

    /// Vyapini test: EITHER end of the kala counts, so the dedupes below prevent both days.
    fn prevails_in_kala(
        &self,
        target_tithi: i32,
        date_rule: FestivalDateRule,
        prefers_last: bool,
    ) -> bool {
        use FestivalDateRule::{Aparahna, Madhyahna, Sunrise};
        let target = Some(target_tithi);
        if date_rule == FestivalDateRule::JanmashtamiNishita {
            let Some(jn) = self.janmashtami_nishita else {
                return self.prevails_in_kala(target_tithi, FestivalDateRule::Nishita, false);
            };
            if self.tithi_index == target_tithi {
                return (jn.ashtami_at_nishita
                    || jn.rohini_at_nishita
                    || jn.ashtami_between_nishitas)
                    && !jn.prev_day_claimed;
            }
            return jn.ashtami_at_nishita && !jn.next_day_claims;
        }
        if date_rule == FestivalDateRule::AparahnaFull {
            let start_tithi = self.tithi_by_rule_start.get(Aparahna);
            let end_tithi = self.tithi_by_rule.get(Aparahna);
            let prior_start_tithi = self.prior_day_tithi_by_rule_start.get(Aparahna);
            let prior_end_tithi = self.prior_day_tithi_by_rule.get(Aparahna);
            let full_today = start_tithi == target && end_tithi == target;
            let full_yesterday = prior_start_tithi == target && prior_end_tithi == target;
            if full_today {
                return !full_yesterday;
            }
            if full_yesterday {
                return false;
            }
            let current_today = self.tithi_index == target_tithi
                || start_tithi == target
                || self.tithi_by_rule.get(Madhyahna) == target;
            return current_today && end_tithi != target;
        }
        let end_tithi = self.tithi_for_rule(date_rule);
        let start_tithi = self.tithi_for_rule_start(date_rule);
        let prior_end_tithi = self.prior_day_tithi_for_rule(date_rule);
        if prefers_last
            && date_rule != Sunrise
            && self
                .next_day_tithi_by_rule
                .is_some_and(|next| next().has(date_rule, target_tithi))
        {
            return false;
        }

        if date_rule == FestivalDateRule::Chandrodaya {
            return (end_tithi == target_tithi || self.tithi_index == target_tithi)
                && prior_end_tithi != target;
        }

        let matched_by_end = end_tithi == target_tithi;
        let matched_by_start =
            date_rule != Sunrise && start_tithi == target && end_tithi != target_tithi;
        if !matched_by_end && !matched_by_start {
            return false;
        }

        if !prefers_last
            && date_rule != Sunrise
            && start_tithi.is_some_and(|start| start != target_tithi)
            && prior_end_tithi == target
        {
            return false;
        }

        if !prefers_last && matched_by_start && prior_end_tithi == target {
            return false;
        }

        true
    }

    /// A lost month's dated festivals are kept in the kshaya lunation that swallowed it.
    fn is_lost_masa(&self, masa: i32) -> Selected {
        if self.is_adhika || masa != (self.chandra_masa_index + 1) % 12 {
            return Ok(false);
        }
        match self.lost_masa_index {
            Some(lost_masa_index) => Ok(lost_masa_index()? == Some(masa)),
            None => Ok(false),
        }
    }

    /// Today's lunation is the last before the nija month that follows `masa`.
    fn is_before_next_nija(&self, masa: i32) -> Selected {
        if self.is_adhika {
            return Ok(self.chandra_masa_index == (masa + 1) % 12);
        }
        if self.chandra_masa_index != masa {
            return Ok(false);
        }
        match self.is_next_masa_adhika {
            Some(is_next_masa_adhika) => Ok(!is_next_masa_adhika()?),
            None => Ok(true),
        }
    }

    fn is_in_region(&self, regions: &[FestivalRegion]) -> bool {
        let region = self.region.unwrap_or(All);
        region == All || regions.contains(&region)
    }
}

fn push_rule(results: &mut Results<'_>, ctx: &FestivalComputeContext<'_>, rule: &FestivalRule) {
    if let Some(regions) = rule.regions {
        if !regions.contains(&All) && !ctx.is_in_region(regions) {
            return;
        }
    }

    let mut description = None;

    if rule.purnimanta_naming && ctx.amanta_masa_name.is_some() {
        if let Some(name) = &ctx.purnimanta_masa_name {
            let template = (results.name_resolver)("desc_purnimanta_krishna_paksha");
            description = Some(template.replacen("{masa}", name, 1).into());
        }
    }

    if rule.bhadra_exclude {
        if let (Some(bhadra), Some(format_clock)) = (&ctx.bhadra, ctx.format_clock) {
            let bhadra_end = format_clock(bhadra.end.ms());
            let template = (results.name_resolver)("desc_bhadra_observe_after");
            description = Some(template.replacen("{time}", &bhadra_end, 1).into());
        }
    }

    results.push(rule.key, rule.r#type, description);
}

/// Festivals for a Hindu day (sunrise to next sunrise).
pub fn compute_festivals(
    ctx: &FestivalComputeContext<'_>,
    name_resolver: &dyn Fn(&str) -> Text,
    rashi_name_resolver: &dyn Fn(i32) -> Text,
) -> Result<Vec<FestivalInfo>, PanchangError> {
    let mut results = Results {
        list: Vec::new(),
        name_resolver,
    };
    let selector = ctx.day_geometry.map(|g| TithiSelector::new(ctx, g));

    for rule in &FESTIVAL_REGISTRY {
        let adhika_behaviour = rule.adhika_behaviour;
        let date_rule = rule.date_rule;
        if let (Some(selector), Some(rule_masa), Some(tithi)) = (&selector, rule.masa, rule.tithi) {
            if rule.select != Some(TithiSelection::UdayaEach)
                && (rule.select.is_some() || date_rule == FestivalDateRule::Sunrise)
            {
                let anchor = rule.anchor_tithi.unwrap_or(tithi);
                if !selector.selects(rule, anchor)? {
                    continue;
                }
                if adhika_behaviour == AdhikaBehaviour::BeforeNextNija {
                    if ctx.is_before_next_nija(rule_masa)? {
                        push_rule(&mut results, ctx, rule);
                    }
                    continue;
                }
                let opens_next_month = ctx.tithi_index - anchor > 15;
                let masa = if opens_next_month {
                    selector.next_month()?
                } else {
                    MonthOfDay {
                        index: ctx.chandra_masa_index,
                        is_adhika: ctx.is_adhika,
                    }
                };
                if masa.is_adhika && adhika_behaviour != AdhikaBehaviour::ObserveInBoth {
                    continue;
                }
                if masa.index != rule_masa && (opens_next_month || !ctx.is_lost_masa(rule_masa)?) {
                    continue;
                }
                push_rule(&mut results, ctx, rule);
                continue;
            }
        }
        let kshaya = rule.masa.is_some()
            && rule.nakshatra.is_none()
            && rule.vara.is_none()
            && date_rule == FestivalDateRule::Sunrise
            && !rule.excludes_kshaya
            && rule
                .tithi
                .is_some_and(|tithi| ctx.kshaya_tithi_indices == [tithi]);
        // A kshaya Shukla Pratipada belongs to the month it opens, tomorrow's, so the adhika guards judge
        // that one.
        let use_next_day_masa = kshaya && rule.tithi == Some(0);
        let (masa_index, is_adhika) = if use_next_day_masa {
            (
                ctx.next_day_masa_index.unwrap_or(ctx.chandra_masa_index),
                ctx.next_day_is_adhika.unwrap_or(ctx.is_adhika),
            )
        } else {
            (ctx.chandra_masa_index, ctx.is_adhika)
        };

        if adhika_behaviour == AdhikaBehaviour::BeforeNextNija {
            if let (Some(masa), Some(tithi)) = (rule.masa, rule.tithi) {
                if (kshaya || ctx.prevails_in_kala(tithi, date_rule, rule.prefers_last))
                    && ctx.is_before_next_nija(masa)?
                {
                    push_rule(&mut results, ctx, rule);
                }
            }
            continue;
        }
        if is_adhika && adhika_behaviour != AdhikaBehaviour::ObserveInBoth {
            continue;
        }

        let not_shifted = adhika_behaviour != AdhikaBehaviour::ShiftToNija || !ctx.is_adhika;
        let matches = match *rule {
            // One day per solar month: vriddha takes the first sunrise, kshaya the day holding it, two
            // transits the later.
            FestivalRule {
                nakshatra: Some(n),
                solar_masa: Some(solar_masa),
                ..
            } => {
                solar_masa == ctx.solar_masa_index && {
                    let vriddha_second_day = ctx.prior_day_nakshatra_index == Some(n)
                        && ctx
                            .prior_day_solar_masa_index
                            .unwrap_or(ctx.solar_masa_index)
                            == solar_masa;
                    let first_sunrise = ctx.nakshatra_index == n && !vriddha_second_day;
                    (first_sunrise || ctx.is_kshaya_nakshatra(n))
                        && !ctx.nakshatra_later_in_solar_month.is_some_and(|f| f(n))
                }
            }
            FestivalRule {
                nakshatra: Some(n),
                masa: Some(masa),
                ..
            } => {
                let masa_matches = masa == ctx.chandra_masa_index && not_shifted;
                let paksha_matches = !rule.shukla_only || ctx.tithi_index < 15;
                match rule.fallback_nakshatra {
                    _ if !(masa_matches && paksha_matches) => false,
                    None => ctx.nakshatra_prevails(rule, n),
                    Some(_) if ctx.nakshatra_prevails(rule, n) => !ctx.nakshatra_day_barred(n)?,
                    Some(fallback) => {
                        (ctx.nakshatra_prevails(rule, fallback)
                            || ctx.is_kshaya_nakshatra(fallback))
                            && (ctx
                                .remaining_paksha_sunrise_nakshatras
                                .is_some_and(|remaining| !remaining().contains(&n))
                                || ctx.nakshatra_day_barred(n)?)
                    }
                }
            }
            FestivalRule {
                vara: Some(vara),
                masa: Some(masa),
                ..
            } => {
                let vara_masa = if rule.follows_masa_system {
                    ctx.vara_masa_index.unwrap_or(ctx.chandra_masa_index)
                } else {
                    ctx.chandra_masa_index
                };
                let in_tithi_range = match (&selector, rule.vara_before_tithi, rule.tithi_range) {
                    (Some(selector), Some(tithi), _) => {
                        vara == ctx.vara_index && selector.vara_before(tithi)?
                    }
                    (_, _, Some((lo, hi))) => {
                        let tithi = ctx.tithi_for_rule(date_rule);
                        tithi >= lo && tithi <= hi
                    }
                    _ => true,
                };
                masa == vara_masa && not_shifted && vara == ctx.vara_index && in_tithi_range
            }
            // Its adhika guards have passed by here.
            FestivalRule {
                masa: Some(masa),
                tithi: Some(tithi),
                ..
            } => {
                (masa == masa_index || (!use_next_day_masa && ctx.is_lost_masa(masa)?))
                    && (kshaya || ctx.prevails_in_kala(tithi, date_rule, rule.prefers_last))
            }
            _ => false,
        };

        if matches {
            push_rule(&mut results, ctx, rule);
        }
    }

    push_ekadashi(&mut results, ctx);

    if ctx.prevails_in_kala(18, FestivalDateRule::Chandrodaya, false) {
        results.push("sankashti_chaturthi", FestivalType::Major, None);
    }

    let is_maha_shivaratri_month = !ctx.is_adhika && ctx.chandra_masa_index == 10;
    let is_shivaratri = |selector: &Option<TithiSelector<'_>>| match selector {
        Some(selector) => selector.shivaratri(),
        None => Ok(ctx.prevails_in_kala(28, FestivalDateRule::Nishita, false)),
    };
    if !is_maha_shivaratri_month && is_shivaratri(&selector)? && !ctx.is_lost_masa(10)? {
        results.push("masik_shivaratri", FestivalType::Minor, None);
    }

    let is_ganesh_chaturthi_month = !ctx.is_adhika && ctx.chandra_masa_index == 5;
    if !is_ganesh_chaturthi_month
        && match &selector {
            Some(selector) => selector.vinayaka()?,
            None => ctx.prevails_in_kala(3, FestivalDateRule::Madhyahna, false),
        }
    {
        results.push("vinayaka_chaturthi", FestivalType::Minor, None);
    }

    if ctx.nakshatra_index == 7 {
        match ctx.vara_index {
            0 => results.push("ravi_pushya", FestivalType::Minor, None),
            4 => results.push("guru_pushya", FestivalType::Minor, None),
            _ => {}
        }
    }

    if ctx
        .masik_karthigai_today
        .unwrap_or(ctx.nakshatra_index == 2)
    {
        let deepam = ctx.is_in_region(KARTHIGAI_DEEPAM_REGIONS)
            && ctx.karthigai_deepam_today.is_some_and(|today| today());
        if deepam {
            results.push("karthigai_deepam", FestivalType::Major, None);
        } else {
            results.push("masik_karthigai", FestivalType::Minor, None);
        }
    }

    let is_pradosha = match &selector {
        Some(selector) => selector.pradosh(12)? || selector.pradosh(27)?,
        None => matches!(ctx.tithi_for_rule(FestivalDateRule::Pradosha), 12 | 27),
    };
    if is_pradosha {
        let variant_key = PRADOSHA_NAMES
            .get(ctx.vara_index as usize)
            .unwrap_or(&"pradosha");
        let name = name_resolver(variant_key);
        results.push("pradosha", FestivalType::Pradosha, Some(name));
    }

    if let Some(rashi) = ctx.sankranti_rashi {
        let name = rashi_name_resolver(rashi);
        results.push("sankranti", FestivalType::Sankranti, Some(name));
    }
    for (rashi, rules) in [
        (ctx.sankranti_rashi, sankranti_regional as fn(i32) -> _),
        (ctx.sunset_sankranti_rashi, sunset_sankranti_regional),
    ] {
        let Some(rashi) = rashi else { continue };
        for r in rules(rashi) {
            if r.regions.contains(&All) || ctx.is_in_region(r.regions) {
                results.push(
                    r.key,
                    FestivalType::Sankranti,
                    Some(rashi_name_resolver(rashi)),
                );
            }
        }
    }

    let mesha_new_years: [(bool, &'static str, &[FestivalRegion]); 3] = [
        (ctx.vaisakhi_today, "baisakhi", &[Punjab, Haryana]),
        (ctx.vishu_today, "vishu", &[Kerala]),
        (ctx.pohela_boishakh_today, "pohela_boishakh", &[WestBengal]),
    ];
    for (flag, key, regions) in mesha_new_years {
        if flag && ctx.is_in_region(regions) {
            results.push(key, FestivalType::Sankranti, Some(rashi_name_resolver(0)));
        }
    }

    if ctx.next_day_sankranti_rashi == Some(9) && ctx.is_in_region(LOHRI_REGIONS) {
        results.push("lohri", FestivalType::Major, None);
    }

    if let Some(key) = ctx
        .raja_parba_day
        .filter(|_| ctx.is_in_region(RAJA_REGIONS))
    {
        if key == "raja_sankranti" {
            results.push(key, FestivalType::Sankranti, Some(rashi_name_resolver(2)));
        } else {
            results.push(key, FestivalType::Major, None);
        }
    }

    Ok(results.list)
}

fn push_ekadashi(results: &mut Results<'_>, ctx: &FestivalComputeContext<'_>) {
    use FestivalType::{Ekadashi, SmartaEkadashi, VaishnavaEkadashi};
    let name_resolver = results.name_resolver;
    // The paksha of the Ekadashi whose Shukla neighbour is `shukla_tithi`.
    let named = |shukla_tithi: i32| {
        let paksha = usize::from(ctx.tithi_index != shukla_tithi);
        let key = ekadashi_name_key(ctx.chandra_masa_index, paksha, ctx.is_adhika);
        Some(name_resolver(&key))
    };
    let is_ekadashi_at_sunrise = ctx.tithi_index == 10 || ctx.tithi_index == 25;

    if is_ekadashi_at_sunrise {
        let description = named(10);
        if ctx.ekadashi_vriddha_trisprisha {
            results.push("smarta_ekadashi", SmartaEkadashi, description.clone());
            results.push("ekadashi", Ekadashi, description);
        } else if ctx.ekadashi_vriddha_first_day {
            // The fast is tomorrow.
        } else if ctx.ekadashi_trisprisha_yesterday {
            results.push("vaishnava_ekadashi", VaishnavaEkadashi, description);
        } else {
            let vaishnava_tomorrow =
                ctx.ekadashi_dashami_viddha || ctx.ekadashi_vriddha_dwadashi_tomorrow;
            if !vaishnava_tomorrow {
                results.push("vaishnava_ekadashi", VaishnavaEkadashi, description.clone());
            }
            results.push("smarta_ekadashi", SmartaEkadashi, description.clone());
            let description = if ctx.ekadashi_dashami_viddha {
                Some(name_resolver("desc_ekadashi_viddha_vaishnava_next"))
            } else if ctx.ekadashi_vriddha_dwadashi_tomorrow {
                Some(name_resolver("desc_ekadashi_vriddha_dwadashi_next"))
            } else {
                description
            };
            results.push("ekadashi", Ekadashi, description);
        }
    } else if ctx.ekadashi_trisprisha_today || ctx.ekadashi_kshaya_today {
        let description = named(9);
        results.push("smarta_ekadashi", SmartaEkadashi, description.clone());
        results.push("ekadashi", Ekadashi, description);
    } else if ctx.ekadashi_gauna_today {
        results.push("vaishnava_ekadashi", VaishnavaEkadashi, named(11));
    } else if ctx.vaishnava_dwadashi_today {
        let description = name_resolver("desc_ekadashi_viddha_vaishnava_today");
        results.push("vaishnava_ekadashi", VaishnavaEkadashi, Some(description));
    } else if ctx.ekadashi_vriddha_dwadashi_today {
        let description = name_resolver("desc_ekadashi_vriddha_dwadashi_vaishnava");
        results.push("vaishnava_ekadashi", VaishnavaEkadashi, Some(description));
    }
}

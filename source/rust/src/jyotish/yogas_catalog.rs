//! Sources per rule group: Mahapurusha: BPHS Ch. 36, Phaladeepika Ch. 6; Lunar / Solar: BPHS Ch. 38,
//! B.V. Raman *300 Important Combinations* §§4-7; Raja: BPHS Ch. 39, Sanjay Rath *Crux of Vedic
//! Astrology* Ch. 9; Vipareeta Raja: BPHS Ch. 41 (Harsha / Sarala / Vimala as one trio rule);
//! Lakshmi / Dhana / Vasumati: BPHS Ch. 40, Raman §§19-21; Vargottama: BPHS Ch. 14;
//! Yogakaraka: BPHS Ch. 34; Neecha Bhanga: BPHS Ch. 36; Daridra: BPHS Ch. 41.

use super::charts::house_from;
use crate::types::{
    AspectMap, BirthChart, Dignity, DivisionalChart, GrahaName, PlanetPlacement, Text, YogaBhanga,
    YogaName, YogaType,
};

use GrahaName::{Jupiter, Ketu, Mars, Mercury, Moon, Rahu, Saturn, Sun, Venus};

const KENDRA_HOUSES: [i32; 4] = [1, 4, 7, 10];
const DUSTHANA_HOUSES: [i32; 3] = [6, 8, 12];

const RASHI_LORDS: [GrahaName; 12] = [
    Mars, Venus, Mercury, Moon, Sun, Mercury, Venus, Mars, Jupiter, Saturn, Saturn, Jupiter,
];

/// 0-based, for Sun to Saturn; mirrors `dignity.rs`, duplicated to keep the catalog self-contained.
const EXALTATION_RASHI: [i32; 7] = [0, 1, 9, 5, 3, 11, 6];

/// BPHS Ch. 34: only these six lagnas have one planet lording both a kendra and a trikona.
fn yogakaraka_by_lagna(lagna_rashi: i32) -> Option<GrahaName> {
    match lagna_rashi {
        1 | 6 => Some(Saturn),
        3 | 4 => Some(Mars),
        9 | 10 => Some(Venus),
        _ => None,
    }
}

const NATURAL_BENEFICS: [GrahaName; 4] = [Jupiter, Venus, Mercury, Moon];

const VISIBLE_GRAHAS: [GrahaName; 7] = [Sun, Moon, Mars, Mercury, Jupiter, Venus, Saturn];

/// Every rashi index of the chart is in 0..12.
pub struct YogaContext<'a> {
    pub chart: &'a BirthChart,
    /// One for each graha, in the order of [`GrahaName`].
    pub dignities: Vec<Dignity>,
    pub aspects: AspectMap,
    pub navamsa: Option<&'a DivisionalChart>,
    /// One for each graha, in the order of [`GrahaName`].
    pub planets: Vec<&'a PlanetPlacement>,
    pub lagna_rashi: i32,
}

impl<'a> YogaContext<'a> {
    fn planet(&self, graha: GrahaName) -> &'a PlanetPlacement {
        self.planets[graha as usize]
    }

    fn dignity(&self, graha: GrahaName) -> Dignity {
        self.dignities[graha as usize]
    }

    fn aspects(&self, graha: GrahaName, house: i32) -> bool {
        self.aspects[&graha].contains(&house)
    }

    /// `house` is 1-indexed; house 1 = lagna.
    fn house_lord(&self, house: i32) -> GrahaName {
        RASHI_LORDS[((self.lagna_rashi + house - 1) % 12) as usize]
    }
}

pub struct YogaMatch {
    pub reasons: Vec<Text>,
    pub bhanga: Option<YogaBhanga>,
}

/// `None` without a reason.
fn found(reasons: Vec<Text>) -> Option<YogaMatch> {
    let is_match = !reasons.is_empty();
    is_match.then_some(YogaMatch {
        reasons,
        bhanga: None,
    })
}

fn because(reason: String) -> Option<YogaMatch> {
    found(vec![reason.into()])
}

/// `applies: false` means evaluated, did not fire.
fn bhanga(reasons: Vec<Text>) -> Option<YogaBhanga> {
    Some(YogaBhanga {
        applies: !reasons.is_empty(),
        reasons,
    })
}

pub struct YogaRule {
    pub name: YogaName,
    pub r#type: YogaType,
    pub evaluate: fn(&YogaContext) -> Option<YogaMatch>,
}

fn is_own_or_exalted(d: Dignity) -> bool {
    matches!(d, Dignity::Own | Dignity::Moolatrikona | Dignity::Exalted)
}

const HOUSE_ORDINAL: [&str; 13] = [
    "", "1st", "2nd", "3rd", "4th", "5th", "6th", "7th", "8th", "9th", "10th", "11th", "12th",
];

fn ordinal(house: i32) -> &'static str {
    HOUSE_ORDINAL[house as usize]
}

fn mahapurusha(ctx: &YogaContext, planet: GrahaName) -> Option<YogaMatch> {
    let p = ctx.planet(planet);
    let dignity = ctx.dignity(planet);
    if !is_own_or_exalted(dignity) || !KENDRA_HOUSES.contains(&p.house) {
        return None;
    }
    let (rashi, house) = (&p.rashi.name, p.house);
    let reason = format!("{planet} {dignity} in {rashi}, in kendra (house {house})");
    Some(YogaMatch {
        reasons: vec![reason.into()],
        bhanga: mahapurusha_bhanga(ctx, planet, p),
    })
}

/// Sun or Moon in the yoga-causing planet's rashi cancels it.
fn mahapurusha_bhanga(
    ctx: &YogaContext,
    planet: GrahaName,
    p: &PlanetPlacement,
) -> Option<YogaBhanga> {
    let mut reasons: Vec<Text> = Vec::new();
    for luminary in [Sun, Moon] {
        if ctx.planet(luminary).rashi.index == p.rashi.index {
            let rashi = &p.rashi.name;
            reasons.push(format!("{planet} conjunct {luminary} in {rashi}").into());
        }
    }
    bhanga(reasons)
}

/// BPHS / Phaladeepika split between 10° and 12°; 10° matches `shadbala.rs`.
const JUPITER_COMBUSTION_ARC_DEG: i32 = 10;

fn gajakesari(ctx: &YogaContext) -> Option<YogaMatch> {
    let moon = ctx.planet(Moon);
    let jup = ctx.planet(Jupiter);
    let offset = house_from(moon.rashi.index, jup.rashi.index);
    if !KENDRA_HOUSES.contains(&offset) {
        return None;
    }
    let desc = if offset == 1 {
        "1st (conjunct)"
    } else {
        ordinal(offset)
    };

    let mut bhanga_reasons: Vec<Text> = Vec::new();
    let sun = ctx.planet(Sun);
    let angular_distance = ((jup.longitude - sun.longitude + 540.0) % 360.0 - 180.0).abs();
    if angular_distance <= f64::from(JUPITER_COMBUSTION_ARC_DEG) {
        let arc = JUPITER_COMBUSTION_ARC_DEG;
        bhanga_reasons.push(format!("Jupiter combust (within {arc}° of Sun)").into());
    }
    if ctx.dignity(Jupiter) == Dignity::Debilitated {
        bhanga_reasons.push(format!("Jupiter debilitated in {}", jup.rashi.name).into());
    }

    Some(YogaMatch {
        reasons: vec![format!("Jupiter in {desc} from Moon (kendra)").into()],
        bhanga: bhanga(bhanga_reasons),
    })
}

/// The names of the visible grahas besides the Sun and Moon in that house from a rashi, or `None`.
fn planets_at_offset_from(ctx: &YogaContext, from: GrahaName, offset: i32) -> Option<String> {
    let from_rashi = ctx.planet(from).rashi.index;
    let there: Vec<&str> = { ctx.chart.planets.iter() }
        .filter(|p| !matches!(p.planet, Sun | Moon | Rahu | Ketu))
        .filter(|p| house_from(from_rashi, p.rashi.index) == offset)
        .map(|p| p.planet.as_str())
        .collect();
    (!there.is_empty()).then(|| there.join(", "))
}

fn sunapha(ctx: &YogaContext) -> Option<YogaMatch> {
    let planets = planets_at_offset_from(ctx, Moon, 2)?;
    because(format!("{planets} in 2nd from Moon"))
}

fn anapha(ctx: &YogaContext) -> Option<YogaMatch> {
    let planets = planets_at_offset_from(ctx, Moon, 12)?;
    because(format!("{planets} in 12th from Moon"))
}

fn durudhura(ctx: &YogaContext) -> Option<YogaMatch> {
    let second = planets_at_offset_from(ctx, Moon, 2)?;
    let twelfth = planets_at_offset_from(ctx, Moon, 12)?;
    because(format!(
        "{second} in 2nd from Moon; {twelfth} in 12th from Moon"
    ))
}

fn kemadruma(ctx: &YogaContext) -> Option<YogaMatch> {
    let moon_rashi = ctx.planet(Moon).rashi.index;
    let mut sun_adjacent = false;
    for p in &ctx.chart.planets {
        if matches!(p.planet, Moon | Rahu | Ketu) {
            continue;
        }
        if !matches!(house_from(moon_rashi, p.rashi.index), 1 | 2 | 12) {
            continue;
        }
        if p.planet != Sun {
            return None;
        }
        sun_adjacent = true;
    }
    let reason = if sun_adjacent {
        "No planet but the Sun in 2nd, 12th, or conjunct with Moon (the Sun does not break Kemadruma)"
    } else {
        "No planet in 2nd, 12th, or conjunct with Moon (Moon isolated from visible grahas)"
    };
    found(vec![reason.into()])
}

fn budha_aditya(ctx: &YogaContext) -> Option<YogaMatch> {
    let sun = ctx.planet(Sun);
    if sun.rashi.index != ctx.planet(Mercury).rashi.index {
        return None;
    }
    because(format!("Sun and Mercury conjunct in {}", sun.rashi.name))
}

fn veshi(ctx: &YogaContext) -> Option<YogaMatch> {
    let planets = planets_at_offset_from(ctx, Sun, 2)?;
    because(format!("{planets} in 2nd from Sun"))
}

fn vasi(ctx: &YogaContext) -> Option<YogaMatch> {
    let planets = planets_at_offset_from(ctx, Sun, 12)?;
    because(format!("{planets} in 12th from Sun"))
}

fn ubhayachari(ctx: &YogaContext) -> Option<YogaMatch> {
    let second = planets_at_offset_from(ctx, Sun, 2)?;
    let twelfth = planets_at_offset_from(ctx, Sun, 12)?;
    because(format!(
        "{second} in 2nd from Sun; {twelfth} in 12th from Sun"
    ))
}

/// The lords of the houses, each once, in the order of the houses.
fn distinct_lords(ctx: &YogaContext, houses: &[i32]) -> Vec<GrahaName> {
    let mut lords = Vec::with_capacity(houses.len());
    for &house in houses {
        let lord = ctx.house_lord(house);
        if !lords.contains(&lord) {
            lords.push(lord);
        }
    }
    lords
}

fn in_mutual_aspect(ctx: &YogaContext, a: GrahaName, b: GrahaName) -> bool {
    ctx.aspects(a, ctx.planet(b).house) && ctx.aspects(b, ctx.planet(a).house)
}

fn raja_yoga(ctx: &YogaContext) -> Option<YogaMatch> {
    let kendra_lords = distinct_lords(ctx, &KENDRA_HOUSES);
    let trikona_lords = distinct_lords(ctx, &[1, 5, 9]);

    let mut reasons: Vec<Text> = Vec::new();
    let mut seen_pairs: Vec<(GrahaName, GrahaName)> = Vec::new();
    for &k in &kendra_lords {
        for &t in &trikona_lords {
            if k == t || seen_pairs.contains(&(t, k)) {
                continue;
            }
            seen_pairs.push((k, t));

            let kp = ctx.planet(k);
            if kp.rashi.index == ctx.planet(t).rashi.index {
                let rashi = &kp.rashi.name;
                reasons
                    .push(format!("Kendra-lord {k} conjunct trikona-lord {t} in {rashi}").into());
                continue;
            }
            if in_mutual_aspect(ctx, k, t) {
                let reason = format!("Kendra-lord {k} and trikona-lord {t} in mutual aspect");
                reasons.push(reason.into());
            }
        }
    }
    found(reasons)
}

fn dharma_karmadhipati(ctx: &YogaContext) -> Option<YogaMatch> {
    let lord9 = ctx.house_lord(9);
    let lord10 = ctx.house_lord(10);
    if lord9 == lord10 {
        return None;
    }
    let p9 = ctx.planet(lord9);
    if p9.rashi.index == ctx.planet(lord10).rashi.index {
        let rashi = &p9.rashi.name;
        return because(format!(
            "9th lord {lord9} conjunct 10th lord {lord10} in {rashi}"
        ));
    }
    if in_mutual_aspect(ctx, lord9, lord10) {
        return because(format!(
            "9th lord {lord9} and 10th lord {lord10} in mutual aspect"
        ));
    }
    None
}

fn vipareeta_raja(ctx: &YogaContext) -> Option<YogaMatch> {
    let distinct = distinct_lords(ctx, &DUSTHANA_HOUSES);

    let first = ctx.planet(distinct[0]);
    let conjunct = |&l: &GrahaName| ctx.planet(l).rashi.index == first.rashi.index;
    if !distinct.iter().all(conjunct) || !DUSTHANA_HOUSES.contains(&first.house) {
        return None;
    }

    let lords: Vec<&str> = distinct.iter().map(|l| l.as_str()).collect();
    because(format!(
        "6th/8th/12th lords ({}) conjunct in {} (house {})",
        lords.join(", "),
        first.rashi.name,
        first.house
    ))
}

fn lakshmi_yoga(ctx: &YogaContext) -> Option<YogaMatch> {
    let lord9 = ctx.house_lord(9);
    let dig9 = ctx.dignity(lord9);
    let dig_v = ctx.dignity(Venus);
    if !is_own_or_exalted(dig9) || !is_own_or_exalted(dig_v) {
        return None;
    }
    because(format!("9th lord {lord9} {dig9}; Venus {dig_v}"))
}

fn lords_conjunct(ctx: &YogaContext, h1: i32, h2: i32) -> Option<YogaMatch> {
    let a = ctx.house_lord(h1);
    let b = ctx.house_lord(h2);
    let pa = ctx.planet(a);
    if a == b || pa.rashi.index != ctx.planet(b).rashi.index {
        return None;
    }
    let (h1, h2, rashi) = (ordinal(h1), ordinal(h2), &pa.rashi.name);
    because(format!("{h1} lord {a} conjunct {h2} lord {b} in {rashi}"))
}

/// 10, not 12: the 12th is a vyaya house (B.V. Raman, *300 Important Combinations* §21).
const UPACHAYA_HOUSES: [i32; 4] = [3, 6, 10, 11];

fn vasumati_yoga(ctx: &YogaContext) -> Option<YogaMatch> {
    let mut placed: Vec<String> = Vec::new();
    for g in NATURAL_BENEFICS {
        let house = ctx.planet(g).house;
        if !UPACHAYA_HOUSES.contains(&house) {
            return None;
        }
        placed.push(format!("{g} (house {house})"));
    }
    because(format!(
        "All natural benefics in upachayas from lagna: {}",
        placed.join(", ")
    ))
}

fn vargottama(ctx: &YogaContext) -> Option<YogaMatch> {
    let navamsa = ctx.navamsa?;
    let mut reasons: Vec<Text> = Vec::new();
    for p in &ctx.chart.planets {
        let d9 = navamsa.planets.iter().find(|np| np.planet == p.planet);
        if d9.is_some_and(|d9| d9.rashi.index == p.rashi.index) {
            let (planet, rashi) = (p.planet, &p.rashi.name);
            reasons.push(format!("{planet} in {rashi} in both D1 and D9").into());
        }
    }
    found(reasons)
}

fn yogakaraka(ctx: &YogaContext) -> Option<YogaMatch> {
    let planet = yogakaraka_by_lagna(ctx.lagna_rashi)?;
    let p = ctx.planet(planet);
    because(format!(
        "{planet} is Yogakaraka for {} lagna (in {}, house {})",
        ctx.chart.lagna.rashi.name, p.rashi.name, p.house
    ))
}

/// Where the planet stands if that is a kendra, from the lagna or else from the Moon.
fn kendra_from_lagna_or_moon(ctx: &YogaContext, planet: GrahaName) -> Option<String> {
    let p = ctx.planet(planet);
    if KENDRA_HOUSES.contains(&p.house) {
        return Some(format!("in kendra from Lagna (house {})", p.house));
    }
    let moon_house = house_from(ctx.planet(Moon).rashi.index, p.rashi.index);
    let nth = ordinal(moon_house);
    { KENDRA_HOUSES.contains(&moon_house) }
        .then(|| format!("in kendra from Moon ({nth} from Moon)"))
}

fn neecha_bhanga(ctx: &YogaContext) -> Option<YogaMatch> {
    let mut reasons: Vec<Text> = Vec::new();

    for g in VISIBLE_GRAHAS {
        if ctx.dignity(g) != Dignity::Debilitated {
            continue;
        }
        let p = ctx.planet(g);
        let rashi = &p.rashi.name;

        let dispositor = RASHI_LORDS[p.rashi.index as usize];
        if dispositor != g {
            if let Some(place) = kendra_from_lagna_or_moon(ctx, dispositor) {
                let reason = format!("{g} debilitated in {rashi}; dispositor {dispositor} {place}");
                reasons.push(reason.into());
            }
        }

        let ex_lord = RASHI_LORDS[EXALTATION_RASHI[g as usize] as usize];
        if ex_lord != g {
            if let Some(place) = kendra_from_lagna_or_moon(ctx, ex_lord) {
                let reason = format!(
                    "{g} debilitated in {rashi}; lord of exaltation rashi {ex_lord} {place}"
                );
                reasons.push(reason.into());
            }
        }

        for other in VISIBLE_GRAHAS {
            if other == g || ctx.dignity(other) != Dignity::Exalted {
                continue;
            }
            let off = house_from(p.house, ctx.planet(other).house);
            if KENDRA_HOUSES.contains(&off) {
                let nth = ordinal(off);
                let reason = format!(
                    "{g} debilitated in {rashi}; exalted {other} in {nth} from {g} (kendra)"
                );
                reasons.push(reason.into());
            }
        }

        if dispositor != g && ctx.aspects(dispositor, p.house) {
            let reason = format!("{g} debilitated in {rashi}; dispositor {dispositor} aspects {g}");
            reasons.push(reason.into());
        }
    }

    found(reasons)
}

fn daridra_yoga(ctx: &YogaContext) -> Option<YogaMatch> {
    let mut reasons: Vec<Text> = Vec::new();
    let lord11 = ctx.house_lord(11);
    if ctx.planet(lord11).house == 12 {
        reasons.push(format!("11th lord {lord11} in 12th house").into());
    }
    let lord2 = ctx.house_lord(2);
    let house2 = ctx.planet(lord2).house;
    if DUSTHANA_HOUSES.contains(&house2) {
        reasons.push(format!("2nd lord {lord2} in dusthana (house {house2})").into());
    }
    found(reasons)
}

const fn rule(
    name: YogaName,
    r#type: YogaType,
    evaluate: fn(&YogaContext) -> Option<YogaMatch>,
) -> YogaRule {
    YogaRule {
        name,
        r#type,
        evaluate,
    }
}

/// Catalog order is the order of the yogas returned by `compute_yogas`.
pub const YOGA_CATALOG: [YogaRule; 25] = {
    use YogaName as N;
    use YogaType as T;
    [
        rule(N::Ruchaka, T::Mahapurusha, |c| mahapurusha(c, Mars)),
        rule(N::Bhadra, T::Mahapurusha, |c| mahapurusha(c, Mercury)),
        rule(N::Hamsa, T::Mahapurusha, |c| mahapurusha(c, Jupiter)),
        rule(N::Malavya, T::Mahapurusha, |c| mahapurusha(c, Venus)),
        rule(N::Sasha, T::Mahapurusha, |c| mahapurusha(c, Saturn)),
        rule(N::Gajakesari, T::Lunar, gajakesari),
        rule(N::Sunapha, T::Lunar, sunapha),
        rule(N::Anapha, T::Lunar, anapha),
        rule(N::Durudhura, T::Lunar, durudhura),
        rule(N::Kemadruma, T::Lunar, kemadruma),
        rule(N::BudhaAditya, T::Solar, budha_aditya),
        rule(N::Veshi, T::Solar, veshi),
        rule(N::Vasi, T::Solar, vasi),
        rule(N::Ubhayachari, T::Solar, ubhayachari),
        rule(N::RajaYoga, T::Raja, raja_yoga),
        rule(N::DharmaKarmadhipati, T::Raja, dharma_karmadhipati),
        rule(N::VipareetaRajaYoga, T::Raja, vipareeta_raja),
        rule(N::LakshmiYoga, T::Raja, lakshmi_yoga),
        rule(N::DhanaYoga2To11, T::Dhana, |c| lords_conjunct(c, 2, 11)),
        rule(N::DhanaYoga5To9, T::Dhana, |c| lords_conjunct(c, 5, 9)),
        rule(N::VasumatiYoga, T::Dhana, vasumati_yoga),
        rule(N::Vargottama, T::Special, vargottama),
        rule(N::Yogakaraka, T::Special, yogakaraka),
        rule(N::NeechaBhanga, T::Cancellation, neecha_bhanga),
        rule(N::DaridraYoga, T::Negative, daridra_yoga),
    ]
};

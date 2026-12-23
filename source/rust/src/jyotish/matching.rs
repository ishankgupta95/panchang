use super::charts::house_from;
use super::matching_tables::{
    gana_idx, maitri_idx, vashya_index, yoni_index, BHAKOOT_DOSHIC_DISTANCES, GANA_SCORE,
    GRAHA_MAITRI_SCORE, INAUSPICIOUS_TARA_REMAINDERS, NAISARGIKA_MAITRI, NAKSHATRA_GANA,
    NAKSHATRA_NADI, NAKSHATRA_YONI, RASHI_LORD, RASHI_VARNA, RASHI_VASHYA, VARNA_RANK,
    VASHYA_SCORE, YONI_SCORE,
};
use crate::types::{
    AshtakootOptions, AshtakootResult, KootName, KootScore, NatalMoon, PanchangError,
    PanchangErrorCode, Text,
};
use crate::utils::validation::assert_nakshatra_index;

/// Ashtakoot Guna Milan: the 36-point compatibility test between groom (vara) and bride (vadhu), scored
/// from each native's natal Moon rashi and nakshatra. `INVALID_INPUT` for an index out of its range.
pub fn compute_ashtakoot(
    boy: &NatalMoon,
    girl: &NatalMoon,
    options: AshtakootOptions,
) -> Result<AshtakootResult, PanchangError> {
    validate_natal_moon(boy, "boy")?;
    validate_natal_moon(girl, "girl")?;

    let mut cancellations: Vec<Text> = Vec::new();

    let koots = vec![
        score_varna(boy, girl),
        score_vashya(boy, girl),
        score_tara(boy, girl),
        score_yoni(boy, girl),
        score_graha_maitri(boy, girl),
        score_gana(boy, girl, &mut cancellations, options.gana_cancellation),
        score_bhakoot(boy, girl, &mut cancellations),
        score_nadi(boy, girl, &mut cancellations),
    ];

    let total_score = koots.iter().fold(0.0, |sum, k| sum + k.score);
    Ok(AshtakootResult {
        total_score,
        koots,
        cancellations,
    })
}

/// `label` is what the error calls the native. The TypeScript has this in `pathuPorutham.ts` too.
pub(super) fn validate_natal_moon(m: &NatalMoon, label: &str) -> Result<(), PanchangError> {
    let within = |value: Option<i32>, name: &str, low: i32, high: i32| match value {
        Some(v) if v < low || v > high => Err(PanchangError::new(
            format!("{label}.{name} must be integer in [{low}, {high}], got {v}"),
            PanchangErrorCode::InvalidInput,
        )),
        _ => Ok(()),
    };
    within(Some(m.rashi), "rashi", 0, 11)?;
    assert_nakshatra_index(m.nakshatra, format_args!("{label}.nakshatra"))?;
    within(m.lagna_rashi, "lagnaRashi", 0, 11)?;
    within(m.navamsa_rashi, "navamsaRashi", 0, 11)?;
    within(m.nakshatra_pada, "nakshatraPada", 1, 4)
}

/// `format!` here and for the names in the checks took 40% of the time of a match.
fn pair_text(boy: &str, girl: &str) -> String {
    [boy, " ↔ ", girl].concat()
}

fn koot(name: KootName, score: f64, max_score: i32, description: String) -> KootScore {
    KootScore {
        name,
        score,
        max_score,
        description: description.into(),
    }
}

fn score_varna(boy: &NatalMoon, girl: &NatalMoon) -> KootScore {
    let boy_varna = RASHI_VARNA[boy.rashi as usize];
    let girl_varna = RASHI_VARNA[girl.rashi as usize];
    let score = if VARNA_RANK[boy_varna as usize] >= VARNA_RANK[girl_varna as usize] {
        1.0
    } else {
        0.0
    };
    koot(
        KootName::Varna,
        score,
        1,
        format!(
            "Boy's varna ({}) vs girl's ({})",
            boy_varna.as_str(),
            girl_varna.as_str()
        ),
    )
}

fn score_vashya(boy: &NatalMoon, girl: &NatalMoon) -> KootScore {
    let b = RASHI_VASHYA[boy.rashi as usize];
    let g = RASHI_VASHYA[girl.rashi as usize];
    let score = VASHYA_SCORE[vashya_index(b)][vashya_index(g)];
    koot(
        KootName::Vashya,
        score,
        2,
        pair_text(b.as_str(), g.as_str()),
    )
}

/// Which nakshatra `nakshatra` is when `from` is the first.
pub(super) fn nakshatra_distance(from: i32, nakshatra: i32) -> i32 {
    ((nakshatra - from + 27) % 27) + 1
}

fn score_tara(boy: &NatalMoon, girl: &NatalMoon) -> KootScore {
    let rem_boy_to_girl = nakshatra_distance(boy.nakshatra, girl.nakshatra) % 9;
    let rem_girl_to_boy = nakshatra_distance(girl.nakshatra, boy.nakshatra) % 9;
    let read = |remainder: i32| {
        if INAUSPICIOUS_TARA_REMAINDERS.contains(&remainder) {
            (0.0, "inauspicious")
        } else {
            (1.5, "auspicious")
        }
    };
    let (boy_to_girl, boy_to_girl_text) = read(rem_boy_to_girl);
    let (girl_to_boy, girl_to_boy_text) = read(rem_girl_to_boy);
    koot(
        KootName::Tara,
        boy_to_girl + girl_to_boy,
        3,
        format!(
            "Boy→Girl rem {rem_boy_to_girl} ({boy_to_girl_text}); \
             Girl→Boy rem {rem_girl_to_boy} ({girl_to_boy_text})"
        ),
    )
}

fn score_yoni(boy: &NatalMoon, girl: &NatalMoon) -> KootScore {
    let b = NAKSHATRA_YONI[boy.nakshatra as usize];
    let g = NAKSHATRA_YONI[girl.nakshatra as usize];
    let score = YONI_SCORE[yoni_index(b)][yoni_index(g)];
    koot(
        KootName::Yoni,
        f64::from(score),
        4,
        pair_text(b.as_str(), g.as_str()),
    )
}

/// How the lords of the two rashis see each other: the boy's the girl's first. 1 = friend, 0 = neutral,
/// -1 = enemy.
pub(super) fn lords_views(boy_lord: i32, girl_lord: i32) -> (i32, i32) {
    let (boy_lord, girl_lord) = (boy_lord as usize, girl_lord as usize);
    (
        NAISARGIKA_MAITRI[boy_lord][girl_lord],
        NAISARGIKA_MAITRI[girl_lord][boy_lord],
    )
}

fn score_graha_maitri(boy: &NatalMoon, girl: &NatalMoon) -> KootScore {
    let boy_lord = RASHI_LORD[boy.rashi as usize];
    let girl_lord = RASHI_LORD[girl.rashi as usize];
    let (score, description) = if boy_lord == girl_lord {
        // The number and not the name, as in the TypeScript.
        let text = format!("Same rashi-lord (graha {boy_lord}), full marks");
        (5.0, text)
    } else {
        let (boy_view, girl_view) = lords_views(boy_lord, girl_lord);
        (
            GRAHA_MAITRI_SCORE[maitri_idx(boy_view)][maitri_idx(girl_view)],
            lords_views_text(boy_view, girl_view),
        )
    };
    koot(KootName::GrahaMaitri, score, 5, description)
}

pub(super) fn lords_views_text(boy_view: i32, girl_view: i32) -> String {
    format!(
        "Boy lord views girl lord as {}; girl lord views boy lord as {}",
        maitri_label(boy_view),
        maitri_label(girl_view)
    )
}

fn maitri_label(v: i32) -> &'static str {
    match v {
        1 => "friend",
        -1 => "enemy",
        _ => "neutral",
    }
}

/// Why the lords of the two rashis cancel a dosha, if they do.
fn lords_cancellation(boy: &NatalMoon, girl: &NatalMoon) -> Option<&'static str> {
    let boy_lord = RASHI_LORD[boy.rashi as usize];
    let girl_lord = RASHI_LORD[girl.rashi as usize];
    if boy_lord == girl_lord {
        Some("same rashi-lord")
    } else if lords_views(boy_lord, girl_lord) == (1, 1) {
        Some("mutual friendship of rashi-lords")
    } else {
        None
    }
}

fn score_gana(
    boy: &NatalMoon,
    girl: &NatalMoon,
    cancellations: &mut Vec<Text>,
    apply_cancellation: bool,
) -> KootScore {
    let b = NAKSHATRA_GANA[boy.nakshatra as usize];
    let g = NAKSHATRA_GANA[girl.nakshatra as usize];
    let mut score = GANA_SCORE[gana_idx(b)][gana_idx(g)];
    let mut description = pair_text(b.as_str(), g.as_str());

    if apply_cancellation && score <= 1 {
        if let Some(reason) = lords_cancellation(boy, girl) {
            score = 6;
            description += &format!(", cancelled by {reason}");
            cancellations.push(format!("Gana: {reason}").into());
        }
    }

    koot(KootName::Gana, f64::from(score), 6, description)
}

fn score_bhakoot(boy: &NatalMoon, girl: &NatalMoon, cancellations: &mut Vec<Text>) -> KootScore {
    let distances = [
        house_from(boy.rashi, girl.rashi),
        house_from(girl.rashi, boy.rashi),
    ];
    let [d_boy_to_girl, d_girl_to_boy] = distances;

    if !BHAKOOT_DOSHIC_DISTANCES.contains(&distances) {
        let description = format!("Distance ({d_boy_to_girl}, {d_girl_to_boy})");
        return koot(KootName::Bhakoot, 7.0, 7, description);
    }

    let mut score = 0.0;
    let mut description = format!("Doshic distance ({d_boy_to_girl}, {d_girl_to_boy})");
    if let Some(reason) = bhakoot_cancellation(boy, girl) {
        score = 7.0;
        description += &format!(", cancelled by {reason}");
        cancellations.push(format!("Bhakoot: {reason}").into());
    }
    koot(KootName::Bhakoot, score, 7, description)
}

fn bhakoot_cancellation(boy: &NatalMoon, girl: &NatalMoon) -> Option<&'static str> {
    if let Some(reason) = lords_cancellation(boy, girl) {
        return Some(reason);
    }
    let same_lord = |a: i32, b: i32| RASHI_LORD[(a % 12) as usize] == RASHI_LORD[(b % 12) as usize];
    if let (Some(boy_lagna), Some(girl_lagna)) = (boy.lagna_rashi, girl.lagna_rashi) {
        if same_lord(boy_lagna, girl_lagna) {
            return Some("same lagna-lord");
        }
        if same_lord(boy_lagna + 6, girl_lagna + 6) {
            return Some("same 7th-house lord");
        }
    }
    if let (Some(boy_navamsa), Some(girl_navamsa)) = (boy.navamsa_rashi, girl.navamsa_rashi) {
        if same_lord(boy_navamsa, girl_navamsa) {
            return Some("same Navamsa lord");
        }
    }
    None
}

fn score_nadi(boy: &NatalMoon, girl: &NatalMoon, cancellations: &mut Vec<Text>) -> KootScore {
    let b = NAKSHATRA_NADI[boy.nakshatra as usize];
    let g = NAKSHATRA_NADI[girl.nakshatra as usize];
    let mut score = if b == g { 0.0 } else { 8.0 };
    let mut description = pair_text(b.as_str(), g.as_str());

    if b == g {
        let reason = if boy.nakshatra == girl.nakshatra {
            Some("same nakshatra")
        } else if boy.rashi == girl.rashi {
            Some("same rashi")
        } else {
            None
        };
        if let Some(reason) = reason {
            score = 8.0;
            description += &format!(", cancelled by {reason}");
            cancellations.push(format!("Nadi: {reason}").into());
        }
    }
    koot(KootName::Nadi, score, 8, description)
}

use super::charts::house_from;
use super::matching::{lords_views, lords_views_text, nakshatra_distance, validate_natal_moon};
use super::matching_tables::{
    vashya_index, Gana, YoniAnimal, NAKSHATRA_GANA, NAKSHATRA_YONI, RASHI_LORD, RASHI_VASHYA,
    VASHYA_SCORE,
};
use super::pathu_porutham_tables::{
    vedha_of, DINA_AUSPICIOUS_REMAINDERS, MAHENDRA_AUSPICIOUS_DISTANCES, NAKSHATRA_RAJJU,
    RASHI_DOSHIC_DISTANCES,
};
use crate::jsnum::to_text;
use crate::types::{NatalMoon, PanchangError, PathuPoruthamResult, PoruthamName, PoruthamScore};

/// Pathu Porutham, the Tamil 10-fold pass/fail marriage compatibility test; Dina, Mahendra and Sthree
/// Deergha count nakshatra distance girl to boy, per Tamil convention. `INVALID_INPUT` for an index out
/// of its range.
pub fn compute_pathu_porutham(
    boy: &NatalMoon,
    girl: &NatalMoon,
) -> Result<PathuPoruthamResult, PanchangError> {
    validate_natal_moon(boy, "boy")?;
    validate_natal_moon(girl, "girl")?;

    let poruthams = vec![
        score_dina(boy, girl),
        score_gana(boy, girl),
        score_mahendra(boy, girl),
        score_sthree_deergha(boy, girl),
        score_yoni(boy, girl),
        score_rashi(boy, girl),
        score_rashyathipathi(boy, girl),
        score_vasya(boy, girl),
        score_rajju(boy, girl),
        score_vedha(boy, girl),
    ];

    let total_passes = poruthams.iter().filter(|k| k.passes).count() as i32;
    let veto_failed = poruthams.iter().any(|k| k.veto == Some(true));
    let recommended = !veto_failed && total_passes >= 5;

    Ok(PathuPoruthamResult {
        total_passes,
        recommended,
        poruthams,
    })
}

fn porutham(name: PoruthamName, passes: bool, description: String) -> PoruthamScore {
    PoruthamScore {
        name,
        passes,
        description: description.into(),
        veto: None,
    }
}

/// One of the three that decide the match by failing.
fn veto_porutham(name: PoruthamName, passes: bool, description: String) -> PoruthamScore {
    PoruthamScore {
        veto: (!passes).then_some(true),
        ..porutham(name, passes, description)
    }
}

fn score_dina(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let distance = nakshatra_distance(girl.nakshatra, boy.nakshatra);
    let remainder = distance % 9;
    let passes = DINA_AUSPICIOUS_REMAINDERS.contains(&remainder);
    let verdict = if passes { "auspicious" } else { "inauspicious" };
    porutham(
        PoruthamName::Dina,
        passes,
        format!("Girl→Boy nakshatra distance {distance} (mod 9 = {remainder}), {verdict}"),
    )
}

fn score_gana(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let boy_gana = NAKSHATRA_GANA[boy.nakshatra as usize];
    let girl_gana = NAKSHATRA_GANA[girl.nakshatra as usize];
    let fails = matches!(
        (boy_gana, girl_gana),
        (Gana::Manushya, Gana::Rakshasa) | (Gana::Rakshasa, Gana::Manushya)
    );
    porutham(
        PoruthamName::Gana,
        !fails,
        format!(
            "Boy {} ↔ Girl {}{}",
            boy_gana.as_str(),
            girl_gana.as_str(),
            if fails { ", clash" } else { "" }
        ),
    )
}

fn score_mahendra(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let distance = nakshatra_distance(girl.nakshatra, boy.nakshatra);
    let passes = MAHENDRA_AUSPICIOUS_DISTANCES.contains(&distance);
    let verdict = if passes {
        "in Mahendra set {4,7,10,13,16,19,22,25}"
    } else {
        "not in Mahendra set"
    };
    porutham(
        PoruthamName::Mahendra,
        passes,
        format!("Girl→Boy nakshatra distance {distance}, {verdict}"),
    )
}

fn score_sthree_deergha(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let distance = nakshatra_distance(girl.nakshatra, boy.nakshatra);
    let passes = distance > 13;
    let verdict = if passes {
        "longevity favorable (> 13)"
    } else {
        "longevity weak (≤ 13)"
    };
    porutham(
        PoruthamName::SthreeDeergha,
        passes,
        format!("Girl→Boy nakshatra distance {distance}, {verdict}"),
    )
}

/// The Tamil Yoni porutham fails only on enemy animals, not on a low Ashtakoot score: the seven mahavaira
/// pairs. Some Tamil lists add snake-rat; it is left out.
const YONI_ENEMY_PAIRS: [(YoniAnimal, YoniAnimal); 7] = [
    (YoniAnimal::Horse, YoniAnimal::Buffalo),
    (YoniAnimal::Elephant, YoniAnimal::Lion),
    (YoniAnimal::Sheep, YoniAnimal::Monkey),
    (YoniAnimal::Snake, YoniAnimal::Mongoose),
    (YoniAnimal::Dog, YoniAnimal::Deer),
    (YoniAnimal::Cat, YoniAnimal::Rat),
    (YoniAnimal::Cow, YoniAnimal::Tiger),
];

fn score_yoni(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let boy_yoni = NAKSHATRA_YONI[boy.nakshatra as usize];
    let girl_yoni = NAKSHATRA_YONI[girl.nakshatra as usize];
    let enemies = YONI_ENEMY_PAIRS.contains(&(boy_yoni, girl_yoni))
        || YONI_ENEMY_PAIRS.contains(&(girl_yoni, boy_yoni));
    veto_porutham(
        PoruthamName::Yoni,
        !enemies,
        format!(
            "{} ↔ {}, {}",
            boy_yoni.as_str(),
            girl_yoni.as_str(),
            if enemies { "enemies" } else { "not enemies" }
        ),
    )
}

fn score_rashi(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let distances = [
        house_from(boy.rashi, girl.rashi),
        house_from(girl.rashi, boy.rashi),
    ];
    let is_doshic = RASHI_DOSHIC_DISTANCES.contains(&distances);
    let [d_boy_to_girl, d_girl_to_boy] = distances;
    let verdict = if is_doshic { ", doshic" } else { "" };
    porutham(
        PoruthamName::Rashi,
        !is_doshic,
        format!("Rashi distance ({d_boy_to_girl}, {d_girl_to_boy}){verdict}"),
    )
}

fn score_rashyathipathi(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let boy_lord = RASHI_LORD[boy.rashi as usize];
    let girl_lord = RASHI_LORD[girl.rashi as usize];
    if boy_lord == girl_lord {
        return porutham(
            PoruthamName::Rashyathipathi,
            true,
            format!("Same rashi-lord (graha index {boy_lord}), full compatibility"),
        );
    }
    let (boy_view, girl_view) = lords_views(boy_lord, girl_lord);
    porutham(
        PoruthamName::Rashyathipathi,
        boy_view != -1 && girl_view != -1,
        lords_views_text(boy_view, girl_view),
    )
}

fn score_vasya(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let boy_vashya = RASHI_VASHYA[boy.rashi as usize];
    let girl_vashya = RASHI_VASHYA[girl.rashi as usize];
    let score = VASHYA_SCORE[vashya_index(boy_vashya)][vashya_index(girl_vashya)];
    porutham(
        PoruthamName::Vasya,
        score > 0.0,
        format!(
            "{} ↔ {} (Ashtakoot Vashya score {}/2)",
            boy_vashya.as_str(),
            girl_vashya.as_str(),
            to_text(score)
        ),
    )
}

fn score_rajju(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let boy_rajju = NAKSHATRA_RAJJU[boy.nakshatra as usize];
    let girl_rajju = NAKSHATRA_RAJJU[girl.nakshatra as usize];
    let same_rajju = boy_rajju == girl_rajju;
    let (boy_rajju, girl_rajju) = (boy_rajju.as_str(), girl_rajju.as_str());
    veto_porutham(
        PoruthamName::Rajju,
        !same_rajju,
        if same_rajju {
            format!("Both in {boy_rajju} Rajju, strong veto (longevity threat)")
        } else {
            format!("Boy {boy_rajju} ↔ Girl {girl_rajju}, different rajju")
        },
    )
}

fn score_vedha(boy: &NatalMoon, girl: &NatalMoon) -> PoruthamScore {
    let is_vedha = vedha_of(boy.nakshatra) == Some(girl.nakshatra);
    veto_porutham(
        PoruthamName::Vedha,
        !is_vedha,
        if is_vedha {
            format!(
                "Boy nakshatra {} ↔ Girl nakshatra {} are vedha partners, strong veto",
                boy.nakshatra, girl.nakshatra
            )
        } else {
            "No Vedha obstruction".to_string()
        },
    )
}

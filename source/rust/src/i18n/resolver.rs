use super::en::EN;
use super::hi::HI;
use super::types::PanchangTranslations;
use crate::types::{
    BhadraLocation, ChoghadiyaQuality, Language, PanchakaType, SpecialYogaType, Text,
};

/// The TypeScript gives English for any other language; here there is no other.
pub fn get_translations(lang: Language) -> &'static PanchangTranslations {
    match lang {
        Language::En => &EN,
        Language::Hi => &HI,
    }
}

pub fn resolve_paksha_name(index: i32, lang: Language) -> Text {
    let t = get_translations(lang);
    if index < 15 {
        t.paksha_names.shukla.into()
    } else {
        t.paksha_names.krishna.into()
    }
}

pub fn resolve_tithi_name(index: i32, lang: Language) -> Text {
    let t = get_translations(lang);
    if index == 14 {
        return t.misc.purnima.into();
    }
    if index == 29 {
        return t.misc.amavasya.into();
    }
    let paksha = resolve_paksha_name(index, lang);
    let name_index = if index < 15 { index } else { index - 15 };
    format!("{paksha} {}", t.tithi_names[name_index as usize]).into()
}

pub fn resolve_nakshatra_name(index: i32, lang: Language) -> Text {
    get_translations(lang).nakshatra_names[index as usize].into()
}

pub fn resolve_yoga_name(index: i32, lang: Language) -> Text {
    get_translations(lang).yoga_names[index as usize].into()
}

pub fn resolve_anandadi_yoga_name(index: i32, lang: Language) -> Text {
    get_translations(lang).anandadi_yoga_names[index as usize].into()
}

pub fn resolve_karana_name(index: i32, lang: Language) -> Text {
    let names = &get_translations(lang).karana_names;
    let name = match index {
        0 => names.fixed[0], // Kimstughna
        // Shakuni=1, Chatushpada=2, Naga=3
        57.. => names.fixed[(index - 56) as usize],
        _ => names.movable[((index - 1) % 7) as usize],
    };
    name.into()
}

pub fn resolve_masa_name(index: i32, lang: Language) -> Text {
    get_translations(lang).masa_names[index as usize].into()
}

pub fn resolve_chandra_masa_name(index: i32, lang: Language, adhika: bool) -> Text {
    let t = get_translations(lang);
    let name = t.chandra_masa_names[index as usize];
    if adhika {
        format!("{} {name}", t.misc.adhika).into()
    } else {
        name.into()
    }
}

/// The name of a festival, or a text about one; a key without either comes back itself.
pub fn resolve_festival_name(key: &str, lang: Language) -> Text {
    let t = get_translations(lang);
    if let Some((_, name)) = t.festival_names.iter().find(|(known, _)| *known == key) {
        return (*name).into();
    }
    match key {
        "purnima" => t.misc.purnima.into(),
        "amavasya" => t.misc.amavasya.into(),
        "adhika" => t.misc.adhika.into(),
        "ekadashi" => t.misc.ekadashi.into(),
        "pradosha" => t.misc.pradosha.into(),
        "sankranti" => t.misc.sankranti.into(),
        _ => key.to_string().into(),
    }
}

/// `qualityNames[quality]`: here a table with a field for each name cannot be asked by a member.
pub fn resolve_quality_name(quality: ChoghadiyaQuality, lang: Language) -> Text {
    let names = &get_translations(lang).quality_names;
    match quality {
        ChoghadiyaQuality::Auspicious => names.auspicious,
        ChoghadiyaQuality::Inauspicious => names.inauspicious,
        ChoghadiyaQuality::Neutral => names.neutral,
    }
    .into()
}

/// `specialYogaNames[type]`.
pub fn resolve_special_yoga_name(r#type: SpecialYogaType, lang: Language) -> Text {
    let names = &get_translations(lang).special_yoga_names;
    match r#type {
        SpecialYogaType::AmritSiddhi => names.amrit_siddhi,
        SpecialYogaType::SarvarthaSiddhi => names.sarvartha_siddhi,
        SpecialYogaType::RaviPushya => names.ravi_pushya,
        SpecialYogaType::GuruPushya => names.guru_pushya,
        SpecialYogaType::Dwipushkar => names.dwipushkar,
        SpecialYogaType::Tripushkar => names.tripushkar,
        SpecialYogaType::Jwalamukhi => names.jwalamukhi,
        SpecialYogaType::Aadal => names.aadal,
        SpecialYogaType::Vidaal => names.vidaal,
        SpecialYogaType::Ravi => names.ravi,
    }
    .into()
}

/// `bhadraLocationNames[location]`.
pub fn resolve_bhadra_location_name(location: BhadraLocation, lang: Language) -> Text {
    let names = &get_translations(lang).bhadra_location_names;
    match location {
        BhadraLocation::Earth => names.earth,
        BhadraLocation::Heaven => names.heaven,
        BhadraLocation::Paatal => names.paatal,
    }
    .into()
}

/// `panchakaTypeNames[type]`.
pub fn resolve_panchaka_type_name(r#type: PanchakaType, lang: Language) -> Text {
    let names = &get_translations(lang).panchaka_type_names;
    match r#type {
        PanchakaType::Roga => names.roga,
        PanchakaType::Raja => names.raja,
        PanchakaType::Agni => names.agni,
        PanchakaType::Chora => names.chora,
        PanchakaType::Mrityu => names.mrityu,
        PanchakaType::Samanya => names.samanya,
    }
    .into()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::json::Json;
    use crate::testing::read_golden;

    #[test]
    fn every_name_is_that_of_the_typescript() {
        let golden = read_golden("core/elements-golden.json");
        type Resolve = fn(i32, Language) -> Text;
        let resolvers: [(&str, usize, Resolve); 9] = [
            ("paksha", 30, resolve_paksha_name),
            ("tithi", 30, resolve_tithi_name),
            ("nakshatra", 27, resolve_nakshatra_name),
            ("yoga", 27, resolve_yoga_name),
            ("anandadiYoga", 28, resolve_anandadi_yoga_name),
            ("karana", 60, resolve_karana_name),
            ("masa", 12, resolve_masa_name),
            ("chandraMasa", 12, |i, lang| {
                resolve_chandra_masa_name(i, lang, false)
            }),
            ("chandraMasaAdhika", 12, |i, lang| {
                resolve_chandra_masa_name(i, lang, true)
            }),
        ];
        for &lang in Language::ALL {
            let names = golden.get("resolvers").get(lang.as_str());
            for (what, count, resolve) in &resolvers {
                let want: Vec<_> = names.get(what).items().iter().map(Json::str).collect();
                assert_eq!(want.len(), *count, "{what}");
                let got: Vec<_> = (0..*count as i32).map(|i| resolve(i, lang)).collect();
                assert_eq!(got, want, "{lang} {what}");
            }
        }
    }
}

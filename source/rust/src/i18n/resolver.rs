use super::en::EN;
use super::hi::HI;
use super::types::PanchangTranslations;
use crate::types::{Language, Text};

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

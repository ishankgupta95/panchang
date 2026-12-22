use super::doshas::rashi_lord_name;
use crate::i18n::resolver::resolve_masa_name;
use crate::types::{Arudha, BirthChart, Language, PanchangError, PanchangErrorCode};

/// The 12 Arudha padas, one per bhava (Jaimini *Upadesa Sutras* Ch. 1, Rath commentary). A lagna rashi index
/// of 12 or more wraps modulo 12; a negative one gives `INVALID_INPUT`, and so does a chart that lacks one of
/// the seven visible grahas, or has it at a negative index from which a pada gets no rashi. There the TypeScript
/// gives padas without one.
pub fn compute_arudhas(chart: &BirthChart, lang: Language) -> Result<Vec<Arudha>, PanchangError> {
    let invalid = |text: String| PanchangError::new(text, PanchangErrorCode::InvalidInput);
    let lagna_rashi = chart.lagna.rashi.index;
    if lagna_rashi < 0 {
        return Err(invalid(format!(
            "lagna rashi must be a non-negative integer, got {lagna_rashi}"
        )));
    }

    let arudha_of = |bhava: i32| {
        let bhava_rashi = (lagna_rashi % 12 + bhava - 1) % 12;
        let bhava_lord = rashi_lord_name(bhava_rashi)?;
        let lord_rashi = { chart.planets.iter() }
            .rfind(|p| p.planet == bhava_lord)
            .map(|p| i64::from(p.rashi.index))
            .ok_or_else(|| invalid(format!("the chart has no {bhava_lord}")))?;

        // The remainders of a negative index are negative, as in the TypeScript.
        let from_bhava = |rashi: i64| (rashi - i64::from(bhava_rashi) + 12) % 12;
        let d = from_bhava(lord_rashi) + 1;

        let mut arudha_rashi = (lord_rashi + d - 1) % 12;

        match from_bhava(arudha_rashi) {
            0 => arudha_rashi = (arudha_rashi + 9) % 12,
            6 => arudha_rashi = (arudha_rashi + 3) % 12,
            _ => {}
        }
        if arudha_rashi < 0 {
            return Err(invalid(format!(
                "{bhava_lord} at rashi {lord_rashi} gives bhava {bhava} no arudha"
            )));
        }
        let arudha_rashi = arudha_rashi as i32;

        Ok(Arudha {
            bhava,
            arudha_rashi,
            arudha_rashi_name: resolve_masa_name(arudha_rashi, lang),
            arudha_lord: rashi_lord_name(arudha_rashi)?,
        })
    };
    (1..=12).map(arudha_of).collect()
}

use super::aspects::compute_aspects;
use super::dignity::compute_dignity;
use super::yogas_catalog::{YogaContext, YOGA_CATALOG};
use crate::types::{
    AspectsOptions, BirthChart, ComputeYogasOptions, Dignity, GrahaName, PanchangError,
    PanchangErrorCode, PlanetPlacement, Yoga,
};

/// Named classical yogas present in a natal D1 chart; names are transliterated proper nouns, not
/// locale-resolved. A chart that lacks a graha, or a rashi index outside 0..11, gives `INVALID_INPUT`.
pub fn compute_yogas(
    chart: &BirthChart,
    options: &ComputeYogasOptions,
) -> Result<Vec<Yoga>, PanchangError> {
    let ctx = build_context(chart, options)?;

    let mut out = Vec::new();
    for rule in &YOGA_CATALOG {
        if !options.types.is_empty() && !options.types.contains(&rule.r#type) {
            continue;
        }
        if let Some(found) = (rule.evaluate)(&ctx) {
            out.push(Yoga {
                name: rule.name,
                r#type: rule.r#type,
                reasons: found.reasons,
                bhanga: found.bhanga,
            });
        }
    }
    Ok(out)
}

fn build_context<'a>(
    chart: &'a BirthChart,
    options: &ComputeYogasOptions<'a>,
) -> Result<YogaContext<'a>, PanchangError> {
    let invalid = |text: String| PanchangError::new(text, PanchangErrorCode::InvalidInput);

    let mut planets: Vec<&PlanetPlacement> = Vec::with_capacity(9);
    let mut dignities: Vec<Dignity> = Vec::with_capacity(9);
    for &graha in GrahaName::ALL {
        let placement = { chart.planets.iter() }
            .rfind(|p| p.planet == graha)
            .ok_or_else(|| invalid(format!("the chart has no {graha}")))?;
        planets.push(placement);
        dignities.push(compute_dignity(graha, placement.rashi.index)?);
    }
    let lagna_rashi = chart.lagna.rashi.index;
    if !(0..12).contains(&lagna_rashi) {
        return Err(invalid(format!(
            "lagna rashi must be integer in [0, 11], got {lagna_rashi}"
        )));
    }

    let aspects = AspectsOptions {
        node_aspects: options.node_aspects,
    };
    Ok(YogaContext {
        chart,
        dignities,
        aspects: compute_aspects(chart, &aspects),
        navamsa: options.navamsa,
        planets,
        lagna_rashi,
    })
}

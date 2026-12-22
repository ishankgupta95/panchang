use crate::types::{
    AspectMap, AspectsOptions, BirthChart, GrahaName, NodeAspects, PlanetPlacement,
};

/// 0-based house offsets, beyond the universal 7th. BPHS Ch. 26.
const fn special_offsets(graha: GrahaName) -> &'static [i32] {
    match graha {
        GrahaName::Mars => &[3, 7],
        GrahaName::Jupiter => &[4, 8],
        GrahaName::Saturn => &[2, 9],
        _ => &[],
    }
}

/// Node 5th/9th aspects: BV Raman / KP convention, not BPHS.
const NODE_5_9_OFFSETS: [i32; 2] = [4, 8];

/// Houses aspected by each graha: the universal 7th plus the special BPHS Ch. 26 aspects.
pub fn compute_aspects(chart: &BirthChart, options: &AspectsOptions) -> AspectMap {
    chart
        .planets
        .iter()
        .map(|planet| (planet.planet, houses_aspected(planet, options.node_aspects)))
        .collect()
}

fn houses_aspected(planet: &PlanetPlacement, node_aspects: NodeAspects) -> Vec<i32> {
    let mut offsets = vec![6];

    offsets.extend(special_offsets(planet.planet));

    if node_aspects == NodeAspects::FiveAndNine
        && matches!(planet.planet, GrahaName::Rahu | GrahaName::Ketu)
    {
        offsets.extend(NODE_5_9_OFFSETS);
    }

    let mut houses: Vec<i32> = offsets
        .into_iter()
        .map(|o| ((planet.house - 1 + o) % 12) + 1)
        .collect();
    houses.sort_unstable();
    houses.dedup();
    houses
}

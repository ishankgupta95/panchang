use std::collections::BTreeMap;

use super::ashtakavarga_tables::{
    AshtakavargaContributor, ASHTAKAVARGA_RECEIVERS, BENEFIC_OFFSETS, EKADHIPATYA_PAIRS,
    TRIKONA_TRIADS,
};
use crate::types::{
    AshtakavargaOptions, AshtakavargaReduced, AshtakavargaResult, BhinnashtakaGrid, BirthChart,
    GrahaName, PlanetPlacement,
};

/// The per-graha Bhinnashtaka grids and their Sarvashtaka sum (BPHS Ch. 66); Rahu and Ketu neither receive
/// nor contribute.
///
/// `reductions` adds the Trikona- and Ekadhipatya-Sodhana grids (BPHS Ch. 67, Santhanam recension). A graha
/// that the chart lacks contributes nothing.
pub fn compute_ashtakavarga(
    chart: &BirthChart,
    options: AshtakavargaOptions,
) -> AshtakavargaResult {
    let contributor_rashi = collect_contributor_rashis(chart);

    let grids: [BhinnashtakaGrid; 7] =
        std::array::from_fn(|receiver| bhinnashtaka_for(receiver, &contributor_rashi));

    let reduced = options.reductions.then(|| {
        let occupied: Vec<i32> = visible(chart).map(|p| p.rashi.index).collect();
        let reduced = grids.map(|grid| apply_reductions(&grid, &occupied));
        AshtakavargaReduced {
            sarvashtaka: sum_grids(&reduced),
            bhinnashtaka: by_receiver(&reduced),
        }
    });

    AshtakavargaResult {
        sarvashtaka: sum_grids(&grids),
        bhinnashtaka: by_receiver(&grids),
        reduced,
    }
}

fn by_receiver(grids: &[BhinnashtakaGrid; 7]) -> BTreeMap<GrahaName, BhinnashtakaGrid> {
    ASHTAKAVARGA_RECEIVERS.into_iter().zip(*grids).collect()
}

fn visible(chart: &BirthChart) -> impl Iterator<Item = &PlanetPlacement> {
    let is_node = |p: &PlanetPlacement| matches!(p.planet, GrahaName::Rahu | GrahaName::Ketu);
    chart.planets.iter().filter(move |p| !is_node(p))
}

/// The rashi of each [`AshtakavargaContributor`], which are the seven visible grahas and the lagna.
pub(super) type ContributorRashis = [Option<i32>; 8];

fn collect_contributor_rashis(chart: &BirthChart) -> ContributorRashis {
    let mut out: ContributorRashis = [None; 8];
    out[AshtakavargaContributor::Lagna as usize] = Some(chart.lagna.rashi.index);
    for placement in visible(chart) {
        out[placement.planet as usize] = Some(placement.rashi.index);
    }
    out
}

/// `receiver` is a place in [`ASHTAKAVARGA_RECEIVERS`].
pub(super) fn bhinnashtaka_for(
    receiver: usize,
    contributor_rashi: &ContributorRashis,
) -> BhinnashtakaGrid {
    let mut grid = [0; 12];
    for (base_rashi, offsets) in contributor_rashi.iter().zip(BENEFIC_OFFSETS[receiver]) {
        let Some(base_rashi) = base_rashi else {
            continue;
        };
        for offset in offsets {
            // Below zero for a negative index, which has no cell in the TypeScript either.
            let target = (i64::from(*base_rashi) + i64::from(*offset) - 1) % 12;
            if let Ok(target) = usize::try_from(target) {
                grid[target] += 1;
            }
        }
    }
    grid
}

fn sum_grids(grids: &[BhinnashtakaGrid; 7]) -> BhinnashtakaGrid {
    std::array::from_fn(|i| grids.iter().map(|g| g[i]).sum())
}

fn apply_reductions(grid: &BhinnashtakaGrid, occupied: &[i32]) -> BhinnashtakaGrid {
    let stage1 = apply_trikona_sodhana(grid);
    apply_ekadhipatya_sodhana(&stage1, occupied)
}

pub(super) fn apply_trikona_sodhana(grid: &BhinnashtakaGrid) -> BhinnashtakaGrid {
    let mut out = *grid;
    for triad in TRIKONA_TRIADS {
        let [a, b, c] = triad.map(|i| i as usize);
        let m = out[a].min(out[b]).min(out[c]);
        out[a] -= m;
        out[b] -= m;
        out[c] -= m;
    }
    out
}

pub(super) fn apply_ekadhipatya_sodhana(
    grid: &BhinnashtakaGrid,
    occupied: &[i32],
) -> BhinnashtakaGrid {
    let mut out = *grid;
    for [a, b] in EKADHIPATYA_PAIRS {
        let a_occ = occupied.contains(&a);
        let b_occ = occupied.contains(&b);
        let (a, b) = (a as usize, b as usize);

        if out[a] == 0 || out[b] == 0 {
            continue;
        }
        if a_occ && b_occ {
            continue;
        }

        if !a_occ && !b_occ {
            let m = if out[a] != out[b] {
                out[a].min(out[b])
            } else {
                0
            };
            out[a] = m;
            out[b] = m;
            continue;
        }

        let (occ, vac) = if a_occ { (a, b) } else { (b, a) };
        out[vac] = if out[vac] <= out[occ] { 0 } else { out[occ] };
    }
    out
}

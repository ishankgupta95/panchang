use std::collections::VecDeque;

use super::ephemeris::Ephemeris;
use super::lunation::{
    moon_sun_elongation, search_moon_phase, PHASE_AGREEMENT_MS, SYNODIC_MONTH_DAYS,
};
use crate::jsnum::time_clip;
use crate::types::{PanchangError, PanchangErrorCode};

const DAY_MS: f64 = 86_400_000.0;

/// No two new moons fit inside 5 days, so a hit in the window is unambiguous.
const SEED_HALF_WINDOW_DAYS: f64 = 2.5;

/// `prev ≤ reference < next`. Never mean motion: it overshoots the Sankranti boundary near aphelion,
/// exactly when Adhika Jyeshtha / Ashadha fall.
pub fn bounding_new_moons(
    ephemeris: &Ephemeris,
    reference_ms: i64,
) -> Result<NewMoonBounds, PanchangError> {
    let elapsed_fraction = moon_sun_elongation(ephemeris, reference_ms) / 360.0;
    let seed_ms = reference_ms as f64 - elapsed_fraction * SYNODIC_MONTH_DAYS * DAY_MS;

    let prev = new_moon_near(ephemeris, seed_ms).map(|found| {
        if found > reference_ms && found - reference_ms <= PHASE_AGREEMENT_MS {
            reference_ms
        } else {
            found
        }
    });
    if let Some(prev) = prev.filter(|&prev| prev <= reference_ms) {
        let next = new_moon_near(ephemeris, prev as f64 + SYNODIC_MONTH_DAYS * DAY_MS);
        if let Some(next) = next.filter(|&next| next > reference_ms) {
            return Ok(NewMoonBounds { prev, next });
        }
    }

    bounding_new_moons_by_scan(ephemeris, reference_ms)
}

fn new_moon_near(ephemeris: &Ephemeris, estimate_ms: f64) -> Option<i64> {
    let start = time_clip(estimate_ms - SEED_HALF_WINDOW_DAYS * DAY_MS)?;
    search_moon_phase(ephemeris, 0.0, start, SEED_HALF_WINDOW_DAYS * 2.0)
}

fn bounding_new_moons_by_scan(
    ephemeris: &Ephemeris,
    reference_ms: i64,
) -> Result<NewMoonBounds, PanchangError> {
    let start = reference_ms - 40 * 86_400_000;
    let Some(mut prev) = search_moon_phase(ephemeris, 0.0, start, 45.0) else {
        return Err(PanchangError::new(
            "boundingNewMoons: no new moon found preceding reference instant",
            PanchangErrorCode::SearchDiverged,
        ));
    };
    let mut next = advance_to_next_new_moon(ephemeris, prev)?;

    while next <= reference_ms {
        prev = next;
        next = advance_to_next_new_moon(ephemeris, prev)?;
    }
    Ok(NewMoonBounds { prev, next })
}

fn advance_to_next_new_moon(ephemeris: &Ephemeris, after_ms: i64) -> Result<i64, PanchangError> {
    search_moon_phase(ephemeris, 0.0, after_ms + 86_400_000, 45.0).ok_or_else(|| {
        PanchangError::new(
            "boundingNewMoons: no subsequent new moon found",
            PanchangErrorCode::SearchDiverged,
        )
    })
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct NewMoonBounds {
    pub prev: i64,
    pub next: i64,
}

const NEW_MOON_CACHE_MAX_ENTRIES: usize = 4;

/// The lunations of one calculation, by containment. Unlike the caches of [`Ephemeris`] it can change a
/// result by up to 2 ms, since the search that finds an entry starts from the first instant asked about.
/// So it must live as long as the TypeScript's does, one daily panchang, and never in a session.
///
/// The containment scan must stay guarded by [`PHASE_AGREEMENT_MS`]: unguarded, an instant on a syzygy
/// gets the lunation *starting* there from the cache and the one *ending* there from a fresh call,
/// order-dependent by a whole month.
#[derive(Default)]
pub struct NewMoonCache {
    entries: VecDeque<NewMoonBounds>,
    pub hits: usize,
    pub misses: usize,
}

impl NewMoonCache {
    pub fn bounding(
        &mut self,
        ephemeris: &Ephemeris,
        reference_ms: i64,
    ) -> Result<NewMoonBounds, PanchangError> {
        let t = reference_ms;
        // At most one entry in practice: lunations overlap by a few milliseconds at most.
        let around = self.entries.iter().find(|e| e.prev <= t && t < e.next);
        if let Some(&e) = around {
            if t - e.prev > PHASE_AGREEMENT_MS && e.next - t > PHASE_AGREEMENT_MS {
                self.hits += 1;
                return Ok(e);
            }
        }
        self.misses += 1;
        let bounds = bounding_new_moons(ephemeris, t)?;
        self.entries.push_back(bounds);
        if self.entries.len() > NEW_MOON_CACHE_MAX_ENTRIES {
            self.entries.pop_front();
        }
        Ok(bounds)
    }
}

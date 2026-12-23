//! What the TypeScript keeps in module-level caches, for a session to own. No TypeScript counterpart.
//!
//! Every value here is a function of its key and of nothing else, and a key is the exact input, never
//! a rounded one. So a hit gives the bits a calculation would, whatever ran before, and several
//! threads can share one `Ephemeris`: two may calculate the same value at once, and get the same.

use std::collections::HashMap;
use std::convert::Infallible;
use std::hash::{Hash, Hasher};
use std::sync::{Arc, Mutex, MutexGuard, PoisonError};

use super::cache::ChebyshevLongitude;
use super::eclipse_geometry::{LocalSolarEclipse, LunarEclipse};
use super::frame::Nutation;
use super::planet::{PlanetBody, PlanetPosition};
use super::rise_set::{DayEventPair, DayFrame, Direction, PositionTrack, RiseSetBody, RiseSetKey};
use crate::types::PanchangError;

pub struct Ephemeris {
    /// By Julian centuries of TT. More than one entry is required: `rise_set.rs` reads a Moon and a Sun
    /// track at the *same* instants.
    pub(super) nutation: Memo<Nutation, 16>,
    /// The Earth's place, by days of TT. A chart interleaves five planets over three distinct Earth
    /// epochs.
    pub(super) earth: Memo<[f64; 3], 4>,
    /// Interpolants of the *tropical* longitude, by block number, so that every ayanamsa shares them.
    pub(super) moon_blocks: Store<i64, Arc<ChebyshevLongitude>>,
    pub(super) sun_blocks: Store<i64, Arc<ChebyshevLongitude>>,
    /// Every chart entry point rebuilds the natal positions, so a rashi chart, its vargas and its
    /// Shadbala each evaluate the same fifteen: five planets at birth and at the two retrograde probes.
    pub(super) planets: Store<(PlanetBody, i64), PlanetPosition>,
    /// By block of four days.
    pub(super) tracks: Store<(RiseSetBody, i64), Arc<PositionTrack>>,
    /// By day.
    pub(super) frames: Store<i64, DayFrame>,
    pub(super) scans: Store<RiseSetKey, DayEventPair>,
    pub(super) events: Store<(RiseSetKey, Direction), Arc<[f64]>>,
    /// By the bits of the target angle, the start and the bits of the limit.
    pub(super) phases: Store<(u64, i64, u64), Option<i64>>,
    /// The Moon's at a syzygy.
    pub(super) latitudes: Store<i64, f64>,
    /// By syzygy, and for a solar one the bits of the place. A walk searched again from a later cursor
    /// mostly lands on the same millisecond.
    pub(super) lunar: Store<i64, Option<LunarEclipse>>,
    pub(super) local_solar: Store<(i64, [u64; 3]), Option<LocalSolarEclipse>>,
    /// The Chaitra new moon of `core/samvat.rs`, by Gregorian year.
    chaitra: Store<i32, i64>,
}

impl Ephemeris {
    pub fn new() -> Ephemeris {
        Ephemeris::keeping_at_most(usize::MAX)
    }

    /// No store holds more than `most`, so that a test can empty them all the time.
    pub(super) fn keeping_at_most(most: usize) -> Ephemeris {
        Ephemeris {
            nutation: Memo::new(),
            earth: Memo::new(),
            moon_blocks: Store::new(most.min(1024)),
            sun_blocks: Store::new(most.min(1024)),
            planets: Store::new(most.min(256)),
            tracks: Store::new(most.min(1024)),
            frames: Store::new(most.min(8192)),
            scans: Store::new(most.min(20_000)),
            events: Store::new(most.min(20_000)),
            phases: Store::new(most.min(2048)),
            latitudes: Store::new(most.min(256)),
            lunar: Store::new(most.min(64)),
            local_solar: Store::new(most.min(64)),
            chaitra: Store::new(most.min(512)),
        }
    }

    /// Kept only when it is found, as in the TypeScript.
    pub fn chaitra_new_moon(
        &self,
        greg_year: i32,
        calculate: impl FnOnce() -> Result<i64, PanchangError>,
    ) -> Result<i64, PanchangError> {
        self.chaitra.try_get(greg_year, calculate)
    }
}

impl Default for Ephemeris {
    fn default() -> Ephemeris {
        Ephemeris::new()
    }
}

/// No value is calculated under a lock, so a panic cannot leave a cache half changed.
fn locked<T>(mutex: &Mutex<T>) -> MutexGuard<'_, T> {
    mutex.lock().unwrap_or_else(PoisonError::into_inner)
}

/// The last `N` values, by a double that must be equal, not merely close.
pub(super) struct Memo<V, const N: usize>(Mutex<Entries<V, N>>);

struct Entries<V, const N: usize> {
    /// NaN, which equals no key, where nothing is kept yet.
    keys: [f64; N],
    values: [V; N],
    next: usize,
}

impl<V: Copy + Default, const N: usize> Memo<V, N> {
    fn new() -> Memo<V, N> {
        Memo(Mutex::new(Entries {
            keys: [f64::NAN; N],
            values: [V::default(); N],
            next: 0,
        }))
    }

    pub fn get(&self, key: f64, calculate: impl FnOnce() -> V) -> V {
        {
            let kept = locked(&self.0);
            if let Some(i) = kept.keys.iter().position(|&k| k == key) {
                return kept.values[i];
            }
        }
        let value = calculate();
        let mut kept = locked(&self.0);
        let i = kept.next;
        kept.keys[i] = key;
        kept.values[i] = value;
        kept.next = (i + 1) % N;
        value
    }
}

/// Values by their exact input.
///
/// In stripes, each with a lock of its own and emptied when full: with one lock for all, eight threads
/// that share a session answer fewer questions than one does.
pub(super) struct Store<K, V> {
    pub(super) limit: usize,
    stripes: Vec<Stripe<K, V>>,
}

/// On cache lines of its own, or threads at different stripes would still wait for each other.
#[repr(align(128))]
struct Stripe<K, V>(Mutex<HashMap<K, V>>);

const STRIPES: usize = 32;
/// Fewer in a stripe and it would be emptied long before the store is full.
const LEAST_IN_A_STRIPE: usize = 32;

/// Chooses a stripe. The map in it has the standard hash, which would cost as much again here.
struct Mix(u64);

impl Hasher for Mix {
    fn write(&mut self, bytes: &[u8]) {
        for chunk in bytes.chunks(8) {
            let mut word = [0; 8];
            word[..chunk.len()].copy_from_slice(chunk);
            self.0 = (self.0.rotate_left(5) ^ u64::from_le_bytes(word))
                .wrapping_mul(0x9e37_79b9_7f4a_7c15);
        }
    }

    fn finish(&self) -> u64 {
        self.0 >> 32
    }
}

impl<K: Eq + Hash, V: Clone> Store<K, V> {
    fn new(limit: usize) -> Store<K, V> {
        let stripes = (limit / LEAST_IN_A_STRIPE).clamp(1, STRIPES);
        Store {
            limit,
            stripes: (0..stripes).map(|_| Stripe(Mutex::default())).collect(),
        }
    }

    pub fn get(&self, key: K, calculate: impl FnOnce() -> V) -> V {
        match self.try_get(key, || Ok::<V, Infallible>(calculate())) {
            Ok(value) => value,
            Err(never) => match never {},
        }
    }

    /// Keeps no error.
    fn try_get<E>(&self, key: K, calculate: impl FnOnce() -> Result<V, E>) -> Result<V, E> {
        let mut mix = Mix(0);
        key.hash(&mut mix);
        let stripe = &self.stripes[mix.finish() as usize % self.stripes.len()].0;
        if let Some(value) = locked(stripe).get(&key) {
            return Ok(value.clone());
        }
        let value = calculate()?;
        let mut entries = locked(stripe);
        if entries.len() >= self.limit / self.stripes.len() {
            entries.clear();
        }
        entries.insert(key, value.clone());
        Ok(value)
    }

    #[allow(dead_code)] // only the tests use it
    pub fn len(&self) -> usize {
        self.stripes.iter().map(|s| locked(&s.0).len()).sum()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_memo_answers_only_for_the_exact_key_and_forgets_the_oldest() {
        let memo: Memo<f64, 4> = Memo::new();
        let calls = std::cell::Cell::new(0);
        let get = |key: f64| {
            memo.get(key, || {
                calls.set(calls.get() + 1);
                key * 2.0
            })
        };
        for key in [1.0, 1.0 + f64::EPSILON, 3.0, 4.0, 1.0, 4.0] {
            assert_eq!(get(key), key * 2.0);
        }
        assert_eq!(calls.get(), 4);
        get(5.0);
        get(4.0);
        assert_eq!(calls.get(), 5);
        get(1.0);
        assert_eq!(calls.get(), 6);
        assert!(get(f64::NAN).is_nan() && get(f64::NAN).is_nan());
        assert_eq!(calls.get(), 8);
    }

    #[test]
    fn the_stripes_of_a_store_fill_evenly() {
        let store: Store<(i64, u64), i64> = Store::new(20_000);
        for day in 0..6400 {
            store.get((day, 18.52_f64.to_bits()), || day);
        }
        for stripe in &store.stripes {
            let length = locked(&stripe.0).len();
            assert!((100..400).contains(&length), "{length}");
        }
        assert_eq!((store.stripes.len(), store.len()), (STRIPES, 6400));
    }

    #[test]
    fn a_store_answers_only_for_the_exact_key_and_stays_within_its_limit() {
        let store: Store<i64, i64> = Store::new(3);
        for key in [1, 2, 3, 2] {
            assert_eq!(store.get(key, || key * 2), key * 2);
        }
        assert_eq!(store.get(2, || panic!("it is kept")), 4);
        assert_eq!(store.len(), 3);
        assert_eq!(store.get(4, || 8), 8);
        assert_eq!(store.len(), 1);
        assert_eq!(store.get(2, || 40), 40);
    }

    #[test]
    fn a_store_keeps_no_error() {
        let store: Store<i64, i64> = Store::new(3);
        assert_eq!(store.try_get(1, || Err("no")), Err("no"));
        assert_eq!(store.try_get(1, || Ok::<i64, &str>(2)), Ok(2));
        assert_eq!(store.try_get(1, || Err("it is kept")), Ok(2));
    }
}

use std::cell::{Cell, RefCell};
use std::collections::HashMap;
use std::sync::Arc;

use super::ayanamsa::ayanamsa_at;
use super::ephemeris::{Ephemeris, Store};
use super::moon::get_tropical_moon_longitude;
use super::sun::get_tropical_sun_longitude;
use crate::types::AyanamsaType;
use crate::utils::angle::normalize360;

/// Both modes must stay pure functions of the instant: a key coarser than `floor(t / BLOCK)`, or a mode
/// chosen adaptively mid-call, makes output depend on call order and leaves `find_transition_time`
/// bisecting a staircase. Blocks are keyed on UTC, so a fit spanning a leap second can be off by that
/// second.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum LongitudeCacheMode {
    #[allow(dead_code)] // only the tests use it
    Exact,
    Interpolated,
}

const DAY_MS: i64 = 86_400_000;

const MOON_BLOCK_MS: i64 = 4 * DAY_MS;
const SUN_BLOCK_MS: i64 = 8 * DAY_MS;

/// `cos(πk / (n-1))`, frozen to V8's values rather than computed: a platform cosine disagrees in the last
/// digit at k = 2 of the Moon's grid, and this grid feeds every interpolated longitude.
static MOON_NODES: [f64; 10] = [
    1.0,
    0.9396926207859084,
    0.766044443118978,
    0.5000000000000001,
    0.17364817766693041,
    -0.1736481776669303,
    -0.4999999999999998,
    -0.7660444431189779,
    -0.9396926207859083,
    -1.0,
];
static SUN_NODES: [f64; 8] = [
    1.0,
    0.9009688679024191,
    0.6234898018587336,
    0.22252093395631445,
    -0.22252093395631434,
    -0.6234898018587335,
    -0.900968867902419,
    -1.0,
];

/// Nodes hold *tropical* longitude, unwrapped against their predecessor so the fit stays continuous
/// across the 360° seam; the ayanamsa is applied per read afterwards.
pub(super) struct ChebyshevLongitude {
    node_x: &'static [f64],
    node_y: Vec<f64>,
    mid_ms: f64,
    half_ms: f64,
}

impl ChebyshevLongitude {
    fn new(
        tropical_at: impl Fn(i64) -> f64,
        t0_ms: f64,
        t1_ms: f64,
        node_x: &'static [f64],
    ) -> ChebyshevLongitude {
        let mid_ms = (t0_ms + t1_ms) / 2.0;
        let half_ms = (t1_ms - t0_ms) / 2.0;
        let mut node_y = Vec::with_capacity(node_x.len());
        let mut previous = 0.0;
        for (k, x) in node_x.iter().enumerate() {
            let mut y = tropical_at((mid_ms + half_ms * x) as i64);
            if k > 0 {
                while y - previous > 180.0 {
                    y -= 360.0;
                }
                while y - previous < -180.0 {
                    y += 360.0;
                }
            }
            node_y.push(y);
            previous = y;
        }
        ChebyshevLongitude {
            node_x,
            node_y,
            mid_ms,
            half_ms,
        }
    }

    fn at(&self, ms: f64) -> f64 {
        let x = (ms - self.mid_ms) / self.half_ms;
        let last = self.node_x.len() - 1;
        let mut numerator = 0.0;
        let mut denominator = 0.0;
        for (k, (node_x, &y)) in self.node_x.iter().zip(&self.node_y).enumerate() {
            let dx = x - node_x;
            if dx == 0.0 {
                return y;
            }
            let end = if k == 0 || k == last { 0.5 } else { 1.0 };
            let weight = if k % 2 == 1 { -end } else { end };
            let q = weight / dx;
            numerator += q * y;
            denominator += q;
        }
        numerator / denominator
    }
}

/// The Sun's and the Moon's longitudes for one calculation. Not to be shared between threads, unlike the
/// [`Ephemeris`] it keeps its interpolants in.
pub struct LongitudeCache<'a> {
    ephemeris: &'a Ephemeris,
    ayanamsa: AyanamsaType,
    mode: LongitudeCacheMode,
    moon: RefCell<HashMap<i64, f64>>,
    sun: RefCell<HashMap<i64, f64>>,
    /// Memoized separately rather than derived by re-adding the ayanamsa to a sidereal hit: normalizing
    /// twice around the 360° seam is not the identity in floating point.
    tropical_moon: RefCell<HashMap<i64, f64>>,
    tropical_sun: RefCell<HashMap<i64, f64>>,
    hits: Cell<usize>,
    misses: Cell<usize>,
}

impl<'a> LongitudeCache<'a> {
    pub fn new(
        ephemeris: &'a Ephemeris,
        ayanamsa: AyanamsaType,
        mode: LongitudeCacheMode,
    ) -> LongitudeCache<'a> {
        LongitudeCache {
            ephemeris,
            ayanamsa,
            mode,
            moon: RefCell::default(),
            sun: RefCell::default(),
            tropical_moon: RefCell::default(),
            tropical_sun: RefCell::default(),
            hits: Cell::new(0),
            misses: Cell::new(0),
        }
    }

    pub fn get_moon(&self, ms: i64) -> f64 {
        match self.mode {
            LongitudeCacheMode::Exact => self.exact(&self.moon, ms, || {
                let tropical = get_tropical_moon_longitude(self.ephemeris, ms);
                normalize360(tropical - ayanamsa_at(ms, self.ayanamsa))
            }),
            LongitudeCacheMode::Interpolated => {
                normalize360(self.moon_block(ms) - ayanamsa_at(ms, self.ayanamsa))
            }
        }
    }

    pub fn get_sun(&self, ms: i64) -> f64 {
        match self.mode {
            LongitudeCacheMode::Exact => self.exact(&self.sun, ms, || {
                let tropical = get_tropical_sun_longitude(self.ephemeris, ms);
                normalize360(tropical - ayanamsa_at(ms, self.ayanamsa))
            }),
            LongitudeCacheMode::Interpolated => {
                normalize360(self.sun_block(ms) - ayanamsa_at(ms, self.ayanamsa))
            }
        }
    }

    /// For consumers whose quantity is a Moon−Sun difference, where the ayanamsa cancels.
    pub fn get_tropical_moon(&self, ms: i64) -> f64 {
        match self.mode {
            LongitudeCacheMode::Exact => self.exact(&self.tropical_moon, ms, || {
                get_tropical_moon_longitude(self.ephemeris, ms)
            }),
            LongitudeCacheMode::Interpolated => normalize360(self.moon_block(ms)),
        }
    }

    pub fn get_tropical_sun(&self, ms: i64) -> f64 {
        match self.mode {
            LongitudeCacheMode::Exact => self.exact(&self.tropical_sun, ms, || {
                get_tropical_sun_longitude(self.ephemeris, ms)
            }),
            LongitudeCacheMode::Interpolated => normalize360(self.sun_block(ms)),
        }
    }

    #[allow(dead_code)] // only the tests use it
    pub fn hits(&self) -> usize {
        self.hits.get()
    }

    #[allow(dead_code)] // only the tests use it
    pub fn misses(&self) -> usize {
        self.misses.get()
    }

    #[allow(dead_code)] // only the tests use it
    pub fn size(&self) -> usize {
        [
            &self.moon,
            &self.sun,
            &self.tropical_moon,
            &self.tropical_sun,
        ]
        .iter()
        .map(|kept| kept.borrow().len())
        .sum::<usize>()
            + self.ephemeris.moon_blocks.len()
            + self.ephemeris.sun_blocks.len()
    }

    fn exact(
        &self,
        kept: &RefCell<HashMap<i64, f64>>,
        ms: i64,
        calculate: impl FnOnce() -> f64,
    ) -> f64 {
        let cached = kept.borrow().get(&ms).copied();
        self.count(cached.is_none());
        cached.unwrap_or_else(|| {
            let longitude = calculate();
            kept.borrow_mut().insert(ms, longitude);
            longitude
        })
    }

    fn moon_block(&self, ms: i64) -> f64 {
        self.block(
            &self.ephemeris.moon_blocks,
            ms,
            MOON_BLOCK_MS,
            &MOON_NODES,
            |t| get_tropical_moon_longitude(self.ephemeris, t),
        )
    }

    fn sun_block(&self, ms: i64) -> f64 {
        self.block(
            &self.ephemeris.sun_blocks,
            ms,
            SUN_BLOCK_MS,
            &SUN_NODES,
            |t| get_tropical_sun_longitude(self.ephemeris, t),
        )
    }

    /// The interpolated tropical longitude, not yet brought into one turn.
    fn block(
        &self,
        store: &Store<i64, Arc<ChebyshevLongitude>>,
        ms: i64,
        span_ms: i64,
        nodes: &'static [f64],
        tropical_at: impl Fn(i64) -> f64,
    ) -> f64 {
        let index = ms.div_euclid(span_ms);
        let mut built = false;
        let interpolant = store.get(index, || {
            built = true;
            let t0 = index as f64 * span_ms as f64;
            let t1 = (index + 1) as f64 * span_ms as f64;
            Arc::new(ChebyshevLongitude::new(tropical_at, t0, t1, nodes))
        });
        self.count(built);
        interpolant.at(ms as f64)
    }

    fn count(&self, missed: bool) {
        let counter = if missed { &self.misses } else { &self.hits };
        counter.set(counter.get() + 1);
    }
}

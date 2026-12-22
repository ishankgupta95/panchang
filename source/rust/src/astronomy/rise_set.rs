//! Position is fitted in **rectangular** coordinates, never RA: a fit across the 24 h seam is wrong for
//! days at a time.

use std::sync::Arc;

use super::delta_t::{tt_days_since_j2000, J2000_MS};
use super::ephemeris::Ephemeris;
use super::frame::{mean_obliquity_arcsec, nutation, ARCSEC_TO_RAD, AU_KM};
use super::moon::get_moon_position_for_track;
use super::sun::get_sun_position;
use super::topocentric::{
    EARTH_EQUATORIAL_RADIUS_KM, EARTH_FLATTENING_SQUARED, MOON_RADIUS_KM,
    REFRACTION_NEAR_HORIZON_DEG, SUN_RADIUS_AU,
};
use super::trig::{cos, sin};
use crate::types::GeoLocation;
use crate::utils::math;

const DAY_MS: f64 = 86_400_000.0;
const DEG_TO_RAD: f64 = std::f64::consts::PI / 180.0;
const RAD_TO_DEG: f64 = 180.0 / std::f64::consts::PI;
const MOON_RADIUS_AU: f64 = MOON_RADIUS_KM / AU_KM;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum RiseSetBody {
    Sun,
    Moon,
}

/// `+1` and `-1` in the TypeScript.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Direction {
    Rise,
    Set,
}

/// Do not widen: ELP carries argument families near a 5-day period, and 8 days is a cliff more nodes do
/// not rescue.
const TRACK_BLOCK_DAYS: i64 = 4;
const TRACK_NODES: usize = 11;

/// Narrow events are caught by the slope bound, not by this step.
const SCAN_STEP_DAYS: f64 = 12.0 / (60.0 * 24.0);

/// Bound on |d(altitude)/dt|: Earth's 360°/day plus ~13° for the fastest body.
const MAX_ALTITUDE_SLOPE_DEG_PER_DAY: f64 = 380.0;

const ROOT_TOLERANCE_DAYS: f64 = 1e-8;

struct Node {
    x: f64,
    weight: f64,
    /// Equatorial of date, AU.
    place: [f64; 3],
}

pub(super) struct PositionTrack {
    nodes: [Node; TRACK_NODES],
    mid_ms: f64,
    half_ms: f64,
    radius_au: f64,
}

impl PositionTrack {
    fn new(ephemeris: &Ephemeris, body: RiseSetBody, block_index: i64) -> PositionTrack {
        let start_ms = (block_index * TRACK_BLOCK_DAYS) as f64 * DAY_MS;
        let end_ms = start_ms + TRACK_BLOCK_DAYS as f64 * DAY_MS;
        let mid_ms = (start_ms + end_ms) / 2.0;
        let half_ms = (end_ms - start_ms) / 2.0;

        let nodes = std::array::from_fn(|k| {
            let x = math::cos((std::f64::consts::PI * k as f64) / (TRACK_NODES - 1) as f64);
            let end = if k == 0 || k == TRACK_NODES - 1 {
                0.5
            } else {
                1.0
            };

            let ms = (mid_ms + half_ms * x) as i64;
            let t = tt_days_since_j2000(ms) / 36525.0;
            let eps = (mean_obliquity_arcsec(t) + nutation(ephemeris, t).deps) * ARCSEC_TO_RAD;

            let (lon_deg, lat_deg, dist_au) = match body {
                RiseSetBody::Sun => {
                    let p = get_sun_position(ephemeris, ms);
                    (p.longitude, p.latitude, p.distance)
                }
                RiseSetBody::Moon => {
                    let p = get_moon_position_for_track(ephemeris, ms);
                    (p.longitude, p.latitude, p.distance / AU_KM)
                }
            };
            let lon = lon_deg * DEG_TO_RAD;
            let lat = lat_deg * DEG_TO_RAD;
            let cos_lat = dist_au * math::cos(lat);
            let ex = cos_lat * math::cos(lon);
            let ey = cos_lat * math::sin(lon);
            let ez = dist_au * math::sin(lat);
            Node {
                x,
                weight: if k % 2 == 1 { -end } else { end },
                place: [
                    ex,
                    math::cos(eps) * ey - math::sin(eps) * ez,
                    math::sin(eps) * ey + math::cos(eps) * ez,
                ],
            }
        });
        PositionTrack {
            nodes,
            mid_ms,
            half_ms,
            radius_au: match body {
                RiseSetBody::Sun => SUN_RADIUS_AU,
                RiseSetBody::Moon => MOON_RADIUS_AU,
            },
        }
    }

    fn position(&self, ms: f64) -> [f64; 3] {
        let x = (ms - self.mid_ms) / self.half_ms;
        let mut sum = [0.0; 3];
        let mut den = 0.0;
        for node in &self.nodes {
            let dx = x - node.x;
            if dx == 0.0 {
                return node.place;
            }
            let q = node.weight / dx;
            for (sum, p) in sum.iter_mut().zip(node.place) {
                *sum += q * p;
            }
            den += q;
        }
        sum.map(|n| n / den)
    }
}

/// Per-day, not per-block, so the two days meeting at a midnight agree exactly there.
#[derive(Clone, Copy)]
pub(super) struct DayFrame {
    /// Arcseconds, at the day's two endpoints.
    eqeq0: f64,
    eqeq1: f64,
    /// ΔT in days. Per day, not shared: that makes sidereal time build-order dependent.
    delta_t_days: f64,
    day_start_ms: f64,
}

impl DayFrame {
    fn new(ephemeris: &Ephemeris, day_index: i64) -> DayFrame {
        let day_start_ms = day_index as f64 * DAY_MS;
        let day_end_ms = day_start_ms + DAY_MS;
        let mid_ms = (day_start_ms + day_end_ms) / 2.0;
        DayFrame {
            eqeq0: equation_of_equinoxes(ephemeris, day_start_ms),
            eqeq1: equation_of_equinoxes(ephemeris, day_end_ms),
            delta_t_days: tt_days_since_j2000(mid_ms as i64) - (mid_ms - J2000_MS as f64) / DAY_MS,
            day_start_ms,
        }
    }

    /// Greenwich Apparent Sidereal Time, degrees.
    fn gast(&self, ms: f64) -> f64 {
        let ut_days = (ms - J2000_MS as f64) / DAY_MS;
        let theta = 360.0
            * (((0.7790572732640 + 0.00273781191135448 * ut_days) % 1.0 + (ut_days % 1.0)) % 1.0);
        let frac = (ms - self.day_start_ms) / DAY_MS;
        let eqeq = self.eqeq0 + (self.eqeq1 - self.eqeq0) * frac;
        let t = (ut_days + self.delta_t_days) / 36525.0;
        let precession = 0.014506
            + (4612.156534
                + (1.3915817 + (-0.00000044 + (-0.000029956 + -0.0000000368 * t) * t) * t) * t)
                * t;
        let gast = (theta + (eqeq + precession) / 3600.0) % 360.0;
        if gast < 0.0 {
            gast + 360.0
        } else {
            gast
        }
    }
}

fn equation_of_equinoxes(ephemeris: &Ephemeris, ms: f64) -> f64 {
    let t = tt_days_since_j2000(ms as i64) / 36525.0;
    let nutation = nutation(ephemeris, t);
    nutation.dpsi * math::cos((mean_obliquity_arcsec(t) + nutation.deps) * ARCSEC_TO_RAD)
}

fn track_for(ephemeris: &Ephemeris, body: RiseSetBody, day_index: i64) -> Arc<PositionTrack> {
    let block_index = day_index.div_euclid(TRACK_BLOCK_DAYS);
    ephemeris.tracks.get((body, block_index), || {
        Arc::new(PositionTrack::new(ephemeris, body, block_index))
    })
}

fn frame_for(ephemeris: &Ephemeris, day_index: i64) -> DayFrame {
    ephemeris
        .frames
        .get(day_index, || DayFrame::new(ephemeris, day_index))
}

struct ObserverGeometry {
    sin_phi: f64,
    cos_phi: f64,
    /// Distance from the Earth's axis, and from its equatorial plane, in AU.
    equatorial_au: f64,
    polar_au: f64,
    longitude: f64,
}

impl ObserverGeometry {
    fn new(location: &GeoLocation) -> ObserverGeometry {
        let phi = location.latitude * DEG_TO_RAD;
        let sin_phi = math::sin(phi);
        let cos_phi = math::cos(phi);
        let flattened = EARTH_FLATTENING_SQUARED * sin_phi * sin_phi;
        let c = 1.0 / (cos_phi * cos_phi + flattened).sqrt();
        let s = EARTH_FLATTENING_SQUARED * c;
        let height_km = location.elevation.unwrap_or(0.0) / 1000.0;
        ObserverGeometry {
            sin_phi,
            cos_phi,
            equatorial_au: (EARTH_EQUATORIAL_RADIUS_KM * c + height_km) / AU_KM * cos_phi,
            polar_au: (EARTH_EQUATORIAL_RADIUS_KM * s + height_km) / AU_KM * sin_phi,
            longitude: location.longitude,
        }
    }
}

/// One day at one place, and the events found in it so far.
struct DayScan {
    track: Arc<PositionTrack>,
    frame: DayFrame,
    geometry: ObserverGeometry,
    rise: Vec<f64>,
    set: Vec<f64>,
}

impl DayScan {
    /// The **upper limb** above the refracted horizon. Parallax is not a separate term: it falls out of
    /// subtracting the observer's position.
    fn altitude_excess(&self, ms: f64) -> f64 {
        let geometry = &self.geometry;
        let body = self.track.position(ms);
        let local = (self.frame.gast(ms) + geometry.longitude) * DEG_TO_RAD;
        let cos_local = cos(local);
        let sin_local = sin(local);

        let x = body[0] - geometry.equatorial_au * cos_local;
        let y = body[1] - geometry.equatorial_au * sin_local;
        let z = body[2] - geometry.polar_au;
        let distance = (x * x + y * y + z * z).sqrt();

        let dot = (x * geometry.cos_phi * cos_local
            + y * geometry.cos_phi * sin_local
            + z * geometry.sin_phi)
            / distance;
        let centre = math::asin(dot.clamp(-1.0, 1.0)) * RAD_TO_DEG;
        centre + (self.track.radius_au / distance) * RAD_TO_DEG + REFRACTION_NEAR_HORIZON_DEG
    }

    fn refine(&self, lo_ms: f64, hi_ms: f64, f_lo: f64, direction: Direction) -> f64 {
        let tol_ms = ROOT_TOLERANCE_DAYS * DAY_MS;
        let mut lo = lo_ms;
        let mut hi = hi_ms;
        let mut f_lo = f_lo;
        let below = |v: f64| match direction {
            Direction::Rise => v < 0.0,
            Direction::Set => v >= 0.0,
        };
        while hi - lo > tol_ms {
            let mid = (lo + hi) / 2.0;
            let f_mid = self.altitude_excess(mid);
            if below(f_lo) == below(f_mid) {
                lo = mid;
                f_lo = f_mid;
            } else {
                hi = mid;
            }
        }
        (lo + hi) / 2.0
    }

    /// At high latitude the Moon can rise and set again inside minutes, so a cell is *proved* empty by
    /// the slope bound, never assumed.
    fn scan(&mut self, lo_ms: f64, hi_ms: f64, f_lo: f64, f_hi: f64, depth: i32) {
        if f_lo < 0.0 && f_hi >= 0.0 {
            self.rise
                .push(self.refine(lo_ms, hi_ms, f_lo, Direction::Rise));
            return;
        }
        if f_lo >= 0.0 && f_hi < 0.0 {
            self.set
                .push(self.refine(lo_ms, hi_ms, f_lo, Direction::Set));
            return;
        }
        if depth >= 12 {
            return;
        }

        let span = MAX_ALTITUDE_SLOPE_DEG_PER_DAY * ((hi_ms - lo_ms) / DAY_MS);
        let highest = (f_lo + f_hi + span) / 2.0;
        let lowest = (f_lo + f_hi - span) / 2.0;
        if (f_lo < 0.0 && highest < 0.0) || (f_lo >= 0.0 && lowest >= 0.0) {
            return;
        }

        let mid_ms = (lo_ms + hi_ms) / 2.0;
        let f_mid = self.altitude_excess(mid_ms);
        self.scan(lo_ms, mid_ms, f_lo, f_mid, depth + 1);
        self.scan(mid_ms, hi_ms, f_mid, f_hi, depth + 1);
    }
}

#[derive(Clone)]
pub(super) struct DayEventPair {
    rise: Arc<[f64]>,
    set: Arc<[f64]>,
}

fn scan_day(
    ephemeris: &Ephemeris,
    body: RiseSetBody,
    location: &GeoLocation,
    day_index: i64,
) -> DayEventPair {
    let day_start = day_index as f64 * DAY_MS;
    let day_end = day_start + DAY_MS;
    let mut day = DayScan {
        track: track_for(ephemeris, body, day_index),
        frame: frame_for(ephemeris, day_index),
        geometry: ObserverGeometry::new(location),
        rise: Vec::new(),
        set: Vec::new(),
    };

    let step_ms = SCAN_STEP_DAYS * DAY_MS;
    let mut prev_ms = day_start;
    let mut prev_f = day.altitude_excess(prev_ms);
    let mut ms = day_start + step_ms;
    loop {
        let capped = ms.min(day_end);
        let value = day.altitude_excess(capped);
        day.scan(prev_ms, capped, prev_f, value, 0);
        prev_ms = capped;
        prev_f = value;
        if capped >= day_end {
            break;
        }
        ms += step_ms;
    }

    let inside = |mut list: Vec<f64>| -> Arc<[f64]> {
        list.retain(|&e| e >= day_start && e < day_end);
        list.sort_by(f64::total_cmp);
        list.into()
    };
    DayEventPair {
        rise: inside(day.rise),
        set: inside(day.set),
    }
}

/// A body, a place and a day. Two places are one exactly when the TypeScript writes their numbers alike,
/// so -0 is 0.
#[derive(Clone, Copy, PartialEq, Eq, Hash)]
pub(super) struct RiseSetKey {
    body: RiseSetBody,
    place: [u64; 3],
    day_index: i64,
}

impl RiseSetKey {
    pub fn new(body: RiseSetBody, location: &GeoLocation, day_index: i64) -> RiseSetKey {
        let elevation = location.elevation.unwrap_or(0.0);
        RiseSetKey {
            body,
            place: [location.latitude, location.longitude, elevation].map(|x| (x + 0.0).to_bits()),
            day_index,
        }
    }
}

/// Every rise or set of `body` inside UTC day `day_index`, ascending, in milliseconds with a fraction.
pub fn day_events(
    ephemeris: &Ephemeris,
    body: RiseSetBody,
    direction: Direction,
    location: &GeoLocation,
    day_index: i64,
) -> Arc<[f64]> {
    let key = RiseSetKey::new(body, location, day_index);
    let pair = ephemeris
        .scans
        .get(key, || scan_day(ephemeris, body, location, day_index));
    match direction {
        Direction::Rise => pair.rise,
        Direction::Set => pair.set,
    }
}

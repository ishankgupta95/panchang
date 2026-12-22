use super::delta_t::tt_days_since_j2000;
use super::ephemeris::Ephemeris;
use super::frame::AU_KM;
use super::moon::get_moon_position;
use super::sun::get_sun_position;
use super::topocentric::{
    altitude_degrees, ecliptic_to_equatorial, gast_degrees, observer_vector, refraction_degrees,
    ut_days, EARTH_EQUATORIAL_RADIUS_KM, MOON_RADIUS_KM, SUN_RADIUS_AU,
};
use crate::jsnum::{self, time_clip};
use crate::types::{EclipseSubtype, GeoLocation};
use crate::utils::math;

const RAD_TO_DEG: f64 = 180.0 / std::f64::consts::PI;
const SUN_RADIUS_KM: f64 = SUN_RADIUS_AU * AU_KM;

/// Danjon's enlargement of the Earth's *radius*, as Espenak's canon states it.
const DANJON_ENLARGEMENT: f64 = 1.0 + 1.0 / 85.0 - 1.0 / 594.0;

const CONTACT_TOLERANCE_MS: f64 = 1.0;

/// `atan2(|a×b|, a·b)`: at sub-degree separations `acos` of the dot loses half its digits.
fn separation_degrees(lon1_deg: f64, lat1_deg: f64, lon2_deg: f64, lat2_deg: f64) -> f64 {
    let unit = |lon_deg: f64, lat_deg: f64| {
        let (l, b) = (lon_deg / RAD_TO_DEG, lat_deg / RAD_TO_DEG);
        let c = math::cos(b);
        [c * math::cos(l), c * math::sin(l), math::sin(b)]
    };
    angle_between(unit(lon1_deg, lat1_deg), unit(lon2_deg, lat2_deg))
}

fn angle_between(a: [f64; 3], b: [f64; 3]) -> f64 {
    let cx = a[1] * b[2] - a[2] * b[1];
    let cy = a[2] * b[0] - a[0] * b[2];
    let cz = a[0] * b[1] - a[1] * b[0];
    let dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    math::atan2(math::hypot(cx, cy, cz), dot) * RAD_TO_DEG
}

/// Circular-overlap area: *obscuration*, not magnitude.
pub fn disc_obscuration(separation: f64, disc_radius: f64, cover_radius: f64) -> f64 {
    if disc_radius <= 0.0 || separation >= disc_radius + cover_radius {
        return 0.0;
    }
    if separation <= (disc_radius - cover_radius).abs() {
        return ((cover_radius * cover_radius) / (disc_radius * disc_radius)).min(1.0);
    }
    let (d, r, s) = (separation, disc_radius, cover_radius);
    let a1 = r * r * math::acos(((d * d + r * r - s * s) / (2.0 * d * r)).clamp(-1.0, 1.0));
    let a2 = s * s * math::acos(((d * d + s * s - r * r) / (2.0 * d * s)).clamp(-1.0, 1.0));
    let a3 = 0.5
        * ((-d + r + s) * (d + r - s) * (d - r + s) * (d + r + s))
            .max(0.0)
            .sqrt();
    ((a1 + a2 - a3) / (std::f64::consts::PI * r * r)).min(1.0)
}

/// `f` must be `separation²`: raw separation has a near-kink at a central solar minimum.
fn refine_minimum(f: impl Fn(f64) -> f64, seed_ms: f64, half_widths_ms: [f64; 4]) -> f64 {
    let mut t = seed_ms;
    for h in half_widths_ms {
        let (y1, y2, y3) = (f(t - h), f(t), f(t + h));
        let denominator = y1 - 2.0 * y2 + y3;
        if denominator <= 0.0 {
            if y1 < y2 {
                t = if y1 < y3 { t - h } else { t + h };
            } else if y3 < y2 {
                t += h;
            }
            continue;
        }
        let shift = (h * (y1 - y3)) / (2.0 * denominator);
        t += shift.clamp(-h, h);
    }
    t
}

/// Where a contact is looked for: [`BEFORE`] the peak or [`AFTER`] it, from `seed_ms` away and at most
/// `limit_ms`.
struct Reach {
    direction: f64,
    seed_ms: f64,
    limit_ms: f64,
}

const BEFORE: f64 = -1.0;
const AFTER: f64 = 1.0;

/// Illinois false position: `f` is convex here, where plain false position stalls on a fixed endpoint.
fn solve_crossing(f: impl Fn(f64) -> f64, peak_ms: f64, reach: Reach) -> Option<i64> {
    let f_peak = f(peak_ms);
    if f_peak.is_nan() || f_peak >= 0.0 {
        return None;
    }

    let (mut lo, mut f_lo) = (peak_ms, f_peak);
    let (mut hi, mut f_hi) = (0.0, 0.0);
    let mut span = reach.seed_ms.max(60_000.0);
    let mut bracketed = false;
    for _ in 0..12 {
        if span > reach.limit_ms {
            break;
        }
        hi = peak_ms + reach.direction * span;
        f_hi = f(hi);
        if f_hi >= 0.0 {
            bracketed = true;
            break;
        }
        lo = hi;
        f_lo = f_hi;
        span *= 1.6;
    }
    if !bracketed {
        hi = peak_ms + reach.direction * reach.limit_ms;
        f_hi = f(hi);
        if f_hi < 0.0 {
            return None;
        }
    }

    let mut side = 0;
    for _ in 0..60 {
        let t = (lo * f_hi - hi * f_lo) / (f_hi - f_lo);
        let ft = f(t);
        if (hi - lo).abs() <= CONTACT_TOLERANCE_MS || ft == 0.0 {
            return instant(t);
        }
        if ft < 0.0 {
            lo = t;
            f_lo = ft;
            if side == -1 {
                f_hi /= 2.0;
            }
            side = -1;
        } else {
            hi = t;
            f_hi = ft;
            if side == 1 {
                f_lo /= 2.0;
            }
            side = 1;
        }
    }
    instant((lo + hi) / 2.0)
}

/// `new Date(Math.round(t))`, or `None` past the range of JavaScript's `Date`.
fn instant(t: f64) -> Option<i64> {
    time_clip(jsnum::round(t))
}

/// Degrees, at one instant.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct LunarShadow {
    /// Moon to the antisolar point.
    pub separation: f64,
    pub umbra: f64,
    pub penumbra: f64,
    pub moon_semidiameter: f64,
}

/// Meeus ch. 54: Danjon's enlargement lands on both parallaxes, neither solar term.
pub fn lunar_shadow_at(ephemeris: &Ephemeris, ms: i64) -> LunarShadow {
    let sun = get_sun_position(ephemeris, ms);
    let moon = get_moon_position(ephemeris, ms);
    let sun_km = sun.distance * AU_KM;

    let parallax_moon = math::asin(EARTH_EQUATORIAL_RADIUS_KM / moon.distance) * RAD_TO_DEG;
    let parallax_sun = math::asin(EARTH_EQUATORIAL_RADIUS_KM / sun_km) * RAD_TO_DEG;
    let semidiameter_sun = math::asin(SUN_RADIUS_KM / sun_km) * RAD_TO_DEG;

    let shadow_axis = DANJON_ENLARGEMENT * (parallax_moon + parallax_sun);
    LunarShadow {
        separation: separation_degrees(
            moon.longitude,
            moon.latitude,
            sun.longitude + 180.0,
            -sun.latitude,
        ),
        umbra: shadow_axis - semidiameter_sun,
        penumbra: shadow_axis + semidiameter_sun,
        moon_semidiameter: math::asin(MOON_RADIUS_KM / moon.distance) * RAD_TO_DEG,
    }
}

/// At `new Date(t)`: NaN for an invalid date.
fn shadow_at(ephemeris: &Ephemeris, t: f64) -> LunarShadow {
    match time_clip(t) {
        Some(ms) => lunar_shadow_at(ephemeris, ms),
        None => LunarShadow {
            separation: f64::NAN,
            umbra: f64::NAN,
            penumbra: f64::NAN,
            moon_semidiameter: f64::NAN,
        },
    }
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct LunarEclipse {
    /// Penumbral, partial or total.
    pub kind: EclipseSubtype,
    pub peak: i64,
    pub penumbral_begin: i64,
    pub penumbral_end: i64,
    pub partial_begin: Option<i64>,
    pub partial_end: Option<i64>,
    pub total_begin: Option<i64>,
    pub total_end: Option<i64>,
    /// *Diameter* fractions at greatest eclipse.
    pub penumbral_magnitude: f64,
    pub umbral_magnitude: f64,
    /// Disc *area* inside the umbra, not a magnitude.
    pub umbral_obscuration: f64,
}

/// Moon 0.5490°/hr less the antisolar point's 0.0410°/hr; seeds a bracket only.
const LUNAR_SEPARATION_RATE_DEG_PER_MS: f64 = 0.5080 / 3_600_000.0;

/// A penumbral phase runs under 6 h.
const LUNAR_CONTACT_LIMIT_MS: f64 = 5.0 * 3_600_000.0;

fn chord(least_separation: f64, threshold: f64) -> f64 {
    (threshold * threshold - least_separation * least_separation)
        .max(0.0)
        .sqrt()
}

/// `opposition_ms` must be a full moon; `None` if that opposition carries no eclipse.
pub fn find_lunar_eclipse(ephemeris: &Ephemeris, opposition_ms: i64) -> Option<LunarEclipse> {
    let separation_squared = |t: f64| {
        let s = shadow_at(ephemeris, t).separation;
        s * s
    };
    let peak_ms = refine_minimum(
        separation_squared,
        opposition_ms as f64,
        [3_600_000.0, 600_000.0, 60_000.0, 5_000.0],
    );
    let peak = shadow_at(ephemeris, peak_ms);
    let least = peak.separation;
    let (umbra, penumbra) = (peak.umbra, peak.penumbra);
    let moon_semidiameter = peak.moon_semidiameter;

    let penumbral_magnitude = (penumbra + moon_semidiameter - least) / (2.0 * moon_semidiameter);
    if penumbral_magnitude <= 0.0 {
        return None;
    }
    let umbral_magnitude = (umbra + moon_semidiameter - least) / (2.0 * moon_semidiameter);

    // The radius of the shadow at one instant, less or plus the Moon's.
    type Radius = fn(&LunarShadow) -> f64;
    let contact = |radius: Radius, direction: f64| {
        let gap = |t: f64| {
            let s = shadow_at(ephemeris, t);
            s.separation - radius(&s)
        };
        let reach = Reach {
            direction,
            seed_ms: chord(least, radius(&peak)) / LUNAR_SEPARATION_RATE_DEG_PER_MS,
            limit_ms: LUNAR_CONTACT_LIMIT_MS,
        };
        solve_crossing(gap, peak_ms, reach)
    };
    let penumbral: Radius = |s| s.penumbra + s.moon_semidiameter;
    let umbral: Radius = |s| s.umbra + s.moon_semidiameter;
    let totality: Radius = |s| s.umbra - s.moon_semidiameter;

    let penumbral_begin = contact(penumbral, BEFORE)?;
    let penumbral_end = contact(penumbral, AFTER)?;

    let has_umbra = umbral_magnitude > 0.0;
    let has_totality = umbral_magnitude >= 1.0;
    let when = |has: bool, radius: Radius, direction: f64| {
        if has {
            contact(radius, direction)
        } else {
            None
        }
    };

    Some(LunarEclipse {
        kind: if has_totality {
            EclipseSubtype::Total
        } else if has_umbra {
            EclipseSubtype::Partial
        } else {
            EclipseSubtype::Penumbral
        },
        peak: instant(peak_ms)?,
        penumbral_begin,
        penumbral_end,
        partial_begin: when(has_umbra, umbral, BEFORE),
        partial_end: when(has_umbra, umbral, AFTER),
        total_begin: when(has_totality, totality, BEFORE),
        total_end: when(has_totality, totality, AFTER),
        penumbral_magnitude,
        umbral_magnitude,
        umbral_obscuration: disc_obscuration(least, moon_semidiameter, umbra),
    })
}

/// All angles degrees, topocentric.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SolarView {
    pub separation: f64,
    pub sun_semidiameter: f64,
    pub moon_semidiameter: f64,
    /// Refracted, of the Sun's centre.
    pub sun_altitude: f64,
    /// East of north.
    pub sun_azimuth: f64,
}

/// The Moon's 57′ parallax decides who sees totality.
pub fn solar_view_at(ephemeris: &Ephemeris, ms: i64, location: &GeoLocation) -> SolarView {
    let tt_days = tt_days_since_j2000(ms);
    let t = tt_days / 36525.0;

    let sun = get_sun_position(ephemeris, ms);
    let moon = get_moon_position(ephemeris, ms);
    let sun_vector =
        ecliptic_to_equatorial(ephemeris, sun.longitude, sun.latitude, sun.distance, t);
    let moon_vector = ecliptic_to_equatorial(
        ephemeris,
        moon.longitude,
        moon.latitude,
        moon.distance / AU_KM,
        t,
    );

    let gast = gast_degrees(ephemeris, tt_days, ut_days(ms));
    let (latitude, longitude) = (location.latitude, location.longitude);
    let elevation = location.elevation.unwrap_or(0.0);
    let observer = observer_vector(latitude, longitude, elevation, gast);
    let from_observer = |v: [f64; 3]| std::array::from_fn(|i| v[i] - observer[i]);
    let sun: [f64; 3] = from_observer(sun_vector);
    let moon: [f64; 3] = from_observer(moon_vector);

    let sun_distance = math::hypot(sun[0], sun[1], sun[2]);
    let moon_distance = math::hypot(moon[0], moon[1], moon[2]);

    let geometric_altitude = altitude_degrees(sun, latitude, longitude, gast);
    SolarView {
        separation: angle_between(sun, moon),
        sun_semidiameter: math::asin(SUN_RADIUS_AU / sun_distance) * RAD_TO_DEG,
        moon_semidiameter: math::asin(MOON_RADIUS_KM / (moon_distance * AU_KM)) * RAD_TO_DEG,
        sun_altitude: geometric_altitude + refraction_degrees(geometric_altitude),
        sun_azimuth: azimuth_degrees(sun, latitude, longitude, gast),
    }
}

/// At `new Date(t)`: NaN for an invalid date.
fn view_at(ephemeris: &Ephemeris, t: f64, location: &GeoLocation) -> SolarView {
    match time_clip(t) {
        Some(ms) => solar_view_at(ephemeris, ms, location),
        None => SolarView {
            separation: f64::NAN,
            sun_semidiameter: f64::NAN,
            moon_semidiameter: f64::NAN,
            sun_altitude: f64::NAN,
            sun_azimuth: f64::NAN,
        },
    }
}

fn azimuth_degrees(vec: [f64; 3], latitude_deg: f64, longitude_deg: f64, gast_deg: f64) -> f64 {
    let phi = latitude_deg / RAD_TO_DEG;
    let local = (gast_deg + longitude_deg) / RAD_TO_DEG;
    let (sin_phi, cos_phi) = (math::sin(phi), math::cos(phi));
    let [x, y, z] = vec;
    let (cos_l, sin_l) = (math::cos(local), math::sin(local));
    let east = -x * sin_l + y * cos_l;
    let north = -x * sin_phi * cos_l - y * sin_phi * sin_l + z * cos_phi;
    let azimuth = math::atan2(east, north) * RAD_TO_DEG;
    if azimuth < 0.0 {
        azimuth + 360.0
    } else {
        azimuth
    }
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct LocalSolarEclipse {
    /// Partial, annular or total.
    pub kind: EclipseSubtype,
    pub peak: i64,
    pub partial_begin: i64,
    pub partial_end: i64,
    /// `None` unless total or annular here.
    pub central_begin: Option<i64>,
    pub central_end: Option<i64>,
    /// Disc *area* covered at maximum; `magnitude` is the *diameter* fraction.
    pub obscuration: f64,
    pub magnitude: f64,
    /// Refracted, degrees.
    pub peak_altitude: f64,
    pub begin_altitude: f64,
    pub end_altitude: f64,
    /// East of north.
    pub peak_azimuth: f64,
}

/// What a total or annular phase needs the separation to be under, by which it also is one or the other.
pub(super) fn phase(separation: f64, sun: f64, moon: f64) -> EclipseSubtype {
    if separation < (moon - sun).abs() {
        if moon >= sun {
            EclipseSubtype::Total
        } else {
            EclipseSubtype::Annular
        }
    } else {
        EclipseSubtype::Partial
    }
}

/// A solar contact is never more than ~3 h from local maximum.
const SOLAR_CONTACT_LIMIT_MS: f64 = 3.0 * 3_600_000.0;

/// Parallax moves the observer's own maximum up to about an hour off conjunction.
const SOLAR_SEARCH_HALF_WIDTH_MS: f64 = 3.0 * 3_600_000.0;
const SOLAR_SCAN_STEPS: i32 = 12;

/// `None` if the observer is outside the penumbra throughout: the common case.
pub fn find_local_solar_eclipse(
    ephemeris: &Ephemeris,
    conjunction_ms: i64,
    location: &GeoLocation,
) -> Option<LocalSolarEclipse> {
    let view = |t: f64| view_at(ephemeris, t, location);
    let separation_squared = |t: f64| {
        let s = view(t).separation;
        s * s
    };

    let centre = conjunction_ms as f64;
    let mut best_ms = centre;
    let mut best_value = f64::INFINITY;
    for i in 0..=SOLAR_SCAN_STEPS {
        let ms = centre - SOLAR_SEARCH_HALF_WIDTH_MS
            + (2.0 * SOLAR_SEARCH_HALF_WIDTH_MS * f64::from(i)) / f64::from(SOLAR_SCAN_STEPS);
        let value = separation_squared(ms);
        if value < best_value {
            best_value = value;
            best_ms = ms;
        }
    }
    let step = (2.0 * SOLAR_SEARCH_HALF_WIDTH_MS) / f64::from(SOLAR_SCAN_STEPS);
    let peak_ms = refine_minimum(
        separation_squared,
        best_ms,
        [step, step / 6.0, 60_000.0, 5_000.0],
    );

    let peak = view(peak_ms);
    let least = peak.separation;
    let (sun, moon) = (peak.sun_semidiameter, peak.moon_semidiameter);

    if least >= sun + moon {
        return None;
    }

    let magnitude = (sun + moon - least) / (2.0 * sun);
    let kind = phase(least, sun, moon);

    let probe = 600_000.0;
    let rate = ((view(peak_ms + probe).separation - least).abs() / probe).max(1e-12);

    // The separation at which the discs touch, from outside or inside.
    type Threshold = fn(&SolarView) -> f64;
    let contact = |threshold: Threshold, direction: f64| {
        let gap = |t: f64| {
            let v = view(t);
            v.separation - threshold(&v)
        };
        let reach = Reach {
            direction,
            seed_ms: chord(least, threshold(&peak)) / rate,
            limit_ms: SOLAR_CONTACT_LIMIT_MS,
        };
        solve_crossing(gap, peak_ms, reach)
    };
    let outer: Threshold = |v| v.sun_semidiameter + v.moon_semidiameter;
    let inner: Threshold = |v| (v.moon_semidiameter - v.sun_semidiameter).abs();

    let partial_begin = contact(outer, BEFORE)?;
    let partial_end = contact(outer, AFTER)?;
    let (central_begin, central_end) = match kind {
        EclipseSubtype::Partial => (None, None),
        _ => (contact(inner, BEFORE), contact(inner, AFTER)),
    };

    Some(LocalSolarEclipse {
        kind,
        peak: instant(peak_ms)?,
        partial_begin,
        partial_end,
        central_begin,
        central_end,
        obscuration: disc_obscuration(least, sun, moon),
        magnitude,
        peak_altitude: peak.sun_altitude,
        begin_altitude: solar_view_at(ephemeris, partial_begin, location).sun_altitude,
        end_altitude: solar_view_at(ephemeris, partial_end, location).sun_altitude,
        peak_azimuth: peak.sun_azimuth,
    })
}

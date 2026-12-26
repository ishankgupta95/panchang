use crate::astronomy::cache::{LongitudeCache, LongitudeCacheMode};
use crate::astronomy::eclipse::get_eclipse_during_day;
use crate::astronomy::ephemeris::Ephemeris;
use crate::core::bhadra::is_vishti_karana;
use crate::core::nakshatra::get_nakshatra_index_at_time;
use crate::types::{
    AyanamsaType, DailyKaranaInfo, DailyNakshatraInfo, DailyPanchangResult, DailyTithiInfo,
    DailyYogaInfo, EclipseKind, EclipseSubtype, JsDate, Language, MuhurtaWindowRule, PanchangError,
    TimePeriod,
};
use crate::utils::constants::NAKSHATRA_SPAN;
use crate::utils::search::{find_transition_time, ElementAngle, STANDARD_PRECISION};
use crate::utils::timezone::format_in_zone;

/// Start and end in milliseconds.
type Span = (i64, i64);

const HOUR_MS: i64 = 3_600_000;
const MIN_WINDOW_MS: i64 = 5 * 60_000;
/// The day's tithis and nakshatras are listed as starting this long after the one before ends.
const SEAM_MS: i64 = 1;
const MAGHA: i32 = 9;
const MULA: i32 = 18;
const REVATI: i32 = 26;

/// What the four lists of a day's angas have alike.
pub trait DailyAnga {
    fn index(&self) -> i32;
    fn start_ms(&self) -> Option<i64>;
    /// `None` for a day built without its end times.
    fn span(&self) -> Option<Span>;
}

macro_rules! daily_anga {
    ($($type:ident),*) => {$(
        impl DailyAnga for $type {
            fn index(&self) -> i32 {
                self.index
            }
            fn start_ms(&self) -> Option<i64> {
                self.start_time.map(JsDate::ms)
            }
            fn span(&self) -> Option<Span> {
                Some((self.start_time?.ms(), self.end_time?.ms()))
            }
        }
    )*};
}
daily_anga!(
    DailyTithiInfo,
    DailyNakshatraInfo,
    DailyYogaInfo,
    DailyKaranaInfo
);

/// Sorted, disjoint spans in, sorted, disjoint spans out.
fn overlap(a: &[Span], b: &[Span]) -> Vec<Span> {
    let mut out = Vec::new();
    for &(a_start, a_end) in a {
        for &(b_start, b_end) in b {
            let (start, end) = (a_start.max(b_start), a_end.min(b_end));
            if end > start {
                out.push((start, end));
            }
        }
    }
    out
}

fn without(spans: &[Span], (cut_start, cut_end): Span) -> Vec<Span> {
    let mut out = Vec::new();
    for &(start, end) in spans {
        if end.min(cut_start) > start {
            out.push((start, end.min(cut_start)));
        }
        if end > start.max(cut_end) {
            out.push((start.max(cut_end), end));
        }
    }
    out
}

fn joined(spans: &[Span]) -> Vec<Span> {
    let mut out: Vec<Span> = Vec::new();
    for &(start, end) in spans {
        match out.last_mut() {
            Some(last) if start - last.1 <= SEAM_MS => last.1 = last.1.max(end),
            _ => out.push((start, end)),
        }
    }
    out
}

/// The first quarter of Magha and Mula and the last of Revati, as quarters of the time the Moon spends in the
/// nakshatra.
fn gandanta_spans(
    ephemeris: &Ephemeris,
    p: &DailyPanchangResult,
    ayanamsa: AyanamsaType,
) -> Result<Vec<Span>, PanchangError> {
    let mut out = Vec::new();
    let day_end = p.sun.next_rise.ms();
    for nakshatra in &p.angas.nakshatras {
        let index = nakshatra.index;
        let (MAGHA | MULA | REVATI, Some((start, mut end))) = (index, nakshatra.span()) else {
            continue;
        };
        if end >= day_end {
            let moon = LongitudeCache::new(ephemeris, ayanamsa, LongitudeCacheMode::Exact);
            let get_moon = |ms: i64| moon.get_moon(ms);
            let index_at = |ms: i64| get_nakshatra_index_at_time(ms, &get_moon);
            if index_at(day_end) == index {
                let angle = ElementAngle {
                    angle_at: &get_moon,
                    span_deg: NAKSHATRA_SPAN,
                };
                let until = day_end + 36 * HOUR_MS;
                let (precision, angle) = (STANDARD_PRECISION, Some(&angle));
                end = find_transition_time(day_end, until, index, &index_at, precision, angle)?;
            }
        }
        let quarter = (end - start).div_euclid(4);
        out.push(match index {
            REVATI => (end - quarter, end),
            _ => (start, start + quarter),
        });
    }
    Ok(out)
}

/// The stretches of the Hindu day that `window` allows, in time order; needs a day built with its end times.
pub fn muhurta_windows(
    ephemeris: &Ephemeris,
    p: &DailyPanchangResult,
    window: &MuhurtaWindowRule,
    ayanamsa: AyanamsaType,
) -> Result<Vec<TimePeriod>, PanchangError> {
    let (rise, set, day_end) = (p.sun.rise.ms(), p.sun.set.ms(), p.sun.next_rise.ms());
    fn spans_of<T: DailyAnga>(
        list: &[T],
        (rise, day_end): Span,
        wanted: impl Fn(i32) -> bool,
    ) -> Vec<Span> {
        let wanted = list.iter().filter(|anga| wanted(anga.index()));
        let spans = wanted.filter_map(DailyAnga::span);
        spans
            .map(|(start, end)| (rise.max(start), day_end.min(end)))
            .collect()
    }
    let (day, angas) = ((rise, day_end), &p.angas);

    let close = match window.daylight_share {
        // The clamp keeps the sum inside an i64.
        Some(share) => {
            day_end.min(rise + ((set - rise) as f64 * share).floor().clamp(-1e17, 1e17) as i64)
        }
        None => day_end,
    };
    let mut spans = vec![(rise, close)];
    if let Some(nakshatras) = &window.nakshatras {
        let allowed = spans_of(&angas.nakshatras, day, |i| nakshatras.contains(&i));
        spans = overlap(&spans, &allowed);
    }
    if let Some(tithis) = &window.tithis {
        let allowed = spans_of(&angas.tithis, day, |i| tithis.contains(&i));
        spans = overlap(&spans, &allowed);
    }

    let mut cuts = spans_of(&angas.yogas, day, |i| window.exclude_yogas.contains(&i));
    if window.exclude_vishti {
        cuts.extend(spans_of(&angas.karanas, day, is_vishti_karana));
    }
    if window.exclude_fixed_karanas {
        cuts.extend(spans_of(&angas.karanas, day, |i| i == 0 || i > 56));
    }
    if window.exclude_gandanta {
        cuts.extend(gandanta_spans(ephemeris, p, ayanamsa)?);
    }
    let listed = p.eclipse.as_ref();
    let mut eclipse = listed.map(|e| (e.kind, e.subtype, (e.start.ms(), e.end.ms())));
    if eclipse.is_none() && angas.tithis.iter().any(|tithi| tithi.index() == 14) {
        // One that peaks after the Moon has set is the next day's eclipse, though the Moon sets in it.
        let until = day_end + 6 * HOUR_MS;
        let next =
            get_eclipse_during_day(ephemeris, day_end, until, &p.location, Language::En, None)?;
        eclipse = next.map(|e| (e.kind, e.subtype, (e.start.ms(), e.end.ms())));
    }
    if let Some((kind, subtype, whole)) = eclipse {
        if subtype != EclipseSubtype::Penumbral {
            // The Sun is up by day and the full Moon by night: the rest of the eclipse is not seen here.
            let up = match kind {
                EclipseKind::Solar => (rise, set),
                EclipseKind::Lunar => (set, day_end),
            };
            cuts.extend(overlap(&[whole], &[up]));
        }
    }
    for cut in cuts {
        spans = without(&spans, cut);
    }

    // A double, so that a NaN allows nothing.
    let latest_start = match window.latest_start_hours {
        Some(hours) => rise as f64 + (hours * HOUR_MS as f64).floor(),
        None => day_end as f64,
    };
    let local = |ms: i64| format_in_zone(ms, p.timezone.offset_minutes);
    joined(&spans)
        .into_iter()
        .filter(|&(start, end)| end - start >= MIN_WINDOW_MS && start as f64 <= latest_start)
        .map(|(start, end)| {
            Ok(TimePeriod {
                start: JsDate::from_ms(start),
                end: JsDate::from_ms(end),
                start_local: local(start)?,
                end_local: local(end)?,
            })
        })
        .collect()
}

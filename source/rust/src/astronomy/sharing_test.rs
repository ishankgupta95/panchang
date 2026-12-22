//! What a session has answered before, and to which thread, does not change an answer.

use super::cache::{LongitudeCache, LongitudeCacheMode};
use super::eclipse::{get_upcoming_lunar_eclipse, get_upcoming_solar_eclipse};
use super::ephemeris::Ephemeris;
use super::lunation::search_moon_phase;
use super::moon::get_moon_position;
use super::moonrise::{get_moonrise, get_moonset};
use super::planet::{get_planet_position, PlanetBody};
use super::sun::get_sun_position;
use super::sunrise::{compute_sunrise, compute_sunset};
use super::topocentric::greenwich_apparent_sidereal_degrees;
use crate::testing::for_each_in_parallel;
use crate::types::{AyanamsaType, GeoLocation, Language};

const HOUR: i64 = 3_600_000;
const DAY: i64 = 24 * HOUR;
const KINDS: usize = 6;
const QUESTIONS: usize = KINDS * 90;

const PLACES: [(f64, f64, Option<f64>); 6] = [
    (18.5204, 73.8567, Some(560.0)),
    (18.5204, 73.8567, None),
    (0.0, -0.0, None),
    (51.5074, -0.1278, None),
    (-33.8688, 151.2093, None),
    (78.2232, 15.6267, None),
];

/// The bits of the answer to one question. Every second one asks for an instant a millisecond after
/// the one before it of its kind.
fn answer(e: &Ephemeris, question: usize) -> Vec<u64> {
    let (kind, n) = (question % KINDS, question / KINDS);
    let ms = 1_735_689_600_000 + (n / 2) as i64 * (9 * DAY + 5 * HOUR) + (n % 2) as i64;
    let (latitude, longitude, elevation) = PLACES[n / 2 % PLACES.len()];
    let place = GeoLocation {
        latitude,
        longitude,
        elevation,
    };
    let whole = |ms: Option<i64>| ms.map_or(u64::MAX, |ms| ms as u64);
    match kind {
        0 => [
            PlanetBody::Mercury,
            PlanetBody::Venus,
            PlanetBody::Mars,
            PlanetBody::Jupiter,
            PlanetBody::Saturn,
        ]
        .into_iter()
        .map(|body| get_planet_position(e, body, ms))
        .flat_map(|p| [p.longitude, p.latitude, p.distance].map(f64::to_bits))
        .collect(),
        1 => {
            let (sun, moon) = (get_sun_position(e, ms), get_moon_position(e, ms));
            let sidereal = greenwich_apparent_sidereal_degrees(e, ms);
            [sun.longitude, sun.distance, moon.longitude, moon.latitude]
                .into_iter()
                .chain([moon.distance, sidereal])
                .map(f64::to_bits)
                .collect()
        }
        2 => {
            let mode = LongitudeCacheMode::Interpolated;
            let longitudes = LongitudeCache::new(e, AyanamsaType::Lahiri, mode);
            [longitudes.get_moon(ms), longitudes.get_sun(ms)]
                .map(f64::to_bits)
                .to_vec()
        }
        3 => vec![
            whole(compute_sunrise(e, ms, &place, 2.0).ok()),
            whole(compute_sunset(e, ms, &place, 2.0).ok()),
            whole(get_moonrise(e, ms, &place, 2.0).unwrap()),
            whole(get_moonset(e, ms, &place, 2.0).unwrap()),
        ],
        4 => [0.0, 90.0, 180.0, 270.0]
            .map(|target| whole(search_moon_phase(e, target, ms, 40.0)))
            .to_vec(),
        _ => {
            // Far apart, so that there are more syzygies than a session keeps.
            let from = ms + n as i64 * 160 * DAY;
            let lunar = get_upcoming_lunar_eclipse(e, from, &place, 200.0, Language::En).unwrap();
            let solar = get_upcoming_solar_eclipse(e, from, &place, 400.0, Language::En).unwrap();
            [lunar, solar]
                .iter()
                .flat_map(|found| match found {
                    None => vec![u64::MAX],
                    Some(info) => vec![
                        info.start.ms() as u64,
                        info.peak.ms() as u64,
                        info.magnitude.to_bits(),
                        info.obscuration.to_bits(),
                    ],
                })
                .collect()
        }
    }
}

fn sizes(e: &Ephemeris) -> [(&'static str, usize, usize); 11] {
    [
        ("moon_blocks", e.moon_blocks.len(), e.moon_blocks.limit),
        ("sun_blocks", e.sun_blocks.len(), e.sun_blocks.limit),
        ("planets", e.planets.len(), e.planets.limit),
        ("tracks", e.tracks.len(), e.tracks.limit),
        ("frames", e.frames.len(), e.frames.limit),
        ("scans", e.scans.len(), e.scans.limit),
        ("events", e.events.len(), e.events.limit),
        ("phases", e.phases.len(), e.phases.limit),
        ("latitudes", e.latitudes.len(), e.latitudes.limit),
        ("lunar", e.lunar.len(), e.lunar.limit),
        ("local_solar", e.local_solar.len(), e.local_solar.limit),
    ]
}

/// What a session that has answered nothing says to each question.
fn answers_of_new_sessions() -> Vec<Vec<u64>> {
    let answers = std::sync::Mutex::new(vec![Vec::new(); QUESTIONS]);
    let questions: Vec<usize> = (0..QUESTIONS).collect();
    for_each_in_parallel(&questions, |&question| {
        let got = answer(&Ephemeris::new(), question);
        answers.lock().unwrap()[question] = got;
    });
    answers.into_inner().unwrap()
}

fn is_within_limits(e: &Ephemeris) {
    for (name, length, limit) in sizes(e) {
        assert!(0 < length && length <= limit, "{name}: {length} of {limit}");
    }
}

#[test]
fn what_a_session_answered_before_changes_nothing() {
    let want = answers_of_new_sessions();
    for most in [usize::MAX, 3] {
        let e = Ephemeris::keeping_at_most(most);
        let twice_and_back = (0..QUESTIONS)
            .chain(0..QUESTIONS)
            .chain((0..QUESTIONS).rev());
        for question in twice_and_back {
            assert_eq!(answer(&e, question), want[question], "{question}");
        }
        is_within_limits(&e);
    }
}

#[test]
fn threads_can_share_a_session() {
    let want = answers_of_new_sessions();
    for most in [usize::MAX, 3] {
        let e = Ephemeris::keeping_at_most(most);
        std::thread::scope(|scope| {
            for thread in 0..16 {
                let (e, want) = (&e, &want);
                scope.spawn(move || {
                    for i in 0..QUESTIONS {
                        // Threads in pairs, which ask the same at the same time.
                        let question = (i + thread / 2 * 67) % QUESTIONS;
                        assert_eq!(answer(e, question), want[question], "{question}");
                    }
                });
            }
        });
        is_within_limits(&e);
    }
}

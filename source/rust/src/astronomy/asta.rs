use super::delta_t::tt_days_since_j2000;
use super::ephemeris::Ephemeris;
use super::planet::{get_planet_position, PlanetBody};
use super::sun::get_sun_position;
use super::topocentric::{
    altitude_degrees, ecliptic_to_equatorial, gast_degrees, observer_vector, ut_days,
};
use crate::types::GeoLocation;

/// The two whose asta ("setting", combustion) bars weddings and other samskaras.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum AstaBody {
    Venus,
    Jupiter,
}

impl AstaBody {
    fn planet(self) -> PlanetBody {
        match self {
            AstaBody::Venus => PlanetBody::Venus,
            AstaBody::Jupiter => PlanetBody::Jupiter,
        }
    }
}

const DAY_MS: i64 = 86_400_000;
/// At one astronomical unit.
const SUN_RADIUS_DEG: f64 = 0.26656;

/// Days the almanacs add on each side: Vriddhatva (old age) before the asta, Shishutva (childhood) after it.
const DAYS_EACH_SIDE: i64 = 3;

/// True altitude of a longitude, latitude and distance: no refraction. `parallax` is for the planet; the arcs
/// below take the Sun's centre as seen from the Earth's.
fn true_altitude(
    ephemeris: &Ephemeris,
    [longitude, latitude, distance]: [f64; 3],
    ms: i64,
    location: &GeoLocation,
    parallax: bool,
) -> f64 {
    let tt_days = tt_days_since_j2000(ms);
    let gast = gast_degrees(ephemeris, tt_days, ut_days(ms));
    let t = tt_days / 36525.0;
    let mut body = ecliptic_to_equatorial(ephemeris, longitude, latitude, distance, t);
    if parallax {
        let observer = observer_vector(location.latitude, location.longitude, 0.0, gast);
        for (axis, from) in body.iter_mut().zip(observer) {
            *axis -= from;
        }
    }
    altitude_degrees(body, location.latitude, location.longitude, gast)
}

/// How far the Sun's lower edge must be below the horizon for the planet to be seen on it, degrees: Schoch's
/// arcus visionis. Venus needs less in the evening before its inferior conjunction, when it is near and bright.
fn arc_of_vision(body: AstaBody, evening: bool, distance_au: f64) -> f64 {
    match (body, evening) {
        (AstaBody::Jupiter, true) => 7.4,
        (AstaBody::Jupiter, false) => 9.3,
        (AstaBody::Venus, true) if distance_au < 1.0 => 5.2,
        (AstaBody::Venus, _) => 6.0,
    }
}

/// The planet's true altitude when the Sun reaches its arc of vision. Where the Sun never gets so low, its
/// lowest point within the search is used.
fn altitude_in_twilight(
    ephemeris: &Ephemeris,
    body: AstaBody,
    evening: bool,
    distance_au: f64,
    rise_or_set_ms: i64,
    location: &GeoLocation,
) -> f64 {
    let sun = get_sun_position(ephemeris, rise_or_set_ms);
    let sun_altitude = SUN_RADIUS_DEG / sun.distance - arc_of_vision(body, evening, distance_au);
    let (mut light, mut dark) = match evening {
        true => (rise_or_set_ms - 3_600_000, rise_or_set_ms + 9_000_000),
        false => (rise_or_set_ms + 3_600_000, rise_or_set_ms - 9_000_000),
    };
    for _ in 0..16 {
        let mid = (light + dark).div_euclid(2);
        let sun = get_sun_position(ephemeris, mid);
        let sun = [sun.longitude, sun.latitude, sun.distance];
        if true_altitude(ephemeris, sun, mid, location, false) > sun_altitude {
            light = mid;
        } else {
            dark = mid;
        }
    }
    let planet = get_planet_position(ephemeris, body.planet(), dark);
    let planet = [planet.longitude, planet.latitude, planet.distance];
    true_altitude(ephemeris, planet, dark, location, true)
}

/// The best altitude the Hindu day gives: at dusk when the planet is east of the Sun, else at the dawn that
/// ends the day. Seen when not negative; 90 when it is too far from the Sun to ask. Near its inferior
/// conjunction Venus can stand far enough north of the Sun to be seen on the other side, so both are asked.
fn best_altitude(
    ephemeris: &Ephemeris,
    body: AstaBody,
    sunset_ms: i64,
    sunrise_ms: i64,
    location: &GeoLocation,
) -> f64 {
    let planet = get_planet_position(ephemeris, body.planet(), sunset_ms);
    let sun = get_sun_position(ephemeris, sunset_ms);
    let elongation = ((planet.longitude - sun.longitude + 540.0) % 360.0) - 180.0;
    if elongation.abs() > 40.0 {
        return 90.0;
    }

    let altitude_at = |evening: bool| {
        let at = if evening { sunset_ms } else { sunrise_ms };
        altitude_in_twilight(ephemeris, body, evening, planet.distance, at, location)
    };
    let evening = elongation > 0.0;
    let altitude = altitude_at(evening);
    if altitude >= 0.0 || body != AstaBody::Venus || planet.distance > 1.0 {
        return altitude;
    }
    altitude.max(altitude_at(!evening))
}

/// Whether the planet's asta, or the three days on either side of it, touches the Hindu day from this sunset's
/// sunrise to the next one. The asta runs from the planet's last sight before conjunction to its first after,
/// so it touches the day when the planet is unseen on it or on a neighbour; hence a reach of one day more.
pub fn is_asta_day(
    ephemeris: &Ephemeris,
    body: AstaBody,
    sunset_ms: i64,
    next_sunrise_ms: i64,
    location: &GeoLocation,
) -> bool {
    let altitude = |day: i64| {
        let (sunset, sunrise) = (sunset_ms + day * DAY_MS, next_sunrise_ms + day * DAY_MS);
        best_altitude(ephemeris, body, sunset, sunrise, location)
    };
    let today = altitude(0);
    if today < 0.0 {
        return true;
    }
    // No planet comes this much closer to the horizon in the days that count.
    if today > 15.0 {
        return false;
    }
    (1..=DAYS_EACH_SIDE + 1).any(|day| altitude(-day) < 0.0 || altitude(day) < 0.0)
}

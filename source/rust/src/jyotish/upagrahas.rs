use super::charts::house_from;
use super::lagna::{compute_lagna, find_sunrise_before};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use crate::i18n::resolver::resolve_masa_name;
use crate::jsnum;
use crate::types::{
    AyanamsaType, BirthChartOptions, GeoLocation, Language, PanchangError, UpagrahaPosition,
    Upagrahas,
};
use crate::utils::angle::normalize360;
use crate::utils::constants::GULIKA_SLOTS;
use crate::utils::validation::{validate_date, validate_location, Years};

pub(super) const DAY_GULIKA_SLOT: [i32; 7] = GULIKA_SLOTS;

/// Phaladeepika Ch. 5: the first night segment is ruled by the planet 5 weekdays from the birth-day lord;
/// these are the slots where Saturn then falls.
pub(super) const NIGHT_GULIKA_SLOT: [i32; 7] = [2, 1, 0, 6, 5, 4, 3];

/// Classical Tajik / BPHS offsets.
pub(super) const DHUMA_OFFSET_DEG: f64 = 133.0 + 20.0 / 60.0;
pub(super) const UPAKETU_OFFSET_DEG: f64 = 16.0 + 40.0 / 60.0;

/// The seven Upagrahas: Gulika is the ascendant at the *start* of Saturn's one-eighth day
/// or night segment, Mandi at its *midpoint*, the other five fixed offsets from the sidereal Sun.
///
/// Houses are whole-sign from the natal lagna whatever `options.house_system` says. `NO_SUNRISE` or
/// `NO_SUNSET` where the Sun does not rise or set.
pub fn compute_upagrahas(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<Upagrahas, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;

    let ayanamsa_type = options.ayanamsa.unwrap_or(AyanamsaType::Lahiri);
    let lang = options.language;
    let lagna_at = |ms: i64| compute_lagna(ephemeris, ms, location, ayanamsa_type, lang);

    let natal_lagna_rashi = lagna_at(birth_date)?.rashi.index;

    let sun_lon = get_sidereal_sun_longitude(ephemeris, birth_date, ayanamsa_type)?;

    let gulika_times = locate_gulika_segment(ephemeris, birth_date, location)?;
    let gulika_lon = lagna_at(gulika_times.start)?.sidereal_longitude;
    let mandi_lon = lagna_at(gulika_times.midpoint)?.sidereal_longitude;

    let dhuma = normalize360(sun_lon + DHUMA_OFFSET_DEG);
    let vyatipata = normalize360(360.0 - dhuma);
    let parivesha = normalize360(vyatipata + 180.0);
    let indrachapa = normalize360(360.0 - parivesha);
    let upaketu = normalize360(indrachapa + UPAKETU_OFFSET_DEG);

    let position = |longitude: f64| make_upagraha_pos(longitude, natal_lagna_rashi, lang);
    Ok(Upagrahas {
        gulika: position(gulika_lon),
        mandi: position(mandi_lon),
        dhuma: position(dhuma),
        vyatipata: position(vyatipata),
        parivesha: position(parivesha),
        indrachapa: position(indrachapa),
        upaketu: position(upaketu),
    })
}

fn make_upagraha_pos(longitude: f64, natal_lagna_rashi: i32, lang: Language) -> UpagrahaPosition {
    let lon = normalize360(longitude);
    let rashi = (lon / 30.0).floor() as i32;
    UpagrahaPosition {
        longitude: lon,
        rashi,
        rashi_name: resolve_masa_name(rashi, lang),
        house: house_from(natal_lagna_rashi, rashi),
    }
}

pub(super) struct GulikaSegment {
    pub start: i64,
    pub midpoint: i64,
}

pub(super) fn locate_gulika_segment(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
) -> Result<GulikaSegment, PanchangError> {
    let sunrise = find_sunrise_before(ephemeris, birth_date, location)?;
    let sunset = compute_sunset(ephemeris, sunrise, location, DEFAULT_LIMIT_DAYS)?;
    let local_solar = sunrise as f64 + (location.longitude / 15.0) * 3_600_000.0;
    let vara_index = jsnum::utc_fields(local_solar as i64).day as usize;

    let (from, to, slot) = if birth_date < sunset {
        (sunrise, sunset, DAY_GULIKA_SLOT[vara_index])
    } else {
        let look_ahead = sunset + 60_000;
        let next_sunrise = compute_sunrise(ephemeris, look_ahead, location, DEFAULT_LIMIT_DAYS)?;
        (sunset, next_sunrise, NIGHT_GULIKA_SLOT[vara_index])
    };

    // Each instant is cut to a whole millisecond before the next is taken from it, as a `Date` does.
    let seg_len = (to - from) as f64 / 8.0;
    let start = (from as f64 + f64::from(slot) * seg_len) as i64;
    let end = (start as f64 + seg_len) as i64;
    let midpoint = ((start + end) as f64 / 2.0) as i64;
    Ok(GulikaSegment { start, midpoint })
}

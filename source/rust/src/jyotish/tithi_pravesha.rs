use super::charts::compute_rashi_chart;
use super::varshaphala::{find_solar_return, instant};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon::get_sidereal_moon_longitude;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::jsnum;
use crate::types::{
    AyanamsaType, BirthChartOptions, GeoLocation, JsDate, PanchangError, PanchangErrorCode,
    TithiPraveshaChart,
};
use crate::utils::angle::normalize360;
use crate::utils::validation::{validate_date, validate_location, Years};

const DAY_MS: f64 = 86_400_000.0;

const MOON_SUN_DIFF_DEG_PER_DAY: f64 = 360.0 / 29.5306;

/// Tithi-Pravesha chart for the native's `year_age`-th annual cycle, 1-indexed: 1 is the first
/// tithi-pravesha. `INVALID_DATE` for one after 2100.
pub fn compute_tithi_pravesha(
    ephemeris: &Ephemeris,
    natal_birth: i64,
    year_age: i32,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<TithiPraveshaChart, PanchangError> {
    validate_date(natal_birth, Years::Supported)?;
    validate_location(location)?;
    if year_age < 1 {
        return Err(PanchangError::new(
            format!(
                "Tithi-Pravesha yearAge must be a positive integer (1 = first cycle); got {year_age}"
            ),
            PanchangErrorCode::InvalidInput,
        ));
    }

    let ayanamsa_type = options.ayanamsa.unwrap_or(AyanamsaType::Lahiri);

    let natal_sun = get_sidereal_sun_longitude(ephemeris, natal_birth, ayanamsa_type)?;
    let natal_moon = get_sidereal_moon_longitude(ephemeris, natal_birth, ayanamsa_type)?;
    let search = Search {
        ephemeris,
        target_delta: normalize360(natal_moon - natal_sun),
        ayanamsa_type,
    };
    let natal_tithi = compute_natal_tithi_index(natal_sun, natal_moon);
    let natal_sun_rashi = rashi_of(natal_sun);

    let solar_return =
        find_solar_return(ephemeris, natal_birth, year_age, natal_sun, ayanamsa_type)?;

    let pravesh_instant = search.in_natal_sign(solar_return, natal_sun_rashi)?;

    let chart = compute_rashi_chart(ephemeris, pravesh_instant, location, options)?;

    let pravesh_sun = get_sidereal_sun_longitude(ephemeris, pravesh_instant, ayanamsa_type)?;
    let pravesh_moon = get_sidereal_moon_longitude(ephemeris, pravesh_instant, ayanamsa_type)?;
    let pravesh_tithi = compute_natal_tithi_index(pravesh_sun, pravesh_moon);

    Ok(TithiPraveshaChart {
        pravesh_instant: JsDate::from_ms(pravesh_instant),
        natal_tithi,
        pravesh_tithi,
        varsha_lagna: chart.lagna,
        planets: chart.planets,
        bhava: chart.bhava,
    })
}

pub(super) fn compute_natal_tithi_index(sun_lon: f64, moon_lon: f64) -> i32 {
    let diff = normalize360(moon_lon - sun_lon);
    ((diff / 12.0).floor() as i32).min(29)
}

fn rashi_of(longitude: f64) -> i32 {
    (longitude / 30.0).floor() as i32
}

const SYNODIC_MONTH_MS: f64 = 29.530589 * DAY_MS;

/// For the instants with the Moon `target_delta` degrees ahead of the Sun.
struct Search<'a> {
    ephemeris: &'a Ephemeris,
    target_delta: f64,
    ayanamsa_type: AyanamsaType,
}

impl Search<'_> {
    /// The match with the Sun in the natal sign, trying first t1, the one Newton reaches
    /// from the solar return; when neither qualifies, the one nearer the solar return.
    fn in_natal_sign(&self, solar_return: i64, natal_sun_rashi: i32) -> Result<i64, PanchangError> {
        let in_natal_sign = |ms: i64| {
            let sun = get_sidereal_sun_longitude(self.ephemeris, ms, self.ayanamsa_type)?;
            Ok(rashi_of(sun) == natal_sun_rashi)
        };

        let t1 = self.near(solar_return)?;
        if in_natal_sign(t1)? {
            return Ok(t1);
        }

        let dir = if t1 < solar_return { 1.0 } else { -1.0 };
        let t2 = self.near(instant(t1 as f64 + dir * SYNODIC_MONTH_MS)?)?;
        if in_natal_sign(t2)? {
            return Ok(t2);
        }

        let d_t1 = (t1 - solar_return).abs();
        let d_t2 = (t2 - solar_return).abs();
        Ok(if d_t1 <= d_t2 { t1 } else { t2 })
    }

    /// Newton on the wrapped Moon-Sun phase deviation; exactly one zero per synodic
    /// period around `center`.
    fn near(&self, center: i64) -> Result<i64, PanchangError> {
        let mut t = center as f64;
        const TOL_DEG: f64 = 0.0001;

        for _ in 0..25 {
            let t0 = instant(t)?;
            let moon = get_sidereal_moon_longitude(self.ephemeris, t0, self.ayanamsa_type)?;
            let sun = get_sidereal_sun_longitude(self.ephemeris, t0, self.ayanamsa_type)?;
            let d = normalize360(moon - sun);
            let phase_delta = (self.target_delta - d + 540.0) % 360.0 - 180.0;

            if phase_delta.abs() < TOL_DEG {
                break;
            }
            t += (phase_delta / MOON_SUN_DIFF_DEG_PER_DAY) * DAY_MS;
        }

        instant(jsnum::round(t))
    }
}

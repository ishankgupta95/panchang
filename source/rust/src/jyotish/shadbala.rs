use super::charts::{house_from, rashi_chart_from_basis};
use super::dignity::compute_dignity;
use super::divisionals::varga_rashi;
use super::doshas::rashi_lord_name;
use super::lagna::find_sunrise_before;
use super::natal_basis::{compute_natal_basis, NatalBasis};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use crate::types::{
    BhavaBalaPerHouse, BhavaBalaResult, BirthChart, BirthChartOptions, Dignity, Divisional,
    GeoLocation, GrahaName, PanchangError, PlanetPlacement, PlanetShadbala, ShadbalaResult,
};
use crate::utils::angle::normalize360;

/// Shadbala: six-fold strength of the seven visible grahas, in Virupas (60 V = 1 Rupa), per BPHS Ch. 27.
/// `NO_SUNRISE` or `NO_SUNSET` where the Sun does not rise or set.
pub fn compute_shadbala(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<ShadbalaResult, PanchangError> {
    let basis = compute_natal_basis(ephemeris, birth_date, location, options)?;
    let chart = rashi_chart_from_basis(ephemeris, &basis, options)?;
    shadbala_for_chart(ephemeris, &chart, &basis)
}

/// The seven visible grahas are the first of [`GrahaName`], and the tables below are in that order.
fn visible() -> &'static [GrahaName] {
    &GrahaName::ALL[..7]
}

fn is_node(graha: GrahaName) -> bool {
    matches!(graha, GrahaName::Rahu | GrahaName::Ketu)
}

/// `chart` is the rashi chart of `basis`.
pub(super) fn shadbala_for_chart(
    ephemeris: &Ephemeris,
    chart: &BirthChart,
    basis: &NatalBasis,
) -> Result<ShadbalaResult, PanchangError> {
    let (birth_date, location) = (basis.birth_date, &basis.location);
    let sunrise = find_sunrise_before(ephemeris, birth_date, location)?;
    let sunset = compute_sunset(ephemeris, sunrise, location, DEFAULT_LIMIT_DAYS)?;
    // Keeps NO_SUNRISE for a night that does not end.
    compute_sunrise(ephemeris, sunset, location, DEFAULT_LIMIT_DAYS)?;

    let sun_lon = chart.by_planet[&GrahaName::Sun].longitude;
    let moon_lon = chart.by_planet[&GrahaName::Moon].longitude;

    let strengths = |&g: &GrahaName| {
        let placement = &chart.by_planet[&g];
        let sthana = sthana_bala(g, placement)?;
        let dig = dig_bala(g, placement.longitude, chart.lagna.sidereal_longitude);
        let kala =
            nathonatha_bala(g, birth_date, sunrise, sunset) + paksha_bala(g, sun_lon, moon_lon);
        let chesta = chesta_bala(g, placement, sun_lon);
        let naisargika = NAISARGIKA[g as usize];
        let drik = drik_bala(g, chart);
        let total = sthana + dig + kala + chesta + naisargika + drik.max(0.0);
        let shadbala = PlanetShadbala {
            sthana,
            dig,
            kala,
            chesta,
            naisargika,
            drik,
            total,
        };
        Ok((g, shadbala))
    };
    visible().iter().map(strengths).collect()
}

/// Exact exaltation longitudes (deg from 0° Aries) per BPHS Ch. 3.
const UCHCHA_DEG: [f64; 7] = [10.0, 33.0, 298.0, 165.0, 95.0, 357.0, 200.0];

fn sthana_bala(graha: GrahaName, placement: &PlanetPlacement) -> Result<f64, PanchangError> {
    let uchcha = uchcha_bala(graha, placement.longitude);
    let saptavargaja = saptavargaja_bala(graha, placement)?;
    let d9_rashi = varga_rashi(Divisional::D9, placement.longitude);
    let ojha_yugma = ojha_yugma_bala(graha, placement.rashi.index, d9_rashi);
    let drekkana = drekkana_bala(graha, placement.degree_in_rashi);
    Ok(uchcha + saptavargaja + ojha_yugma + drekkana)
}

/// 60 V at a longitude, falling to 0 opposite it.
fn nearness(lon: f64, to: f64) -> f64 {
    let arc = ((lon - to + 540.0) % 360.0 - 180.0).abs();
    ((180.0 - arc) / 180.0) * 60.0
}

fn uchcha_bala(graha: GrahaName, sidereal_lon: f64) -> f64 {
    nearness(sidereal_lon, UCHCHA_DEG[graha as usize])
}

/// Dignity → Virupas, BPHS Ch. 27 v17; `compute_dignity` collapses great-friend and great-enemy into
/// friend and enemy, so those take the lower bound.
fn sapt_virupas(dignity: Dignity) -> f64 {
    match dignity {
        Dignity::Exalted | Dignity::Moolatrikona => 45.0,
        Dignity::Own => 30.0,
        Dignity::Friend => 15.0,
        Dignity::Neutral => 7.5,
        Dignity::Enemy => 3.75,
        Dignity::Debilitated => 1.875,
    }
}

/// The vargas besides D1.
const SAPT_VARGAS: [Divisional; 6] = [
    Divisional::D2,
    Divisional::D3,
    Divisional::D7,
    Divisional::D9,
    Divisional::D12,
    Divisional::D30,
];

fn saptavargaja_bala(graha: GrahaName, placement: &PlanetPlacement) -> Result<f64, PanchangError> {
    let mut total = sapt_virupas(compute_dignity(graha, placement.rashi.index)?);
    for varga in SAPT_VARGAS {
        let rashi = varga_rashi(varga, placement.longitude);
        total += sapt_virupas(compute_dignity(graha, rashi)?);
    }
    Ok(total)
}

/// NOT the Drekkana gender triple: only Moon and Venus gain in even signs (BPHS Ch. 27 v18-19).
pub(super) fn ojha_yugma_bala(graha: GrahaName, d1_rashi: i32, d9_rashi: i32) -> f64 {
    let gains_in_odd = !matches!(graha, GrahaName::Moon | GrahaName::Venus);
    let mut total = 0.0;
    for rashi in [d1_rashi, d9_rashi] {
        let is_odd = rashi % 2 == 0; // Aries (0) is the 1st sign
        if is_odd == gains_in_odd {
            total += 15.0;
        }
    }
    total
}

/// BPHS Ch. 27 v20: Male → 1st decanate, Eunuch → 2nd, Female → 3rd.
fn drekkana_bala(graha: GrahaName, degree_in_rashi: f64) -> f64 {
    let group = match graha {
        GrahaName::Mercury | GrahaName::Saturn => 1.0,
        GrahaName::Moon | GrahaName::Venus => 2.0,
        _ => 0.0,
    };
    let decanate = (degree_in_rashi / 10.0).floor();
    if decanate == group {
        15.0
    } else {
        0.0
    }
}

/// Strong directional house per graha, BPHS Ch. 27: 1 = east, 4 = north, 7 = west, 10 = south.
const DIG_HOUSE: [i32; 7] = [10, 4, 10, 1, 1, 4, 7];

fn dig_bala(graha: GrahaName, planet_lon: f64, lagna_lon: f64) -> f64 {
    let lagna_rashi = (lagna_lon / 30.0).floor() as i32;
    let dir_rashi = (lagna_rashi + DIG_HOUSE[graha as usize] - 1) % 12;
    nearness(planet_lon, f64::from(dir_rashi * 30))
}

fn is_benefic(graha: GrahaName) -> bool {
    matches!(
        graha,
        GrahaName::Moon | GrahaName::Mercury | GrahaName::Jupiter | GrahaName::Venus
    )
}

const HOUR_MS: f64 = 3_600_000.0;

/// BPHS Ch. 27 v8-9: Divabala = 2 x Unnata, 5 V per hour from 0 at apparent midnight to 60 at apparent
/// noon, taken by the day-strong grahas; the night-strong take 60 minus it. Apparent noon is the midpoint
/// of sunrise and sunset, half a millisecond included, and apparent midnight 12 h after it, so the curve
/// is continuous at sunset and steps by a few hundredths of a V at sunrise, where the frame moves to the
/// next day's noon.
fn nathonatha_bala(graha: GrahaName, birth_date: i64, sunrise: i64, sunset: i64) -> f64 {
    let day_strong = match graha {
        GrahaName::Mercury => return 60.0,
        GrahaName::Sun | GrahaName::Jupiter | GrahaName::Venus => true,
        _ => false,
    };
    let t = birth_date as f64;
    let noon = (sunrise + sunset) as f64 / 2.0;
    let divabala = if birth_date >= sunrise && birth_date < sunset {
        60.0 - ((t - noon).abs() / HOUR_MS) * 5.0
    } else {
        ((t - (noon + 12.0 * HOUR_MS)).abs() / HOUR_MS) * 5.0
    };
    let clamped = divabala.clamp(0.0, 60.0);
    if day_strong {
        clamped
    } else {
        60.0 - clamped
    }
}

/// The classical doubling of the Moon's own Paksha is dropped, to keep the 60 V scale.
fn paksha_bala(graha: GrahaName, sun_lon: f64, moon_lon: f64) -> f64 {
    let sep_from_sun = normalize360(moon_lon - sun_lon);
    let arc = if sep_from_sun > 180.0 {
        360.0 - sep_from_sun
    } else {
        sep_from_sun
    };
    let benefic_bala = (arc / 180.0) * 60.0;
    if is_benefic(graha) {
        benefic_bala
    } else {
        60.0 - benefic_bala
    }
}

/// The classical 8-fold vakra split reduced to three buckets; Sun's and Moon's Chesta is tied to Ayana and
/// Paksha, so they take fixed values.
fn chesta_bala(graha: GrahaName, placement: &PlanetPlacement, sun_lon: f64) -> f64 {
    if matches!(graha, GrahaName::Sun | GrahaName::Moon) {
        return 30.0;
    }
    if placement.is_retrograde {
        return 60.0;
    }
    let angular_distance = ((placement.longitude - sun_lon + 540.0) % 360.0 - 180.0).abs();
    if angular_distance <= 10.0 {
        15.0
    } else {
        30.0
    }
}

/// BPHS natural strengths in Virupas: 60·k/7 for k = 7..1 down the rank order Sun, Moon, Venus, Jupiter,
/// Mercury, Mars, Saturn.
const NAISARGIKA: [f64; 7] = [60.00, 51.43, 17.14, 25.71, 34.29, 42.86, 8.57];

/// The drishti of a graha on a house, in Virupas: `from` and `house` count from 1. A benefic adds, a malefic
/// takes away, and Rahu and Ketu have none.
fn drishti(aspector: GrahaName, from: i32, house: i32) -> f64 {
    let weight = match (aspector, house_from(from, house)) {
        (GrahaName::Rahu | GrahaName::Ketu, _) => 0.0,
        (_, 7) => 1.0,
        (GrahaName::Mars, 4 | 8) => 0.5,
        (GrahaName::Jupiter, 5 | 9) => 0.75,
        (GrahaName::Saturn, 3 | 10) => 0.25,
        _ => 0.0,
    };
    let sign = if is_benefic(aspector) { 1.0 } else { -1.0 };
    sign * weight * 60.0
}

/// The drishti of all grahas on a house. One in the house itself has none on it.
fn net_drishti(chart: &BirthChart, house: i32) -> f64 {
    let on_house = |p: &PlanetPlacement| drishti(p.planet, p.house, house);
    chart.planets.iter().fold(0.0, |net, p| net + on_house(p))
}

fn drik_bala(graha: GrahaName, chart: &BirthChart) -> f64 {
    net_drishti(chart, chart.by_planet[&graha].house)
}

/// Not the canonical BPHS Ch. 27 table: cardinal bhavas 1/4/7/10 anchor at 60/0/15/30 V and the rest
/// interpolate, per Sanjay Rath, *Crux of Vedic Astrology* Ch. 6.
pub(super) const BHAVA_DIK_VALUES: [f64; 12] = [
    60.0, 40.0, 20.0, 0.0, 5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0,
];

/// Bhava Bala, the per-house strength in Virupas, BPHS Ch. 27: Bhavadhipati + Bhava Dik + Bhava Drik +
/// Bhavasthana. Errors as in [`compute_shadbala`].
pub fn compute_bhava_bala(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<BhavaBalaResult, PanchangError> {
    let basis = compute_natal_basis(ephemeris, birth_date, location, options)?;
    let chart = rashi_chart_from_basis(ephemeris, &basis, options)?;
    let shadbala = shadbala_for_chart(ephemeris, &chart, &basis)?;

    let mut houses = Vec::with_capacity(12);
    for (bhava_number, (house, dik)) in (1..).zip(chart.bhava.houses.iter().zip(BHAVA_DIK_VALUES)) {
        let lord = rashi_lord_name(house.rashi.index)?;
        let bhavadhipati = shadbala[&lord].total;

        let drik = net_drishti(&chart, bhava_number).max(0.0);

        let mut sthana = 0.0;
        for p in &chart.planets {
            if is_node(p.planet) || p.house != bhava_number {
                continue;
            }
            let sign = if is_benefic(p.planet) { 1.0 } else { -1.0 };
            sthana += sign * NAISARGIKA[p.planet as usize];
        }

        let total = bhavadhipati + dik + drik + sthana;
        houses.push(BhavaBalaPerHouse {
            bhavadhipati,
            dik,
            drik,
            sthana,
            total,
        });
    }

    Ok(BhavaBalaResult { houses })
}

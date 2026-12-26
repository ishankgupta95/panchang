use crate::astronomy::new_moon::NewMoonBounds;
use crate::types::{ChandraMasaInfo, MasaSystem, PanchangError, Text};

/// The new moons around an instant: `bounding_new_moons`, or a `NewMoonCache` in front of it.
pub type GetBounds<'a> = &'a dyn Fn(i64) -> Result<NewMoonBounds, PanchangError>;

fn rashi_at(ms: i64, get_sidereal_sun: &dyn Fn(i64) -> f64) -> i32 {
    ((get_sidereal_sun(ms) % 360.0 + 360.0) % 360.0 / 30.0).floor() as i32
}

/// The Amavasya initiating an Amanta month falls one rashi behind the month's name (Sun in Meena →
/// Chaitra). Mean-motion new moons overshoot the Sankranti boundary near aphelion, where Adhika
/// Jyeshtha/Ashadha occur, so the TRUE ones are required.
pub fn compute_chandra_masa(
    sidereal_sun: f64,
    sidereal_moon: f64,
    name_fn: &dyn Fn(i32, bool) -> Text,
    system: MasaSystem,
    ref_ms: i64,
    get_sidereal_sun: &dyn Fn(i64) -> f64,
    get_bounds: GetBounds<'_>,
) -> Result<ChandraMasaInfo, PanchangError> {
    let elongation = ((sidereal_moon - sidereal_sun) + 360.0) % 360.0;

    let bounds = get_bounds(ref_ms)?;
    let solar_month_at_prev = rashi_at(bounds.prev, get_sidereal_sun);
    let solar_month_at_next = rashi_at(bounds.next, get_sidereal_sun);

    let is_adhika = solar_month_at_prev == solar_month_at_next;

    let amanta_index = (solar_month_at_prev + 1) % 12;
    let amanta_name = name_fn(amanta_index, is_adhika);

    let is_krishna_paksha = elongation >= 180.0;
    let purnimanta_index = if is_krishna_paksha && !is_adhika {
        (amanta_index + 1) % 12
    } else {
        amanta_index
    };
    let purnimanta_name = name_fn(purnimanta_index, is_adhika);

    let (index, name) = match system {
        MasaSystem::Amanta => (amanta_index, amanta_name.clone()),
        MasaSystem::Purnimanta => (purnimanta_index, purnimanta_name.clone()),
    };

    Ok(ChandraMasaInfo {
        index,
        name,
        is_adhika,
        system,
        amanta_index,
        amanta_name,
        purnimanta_index,
        purnimanta_name,
    })
}

/// Whether the lunation after today's is adhika. Bathukamma opens on the last Amavasya before
/// Navaratri, so an Adhika Ashwin (2020) moves it on a month.
pub fn is_next_masa_adhika(
    ref_ms: i64,
    get_sidereal_sun: &dyn Fn(i64) -> f64,
    get_bounds: GetBounds<'_>,
) -> Result<bool, PanchangError> {
    let next = get_bounds(ref_ms)?.next;
    let following = get_bounds(next + 15 * 86_400_000)?;
    Ok(rashi_at(next, get_sidereal_sun) == rashi_at(following.next, get_sidereal_sun))
}

/// The amanta month a kshaya lunation swallows (its two Sankrantis name two months, and it keeps the
/// first), or `None`. 1983: Pausha held Magha too, and Adhika Phalguna followed.
pub fn lost_masa_index(
    ref_ms: i64,
    get_sidereal_sun: &dyn Fn(i64) -> f64,
    get_bounds: GetBounds<'_>,
) -> Result<Option<i32>, PanchangError> {
    let bounds = get_bounds(ref_ms)?;
    let at_prev = rashi_at(bounds.prev, get_sidereal_sun);
    let at_next = rashi_at(bounds.next, get_sidereal_sun);
    Ok(((at_next - at_prev + 12) % 12 == 2).then_some((at_prev + 2) % 12))
}

use super::yearly::{bisect_transit, is_no_event, rashi_at, sunrise_before};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use crate::core::panchang::get_daily_labels;
use crate::core::samvat::chaitra_new_moon;
use crate::jsnum::is_date;
use crate::types::{
    ConvertOptions, FestivalRegion, GeoLocation, HinduCalendarCoords, HinduDateCoords, JsDate,
    MasaSystem, Paksha, PanchangError, PanchangErrorCode, PanchangOptions,
};
use crate::utils::timezone::{
    civil_day_value, instant_in_civil_day, resolve_utc_offset, utc_date_ms, SUPPORTED_END_MS,
    SUPPORTED_START_MS,
};
use crate::utils::validation::{validate_date, validate_location, Years};
use crate::utils::zones::Zones;

const MINUTE_MS: i64 = 60_000;
const DAY_MS: i64 = 86_400_000;

/// The converters read only a day's sunrise tithi, vara, lunar month and samvat, which no section and no
/// end-time search changes, so every section is off.
fn label_options(options: &ConvertOptions) -> PanchangOptions {
    PanchangOptions {
        ayanamsa: options.ayanamsa,
        masa_system: options.masa_system,
        language: options.language,
        sections: Some(Vec::new()),
        compute_end_times: false,
        ..PanchangOptions::new(options.timezone.clone())
    }
}

/// Gregorian date → Hindu lunisolar coordinates at sunrise of the calendar day containing `ms` in
/// `options.timezone`. West of UTC a UTC-midnight label names the day before; pass an instant inside the
/// wanted local day, such as a date [`convert_hindu_to_gregorian`] returns.
pub fn convert_gregorian_to_hindu(
    ephemeris: &Ephemeris,
    zones: &Zones,
    ms: i64,
    location: &GeoLocation,
    options: &ConvertOptions,
) -> Result<HinduCalendarCoords, PanchangError> {
    validate_date(ms, Years::Supported)?;
    validate_location(location)?;
    let day = get_daily_labels(ephemeris, zones, ms, location, &label_options(options))?;
    let day = day.ok_or_else(|| {
        PanchangError::new(
            format!(
                "Cannot convert {} to Hindu calendar: polar location with no sunrise",
                JsDate::from_ms(ms)
            ),
            PanchangErrorCode::NoSunrise,
        )
    })?;
    let tithi_at_sunrise = day.tithi;
    Ok(HinduCalendarCoords {
        tithi_name: tithi_at_sunrise.name,
        tithi: tithi_at_sunrise.index + 1,
        paksha_tithi: tithi_at_sunrise.number,
        paksha: if tithi_at_sunrise.index < 15 {
            Paksha::Shukla
        } else {
            Paksha::Krishna
        },
        masa_name: day.chandramasa.name,
        masa_index: day.chandramasa.index,
        is_adhika: day.chandramasa.is_adhika,
        vikram_samvat: day.samvat.vikram_samvat,
        shaka_samvat: day.samvat.shaka_samvat,
        vara_name: day.vara.name,
        vara_index: day.vara.index,
    })
}

/// Hindu lunisolar coordinates → Gregorian dates, each the UTC midnight that falls within a local day
/// whose sunrise carries them (that date's own UTC midnight at or east of UTC, the next one west of it,
/// so read them in `options.timezone`); more than one when the tithi repeats. A `vikram_samvat` whose
/// scan window leaves 1900..2100 (or the range of JavaScript's `Date`) gives `INVALID_DATE`.
pub fn convert_hindu_to_gregorian(
    ephemeris: &Ephemeris,
    zones: &Zones,
    coords: &HinduDateCoords,
    location: &GeoLocation,
    options: &ConvertOptions,
) -> Result<Vec<JsDate>, PanchangError> {
    validate_location(location)?;
    let bad = |message: String| Err(PanchangError::new(message, PanchangErrorCode::InvalidInput));
    if !(0..=11).contains(&coords.masa_index) {
        return bad(format!(
            "masaIndex must be in [0, 11], got {}",
            coords.masa_index
        ));
    }
    if !(1..=15).contains(&coords.paksha_tithi) {
        return bad(format!(
            "pakshaTithi must be in [1, 15], got {}",
            coords.paksha_tithi
        ));
    }

    let ce_year = coords.vikram_samvat.saturating_sub(57);
    let wraps_year_end = options.masa_system == MasaSystem::Purnimanta
        && coords.masa_index == 0
        && coords.paksha == Paksha::Krishna;
    let masa_mid = if wraps_year_end {
        utc_date_ms(ce_year.saturating_add(1), 2, 10)
    } else {
        utc_date_ms(ce_year, 2, 25) + i64::from(coords.masa_index) * 30 * DAY_MS
    };
    validate_date(masa_mid - 50 * DAY_MS, Years::Any)?;
    validate_date(masa_mid + 60 * DAY_MS, Years::Any)?;
    let target_tithi = match coords.paksha {
        Paksha::Shukla => coords.paksha_tithi - 1,
        Paksha::Krishna => coords.paksha_tithi - 1 + 15,
    };

    let day_options = label_options(options);
    let scan = |first: i64, last: i64| -> Result<Vec<JsDate>, PanchangError> {
        let mut out = Vec::new();
        for day in (first..=last).step_by(DAY_MS as usize) {
            validate_date(day, Years::Supported)?;
            let Some(t) = instant_in_civil_day(day, &options.timezone, zones)? else {
                continue;
            };
            let Some(p) = get_daily_labels(ephemeris, zones, t, location, &day_options)? else {
                continue;
            };
            if p.tithi.index == target_tithi
                && p.chandramasa.index == coords.masa_index
                && p.samvat.vikram_samvat == coords.vikram_samvat
                && (!coords.adhika_only || p.chandramasa.is_adhika)
            {
                let value = civil_day_value(day, &options.timezone, zones)?;
                out.push(JsDate::from_ms(value));
            }
        }
        Ok(out)
    };

    let out = scan(masa_mid - 50 * DAY_MS, masa_mid + 60 * DAY_MS)?;
    if !wraps_year_end {
        return Ok(out);
    }
    // An Adhika Chaitra's Krishna paksha opens the samvat year instead of closing it.
    let adhika_mid = utc_date_ms(ce_year, 2, 25);
    let mut all = scan(
        (adhika_mid - 50 * DAY_MS).max(SUPPORTED_START_MS),
        (adhika_mid + 60 * DAY_MS).min(SUPPORTED_END_MS),
    )?;
    all.extend(out);
    Ok(all)
}

const KALIYUGA_EPOCH_YEAR: i32 = -3101; // Kali Yuga begins 18 Feb 3102 BCE (proleptic).

/// Kali Yuga year, incrementing at Chaitra Shukla Pratipada, not on the Gregorian anniversary.
pub fn get_kali_yuga_year(ephemeris: &Ephemeris, ms: i64) -> Result<i32, PanchangError> {
    validate_date(ms, Years::Supported)?;
    let y = JsDate::from_ms(ms).utc_full_year();
    let past_new_year = ms >= chaitra_new_moon(ephemeris, y)?;
    Ok(y - KALIYUGA_EPOCH_YEAR - i32::from(!past_new_year))
}

/// The day the Hindu year begins: Chaitra Shukla Pratipada (the day containing it when no sunrise does,
/// as for Ugadi), or, in Tamil Nadu, Kerala, Punjab, Bengal, Assam, Odisha and Nepal, the Mesha Sankranti
/// day by that region's rule (Nepal's Baisakh 1: the transit's civil date; Odisha's Pana Sankranti: the
/// same, or the next date when the transit falls later than 0.315 of the night after sunset). Either way
/// the value is the UTC midnight that falls within that local day, the date's own UTC midnight at or east
/// of UTC and the next one west of it, so read it in `options.timezone`.
pub fn get_hindu_new_year(
    ephemeris: &Ephemeris,
    zones: &Zones,
    gregorian_year: i32,
    region: FestivalRegion,
    location: &GeoLocation,
    options: &ConvertOptions,
) -> Result<Option<JsDate>, PanchangError> {
    validate_location(location)?;

    let use_solar_anchor = matches!(
        region,
        FestivalRegion::TamilNadu
            | FestivalRegion::Kerala
            | FestivalRegion::Punjab
            | FestivalRegion::WestBengal
            | FestivalRegion::Assam
            | FestivalRegion::Odisha
            | FestivalRegion::Nepal
    );

    if use_solar_anchor {
        return find_mesha_sankranti(ephemeris, zones, gregorian_year, region, location, options);
    }

    find_chaitra_shukla_pratipada(ephemeris, zones, gregorian_year, location, options)
}

struct SunriseLabels {
    day: i64,
    masa: i32,
    adhika: bool,
    tithi: i32,
}

fn find_chaitra_shukla_pratipada(
    ephemeris: &Ephemeris,
    zones: &Zones,
    gregorian_year: i32,
    location: &GeoLocation,
    options: &ConvertOptions,
) -> Result<Option<JsDate>, PanchangError> {
    let amanta_options = PanchangOptions {
        masa_system: MasaSystem::Amanta,
        ..label_options(options)
    };
    let first = utc_date_ms(gregorian_year, 1, 15);
    let last = utc_date_ms(gregorian_year, 4, 15);
    // The TypeScript loops up to NaN here, which is not at all.
    if !is_date(first) || !is_date(last) {
        return Ok(None);
    }
    let mut prev: Option<SunriseLabels> = None;
    for day in (first..=last).step_by(DAY_MS as usize) {
        validate_date(day, Years::Supported)?;
        let Some(t) = instant_in_civil_day(day, &options.timezone, zones)? else {
            continue;
        };
        let Some(p) = get_daily_labels(ephemeris, zones, t, location, &amanta_options)? else {
            continue;
        };
        let now = SunriseLabels {
            day,
            masa: p.chandramasa.index,
            adhika: p.chandramasa.is_adhika,
            tithi: p.tithi.index,
        };
        if let Some(prev) =
            prev.filter(|prev| now.masa == 0 && !now.adhika && (prev.masa != 0 || prev.adhika))
        {
            let kshaya_pratipada =
                prev.day == day - DAY_MS && !prev.adhika && prev.tithi == 29 && now.tithi == 1;
            let day = if kshaya_pratipada { prev.day } else { day };
            let value = civil_day_value(day, &options.timezone, zones)?;
            return Ok(Some(JsDate::from_ms(value)));
        }
        prev = Some(now);
    }
    Ok(None)
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum MeshaDayRule {
    SankrantiDay,
    CivilDay,
    NextSunrise,
    CivilDayPlus1,
    NightCutoff,
}

/// Pana Sankranti moves to the next civil date once the transit is this far into the night, in
/// thousandths of sunset to sunrise: the reference almanac's Bhubaneswar dates put the boundary between
/// 305 (2067, same date) and 327 (2028, next date).
const PANA_NIGHT_CUTOFF_PER_MILLE: i64 = 315;

fn mesha_day_rule_for(region: FestivalRegion) -> MeshaDayRule {
    match region {
        FestivalRegion::Punjab | FestivalRegion::Nepal => MeshaDayRule::CivilDay,
        FestivalRegion::Kerala => MeshaDayRule::NextSunrise,
        FestivalRegion::WestBengal => MeshaDayRule::CivilDayPlus1,
        FestivalRegion::Odisha => MeshaDayRule::NightCutoff,
        _ => MeshaDayRule::SankrantiDay,
    }
}

fn find_mesha_sankranti(
    ephemeris: &Ephemeris,
    zones: &Zones,
    gregorian_year: i32,
    region: FestivalRegion,
    location: &GeoLocation,
    options: &ConvertOptions,
) -> Result<Option<JsDate>, PanchangError> {
    let offset_at = |ms: i64| resolve_utc_offset(&options.timezone, ms, zones);
    let grid_offset = i64::from(offset_at(utc_date_ms(gregorian_year, 3, 1))?);
    let rashi_at = |ms: i64| rashi_at(ephemeris, ms, options.ayanamsa);

    let scan_start = utc_date_ms(gregorian_year, 3, 1) - grid_offset * MINUTE_MS - DAY_MS;
    let scan_end = utc_date_ms(gregorian_year, 3, 20) - grid_offset * MINUTE_MS;
    let mut transit = None;
    let mut prev_ms = scan_start;
    let mut prev_rashi = rashi_at(prev_ms)?;
    for t in (scan_start + DAY_MS..=scan_end).step_by(DAY_MS as usize) {
        let rashi = rashi_at(t)?;
        if rashi != prev_rashi && rashi == 0 {
            transit = Some(bisect_transit(prev_ms, t, prev_rashi, rashi_at)?);
            break;
        }
        prev_ms = t;
        prev_rashi = rashi;
    }
    let Some(transit) = transit else {
        return Ok(None);
    };

    let civil_day = |ms: i64, day_shift: i32| -> Result<JsDate, PanchangError> {
        let local = JsDate::from_ms(ms + i64::from(offset_at(ms)?) * MINUTE_MS);
        let date = local.utc_date() + day_shift;
        let day = utc_date_ms(local.utc_full_year(), local.utc_month(), date);
        let value = civil_day_value(day, &options.timezone, zones)?;
        Ok(JsDate::from_ms(value))
    };

    let rule = mesha_day_rule_for(region);
    if rule == MeshaDayRule::CivilDay {
        return civil_day(transit, 0).map(Some);
    }
    if rule == MeshaDayRule::CivilDayPlus1 {
        return civil_day(transit, 1).map(Some);
    }

    let sunrise = |from: i64| compute_sunrise(ephemeris, from, location, DEFAULT_LIMIT_DAYS);
    let sunset = |from: i64| compute_sunset(ephemeris, from, location, DEFAULT_LIMIT_DAYS);
    let anchor = sunrise_before(ephemeris, transit, location).and_then(|day_start| {
        if rule == MeshaDayRule::NextSunrise {
            if day_start >= transit {
                return Ok(day_start);
            }
            return sunrise(sunset(day_start)?);
        }
        let day_end = sunset(day_start)?;
        if rule == MeshaDayRule::NightCutoff {
            if transit <= day_end {
                return Ok(transit);
            }
            let next_sunrise = sunrise(day_end)?;
            let late =
                1000 * (transit - day_end) > PANA_NIGHT_CUTOFF_PER_MILLE * (next_sunrise - day_end);
            return Ok(if late { next_sunrise } else { transit });
        }
        if transit <= day_end {
            return Ok(day_start);
        }
        sunrise(day_end)
    });
    match anchor {
        Ok(anchor) => civil_day(anchor, 0).map(Some),
        Err(e) if is_no_event(&e) => civil_day(transit, 0).map(Some),
        Err(e) => Err(e),
    }
}

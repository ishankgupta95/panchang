use crate::astronomy::eclipse::{get_upcoming_lunar_eclipse, get_upcoming_solar_eclipse};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon::get_sidereal_moon_longitude;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use crate::core::day_festivals::odia_sankranti_cut_ms;
use crate::core::panchang::get_daily_labels;
use crate::core::tithi::get_tithi_index_from_lons;
use crate::i18n::resolver::resolve_masa_name;
use crate::jsnum::is_date;
use crate::types::{
    AyanamsaType, EclipseInfo, FestivalDay, FestivalRegion, GeoLocation, JsDate, Language,
    PanchangError, PanchangErrorCode, PanchangOptions, PanchangSection, SankrantiEvent, Timezone,
    YearlyListingOptions,
};
use crate::utils::cancel::{check_stop, ShouldStop};
use crate::utils::timezone::{
    civil_day_stepper, civil_day_value, clamp_to_supported, local_year_window, resolve_utc_offset,
    utc_date_ms, utc_to_local_display, wall_clock_to_utc,
};
use crate::utils::validation::{
    validate_date, validate_local_year_window, validate_location, Years,
};
use crate::utils::zones::Zones;

const MINUTE_MS: i64 = 60_000;
const HOUR_MS: i64 = 3_600_000;
const DAY_MS: i64 = 86_400_000;

/// A day near the poles without a sunrise or a sunset, which the listings pass over.
pub(super) fn is_no_event(error: &PanchangError) -> bool {
    matches!(
        error.code(),
        PanchangErrorCode::NoSunrise | PanchangErrorCode::NoSunset
    )
}

/// Smarta Ekadashi fast dates in a Gregorian year (the local calendar year in `options.timezone`); no
/// arunodaya (Dashami-viddha) deferral. Each is the UTC midnight that falls within the local day of the
/// fast, so read it in that zone: the UTC midnight of the fast's own date at every offset at or east of
/// UTC, and the next UTC midnight west of it.
pub fn compute_ekadashi_dates_for_year(
    ephemeris: &Ephemeris,
    zones: &Zones,
    year: i32,
    location: &GeoLocation,
    options: &YearlyListingOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<JsDate>, PanchangError> {
    validate_location(location)?;
    let mut out = Vec::new();
    let first = utc_date_ms(year, 0, 1);
    let last = utc_date_ms(year, 11, 31);
    // The TypeScript loops up to NaN here, which is not at all.
    if !is_date(first) || !is_date(last) {
        return Ok(out);
    }
    let ayanamsa = options.ayanamsa;

    let mut days: Vec<(i64, i32)> = Vec::new();
    let mut offset = None;
    let mut d = first - DAY_MS;
    while d <= last + 2 * DAY_MS {
        check_stop(should_stop)?;
        let day = d;
        d += DAY_MS;
        let (midnight, day_offset) = wall_clock_to_utc(day, &options.timezone, offset, zones)?;
        offset = Some(day_offset);
        if (midnight + i64::from(day_offset) * MINUTE_MS).div_euclid(DAY_MS) * DAY_MS != day {
            continue;
        }
        let next_sunrise = |sunrise| {
            let sunset = compute_sunset(ephemeris, sunrise, location, DEFAULT_LIMIT_DAYS)?;
            compute_sunrise(ephemeris, sunset, location, DEFAULT_LIMIT_DAYS)
        };
        let sunrise = compute_sunrise(ephemeris, midnight, location, DEFAULT_LIMIT_DAYS);
        let sunrise = match sunrise.and_then(|sunrise| next_sunrise(sunrise).map(|_| sunrise)) {
            Ok(sunrise) => sunrise,
            Err(e) if is_no_event(&e) => continue,
            Err(e) => return Err(e),
        };
        let tithi = get_tithi_index_from_lons(
            get_sidereal_moon_longitude(ephemeris, sunrise, ayanamsa)?,
            get_sidereal_sun_longitude(ephemeris, sunrise, ayanamsa)?,
        );
        days.push((day, tithi));
    }

    for (i, &(d, tithi)) in days.iter().enumerate() {
        let next = { days.get(i + 1) }
            .filter(|(next, _)| next - d == DAY_MS)
            .map(|&(_, tithi)| tithi);
        let mut fast = None;
        if (tithi == 10 || tithi == 25) && next != Some(tithi) {
            fast = Some(d);
            if matches!(next, Some(12 | 27)) && i > 0 && d - days[i - 1].0 == DAY_MS {
                fast = Some(days[i - 1].0);
            }
        } else if (tithi == 9 && next == Some(11)) || (tithi == 24 && next == Some(26)) {
            fast = Some(d);
        }
        if let Some(fast) = fast.filter(|fast| (first..=last).contains(fast)) {
            let value = civil_day_value(fast, &options.timezone, zones)?;
            out.push(JsDate::from_ms(value));
        }
    }
    Ok(out)
}

/// Narrows the Sun's passage out of `rashi`, between `lo` and `hi`, to a second, and gives its end.
pub(super) fn bisect_transit(
    mut lo: i64,
    mut hi: i64,
    rashi: i32,
    rashi_at: impl Fn(i64) -> Result<i32, PanchangError>,
) -> Result<i64, PanchangError> {
    while hi - lo > 1000 {
        // As a number of JavaScript: past 2^53 the sum is rounded to an even one.
        let mid = ((lo + hi) as f64 / 2.0).floor() as i64;
        if rashi_at(mid)? == rashi {
            lo = mid;
        } else {
            hi = mid;
        }
    }
    Ok(hi)
}

/// The last sunrise at or before a transit, or the first one the search finds after it.
pub(super) fn sunrise_before(
    ephemeris: &Ephemeris,
    transit: i64,
    location: &GeoLocation,
) -> Result<i64, PanchangError> {
    let from = transit - 30 * HOUR_MS;
    let mut day_start = compute_sunrise(ephemeris, from, location, DEFAULT_LIMIT_DAYS)?;
    for _ in 0..3 {
        let sunset = compute_sunset(ephemeris, day_start, location, DEFAULT_LIMIT_DAYS)?;
        let next = compute_sunrise(ephemeris, sunset, location, DEFAULT_LIMIT_DAYS)?;
        if next > transit {
            break;
        }
        day_start = next;
    }
    Ok(day_start)
}

pub(super) fn rashi_at(
    ephemeris: &Ephemeris,
    ms: i64,
    ayanamsa: AyanamsaType,
) -> Result<i32, PanchangError> {
    let sun = get_sidereal_sun_longitude(ephemeris, ms, ayanamsa)?;
    Ok((sun / 30.0).floor() as i32 % 12)
}

const MAKARA: i32 = 9;

/// All 12 Sankranti (solar transit) dates for a Gregorian year, one per rashi.
pub fn compute_sankrantis_for_year(
    ephemeris: &Ephemeris,
    zones: &Zones,
    year: i32,
    location: &GeoLocation,
    options: &YearlyListingOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<SankrantiEvent>, PanchangError> {
    validate_location(location)?;
    let offset_at = |ms: i64| resolve_utc_offset(&options.timezone, ms, zones);
    let rashi_at = |ms: i64| rashi_at(ephemeris, ms, options.ayanamsa);

    // The scan grid's offset only aligns the daily probes: each transit's year comes from its own day.
    let grid_offset = i64::from(offset_at(utc_date_ms(year, 6, 1))?);
    let scan_start = utc_date_ms(year, 0, 1) - grid_offset * MINUTE_MS - DAY_MS;
    let last_day = utc_date_ms(year, 11, 31);
    let scan_end = last_day + (23 * 60 + 59) * MINUTE_MS - grid_offset * MINUTE_MS + DAY_MS;

    let mut out = Vec::new();
    let mut prev_ms = scan_start;
    let mut prev_rashi = rashi_at(prev_ms)?;
    if !is_date(last_day) {
        return Ok(out);
    }
    let mut t = scan_start + DAY_MS;
    while t <= scan_end {
        check_stop(should_stop)?;
        let rashi = rashi_at(t)?;
        if rashi != prev_rashi {
            let transit = bisect_transit(prev_ms, t, prev_rashi, rashi_at)?;

            let anchor = sunrise_before(ephemeris, transit, location).and_then(|day_start| {
                let sunset = compute_sunset(ephemeris, day_start, location, DEFAULT_LIMIT_DAYS)?;
                if transit <= sunset {
                    return Ok(day_start);
                }
                let next_sunrise =
                    compute_sunrise(ephemeris, sunset, location, DEFAULT_LIMIT_DAYS)?;
                let keeps_day = if options.region == FestivalRegion::Odisha {
                    transit <= odia_sankranti_cut_ms(sunset, next_sunrise, location)
                } else {
                    rashi != MAKARA && transit <= (sunset + next_sunrise) / 2
                };
                Ok(if keeps_day { day_start } else { next_sunrise })
            });
            let anchor = match anchor {
                Ok(anchor) => anchor,
                Err(e) if is_no_event(&e) => transit,
                Err(e) => return Err(e),
            };

            let local = JsDate::from_ms(utc_to_local_display(anchor, offset_at(anchor)?));
            let local_year = local.utc_full_year();
            let day = utc_date_ms(local_year, local.utc_month(), local.utc_date());
            let date = civil_day_value(day, &options.timezone, zones)?;
            if local_year == year {
                out.push(SankrantiEvent {
                    date: JsDate::from_ms(date),
                    moment: JsDate::from_ms(transit),
                    rashi,
                    rashi_name: resolve_masa_name(rashi, options.language),
                });
            }
        }
        prev_ms = t;
        prev_rashi = rashi;
        t += DAY_MS;
    }
    Ok(out)
}

/// `INVALID_INPUT` where the TypeScript throws a `RangeError`.
pub(crate) fn validate_order(start_ms: i64, end_ms: i64) -> Result<(), PanchangError> {
    if start_ms <= end_ms {
        return Ok(());
    }
    Err(PanchangError::new(
        format!(
            "start ({}) must be ≤ end ({})",
            JsDate::from_ms(start_ms),
            JsDate::from_ms(end_ms)
        ),
        PanchangErrorCode::InvalidInput,
    ))
}

/// Every festival emission in an inclusive range, one civil day of `options.timezone` at a time.
pub fn compute_festivals_in_range(
    ephemeris: &Ephemeris,
    zones: &Zones,
    start_ms: i64,
    end_ms: i64,
    location: &GeoLocation,
    options: &YearlyListingOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<FestivalDay>, PanchangError> {
    validate_date(start_ms, Years::Supported)?;
    validate_date(end_ms, Years::Supported)?;
    validate_location(location)?;
    validate_order(start_ms, end_ms)?;
    festivals_on_civil_days(
        ephemeris,
        zones,
        start_ms,
        end_ms,
        location,
        options,
        should_stop,
    )
}

fn festivals_on_civil_days(
    ephemeris: &Ephemeris,
    zones: &Zones,
    start_ms: i64,
    end_ms: i64,
    location: &GeoLocation,
    options: &YearlyListingOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<FestivalDay>, PanchangError> {
    let mut out = Vec::new();
    let day_options = PanchangOptions {
        ayanamsa: options.ayanamsa,
        masa_system: options.masa_system,
        language: options.language,
        region: options.region,
        sections: Some(vec![PanchangSection::Festivals, PanchangSection::Eclipse]),
        compute_end_times: false,
        ..PanchangOptions::new(options.timezone.clone())
    };
    let mut days = civil_day_stepper(start_ms, &options.timezone, zones)?;
    loop {
        check_stop(should_stop)?;
        let t = days.next_day()?;
        if t > end_ms {
            return Ok(out);
        }
        let t = clamp_to_supported(t);
        if let Some(day) = get_daily_labels(ephemeris, zones, t, location, &day_options)? {
            let date = day.date;
            out.extend(
                { day.festivals.into_iter() }.map(|festival| FestivalDay { date, festival }),
            );
        }
    }
}

/// The next `count` eclipses after `from_ms`, solar and lunar merged by peak. Only `from_ms` is checked
/// against 1900..2100: the walk is not clipped at 2100 and runs until it has `count` eclipses.
pub fn get_upcoming_eclipses(
    ephemeris: &Ephemeris,
    from_ms: i64,
    location: &GeoLocation,
    count: i32,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<EclipseInfo>, PanchangError> {
    validate_date(from_ms, Years::Supported)?;
    validate_location(location)?;
    if count < 1 {
        return Err(PanchangError::new(
            format!("count must be a positive integer, got {count}"),
            PanchangErrorCode::InvalidInput,
        ));
    }
    let years_ahead = count.max(3);
    let within_days = f64::from(years_ahead) * 366.0;

    let mut collected = Vec::new();
    let mut cursor = from_ms;

    while collected.len() < count as usize {
        check_stop(should_stop)?;
        let lang = Language::En;
        let sol = get_upcoming_solar_eclipse(ephemeris, cursor, location, within_days, lang)?;
        let lun = get_upcoming_lunar_eclipse(ephemeris, cursor, location, within_days, lang)?;
        let next = match (sol, lun) {
            (None, None) => break,
            (Some(sol), Some(lun)) if sol.peak < lun.peak => sol,
            (_, Some(lun)) => lun,
            (Some(sol), None) => sol,
        };

        cursor = next.end.ms() + 1000;
        collected.push(next);
    }

    Ok(collected)
}

/// Every eclipse peaking in a range, sorted by `peak`; solar ones are location-filtered.
pub fn compute_eclipses_in_range(
    ephemeris: &Ephemeris,
    start_ms: i64,
    end_ms: i64,
    location: &GeoLocation,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<EclipseInfo>, PanchangError> {
    validate_date(start_ms, Years::Supported)?;
    validate_date(end_ms, Years::Supported)?;
    validate_location(location)?;
    validate_order(start_ms, end_ms)?;

    let span_days = ((end_ms - start_ms) as f64 / DAY_MS as f64).ceil() + 1.0;
    let max_steps = (span_days / 20.0).ceil() as i32 + 50;
    let in_range = |e: &EclipseInfo| (start_ms..=end_ms).contains(&e.peak.ms());

    // A walk only finds syzygies at or after `start`; the search from a day earlier adds one that peaks
    // after it.
    type Next<'a> = &'a dyn Fn(i64, f64) -> Result<Option<EclipseInfo>, PanchangError>;
    let walk = |next: Next<'_>| -> Result<Vec<EclipseInfo>, PanchangError> {
        let mut acc: Vec<EclipseInfo> = Vec::new();
        let mut cursor = start_ms;
        for _ in 0..max_steps {
            check_stop(should_stop)?;
            let Some(e) = next(cursor, span_days)?.filter(|e| e.peak.ms() <= end_ms) else {
                break;
            };
            cursor = e.end.ms() + 1000;
            if e.peak.ms() >= start_ms {
                acc.push(e);
            }
        }
        check_stop(should_stop)?;
        if let Some(early) = next(start_ms - DAY_MS, 2.0)?.filter(in_range) {
            let same = |e: &EclipseInfo| (e.peak.ms() - early.peak.ms()).abs() < DAY_MS;
            if !acc.iter().any(same) {
                acc.insert(0, early);
            }
        }
        Ok(acc)
    };

    let mut all = walk(&|from, days| {
        get_upcoming_solar_eclipse(ephemeris, from, location, days, Language::En)
    })?;
    all.extend(walk(&|from, days| {
        get_upcoming_lunar_eclipse(ephemeris, from, location, days, Language::En)
    })?);
    all.sort_by_key(|e| e.peak);
    Ok(all)
}

/// Every festival emission in local calendar year `year`, each day queried at its local midnight.
pub fn compute_festivals_for_year(
    ephemeris: &Ephemeris,
    zones: &Zones,
    year: i32,
    location: &GeoLocation,
    options: &YearlyListingOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<FestivalDay>, PanchangError> {
    let (start, end) = local_year_window(year, &options.timezone, zones)?;
    validate_local_year_window(year, start, end)?;
    validate_location(location)?;
    festivals_on_civil_days(ephemeris, zones, start, end, location, options, should_stop)
}

/// Every eclipse peaking in local calendar year `year`, as [`compute_eclipses_in_range`] lists them.
pub fn compute_eclipses_for_year(
    ephemeris: &Ephemeris,
    zones: &Zones,
    year: i32,
    location: &GeoLocation,
    timezone: &Timezone,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<EclipseInfo>, PanchangError> {
    let (start, end) = local_year_window(year, timezone, zones)?;
    validate_local_year_window(year, start, end)?;
    compute_eclipses_in_range(
        ephemeris,
        clamp_to_supported(start),
        clamp_to_supported(end),
        location,
        should_stop,
    )
}

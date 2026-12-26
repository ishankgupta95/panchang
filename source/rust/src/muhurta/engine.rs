use super::rules::{StockMuhurtaRule, StockWindowRule};
use super::vara_tithi_yogas::compute_vara_tithi_yogas;
use super::windows::{muhurta_windows, DailyAnga};
use crate::astronomy::asta::{is_asta_day, AstaBody};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::calendar::yearly::validate_order;
use crate::core::panchang::get_daily_panchang;
use crate::types::{
    AyanamsaType, BhadraMode, DailyPanchangResult, GandaMulaInfo, GeoLocation, JsDate, MuhurtaAxis,
    MuhurtaDay, MuhurtaFactor, MuhurtaRule, MuhurtaScore, MuhurtaScoreOptions, MuhurtaWindowRule,
    Paksha, PanchakaInfo, PanchangError, PanchangOptions, PanchangSection, SpecialYogaType, Text,
    TimePeriod, VaraTithiYogaPolarity, VaraTithiYogaType,
};
use crate::utils::cancel::{check_stop, ShouldStop};
use crate::utils::timezone::{civil_day_stepper, clamp_to_supported, local_year_window};
use crate::utils::validation::{
    validate_date, validate_local_year_window, validate_location, Years,
};
use crate::utils::zones::Zones;

/// Everything [`score_from_panchang`] reads beyond the sections every day computes: the eclipse, and the
/// Bhadra that `LunarWindows` brings. No value depends on which sections were asked for
/// (`INTERPOLATE_ALWAYS` in `core::panchang`), so these score a day as a full one does.
const SCORED_SECTIONS: [PanchangSection; 2] =
    [PanchangSection::Eclipse, PanchangSection::LunarWindows];

/// A stock rule as one that can be changed.
impl From<&StockMuhurtaRule> for MuhurtaRule {
    fn from(stock: &StockMuhurtaRule) -> MuhurtaRule {
        let list = |indices: Option<&[i32]>| indices.unwrap_or_default().to_vec();
        MuhurtaRule {
            name: Some(stock.name.into()),
            auspicious_tithis: list(stock.auspicious_tithis),
            inauspicious_tithis: list(stock.inauspicious_tithis),
            auspicious_nakshatras: list(stock.auspicious_nakshatras),
            auspicious_varas: list(stock.auspicious_varas),
            inauspicious_varas: list(stock.inauspicious_varas),
            exclude_adhika_masa: stock.exclude_adhika_masa == Some(true),
            exclude_eclipse: stock.exclude_eclipse == Some(true),
            exclude_kharmas: stock.exclude_kharmas == Some(true),
            exclude_chaturmas: stock.exclude_chaturmas == Some(true),
            exclude_amavasya: stock.exclude_amavasya == Some(true),
            exclude_solar_months: list(stock.exclude_solar_months),
            exclude_lunar_months: list(stock.exclude_lunar_months),
            exclude_pitru_paksha: stock.exclude_pitru_paksha == Some(true),
            exclude_combustion: stock.exclude_combustion == Some(true),
            window: stock.window.as_ref().map(MuhurtaWindowRule::from),
            ..MuhurtaRule::new(stock.occasion)
        }
    }
}

impl From<&StockWindowRule> for MuhurtaWindowRule {
    fn from(stock: &StockWindowRule) -> MuhurtaWindowRule {
        MuhurtaWindowRule {
            nakshatras: stock.nakshatras.map(<[i32]>::to_vec),
            tithis: stock.tithis.map(<[i32]>::to_vec),
            varas: stock.varas.map(<[i32]>::to_vec),
            exclude_yogas: stock.exclude_yogas.unwrap_or_default().to_vec(),
            exclude_vishti: stock.exclude_vishti == Some(true),
            exclude_fixed_karanas: stock.exclude_fixed_karanas == Some(true),
            exclude_gandanta: stock.exclude_gandanta == Some(true),
            daylight_share: stock.daylight_share,
            latest_start_hours: stock.latest_start_hours,
        }
    }
}

fn day_options(options: &MuhurtaScoreOptions) -> PanchangOptions {
    PanchangOptions {
        ayanamsa: options.ayanamsa,
        language: options.language,
        masa_system: options.masa_system,
        ..PanchangOptions::new(options.timezone.clone())
    }
}

/// Score one day against a muhurta rule; baseline 50, exclusions zero it outright. `ms` is any instant
/// within the local calendar day to evaluate.
pub fn score_muhurta(
    ephemeris: &Ephemeris,
    zones: &Zones,
    ms: i64,
    location: &GeoLocation,
    rule: &MuhurtaRule,
    options: &MuhurtaScoreOptions,
) -> Result<MuhurtaScore, PanchangError> {
    validate_date(ms, Years::Supported)?;
    validate_location(location)?;
    let day_options = PanchangOptions {
        sections: Some(SCORED_SECTIONS.to_vec()),
        ..day_options(options)
    };
    match get_daily_panchang(ephemeris, zones, ms, location, &day_options)? {
        Some(panchang) => score_from_panchang(ephemeris, &panchang, rule, options.ayanamsa),
        None => Ok(zero(
            rule,
            JsDate::from_ms(ms),
            "polar location with no sunrise, Hindu day undefined".into(),
            "no_sunrise",
        )),
    }
}

/// Every civil day of `options.timezone` from `start_ms` to `end_ms` inclusive, each at start's local
/// time of day, best score first; failures omitted unless asked for.
#[allow(clippy::too_many_arguments)]
pub fn compute_auspicious_dates_in_range(
    ephemeris: &Ephemeris,
    zones: &Zones,
    rule: &MuhurtaRule,
    start_ms: i64,
    end_ms: i64,
    location: &GeoLocation,
    options: &MuhurtaScoreOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<MuhurtaDay>, PanchangError> {
    validate_date(start_ms, Years::Supported)?;
    validate_date(end_ms, Years::Supported)?;
    validate_location(location)?;
    validate_order(start_ms, end_ms)?;
    score_civil_days(
        ephemeris,
        zones,
        rule,
        start_ms,
        end_ms,
        location,
        options,
        should_stop,
    )
}

#[allow(clippy::too_many_arguments)]
pub fn score_civil_days(
    ephemeris: &Ephemeris,
    zones: &Zones,
    rule: &MuhurtaRule,
    start_ms: i64,
    end_ms: i64,
    location: &GeoLocation,
    options: &MuhurtaScoreOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<MuhurtaDay>, PanchangError> {
    let day_options = day_options(options);
    let mut out = Vec::new();
    let mut days = civil_day_stepper(start_ms, &options.timezone, zones)?;
    loop {
        check_stop(should_stop)?;
        let t = days.next_day()?;
        if t > end_ms {
            break;
        }
        let t = clamp_to_supported(t);
        let Some(panchang) = get_daily_panchang(ephemeris, zones, t, location, &day_options)?
        else {
            continue;
        };
        let result = score_from_panchang(ephemeris, &panchang, rule, options.ayanamsa)?;
        if result.passes || options.include_failures {
            out.push(MuhurtaDay {
                date: result.date,
                score: result.score,
                passes: result.passes,
                reasons: result.reasons,
                factors: result.factors,
                windows: result.windows,
                panchang,
            });
        }
    }

    out.sort_by_key(|day| std::cmp::Reverse(day.score));
    Ok(out)
}

/// [`score_civil_days`] for a caller that keeps only the scores, as `build_muhurta_table` does: each day
/// is built with [`SCORED_SECTIONS`], and with anga end times only for a rule with a `window` (the special
/// yogas are found from the tithi and nakshatra spans either way), which scores it exactly as the full day
/// does, and no panchang is kept. The same days in the same order.
#[allow(clippy::too_many_arguments)]
pub fn score_only_civil_days(
    ephemeris: &Ephemeris,
    zones: &Zones,
    rule: &MuhurtaRule,
    start_ms: i64,
    end_ms: i64,
    location: &GeoLocation,
    options: &MuhurtaScoreOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<MuhurtaScore>, PanchangError> {
    let day_options = PanchangOptions {
        sections: Some(SCORED_SECTIONS.to_vec()),
        compute_end_times: rule.window.is_some(),
        ..day_options(options)
    };
    let mut out = Vec::new();
    let mut days = civil_day_stepper(start_ms, &options.timezone, zones)?;
    loop {
        check_stop(should_stop)?;
        let t = days.next_day()?;
        if t > end_ms {
            break;
        }
        let t = clamp_to_supported(t);
        let Some(panchang) = get_daily_panchang(ephemeris, zones, t, location, &day_options)?
        else {
            continue;
        };
        let result = score_from_panchang(ephemeris, &panchang, rule, options.ayanamsa)?;
        if result.passes || options.include_failures {
            out.push(result);
        }
    }

    out.sort_by_key(|day| std::cmp::Reverse(day.score));
    Ok(out)
}

const DHANU: i32 = 8;
const MEENA: i32 = 11;
const ASHADHA: i32 = 3;
const KARTIKA: i32 = 7;

fn is_chaturmas(amanta_masa: i32, is_adhika: bool, tithi: i32) -> bool {
    match amanta_masa {
        ASHADHA => !is_adhika && tithi >= 10,
        KARTIKA => is_adhika || tithi < 10,
        _ => amanta_masa > ASHADHA && amanta_masa < KARTIKA,
    }
}

/// The Sun's signs at sunrise and at the next one: two on the Hindu day of a Sankranti.
fn solar_months_of(
    ephemeris: &Ephemeris,
    p: &DailyPanchangResult,
    ayanamsa: AyanamsaType,
) -> Result<[i32; 2], PanchangError> {
    let sun = get_sidereal_sun_longitude(ephemeris, p.sun.next_rise.ms(), ayanamsa)?;
    Ok([p.calendar.masa.index, (sun / 30.0).floor() as i32 % 12])
}

const BHADRAPADA: i32 = 5;
/// Further into a window than the search for the end of a tithi can be out, and well inside the shortest one.
const INSIDE_MS: i64 = 60_000;

/// The index of the last of these to have begun by `ms`.
fn running_at<T: DailyAnga>(list: &[T], ms: i64) -> i32 {
    let begun = |anga: &&T| anga.start_ms().is_some_and(|start| start <= ms);
    list.iter().rev().find(begun).unwrap_or(&list[0]).index()
}

/// The first of the longest; `None` when there is none.
fn longest(windows: &[TimePeriod]) -> Option<&TimePeriod> {
    let length = |w: &TimePeriod| w.end.ms() - w.start.ms();
    windows
        .iter()
        .reduce(|best, w| if length(w) > length(best) { w } else { best })
}

fn score_from_panchang(
    ephemeris: &Ephemeris,
    p: &DailyPanchangResult,
    rule: &MuhurtaRule,
    ayanamsa: AyanamsaType,
) -> Result<MuhurtaScore, PanchangError> {
    let tithi_at_sunrise = p.angas.tithis[0].index;
    let nak_at_sunrise = p.angas.nakshatras[0].index;
    let yoga_at_sunrise = p.angas.yogas[0].index;
    let vara_idx = p.angas.vara.index;
    let zeroed = |reason: String, code| Ok(zero(rule, p.date, reason, code));

    let bhadra_mode = rule.bhadra.unwrap_or(match rule.exclude_bhadra {
        true => BhadraMode::Exclude,
        false => BhadraMode::Ignore,
    });

    if bhadra_mode == BhadraMode::Exclude && p.inauspicious.bhadra.is_some() {
        return zeroed("Bhadra Kala active on this day".into(), "bhadra");
    }
    if rule.exclude_ekadashi && (tithi_at_sunrise == 10 || tithi_at_sunrise == 25) {
        return zeroed("Ekadashi tithi at sunrise".into(), "ekadashi");
    }
    if let (true, Some(eclipse)) = (rule.exclude_eclipse, &p.eclipse) {
        return zeroed(format!("Eclipse overlap ({})", eclipse.subtype), "eclipse");
    }
    if rule.exclude_adhika_masa && p.calendar.chandramasa.is_adhika {
        return zeroed("Adhika (intercalary) lunar month".into(), "adhika_masa");
    }
    if let (true, GandaMulaInfo::Active { severity, .. }) =
        (rule.exclude_ganda_mula, &p.inauspicious.ganda_mula)
    {
        return zeroed(format!("Ganda Mula nakshatra ({severity})"), "ganda_mula");
    }
    if let PanchakaInfo::Active {
        r#type,
        is_dosha: true,
        ..
    } = &p.inauspicious.panchaka_info
    {
        if rule.exclude_panchaka {
            return zeroed(format!("Panchaka active ({})", r#type), "panchaka");
        }
    }
    if let Some(required) = rule.require_paksha {
        let paksha = match tithi_at_sunrise < 15 {
            true => Paksha::Shukla,
            false => Paksha::Krishna,
        };
        if paksha != required {
            let reason = format!("paksha is {paksha}, rule requires {required}");
            return zeroed(reason, "paksha");
        }
    }

    let solar_months = match rule.exclude_kharmas || !rule.exclude_solar_months.is_empty() {
        true => Some(solar_months_of(ephemeris, p, ayanamsa)?),
        false => None,
    };
    let solar_month = |wanted: &dyn Fn(i32) -> bool| {
        let mut months = solar_months.into_iter().flatten();
        months.find(|&month| wanted(month))
    };
    let chandramasa = &p.calendar.chandramasa;
    let lunar_month = chandramasa.amanta_index;
    if let (true, Some(month)) = (
        rule.exclude_kharmas,
        solar_month(&|month| month == DHANU || month == MEENA),
    ) {
        let sign = if month == DHANU { "Dhanu" } else { "Meena" };
        return zeroed(format!("Kharmas (Sun in {sign})"), "kharmas");
    }
    if rule.exclude_chaturmas && is_chaturmas(lunar_month, chandramasa.is_adhika, tithi_at_sunrise)
    {
        return zeroed("Chaturmas".into(), "chaturmas");
    }
    if let Some(month) = solar_month(&|month| rule.exclude_solar_months.contains(&month)) {
        return zeroed(format!("excluded solar month ({month})"), "solar_month");
    }
    if rule.exclude_lunar_months.contains(&lunar_month) {
        return zeroed(
            format!("excluded lunar month ({lunar_month})"),
            "lunar_month",
        );
    }
    if rule.exclude_amavasya && tithi_at_sunrise == 29 {
        return zeroed("Amavasya tithi at sunrise".into(), "amavasya");
    }
    if rule.exclude_pitru_paksha
        && lunar_month == BHADRAPADA
        && !chandramasa.is_adhika
        && tithi_at_sunrise >= 15
    {
        return zeroed("Pitru Paksha".into(), "pitru_paksha");
    }

    if rule.exclude_combustion {
        let (sunset, next_sunrise) = (p.sun.set.ms(), p.sun.next_rise.ms());
        for (body, name, code) in [
            (AstaBody::Venus, "Venus", "venus_combust"),
            (AstaBody::Jupiter, "Jupiter", "jupiter_combust"),
        ] {
            if is_asta_day(ephemeris, body, sunset, next_sunrise, &p.location) {
                let reason = format!("{name} is combust, or was or will be within three days");
                return zeroed(reason, code);
            }
        }
    }

    let mut windows = None;
    let (mut tithi, mut nakshatra, mut yoga) = (tithi_at_sunrise, nak_at_sunrise, yoga_at_sunrise);
    if let Some(window) = &rule.window {
        if window
            .varas
            .as_ref()
            .is_some_and(|varas| !varas.contains(&vara_idx))
        {
            return zeroed(format!("weekday not allowed ({vara_idx})"), "weekday");
        }
        let found = muhurta_windows(ephemeris, p, window, ayanamsa)?;
        let Some(inside) = longest(&found).map(|longest| longest.start.ms() + INSIDE_MS) else {
            return zeroed("no time of the day suits".into(), "no_window");
        };
        tithi = running_at(&p.angas.tithis, inside);
        nakshatra = running_at(&p.angas.nakshatras, inside);
        yoga = running_at(&p.angas.yogas, inside);
        windows = Some(found);
    }

    let mut reasons = Vec::new();
    let mut factors = Vec::new();
    let mut score = 50;
    let mut add = |reason: String, code: &'static str, axis, index, delta| {
        score += delta;
        reasons.push(reason);
        factors.push(MuhurtaFactor {
            code: Text::Borrowed(code),
            axis,
            index,
            delta,
        });
    };

    let (at, axis) = (tithi, MuhurtaAxis::Tithi);
    if rule.auspicious_tithis.contains(&at) {
        let reason = format!("auspicious tithi ({at})");
        add(reason, "auspicious_tithi", axis, Some(at), 10);
    } else if rule.inauspicious_tithis.contains(&at) {
        let reason = format!("inauspicious tithi ({at})");
        add(reason, "inauspicious_tithi", axis, Some(at), -15);
    }

    let (at, axis) = (nakshatra, MuhurtaAxis::Nakshatra);
    if rule.auspicious_nakshatras.contains(&at) {
        let reason = format!("auspicious nakshatra ({at})");
        add(reason, "auspicious_nakshatra", axis, Some(at), 10);
    } else if rule.inauspicious_nakshatras.contains(&at) {
        let reason = format!("inauspicious nakshatra ({at})");
        add(reason, "inauspicious_nakshatra", axis, Some(at), -15);
    }

    let (at, axis) = (vara_idx, MuhurtaAxis::Vara);
    if rule.auspicious_varas.contains(&at) {
        let reason = format!("auspicious vara ({at})");
        add(reason, "auspicious_vara", axis, Some(at), 10);
    } else if rule.inauspicious_varas.contains(&at) {
        let reason = format!("inauspicious vara ({at})");
        add(reason, "inauspicious_vara", axis, Some(at), -15);
    }

    let (at, axis) = (yoga, MuhurtaAxis::Yoga);
    if rule.auspicious_yogas.contains(&at) {
        let reason = format!("auspicious yoga ({at})");
        add(reason, "auspicious_yoga", axis, Some(at), 10);
    } else if rule.inauspicious_yogas.contains(&at) {
        let reason = format!("inauspicious yoga ({at})");
        add(reason, "inauspicious_yoga", axis, Some(at), -15);
    }

    if rule.vara_tithi_yogas {
        for vty in compute_vara_tithi_yogas(vara_idx, tithi)? {
            let delta = match vty.polarity {
                VaraTithiYogaPolarity::Auspicious => 10,
                VaraTithiYogaPolarity::Inauspicious => -15,
            };
            let reason = format!("{} yoga (vara x tithi, {})", vty.r#type, vty.polarity);
            let code = match vty.r#type {
                VaraTithiYogaType::Siddha => "vara_tithi_siddha",
                VaraTithiYogaType::Amrita => "vara_tithi_amrita",
                VaraTithiYogaType::Dagdha => "vara_tithi_dagdha",
                VaraTithiYogaType::Visha => "vara_tithi_visha",
                VaraTithiYogaType::Hutasana => "vara_tithi_hutasana",
                VaraTithiYogaType::Krakacha => "vara_tithi_krakacha",
                VaraTithiYogaType::Samvartaka => "vara_tithi_samvartaka",
            };
            add(reason, code, MuhurtaAxis::VaraTithiYoga, None, delta);
        }
    }

    let bhadra_is_cut = rule.window.as_ref().is_some_and(|w| w.exclude_vishti);
    if bhadra_mode == BhadraMode::Penalize && p.inauspicious.bhadra.is_some() && !bhadra_is_cut {
        let reason = "Bhadra Kala active during part of the day".into();
        add(reason, "bhadra", MuhurtaAxis::Karana, None, -15);
    }

    for sy in &p.special_yogas {
        let axis = MuhurtaAxis::SpecialYoga;
        match sy.r#type {
            SpecialYogaType::AmritSiddhi
            | SpecialYogaType::SarvarthaSiddhi
            | SpecialYogaType::RaviPushya
            | SpecialYogaType::GuruPushya => {
                let code = sy.r#type.as_str();
                add(format!("{code} bonus"), code, axis, None, 5);
            }
            SpecialYogaType::Jwalamukhi => {
                let reason = "Jwalamukhi yoga penalty".into();
                add(reason, "jwalamukhi", axis, None, -10);
            }
            _ => {}
        }
    }

    let score = score.clamp(if windows.is_some() { 50 } else { 0 }, 100);
    Ok(MuhurtaScore {
        date: p.date,
        score,
        passes: score >= 50,
        reasons,
        factors,
        windows,
    })
}

fn zero(rule: &MuhurtaRule, date: JsDate, reason: String, code: &'static str) -> MuhurtaScore {
    MuhurtaScore {
        date,
        score: 0,
        passes: false,
        reasons: vec![reason],
        factors: vec![MuhurtaFactor {
            code: code.into(),
            axis: MuhurtaAxis::Exclusion,
            index: None,
            delta: 0,
        }],
        windows: rule.window.as_ref().map(|_| Vec::new()),
    }
}

/// Every scored day in the local calendar year `year`, each queried at its local midnight.
pub fn compute_auspicious_dates_for_year(
    ephemeris: &Ephemeris,
    zones: &Zones,
    year: i32,
    rule: &MuhurtaRule,
    location: &GeoLocation,
    options: &MuhurtaScoreOptions,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<MuhurtaDay>, PanchangError> {
    let (start, end) = local_year_window(year, &options.timezone, zones)?;
    validate_local_year_window(year, start, end)?;
    validate_location(location)?;
    score_civil_days(
        ephemeris,
        zones,
        rule,
        start,
        end,
        location,
        options,
        should_stop,
    )
}

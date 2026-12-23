use std::collections::BTreeMap;

use super::table_file::{to_date_key, validate_languages, validate_years};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon_phase::compute_moon_phases_in_range;
use crate::types::{
    BuildMoonPhasesTableOptions, Language, LocalizedString, MoonPhaseDictEntry, MoonPhaseName,
    MoonPhaseTableMeta, MoonPhasesFile, PackedMoonPhaseEvent, PackedMoonPhaseTableDay,
    PanchangError, Text, Timezone,
};
use crate::utils::timezone::{padded_year_window, resolve_utc_offset};
use crate::utils::zones::Zones;

const DEFAULT_NOTE: &str =
    "Pre-computed Moon-phase table (new / first quarter / full / last quarter). Phases are \
     astronomical instants, the same worldwide; the date column is the instant mapped to \
     the table timezone. New moon = Amavasya, full moon = Purnima. These are precise \
     instants, distinct from the same-named tithis (which are ~24h windows). Times are ISO \
     UTC.";

fn phase_name(lang: Language, phase: MoonPhaseName) -> &'static str {
    match (lang, phase) {
        (Language::En, MoonPhaseName::New) => "New Moon",
        (Language::En, MoonPhaseName::FirstQuarter) => "First Quarter",
        (Language::En, MoonPhaseName::Full) => "Full Moon",
        (Language::En, MoonPhaseName::LastQuarter) => "Last Quarter",
        (Language::Hi, MoonPhaseName::New) => "अमावस्या",
        (Language::Hi, MoonPhaseName::FirstQuarter) => "शुक्ल पक्ष अर्धचंद्र",
        (Language::Hi, MoonPhaseName::Full) => "पूर्णिमा",
        (Language::Hi, MoonPhaseName::LastQuarter) => "कृष्ण पक्ष अर्धचंद्र",
    }
}

fn phase_desc(lang: Language, phase: MoonPhaseName) -> &'static str {
    match (lang, phase) {
        (Language::En, MoonPhaseName::New) => "New moon (Amavasya).",
        (Language::En, MoonPhaseName::FirstQuarter) => "First quarter: waxing half moon.",
        (Language::En, MoonPhaseName::Full) => "Full moon (Purnima).",
        (Language::En, MoonPhaseName::LastQuarter) => "Last quarter: waning half moon.",
        (Language::Hi, MoonPhaseName::New) => "अमावस्या: नया चंद्रमा।",
        (Language::Hi, MoonPhaseName::FirstQuarter) => "शुक्ल पक्ष अर्धचंद्र।",
        (Language::Hi, MoonPhaseName::Full) => "पूर्णिमा: पूर्ण चंद्रमा।",
        (Language::Hi, MoonPhaseName::LastQuarter) => "कृष्ण पक्ष अर्धचंद्र।",
    }
}

fn make_dict_entry(phase: MoonPhaseName, languages: &[Language]) -> MoonPhaseDictEntry {
    let mut name = LocalizedString::new();
    let mut description = LocalizedString::new();
    for &lang in languages {
        name.set(lang, phase_name(lang, phase));
        description.set(lang, phase_desc(lang, phase));
    }
    MoonPhaseDictEntry {
        phase,
        name,
        description: Some(description),
    }
}

/// Moon-phases table for a time zone over an inclusive year range, bucketed by the local date each
/// instant falls on.
pub fn build_moon_phases_table(
    ephemeris: &Ephemeris,
    zones: &Zones,
    opts: &BuildMoonPhasesTableOptions,
) -> Result<MoonPhasesFile, PanchangError> {
    validate_years(opts.start_year, opts.end_year)?;
    validate_languages(&opts.languages)?;
    let offset = opts.timezone_offset_minutes;
    resolve_utc_offset(&Timezone::Offset(offset), 0, zones)?;

    let (window_start, window_end) = padded_year_window(opts.start_year, opts.end_year);

    let events = compute_moon_phases_in_range(ephemeris, window_start, window_end)?;
    // An index into the dictionary is the phase's place in the enum.
    let dict = MoonPhaseName::ALL.iter();
    let dict = dict.map(|&phase| make_dict_entry(phase, &opts.languages));

    let mut by_year: BTreeMap<i32, BTreeMap<String, Vec<PackedMoonPhaseEvent>>> = (opts.start_year
        ..=opts.end_year)
        .map(|year| (year, BTreeMap::new()))
        .collect();

    for ev in &events {
        let (year, date) = to_date_key(ev.time, offset);
        if let Some(date_buckets) = by_year.get_mut(&year) {
            date_buckets
                .entry(date)
                .or_default()
                .push(PackedMoonPhaseEvent {
                    i: ev.phase as i32,
                    t: ev.time.ms(),
                });
        }
    }

    let years = by_year.into_iter().map(|(year, date_buckets)| {
        let days = date_buckets.into_iter();
        let days = days.map(|(date, phases)| PackedMoonPhaseTableDay { date, phases });
        (year, days.collect())
    });
    Ok(MoonPhasesFile {
        meta: MoonPhaseTableMeta {
            format: Some(2),
            reference_location: opts.reference_location.clone(),
            timezone_offset_minutes: offset,
            languages: opts.languages.clone(),
            start_year: opts.start_year,
            end_year: opts.end_year,
            generated_at: opts.generated_at.clone(),
            note: opts.note.clone().map_or(DEFAULT_NOTE.into(), Text::from),
        },
        dict: dict.collect(),
        years: years.collect(),
    })
}

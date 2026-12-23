use std::collections::BTreeMap;

use super::table_file::{to_date_key, validate_languages, validate_years};
use super::yearly::compute_eclipses_in_range;
use crate::astronomy::eclipse::is_eclipse_visible_any_phase;
use crate::astronomy::ephemeris::Ephemeris;
use crate::jsnum::{round, to_text};
use crate::types::{
    BuildEclipsesTableOptions, EclipseInfo, EclipseKind, EclipseSubtype, EclipseSutak,
    EclipseTableEntryRaw, EclipseTableMeta, EclipsesFile, Language, LocalizedString, PanchangError,
    RawEclipseTableDay, Text, Timezone,
};
use crate::utils::cancel::ShouldStop;
use crate::utils::timezone::{padded_year_window, resolve_utc_offset};
use crate::utils::zones::Zones;

const DEFAULT_NOTE: &str =
    "Pre-computed eclipse table. Includes every eclipse observable from the reference \
     location during any phase (eclipsed body above the horizon between first and last \
     contact), so an eclipse already in progress at moon/sunrise or moon/sunset is listed. \
     `visibleAtPeak` flags whether the peak itself is observable. Solar eclipses carry the \
     subtype seen locally. The sutak window is present only for eclipses that warrant it: \
     visible solar (all subtypes) and visible umbral lunar (partial/total). Penumbral \
     lunar eclipses carry no sutak and are not religiously observed (reference almanac / \
     pandit consensus). Times are ISO UTC.";

fn kind_noun(lang: Language, kind: EclipseKind) -> &'static str {
    match (lang, kind) {
        (Language::En, EclipseKind::Solar) => "Solar Eclipse",
        (Language::En, EclipseKind::Lunar) => "Lunar Eclipse",
        (Language::Hi, EclipseKind::Solar) => "सूर्य ग्रहण",
        (Language::Hi, EclipseKind::Lunar) => "चंद्र ग्रहण",
    }
}

fn subtype_adj(lang: Language, subtype: EclipseSubtype) -> &'static str {
    match (lang, subtype) {
        (Language::En, EclipseSubtype::Total) => "Total",
        (Language::En, EclipseSubtype::Partial) => "Partial",
        (Language::En, EclipseSubtype::Annular) => "Annular",
        (Language::En, EclipseSubtype::Penumbral) => "Penumbral",
        (Language::Hi, EclipseSubtype::Total) => "पूर्ण",
        (Language::Hi, EclipseSubtype::Partial) => "आंशिक",
        (Language::Hi, EclipseSubtype::Annular) => "वलयाकार",
        (Language::Hi, EclipseSubtype::Penumbral) => "उपच्छाया",
    }
}

fn localized_name(kind: EclipseKind, subtype: EclipseSubtype, lang: Language) -> String {
    format!("{} {}", subtype_adj(lang, subtype), kind_noun(lang, kind))
}

fn localized_description(
    kind: EclipseKind,
    subtype: EclipseSubtype,
    obscuration: f64,
    lang: Language,
) -> String {
    let name = localized_name(kind, subtype, lang);
    if subtype == EclipseSubtype::Penumbral {
        return match lang {
            Language::Hi => format!("{name}: केवल उपच्छाया छाया; सूतक नहीं।"),
            Language::En => format!("{name}: penumbral shadow only; no sutak."),
        };
    }
    let pct = to_text(round(obscuration * 100.0));
    match lang {
        Language::Hi => format!("{name}: {pct}% ग्रास।"),
        Language::En => format!("{name}: {pct}% obscuration."),
    }
}

fn make_entry(
    e: &EclipseInfo,
    any_phase_visible: bool,
    languages: &[Language],
) -> EclipseTableEntryRaw {
    let (kind, subtype) = (e.kind, e.subtype);

    let mut name = LocalizedString::new();
    let mut description = LocalizedString::new();
    for &lang in languages {
        name.set(lang, localized_name(kind, subtype, lang));
        let text = localized_description(kind, subtype, e.obscuration, lang);
        description.set(lang, text);
    }

    let sutak = match (e.sutak_start, e.sutak_end) {
        (Some(start), Some(end)) if any_phase_visible && subtype != EclipseSubtype::Penumbral => {
            Some(EclipseSutak {
                start: start.to_string(),
                end: end.to_string(),
            })
        }
        _ => None,
    };
    EclipseTableEntryRaw {
        name,
        kind,
        subtype,
        start: e.start.to_string(),
        peak: e.peak.to_string(),
        end: e.end.to_string(),
        obscuration: e.obscuration,
        magnitude: e.magnitude,
        visible_from_location: any_phase_visible,
        visible_at_peak: e.visible_from_location,
        description: Some(description),
        sutak,
    }
}

/// Eclipse table for a location over an inclusive year range, bucketed by local peak date.
pub fn build_eclipses_table(
    ephemeris: &Ephemeris,
    zones: &Zones,
    opts: &BuildEclipsesTableOptions,
    should_stop: ShouldStop<'_>,
) -> Result<EclipsesFile, PanchangError> {
    validate_years(opts.start_year, opts.end_year)?;
    validate_languages(&opts.languages)?;
    let offset = opts.timezone_offset_minutes;
    resolve_utc_offset(&Timezone::Offset(offset), 0, zones)?;

    let (window_start, window_end) = padded_year_window(opts.start_year, opts.end_year);

    let location = &opts.location;
    let eclipses =
        compute_eclipses_in_range(ephemeris, window_start, window_end, location, should_stop)?;

    let mut by_year: BTreeMap<i32, BTreeMap<String, Vec<EclipseTableEntryRaw>>> = (opts.start_year
        ..=opts.end_year)
        .map(|year| (year, BTreeMap::new()))
        .collect();

    for e in &eclipses {
        let any_phase = is_eclipse_visible_any_phase(ephemeris, e, location);
        if opts.visible_only && !any_phase {
            continue;
        }
        let (year, date) = to_date_key(e.peak, offset);
        if let Some(date_buckets) = by_year.get_mut(&year) {
            let entry = make_entry(e, any_phase, &opts.languages);
            date_buckets.entry(date).or_default().push(entry);
        }
    }

    let years = by_year.into_iter().map(|(year, date_buckets)| {
        let days = date_buckets.into_iter();
        let days = days.map(|(date, eclipses)| RawEclipseTableDay { date, eclipses });
        (year, days.collect())
    });
    Ok(EclipsesFile {
        meta: EclipseTableMeta {
            reference_location: opts.reference_location.clone(),
            latitude: location.latitude,
            longitude: location.longitude,
            timezone_offset_minutes: offset,
            visible_only: opts.visible_only,
            languages: opts.languages.clone(),
            start_year: opts.start_year,
            end_year: opts.end_year,
            generated_at: opts.generated_at.clone(),
            note: opts.note.clone().map_or(DEFAULT_NOTE.into(), Text::from),
        },
        years: years.collect(),
    })
}

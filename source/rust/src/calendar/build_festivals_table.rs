use std::collections::{BTreeMap, HashMap};

use super::table_file::{to_date_key, validate_languages, validate_years};
use super::yearly::compute_festivals_in_range;
use crate::astronomy::ephemeris::Ephemeris;
use crate::types::{
    BuildFestivalsTableOptions, FestivalDictEntry, FestivalTableMeta, FestivalType, FestivalsFile,
    LocalizedString, PackedFestivalTableDay, PanchangError, PanchangErrorCode, Text, Timezone,
    YearlyListingOptions,
};
use crate::utils::cancel::ShouldStop;
use crate::utils::timezone::utc_date_ms;
use crate::utils::zones::Zones;

const DEFAULT_NOTE: &str =
    "Pre-computed festival table. Eclipses are excluded because visibility is \
     location-dependent; use getUpcomingEclipses for those.";

/// Dedups on the whole tuple: a description is not a function of the key (Raksha Bandhan's varies).
#[derive(Default)]
struct FestivalDictionary {
    entries: Vec<FestivalDictEntry>,
    index: HashMap<FestivalDictEntry, i32>,
}

impl FestivalDictionary {
    fn intern(&mut self, entry: FestivalDictEntry) -> i32 {
        if let Some(&seen) = self.index.get(&entry) {
            return seen;
        }
        let next = self.entries.len() as i32;
        self.entries.push(entry.clone());
        self.index.insert(entry, next);
        next
    }
}

/// Dictionary-encoded festival table for an inclusive year range; eclipses are dropped.
pub fn build_festivals_table(
    ephemeris: &Ephemeris,
    zones: &Zones,
    opts: &BuildFestivalsTableOptions,
    should_stop: ShouldStop<'_>,
) -> Result<FestivalsFile, PanchangError> {
    validate_years(opts.start_year, opts.end_year)?;
    validate_languages(&opts.languages)?;

    let mut years = BTreeMap::new();
    let mut dict = FestivalDictionary::default();

    for year in opts.start_year..=opts.end_year {
        let days = build_year(ephemeris, zones, year, opts, &mut dict, should_stop)?;
        years.insert(year, days);
    }

    Ok(FestivalsFile {
        meta: FestivalTableMeta {
            format: Some(2),
            reference_location: opts.reference_location.clone(),
            latitude: opts.location.latitude,
            longitude: opts.location.longitude,
            timezone_offset_minutes: opts.timezone_offset_minutes,
            ayanamsa: opts.ayanamsa.as_str().into(),
            masa_system: opts.masa_system.as_str().into(),
            region: opts.region.as_str().into(),
            languages: opts.languages.clone(),
            start_year: opts.start_year,
            end_year: opts.end_year,
            generated_at: opts.generated_at.clone(),
            note: opts.note.clone().map_or(DEFAULT_NOTE.into(), Text::from),
        },
        dict: dict.entries,
        years,
    })
}

fn build_year(
    ephemeris: &Ephemeris,
    zones: &Zones,
    year: i32,
    opts: &BuildFestivalsTableOptions,
    dict: &mut FestivalDictionary,
    should_stop: ShouldStop<'_>,
) -> Result<Vec<PackedFestivalTableDay>, PanchangError> {
    let offset = opts.timezone_offset_minutes;
    let west_shift = i64::from(offset.min(0)) * 60_000;
    let start = utc_date_ms(year, 0, 1) - west_shift;
    let end = utc_date_ms(year, 11, 31) - west_shift;

    let mut runs = Vec::new();
    for &language in &opts.languages {
        let options = YearlyListingOptions {
            timezone: Timezone::Offset(offset),
            ayanamsa: opts.ayanamsa,
            masa_system: opts.masa_system,
            region: opts.region,
            language,
        };
        let location = &opts.location;
        runs.push(compute_festivals_in_range(
            ephemeris,
            zones,
            start,
            end,
            location,
            &options,
            should_stop,
        )?);
    }

    let len = runs[0].len();
    for (language, run) in opts.languages.iter().zip(&runs) {
        if run.len() != len {
            return Err(PanchangError::new(
                format!(
                    "language-run length mismatch for {year}: {}={len} {language}={}",
                    opts.languages[0],
                    run.len()
                ),
                PanchangErrorCode::InvalidInput,
            ));
        }
    }

    // The dates sort as text here and in JavaScript alike.
    let mut by_date: BTreeMap<String, Vec<i32>> = BTreeMap::new();
    for i in 0..len {
        let base = &runs[0][i];
        if base.festival.r#type == FestivalType::Eclipse {
            continue;
        }

        let mut name = LocalizedString::new();
        let mut description: Option<LocalizedString> = None;
        for (&language, run) in opts.languages.iter().zip(&runs) {
            let f = &run[i].festival;
            name.set(language, f.name.clone());
            if let Some(text) = f.description.clone().filter(|text| !text.is_empty()) {
                { description.get_or_insert_with(LocalizedString::new) }.set(language, text);
            }
        }

        let entry = FestivalDictEntry {
            key: base.festival.key.clone(),
            r#type: base.festival.r#type,
            name,
            description,
        };
        let (_, date) = to_date_key(base.date, offset);
        by_date.entry(date).or_default().push(dict.intern(entry));
    }

    let days = by_date.into_iter();
    Ok(days
        .map(|(date, festivals)| PackedFestivalTableDay { date, festivals })
        .collect())
}

use std::collections::{BTreeMap, HashMap};

use super::engine::score_only_civil_days;
use crate::astronomy::ephemeris::Ephemeris;
use crate::calendar::table_file::{to_date_key, validate_years};
use crate::types::{
    BuildMuhurtaTableOptions, MuhurtaFactor, MuhurtaFile, MuhurtaScoreOptions, MuhurtaTableMeta,
    PackedMuhurtaTableDay, PanchangError, Text, Timezone,
};
use crate::utils::cancel::ShouldStop;
use crate::utils::timezone::utc_date_ms;
use crate::utils::validation::{validate_local_year_window, validate_location};
use crate::utils::zones::Zones;

const DEFAULT_NOTE: &str =
    "Pre-computed muhurta table for one occasion at one location. Scores are location- and \
     rule-dependent, so a table built for one place and rule says nothing about another.";

#[derive(Default)]
struct FactorDictionary {
    entries: Vec<MuhurtaFactor>,
    index: HashMap<MuhurtaFactor, i32>,
}

impl FactorDictionary {
    fn intern(&mut self, f: MuhurtaFactor) -> i32 {
        if let Some(&seen) = self.index.get(&f) {
            return seen;
        }
        let next = self.entries.len() as i32;
        self.entries.push(f.clone());
        self.index.insert(f, next);
        next
    }
}

/// Muhurta table for one rule, location and year range.
pub fn build_muhurta_table(
    ephemeris: &Ephemeris,
    zones: &Zones,
    opts: &BuildMuhurtaTableOptions,
    should_stop: ShouldStop<'_>,
) -> Result<MuhurtaFile, PanchangError> {
    let (rule, location) = (&opts.rule, &opts.location);
    let offset = opts.timezone_offset_minutes;

    validate_location(location)?;
    validate_years(opts.start_year, opts.end_year)?;

    let mut dict = FactorDictionary::default();
    let mut years = BTreeMap::new();

    for year in opts.start_year..=opts.end_year {
        let shift = i64::from(offset) * 60_000;
        let start = utc_date_ms(year, 0, 1) - shift;
        // The largest `i32` has no next year.
        let end = utc_date_ms(year.saturating_add(1), 0, 1) - 1 - shift;
        validate_local_year_window(year, start, end)?;

        let options = MuhurtaScoreOptions {
            ayanamsa: opts.ayanamsa,
            masa_system: opts.masa_system,
            language: opts.language,
            include_failures: true,
            ..MuhurtaScoreOptions::new(Timezone::Offset(offset))
        };
        let scored = score_only_civil_days(
            ephemeris,
            zones,
            rule,
            start,
            end,
            location,
            &options,
            should_stop,
        )?;

        // The dictionary is filled from the best day down, before the days are put in order.
        let mut days = Vec::new();
        for day in scored {
            if !opts.include_failures && !day.passes {
                continue;
            }
            let (_, date) = to_date_key(day.date, offset);
            days.push(PackedMuhurtaTableDay {
                date,
                s: day.score,
                p: i32::from(day.passes),
                f: day.factors.into_iter().map(|f| dict.intern(f)).collect(),
            });
        }
        days.sort_by(|a, b| a.date.cmp(&b.date));
        years.insert(year, days);
    }

    Ok(MuhurtaFile {
        meta: MuhurtaTableMeta {
            format: 2,
            occasion: rule.occasion.clone(),
            reference_location: opts.reference_location.clone(),
            latitude: location.latitude,
            longitude: location.longitude,
            timezone_offset_minutes: offset,
            ayanamsa: opts.ayanamsa.as_str().into(),
            masa_system: opts.masa_system.as_str().into(),
            start_year: opts.start_year,
            end_year: opts.end_year,
            include_failures: opts.include_failures,
            generated_at: opts.generated_at.clone(),
            note: opts.note.clone().map_or(DEFAULT_NOTE.into(), Text::from),
            occasion_name: rule.name.clone(),
        },
        dict: dict.entries,
        years,
    })
}

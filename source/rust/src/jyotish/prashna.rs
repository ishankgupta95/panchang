use super::charts::compute_rashi_chart;
use crate::astronomy::ephemeris::Ephemeris;
use crate::types::{
    AyanamsaType, BirthChart, BirthChartOptions, GeoLocation, HouseSystem, PanchangError,
};

/// Prashna (horary) chart for the moment a question is asked, with KP defaults (`PlacidusKp` houses,
/// `Krishnamurti` ayanamsa) that `options` can override.
pub fn compute_prashna_chart(
    ephemeris: &Ephemeris,
    question_moment: i64,
    location: &GeoLocation,
    options: &BirthChartOptions,
) -> Result<BirthChart, PanchangError> {
    let prashna_options = BirthChartOptions {
        house_system: options.house_system.or(Some(HouseSystem::PlacidusKp)),
        ayanamsa: options.ayanamsa.or(Some(AyanamsaType::Krishnamurti)),
        ..*options
    };
    compute_rashi_chart(ephemeris, question_moment, location, &prashna_options)
}

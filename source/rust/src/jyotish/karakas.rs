use crate::types::{
    BirthChart, GrahaName, Jaimini8Karakas, JaiminiKarakas, Karaka8Name, KarakaName, PanchangError,
    PanchangErrorCode,
};

/// Chara (movable) Jaimini Karakas, the 7-Karaka Parashara variant of BPHS Ch. 32: grahas ranked by
/// descending `degree_in_rashi`, highest first; Rahu and Ketu are not in it. `INVALID_INPUT` when the chart
/// lacks one of the seven.
pub fn compute_jaimini_karakas(chart: &BirthChart) -> Result<JaiminiKarakas, PanchangError> {
    let ranked = rank(chart, &GrahaName::ALL[..7])?;
    Ok(KarakaName::ALL.iter().copied().zip(ranked).collect())
}

/// The 8-Karaka variant (Upadesa Sutras Ch. 1, per Sanjay Rath): what the TypeScript does for
/// `{ variant: '8-jaimini' }`. It adds Rahu with its degree reversed, 30 - deg, for its permanent
/// retrogression, and makes Pitrukaraka the 5th role.
pub fn compute_jaimini8_karakas(chart: &BirthChart) -> Result<Jaimini8Karakas, PanchangError> {
    let ranked = rank(chart, &GrahaName::ALL[..8])?;
    Ok(Karaka8Name::ALL.iter().copied().zip(ranked).collect())
}

/// `grahas` in Parashara order, which doubles as the tie-break of the stable sort on equal degrees. Rahu is
/// last, so it loses every tie.
fn rank(chart: &BirthChart, grahas: &[GrahaName]) -> Result<Vec<GrahaName>, PanchangError> {
    let mut ranked = Vec::with_capacity(grahas.len());
    for &graha in grahas {
        let placement = chart.planets.iter().rfind(|p| p.planet == graha);
        let degree = placement.map_or(f64::NAN, |p| p.degree_in_rashi);
        // No order has a place for NaN.
        if degree.is_nan() {
            return Err(PanchangError::new(
                format!("the chart has no degree for {graha}"),
                PanchangErrorCode::InvalidInput,
            ));
        }
        let degree = if graha == GrahaName::Rahu {
            30.0 - degree
        } else {
            degree
        };
        ranked.push((graha, degree));
    }
    ranked.sort_by(|(_, a), (_, b)| b.partial_cmp(a).expect("no NaN"));
    Ok(ranked.into_iter().map(|(graha, _)| graha).collect())
}

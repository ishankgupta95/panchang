use super::matching_tables::{NAISARGIKA_MAITRI, RASHI_LORD};
use crate::types::{Dignity, GrahaName, PanchangError, PanchangErrorCode};

// These four are in the order of `GrahaName`.

/// BPHS ch. 3.
const EXALTATION: [i32; 9] = [
    0, 1, 9, 5, 3, 11, 6, //
    1, // Rahu; some traditions: Gemini
    7, // Ketu; some traditions: Sagittarius
];

const DEBILITATION: [i32; 9] = [6, 7, 3, 11, 9, 5, 0, 7, 1];

/// BPHS ch. 3.
const MOOLATRIKONA: [Option<i32>; 9] = [
    Some(4),
    Some(1),
    Some(0),
    Some(5),
    Some(8),
    Some(6),
    Some(10),
    None,
    None,
];

const OWN_RASHIS: [&[i32]; 9] = [
    &[4],
    &[3],
    &[0, 7],
    &[2, 5],
    &[8, 11],
    &[1, 6],
    &[9, 10],
    &[], // Rahu/Ketu have no own sign in classical Vedic
    &[],
];

/// Dignity of a graha in a rashi (0 = Mesha … 11 = Meena, and any other is an error); friend / neutral /
/// enemy come from the rashi lord's Naisargika Maitri (BPHS ch. 4).
pub fn compute_dignity(graha: GrahaName, rashi: i32) -> Result<Dignity, PanchangError> {
    if !(0..12).contains(&rashi) {
        return Err(PanchangError::new(
            format!("rashi must be integer in [0, 11], got {rashi}"),
            PanchangErrorCode::InvalidInput,
        ));
    }

    let graha_idx = graha as usize;
    if EXALTATION[graha_idx] == rashi {
        return Ok(Dignity::Exalted);
    }
    if DEBILITATION[graha_idx] == rashi {
        return Ok(Dignity::Debilitated);
    }
    if MOOLATRIKONA[graha_idx] == Some(rashi) {
        return Ok(Dignity::Moolatrikona);
    }
    if OWN_RASHIS[graha_idx].contains(&rashi) {
        return Ok(Dignity::Own);
    }

    // Rahu and Ketu have no row in the 7-planet table.
    let Some(friendships) = NAISARGIKA_MAITRI.get(graha_idx) else {
        return Ok(Dignity::Neutral);
    };
    let lord_idx = RASHI_LORD[rashi as usize] as usize;
    if graha_idx == lord_idx {
        return Ok(Dignity::Own);
    }
    Ok(match friendships[lord_idx] {
        1 => Dignity::Friend,
        -1 => Dignity::Enemy,
        _ => Dignity::Neutral,
    })
}

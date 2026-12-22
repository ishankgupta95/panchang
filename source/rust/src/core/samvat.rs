use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::new_moon::bounding_new_moons;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::types::{AyanamsaType, JsDate, PanchangError, SamvatInfo};
use crate::utils::timezone::utc_date_ms;
use crate::utils::validation::{validate_date, Years};

const DAY_MS: i64 = 86_400_000;

#[rustfmt::skip]
const SAMVATSARA_NAMES: [&str; 60] = [
    "Prabhava", "Vibhava", "Shukla", "Pramoda", "Prajapati", "Angirasa",
    "Shrimukha", "Bhava", "Yuva", "Dhata", "Ishvara", "Bahudhanya",
    "Pramathi", "Vikrama", "Vrisha", "Chitrabhanu", "Svabhanu", "Tarana",
    "Parthiva", "Vyaya", "Sarvajit", "Sarvadhari", "Virodhi", "Vikriti",
    "Khara", "Nandana", "Vijaya", "Jaya", "Manmatha", "Durmukhi",
    "Hevilambi", "Vilambi", "Vikari", "Sharvari", "Plava", "Shubhakrit",
    "Shobhakrit", "Krodhi", "Vishvavasu", "Parabhava", "Plavanga", "Kilaka",
    "Saumya", "Sadharana", "Virodhakrit", "Paridhavi", "Pramadi", "Ananda",
    "Rakshasa", "Nala", "Pingala", "Kalayukta", "Siddharthi", "Raudra",
    "Durmati", "Dundubhi", "Rudhirodgari", "Raktakshi", "Krodhana", "Akshaya",
];

/// The Chaitra new moon opening the lunar year: the last one before Mesha Sankranti.
pub fn chaitra_new_moon(ephemeris: &Ephemeris, greg_year: i32) -> Result<i64, PanchangError> {
    ephemeris.chaitra_new_moon(greg_year, || {
        let mut reference = utc_date_ms(greg_year, 0, 20);
        for _ in 0..6 {
            let next = bounding_new_moons(ephemeris, reference)?.next;
            let sun = get_sidereal_sun_longitude(ephemeris, next, AyanamsaType::Lahiri)?;
            if (330.0..360.0).contains(&sun) {
                return Ok(next);
            }
            reference = next + DAY_MS;
        }
        Ok(utc_date_ms(greg_year, 2, 22)) // fallback; should not be hit
    })
}

/// Both eras turn over at Chaitra Shukla Pratipada; the +9 / +11 name offsets encode the 13-position
/// gap between the northern and southern samvatsara lists.
pub fn compute_samvat(ephemeris: &Ephemeris, ms: i64) -> Result<SamvatInfo, PanchangError> {
    validate_date(ms, Years::Any)?;
    let greg_year = JsDate::from_ms(ms).utc_full_year();
    let past_new_year = ms >= chaitra_new_moon(ephemeris, greg_year)?;

    let vikram_samvat = greg_year + if past_new_year { 57 } else { 56 };
    let shaka_samvat = greg_year + if past_new_year { -78 } else { -79 };
    let name = |n: i32| SAMVATSARA_NAMES[n.rem_euclid(60) as usize].into();

    Ok(SamvatInfo {
        vikram_samvat,
        shaka_samvat,
        vikram_samvatsara: name(vikram_samvat + 9),
        shaka_samvatsara: name(shaka_samvat + 11),
    })
}

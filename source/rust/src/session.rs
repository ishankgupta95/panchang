use crate::astronomy::ephemeris::Ephemeris;
use crate::core::panchang::{get_daily_panchang, get_instant_panchang};
use crate::types::{
    DailyPanchangResult, GeoLocation, InstantPanchangOptions, InstantPanchangResult, JsDate,
    PanchangError, PanchangOptions,
};
use crate::utils::zones::Zones;

/// Where the calculations are made. It keeps what several of them need, such as the Moon's path over a
/// month, so days near each other are faster on one session than on one each. What it keeps never changes
/// a result, and it stops growing at a few megabytes.
///
/// Threads can share one by reference: it needs no lock around it.
///
/// ```
/// use panchang::types::*;
/// use panchang::Session;
///
/// let session = Session::new();
/// let pune = GeoLocation { latitude: 18.52, longitude: 73.86, elevation: None };
/// // 4 July 2025, on a clock 330 minutes ahead of UTC.
/// let date = JsDate::from_ms(1_751_587_200_000);
/// let day = session.daily_panchang(date, &pune, &PanchangOptions::new(330))?;
/// // `None` is a day with no sunrise, near the poles.
/// let day = day.expect("Pune has a sunrise every day");
/// assert_eq!(day.angas.tithis[0].name, "Shukla Navami");
/// # Ok::<(), PanchangError>(())
/// ```
pub struct Session {
    ephemeris: Ephemeris,
    zones: Zones,
}

impl Default for Session {
    fn default() -> Session {
        Session::new()
    }
}

impl Session {
    /// With the time zones of the system.
    pub fn new() -> Session {
        Session {
            ephemeris: Ephemeris::new(),
            zones: Zones::system(),
        }
    }

    /// The full Hindu Panchang for one local sunrise → next sunrise day. `date` is any instant in the
    /// local calendar day wanted; the time is ignored.
    ///
    /// `None` when the Hindu day cannot be formed: the local calendar day holds no sunrise (polar night or
    /// polar day, including the day each ends, or a fixed offset far from the location's solar time), or
    /// no sunset and next sunrise follow within two days (the last day before polar night or polar day).
    pub fn daily_panchang(
        &self,
        date: JsDate,
        location: &GeoLocation,
        options: &PanchangOptions,
    ) -> Result<Option<DailyPanchangResult>, PanchangError> {
        get_daily_panchang(&self.ephemeris, &self.zones, date.ms(), location, options)
    }

    /// The Panchang elements active at a single instant, not over a sunrise-to-sunrise day.
    ///
    /// `None` when the last sunrise at or before the instant, which gives the vara, cannot be settled:
    /// none falls in the 26 h before it, or the last one is not followed by another within two days
    /// (polar night or polar day).
    pub fn instant_panchang(
        &self,
        date: JsDate,
        location: &GeoLocation,
        options: &InstantPanchangOptions,
    ) -> Result<Option<InstantPanchangResult>, PanchangError> {
        get_instant_panchang(&self.ephemeris, date.ms(), location, options)
    }
}

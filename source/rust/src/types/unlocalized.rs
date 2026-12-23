//! Results before they have local times: `Unlocalized` of `types/elements.ts`, one type for each use.

use super::{BhadraLocation, ChoghadiyaQuality, DayNightSegment, JsDate, Text};
use crate::json_writer::{json_object, JsonWriter, WriteJson};

/// `TimePeriod` before it has local times.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UtcWindow {
    /// The start instant.
    pub start: JsDate,
    /// The end instant.
    pub end: JsDate,
}

json_object!(UtcWindow {
    "start": start,
    "end": end,
});

#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedDurMuhurtaPeriod {
    pub start: JsDate,
    pub end: JsDate,
    pub segment: DayNightSegment,
}

json_object!(UnlocalizedDurMuhurtaPeriod {
    "start": start,
    "end": end,
    "segment": segment,
});

#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedChoghadiyaSlot {
    pub start: JsDate,
    pub end: JsDate,
    pub index: i32,
    pub name: Text,
    pub quality: ChoghadiyaQuality,
    pub quality_name: Text,
}

json_object!(UnlocalizedChoghadiyaSlot {
    "start": start,
    "end": end,
    "index": index,
    "name": name,
    "quality": quality,
    "qualityName": quality_name,
});

/// One Do Ghati Muhurta slot before the local time strings are added: the form `do_ghati` returns
/// inside `UnlocalizedDoGhatiInfo`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedDoGhatiSlot {
    /// The slot start.
    pub start: JsDate,
    /// The slot end; the last slot of a half ends exactly at sunset (day) or the next sunrise
    /// (night).
    pub end: JsDate,
    /// The slot's place in the fixed 30-name Do Ghati sequence: 0 to 14 are the day slots (0 =
    /// Rudra through 14 = Bhaga) and 15 to 29 the night slots (15 = Ishwara through 29 = Samirana).
    pub index: i32,
    /// The deity name for `index` in the requested language.
    pub name: Text,
    /// The fixed quality of the name: `ChoghadiyaQuality::Auspicious` or
    /// `ChoghadiyaQuality::Inauspicious`, never `ChoghadiyaQuality::Neutral`.
    pub quality: ChoghadiyaQuality,
    /// Quality rendered in the requested language.
    pub quality_name: Text,
}

json_object!(UnlocalizedDoGhatiSlot {
    "start": start,
    "end": end,
    "index": index,
    "name": name,
    "quality": quality,
    "qualityName": quality_name,
});

/// One Gowri Panchangam slot before the local time strings are added: the form `gowri_panchangam`
/// returns inside `UnlocalizedGowriInfo`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedGowriSlot {
    /// The slot start.
    pub start: JsDate,
    /// The slot end; the last slot of a half ends exactly at sunset (day) or the next sunrise
    /// (night).
    pub end: JsDate,
    /// The position in the 8-name Gowri cycle, 0 = Udyog, 1 = Amrit, 2 = roga, 3 = Laabh, 4 =
    /// Shubh, 5 = Kaal, 6 = Dhan, 7 = Chal.
    pub index: i32,
    /// The Gowri name for `index` in the requested language.
    pub name: Text,
    /// The fixed quality of the name: `ChoghadiyaQuality::Auspicious` or
    /// `ChoghadiyaQuality::Inauspicious`, never `ChoghadiyaQuality::Neutral`.
    pub quality: ChoghadiyaQuality,
    /// Quality rendered in the requested language.
    pub quality_name: Text,
}

json_object!(UnlocalizedGowriSlot {
    "start": start,
    "end": end,
    "index": index,
    "name": name,
    "quality": quality,
    "qualityName": quality_name,
});

#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedHoraSlot {
    pub start: JsDate,
    pub end: JsDate,
    pub planet_index: i32,
    pub planet: Text,
}

json_object!(UnlocalizedHoraSlot {
    "start": start,
    "end": end,
    "planetIndex": planet_index,
    "planet": planet,
});

/// The slots of a day and its night.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedInfo<T> {
    /// From sunrise to sunset.
    pub day: Vec<T>,
    /// From sunset to the next sunrise.
    pub night: Vec<T>,
}

impl<T: WriteJson> WriteJson for UnlocalizedInfo<T> {
    fn write_json(&self, out: &mut JsonWriter) {
        out.begin_object();
        out.key("day");
        self.day.write_json(out);
        out.key("night");
        self.night.write_json(out);
        out.end_object();
    }
}

#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedBhadraVasaSegment {
    pub start: JsDate,
    pub end: JsDate,
    pub location: BhadraLocation,
    pub location_name: Text,
}

json_object!(UnlocalizedBhadraVasaSegment {
    "start": start,
    "end": end,
    "location": location,
    "locationName": location_name,
});

#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UnlocalizedBhadraInfo {
    pub start: JsDate,
    pub end: JsDate,
    pub location: BhadraLocation,
    pub location_name: Text,
    pub vasa: Vec<UnlocalizedBhadraVasaSegment>,
    pub is_active: bool,
}

json_object!(UnlocalizedBhadraInfo {
    "start": start,
    "end": end,
    "location": location,
    "locationName": location_name,
    "vasa": vasa,
    "isActive": is_active,
});

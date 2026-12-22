//! Results before they have local times: `Unlocalized` of `types/elements.ts`, one type for each use.

use super::{BhadraLocation, ChoghadiyaQuality, DayNightSegment, JsDate, Text};
use crate::json_writer::json_object;

/// [`TimePeriod`] before it has local times.
#[derive(Clone, Debug, PartialEq)]
pub struct UtcWindow {
    pub start: JsDate,
    pub end: JsDate,
}

json_object!(UtcWindow {
    "start": start,
    "end": end,
});

#[derive(Clone, Debug, PartialEq)]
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

#[derive(Clone, Debug, PartialEq)]
pub struct UnlocalizedDoGhatiSlot {
    pub start: JsDate,
    pub end: JsDate,
    pub index: i32,
    pub name: Text,
    pub quality: ChoghadiyaQuality,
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

#[derive(Clone, Debug, PartialEq)]
pub struct UnlocalizedGowriSlot {
    pub start: JsDate,
    pub end: JsDate,
    pub index: i32,
    pub name: Text,
    pub quality: ChoghadiyaQuality,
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

#[derive(Clone, Debug, PartialEq)]
pub struct UnlocalizedInfo<T> {
    pub day: Vec<T>,
    pub night: Vec<T>,
}

#[derive(Clone, Debug, PartialEq)]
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

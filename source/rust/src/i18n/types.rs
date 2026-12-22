//! GENERATED FILE: do not edit. Written from `source/ts/src/i18n/types.ts` by
//! `bash generate/tables/tables.sh`.

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct KaranaNames {
    pub movable: [&'static str; 7],
    pub fixed: [&'static str; 4],
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct VaraName {
    pub name: &'static str,
    pub short: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct PakshaNames {
    pub shukla: &'static str,
    pub krishna: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SpecialYogaNames {
    pub amrit_siddhi: &'static str,
    pub sarvartha_siddhi: &'static str,
    pub ravi_pushya: &'static str,
    pub guru_pushya: &'static str,
    pub dwipushkar: &'static str,
    pub tripushkar: &'static str,
    pub jwalamukhi: &'static str,
    pub aadal: &'static str,
    pub vidaal: &'static str,
    pub ravi: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct ChandraBalamNames {
    pub shubha: &'static str,
    pub ashubha: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct TarabalaNames {
    pub janma: &'static str,
    pub sampat: &'static str,
    pub vipat: &'static str,
    pub kshema: &'static str,
    pub pratyari: &'static str,
    pub sadhaka: &'static str,
    pub vadha: &'static str,
    pub mitra: &'static str,
    pub ati_mitra: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct QualityNames {
    pub auspicious: &'static str,
    pub inauspicious: &'static str,
    pub neutral: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct BhadraLocationNames {
    pub earth: &'static str,
    pub heaven: &'static str,
    pub paatal: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct PanchakaTypeNames {
    pub roga: &'static str,
    pub raja: &'static str,
    pub agni: &'static str,
    pub chora: &'static str,
    pub mrityu: &'static str,
    pub samanya: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct EclipseKindNames {
    pub solar: &'static str,
    pub lunar: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct EclipseSubtypeNames {
    pub partial: &'static str,
    pub total: &'static str,
    pub annular: &'static str,
    pub penumbral: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct EclipseVisibilityNames {
    pub visible: &'static str,
    pub not_visible: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct EclipseTranslations {
    /// `{subtype}`, `{kind}`, `{percent}`, `{visibility}` are substituted.
    pub template: &'static str,
    pub kind: EclipseKindNames,
    pub subtype: EclipseSubtypeNames,
    pub visibility: EclipseVisibilityNames,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct MiscNames {
    pub purnima: &'static str,
    pub amavasya: &'static str,
    pub adhika: &'static str,
    pub ekadashi: &'static str,
    pub pradosha: &'static str,
    pub sankranti: &'static str,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct PanchangTranslations {
    pub tithi_names: [&'static str; 14],
    pub nakshatra_names: [&'static str; 27],
    pub yoga_names: [&'static str; 27],
    pub karana_names: KaranaNames,
    pub vara_names: [VaraName; 7],
    pub paksha_names: PakshaNames,
    pub masa_names: [&'static str; 12],
    pub chandra_masa_names: [&'static str; 12],
    pub choghadiya_names: [&'static str; 7],
    pub gowri_names: [&'static str; 8],
    /// 30 entries: 0-14 daytime, 15-29 nighttime.
    pub do_ghati_names: [&'static str; 30],
    /// Chaldean order: Sun, Venus, Mercury, Moon, Saturn, Jupiter, Mars
    pub graha_names: [&'static str; 7],
    pub special_yoga_names: SpecialYogaNames,
    /// 28 entries, 0 = Ananda … 27 = Vardhamana.
    pub anandadi_yoga_names: [&'static str; 28],
    pub chandra_balam_names: ChandraBalamNames,
    pub tarabala_names: TarabalaNames,
    pub quality_names: QualityNames,
    pub bhadra_location_names: BhadraLocationNames,
    pub panchaka_type_names: PanchakaTypeNames,
    pub eclipse: EclipseTranslations,
    pub festival_names: &'static [(&'static str, &'static str)],
    pub misc: MiscNames,
}

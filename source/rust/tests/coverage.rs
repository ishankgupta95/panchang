//! Every name the npm package exports has a public one here or a written reason, and every public name here
//! that TypeScript lacks has one too. This is outside the crate, so the compiler finds a name that a user
//! could not reach.

use std::collections::{BTreeMap, BTreeSet};
use std::path::PathBuf;

use panchang::types::*;
use panchang::*;

macro_rules! ported_values {
    ($($typescript:literal => $path:path,)*) => {
        &[$({
            #[allow(unused_imports)]
            use $path as _;
            ($typescript, stringify!($path))
        }),*]
    };
}

macro_rules! ported_methods {
    ($($typescript:literal => $path:path,)*) => {
        &[$({ let _ = $path; ($typescript, stringify!($path)) }),*]
    };
}

macro_rules! ported_types {
    ($($typescript:literal => $type:ident,)*) => {
        &[$({ fn _exists(_: &$type) {} ($typescript, stringify!($type)) }),*]
    };
}

/// The methods of a session, by their TypeScript names.
const METHODS: &[(&str, &str)] = ported_methods! {
    "getDailyPanchang" => Session::daily_panchang,
    "getInstantPanchang" => Session::instant_panchang,
    "computePlanetaryPositions" => Session::planetary_positions,
    "computeVimshottariDashaFromBirth" => Session::vimshottari_dasha_from_birth,
    "computeCharaDasha" => Session::chara_dasha,
    "computeNarayanDasha" => Session::narayan_dasha,
    "computeLagna" => Session::lagna,
    "computeBhava" => Session::bhava,
    "computeRashiChart" => Session::rashi_chart,
    "computeNavamsa" => Session::navamsa,
    "computeDivisionalChart" => Session::divisional_chart,
    "computeSadeSati" => Session::sade_sati,
    "computeShadbala" => Session::shadbala,
    "computeBhavaBala" => Session::bhava_bala,
    "computeVarshaphala" => Session::varshaphala,
    "computeTithiPravesha" => Session::tithi_pravesha,
    "computeHoraLagna" => Session::hora_lagna,
    "computeGhatiLagna" => Session::ghati_lagna,
    "computeBhavaLagna" => Session::bhava_lagna,
    "computeSripatiLagna" => Session::sripati_lagna,
    "computeUpagrahas" => Session::upagrahas,
    "computeKpCuspalSubLords" => Session::kp_cuspal_sub_lords,
    "computePrashnaChart" => Session::prashna_chart,
    "getSunrise" => Session::sunrise,
    "getSunset" => Session::sunset,
    "getMoonrise" => Session::moonrise,
    "getMoonset" => Session::moonset,
    "getSiderealSunLongitude" => Session::sidereal_sun_longitude,
    "getSiderealMoonLongitude" => Session::sidereal_moon_longitude,
    "getUpcomingSolarEclipse" => Session::upcoming_solar_eclipse,
    "getUpcomingLunarEclipse" => Session::upcoming_lunar_eclipse,
    "getEclipseDuringDay" => Session::eclipse_during_day,
    "isEclipseVisibleAnyPhase" => Session::is_eclipse_visible_any_phase,
    "computeMoonPhasesInRange" => Session::moon_phases_in_range,
    "computeMoonPhasesForYear" => Session::moon_phases_for_year,
    "scoreMuhurta" => Session::score_muhurta,
    "computeAuspiciousDatesInRange" => Session::auspicious_dates_in_range,
    "computeAuspiciousDatesForYear" => Session::auspicious_dates_for_year,
    "buildMuhurtaTable" => Session::build_muhurta_table,
    "convertGregorianToHindu" => Session::convert_gregorian_to_hindu,
    "convertHinduToGregorian" => Session::convert_hindu_to_gregorian,
    "getKaliYugaYear" => Session::kali_yuga_year,
    "getHinduNewYear" => Session::hindu_new_year,
    "computeSamvat" => Session::samvat,
    "computeEkadashiDatesForYear" => Session::ekadashi_dates_for_year,
    "computeSankrantisForYear" => Session::sankrantis_for_year,
    "computeFestivalsInRange" => Session::festivals_in_range,
    "computeFestivalsForYear" => Session::festivals_for_year,
    "computeEclipsesInRange" => Session::eclipses_in_range,
    "computeEclipsesForYear" => Session::eclipses_for_year,
    "getUpcomingEclipses" => Session::upcoming_eclipses,
    "buildFestivalsTable" => Session::build_festivals_table,
    "buildEclipsesTable" => Session::build_eclipses_table,
    "buildMoonPhasesTable" => Session::build_moon_phases_table,
};

/// The functions and constants.
const VALUES: &[(&str, &str)] = ported_values! {
    "TRADITIONAL_REFERENCE" => TRADITIONAL_REFERENCE,
    "MODERN_REFERENCE" => MODERN_REFERENCE,
    "IST_TIMEZONE" => IST_TIMEZONE,
    "IST_OFFSET_MINUTES" => IST_OFFSET_MINUTES,
    "referenceLocation" => reference_location,
    "resolveLocation" => resolve_location,
    "GRAHA_ABBR" => GRAHA_ABBR,
    "computeVimshottariDasha" => vimshottari_dasha,
    "computeAshtottariDasha" => ashtottari_dasha,
    "computeYoginiDasha" => yogini_dasha,
    "ASHTOTTARI_ORDER" => ASHTOTTARI_ORDER,
    "ASHTOTTARI_YEARS" => ASHTOTTARI_YEARS,
    "YOGINI_ORDER" => YOGINI_ORDER,
    "YOGINI_YEARS" => YOGINI_YEARS,
    "YOGINI_PLANET" => YOGINI_PLANET,
    "CHARA_RASHI_YEARS" => CHARA_RASHI_YEARS,
    "VISHAMA_PADA_RASHIS" => VISHAMA_PADA_RASHIS,
    "SAMA_PADA_RASHIS" => SAMA_PADA_RASHIS,
    "computeChandraBalam" => chandra_balam,
    "computeTarabala" => tarabala,
    "computeAshtakoot" => ashtakoot,
    "computeMangalDosha" => mangal_dosha,
    "computeMangalCompatibility" => mangal_compatibility,
    "computeKaalSarp" => kaal_sarp,
    "computePitruDosha" => pitru_dosha,
    "computeDignity" => dignity,
    "computeVimshottariPratyantar" => vimshottari_pratyantar,
    "computeVimshottariPratyantarIn" => vimshottari_pratyantar_in,
    "computeAspects" => aspects,
    "computeAshtakavarga" => ashtakavarga,
    "computeYogas" => yogas,
    "computeJaiminiKarakas" => jaimini_karakas,
    "ALL_SAHAM_NAMES" => ALL_SAHAM_NAMES,
    "computeArudhas" => arudhas,
    "computeArgala" => argala,
    "computePathuPorutham" => pathu_porutham,
    "computeKpSubLord" => kp_sub_lord,
    "computeKpSignificators" => kp_significators,
    "getAyanamsa" => ayanamsa,
    "formatInZone" => format_in_zone,
    "computeRahuKalam" => rahu_kalam,
    "computeGulikaKalam" => gulika_kalam,
    "computeYamaganda" => yamaganda,
    "computeVarjyam" => varjyam,
    "computeVarjyamWindows" => varjyam_windows,
    "computeGandaMula" => ganda_mula,
    "computeAnandadiYoga" => anandadi_yoga,
    "computePanchakaRahita" => panchaka_rahita,
    "computeDoGhati" => do_ghati,
    "computeAbhijitMuhurta" => abhijit_muhurta,
    "computeBrahmaMuhurta" => brahma_muhurta,
    "computeVijayaMuhurta" => vijaya_muhurta,
    "computeGodhuliMuhurta" => godhuli_muhurta,
    "computeNishitaMuhurta" => nishita_muhurta,
    "computeAmritKalaWindows" => amrit_kala_windows,
    "computeMadhyahna" => madhyahna,
    "computePratahSandhya" => pratah_sandhya,
    "computeSayahnaSandhya" => sayahna_sandhya,
    "computeGowriPanchangam" => gowri_panchangam,
    "computePanchaka" => panchaka,
    "classifyPanchaka" => classify_panchaka,
    "isPanchakaDosha" => is_panchaka_dosha,
    "findPanchakaOnset" => find_panchaka_onset,
    "computeVaraTithiYogas" => vara_tithi_yogas,
    "vivahRule" => stock_muhurta_rule,
    "grihaPraveshRule" => stock_muhurta_rule,
    "namakaranaRule" => stock_muhurta_rule,
    "vidyarambhRule" => stock_muhurta_rule,
    "vahanKharidiRule" => stock_muhurta_rule,
    "annaprashanRule" => stock_muhurta_rule,
    "mundanRule" => stock_muhurta_rule,
    "upanayanamRule" => stock_muhurta_rule,
    "karnavedhaRule" => stock_muhurta_rule,
    "aksharabhyasamRule" => stock_muhurta_rule,
    "seemanthamRule" => stock_muhurta_rule,
    "shopOpeningRule" => stock_muhurta_rule,
    "travelStartRule" => stock_muhurta_rule,
    "STOCK_MUHURTA_RULES" => stock_muhurta_rules,
    "readFestivalsYearRange" => tables::read_festivals_year_range,
    "readFestivalsForYear" => tables::read_festivals_for_year,
    "readFestivalsForDate" => tables::read_festivals_for_date,
    "readEclipsesYearRange" => tables::read_eclipses_year_range,
    "readEclipsesForYear" => tables::read_eclipses_for_year,
    "readEclipsesForDate" => tables::read_eclipses_for_date,
    "readMoonPhasesYearRange" => tables::read_moon_phases_year_range,
    "readMoonPhasesForYear" => tables::read_moon_phases_for_year,
    "readMoonPhasesForDate" => tables::read_moon_phases_for_date,
    "readMuhurtaYearRange" => tables::read_muhurta_year_range,
    "readMuhurtaOccasion" => tables::read_muhurta_occasion,
    "readMuhurtaForYear" => tables::read_muhurta_for_year,
    "readMuhurtaForDate" => tables::read_muhurta_for_date,
    "readBestMuhurtaDays" => tables::read_best_muhurta_days,
};

/// The types.
const TYPES: &[(&str, &str)] = ported_types! {
    "PanchangError" => PanchangError,
    "PanchangReference" => PanchangReference,
    "ReferenceMode" => ReferenceMode,
    "ResolvedLocation" => ResolvedLocation,
    "YoginiName" => YoginiName,
    "YoginiMahaDasha" => YoginiMahaDasha,
    "YoginiAntarDasha" => YoginiAntarDasha,
    "YoginiDashaResult" => YoginiDashaResult,
    "CharaMahaDasha" => CharaMahaDasha,
    "CharaDashaResult" => CharaDashaResult,
    "NarayanMahaDasha" => NarayanMahaDasha,
    "NarayanDashaResult" => NarayanDashaResult,
    "NatalMoon" => NatalMoon,
    "KootName" => KootName,
    "KootScore" => KootScore,
    "AshtakootResult" => AshtakootResult,
    "AshtakootOptions" => AshtakootOptions,
    "Dignity" => Dignity,
    "AspectsOptions" => AspectsOptions,
    "ComputeYogasOptions" => ComputeYogasOptions,
    "VarshaphalaChart" => VarshaphalaChart,
    "MunthaInfo" => MunthaInfo,
    "SahamPosition" => SahamPosition,
    "SahamName" => SahamName,
    "TithiPraveshaChart" => TithiPraveshaChart,
    "PoruthamName" => PoruthamName,
    "PoruthamScore" => PoruthamScore,
    "PathuPoruthamResult" => PathuPoruthamResult,
    "KpSubLordInfo" => KpSubLordInfo,
    "KpCuspalSubLords" => KpCuspalSubLords,
    "KpSignificators" => KpSignificators,
    "MoonPhaseName" => MoonPhaseName,
    "MoonPhaseEvent" => MoonPhaseEvent,
    "MuhurtaRule" => MuhurtaRule,
    "MuhurtaWindowRule" => MuhurtaWindowRule,
    "MuhurtaScore" => MuhurtaScore,
    "MuhurtaDay" => MuhurtaDay,
    "MuhurtaScoreOptions" => MuhurtaScoreOptions,
    "MuhurtaFactor" => MuhurtaFactor,
    "VaraTithiYoga" => VaraTithiYoga,
    "VaraTithiYogaType" => VaraTithiYogaType,
    "BuildMuhurtaTableOptions" => BuildMuhurtaTableOptions,
    "MuhurtaFile" => MuhurtaFile,
    "MuhurtaTableMeta" => MuhurtaTableMeta,
    "MuhurtaTableDay" => MuhurtaTableDay,
    "MuhurtaTableLanguage" => Language,
    "PackedMuhurtaTableDay" => PackedMuhurtaTableDay,
    "HinduCalendarCoords" => HinduCalendarCoords,
    "ConvertOptions" => ConvertOptions,
    "YearlyListingOptions" => YearlyListingOptions,
    "FestivalDay" => FestivalDay,
    "SankrantiEvent" => SankrantiEvent,
    "BuildFestivalsTableOptions" => BuildFestivalsTableOptions,
    "FestivalsFile" => FestivalsFile,
    "FestivalsTableLanguage" => Language,
    "FestivalsTableType" => FestivalType,
    "FestivalTableMeta" => FestivalTableMeta,
    "FestivalTableDay" => FestivalTableDay,
    "FestivalTableEntry" => FestivalTableEntry,
    "FestivalDictEntry" => FestivalDictEntry,
    "PackedFestivalTableDay" => PackedFestivalTableDay,
    "AnyFestivalsFile" => AnyFestivalsFile,
    "FestivalsFileV1" => FestivalsFileV1,
    "FestivalTableEntryRaw" => FestivalTableEntryRaw,
    "RawFestivalTableDay" => RawFestivalTableDay,
    "LocalizedString" => LocalizedString,
    "BuildEclipsesTableOptions" => BuildEclipsesTableOptions,
    "EclipsesFile" => EclipsesFile,
    "EclipsesTableLanguage" => Language,
    "EclipseTableKind" => EclipseKind,
    "EclipseTableSubtype" => EclipseSubtype,
    "EclipseTableMeta" => EclipseTableMeta,
    "EclipseTableDay" => EclipseTableDay,
    "EclipseTableEntry" => EclipseTableEntry,
    "EclipseTableEntryRaw" => EclipseTableEntryRaw,
    "RawEclipseTableDay" => RawEclipseTableDay,
    "EclipseSutak" => EclipseSutak,
    "BuildMoonPhasesTableOptions" => BuildMoonPhasesTableOptions,
    "MoonPhasesFile" => MoonPhasesFile,
    "MoonPhasesTableLanguage" => Language,
    "MoonPhaseTableName" => MoonPhaseName,
    "MoonPhaseTableMeta" => MoonPhaseTableMeta,
    "MoonPhaseTableDay" => MoonPhaseTableDay,
    "MoonPhaseTableEntry" => MoonPhaseTableEntry,
    "MoonPhaseDictEntry" => MoonPhaseDictEntry,
    "PackedMoonPhaseEvent" => PackedMoonPhaseEvent,
    "PackedMoonPhaseTableDay" => PackedMoonPhaseTableDay,
    "AnyMoonPhasesFile" => AnyMoonPhasesFile,
    "MoonPhasesFileV1" => MoonPhasesFileV1,
    "MoonPhaseTableEntryRaw" => MoonPhaseTableEntryRaw,
    "RawMoonPhaseTableDay" => RawMoonPhaseTableDay,
    "GeoLocation" => GeoLocation,
    "PanchangOptions" => PanchangOptions,
    "InstantPanchangOptions" => InstantPanchangOptions,
    "BirthChartOptions" => BirthChartOptions,
    "AyanamsaType" => AyanamsaType,
    "Language" => Language,
    "MasaSystem" => MasaSystem,
    "FestivalRegion" => FestivalRegion,
    "HouseSystem" => HouseSystem,
    "PanchangSection" => PanchangSection,
    "DailyPanchangResult" => DailyPanchangResult,
    "InstantPanchangResult" => InstantPanchangResult,
    "ResolvedTimezone" => ResolvedTimezone,
    "SunPosition" => SunPosition,
    "MoonPosition" => MoonPosition,
    "DailySun" => DailySun,
    "DailyMoon" => DailyMoon,
    "DailyAngas" => DailyAngas,
    "InstantAngas" => InstantAngas,
    "CalendarLabels" => CalendarLabels,
    "DailyCalendarLabels" => DailyCalendarLabels,
    "MuhurtaWindows" => MuhurtaWindows,
    "InauspiciousWindows" => InauspiciousWindows,
    "InstantInauspicious" => InstantInauspicious,
    "DayPeriods" => DayPeriods,
    "TithiInfo" => TithiInfo,
    "NakshatraInfo" => NakshatraInfo,
    "YogaInfo" => YogaInfo,
    "KaranaInfo" => KaranaInfo,
    "VaraInfo" => VaraInfo,
    "MasaInfo" => MasaInfo,
    "DailyTithiInfo" => DailyTithiInfo,
    "DailyNakshatraInfo" => DailyNakshatraInfo,
    "DailyYogaInfo" => DailyYogaInfo,
    "DailyKaranaInfo" => DailyKaranaInfo,
    "ChandraMasaInfo" => ChandraMasaInfo,
    "SamvatInfo" => SamvatInfo,
    "RashiInfo" => RashiInfo,
    "NakshatraIndexInfo" => NakshatraIndexInfo,
    "ChoghadiyaSlot" => ChoghadiyaSlot,
    "ChoghadiyaInfo" => ChoghadiyaInfo,
    "ChoghadiyaQuality" => ChoghadiyaQuality,
    "DoGhatiSlot" => DoGhatiSlot,
    "DoGhatiInfo" => DoGhatiInfo,
    "HoraSlot" => HoraSlot,
    "HoraInfo" => HoraInfo,
    "GowriSlot" => GowriSlot,
    "GowriInfo" => GowriInfo,
    "SpecialYogaInfo" => SpecialYogaInfo,
    "FestivalInfo" => FestivalInfo,
    "BhadraInfo" => BhadraInfo,
    "BhadraVasaSegment" => BhadraVasaSegment,
    "EclipseInfo" => EclipseInfo,
    "EclipseSubtype" => EclipseSubtype,
    "GandaMulaInfo" => GandaMulaInfo,
    "PanchakaInfo" => PanchakaInfo,
    "PanchakaType" => PanchakaType,
    "AnandadiYogaInfo" => AnandadiYogaInfo,
    "TimePeriod" => TimePeriod,
    "UtcWindow" => UtcWindow,
    "DurMuhurtaPeriod" => DurMuhurtaPeriod,
    "PanchangErrorCode" => PanchangErrorCode,
    "GrahaName" => GrahaName,
    "GrahaPosition" => GrahaPosition,
    "PlanetaryPositions" => PlanetaryPositions,
    "DashaLord" => DashaLord,
    "AntarDasha" => AntarDasha,
    "PratyantarDasha" => PratyantarDasha,
    "MahaDasha" => MahaDasha,
    "VimshottariDashaResult" => VimshottariDashaResult,
    "ChandraBalamInfo" => ChandraBalamInfo,
    "TarabalaInfo" => TarabalaInfo,
    "LagnaInfo" => LagnaInfo,
    "SripatiLagnaInfo" => SripatiLagnaInfo,
    "HouseInfo" => HouseInfo,
    "BhavaChart" => BhavaChart,
    "PlanetPlacement" => PlanetPlacement,
    "BirthChart" => BirthChart,
    "DivisionalChart" => DivisionalChart,
    "Divisional" => Divisional,
    "MangalDoshaInfo" => MangalDoshaInfo,
    "MangalDoshaSeverity" => MangalDoshaSeverity,
    "MangalCompatibility" => MangalCompatibility,
    "SadeSatiInfo" => SadeSatiInfo,
    "AspectMap" => AspectMap,
    "PlanetShadbala" => PlanetShadbala,
    "ShadbalaResult" => ShadbalaResult,
    "KaalSarpDoshaInfo" => KaalSarpDoshaInfo,
    "KaalSarpSubtype" => KaalSarpSubtype,
    "PitruDoshaInfo" => PitruDoshaInfo,
    "AshtakavargaResult" => AshtakavargaResult,
    "BhinnashtakaGrid" => BhinnashtakaGrid,
    "Yoga" => Yoga,
    "YogaName" => YogaName,
    "YogaType" => YogaType,
    "KarakaName" => KarakaName,
    "JaiminiKarakas" => JaiminiKarakas,
    "Karaka8Name" => Karaka8Name,
    "Jaimini8Karakas" => Jaimini8Karakas,
    "BhavaBalaPerHouse" => BhavaBalaPerHouse,
    "BhavaBalaResult" => BhavaBalaResult,
    "Arudha" => Arudha,
    "SpecialLagnaKind" => SpecialLagnaKind,
    "UpagrahaPosition" => UpagrahaPosition,
    "Upagrahas" => Upagrahas,
    "ArgalaPerBhava" => ArgalaPerBhava,
};

/// The TypeScript names that are not here, but for the deprecated ones.
const LEFT_OUT: &[(&str, &str)] = &[
    ("LegacyFestivalRegion", "the three region names that were deprecated in TypeScript"),
    ("SahamOperand", "a part of a Saham formula, which no public function takes or returns"),
    ("SahamFormula", "the same"),
    ("Unlocalized", "a type without its `name`, which cannot be computed here: UnlocalizedDoGhatiSlot and UnlocalizedGowriSlot are written out"),
];

/// The deprecated names, which were not ported, and the names that replaced them.
const DEPRECATED: &[(&str, &str)] = &[
    ("getMoonPhasesInRange", "computeMoonPhasesInRange"),
    ("findAuspiciousDates", "computeAuspiciousDatesInRange"),
    ("getEkadashiDatesForYear", "computeEkadashiDatesForYear"),
    ("getSankrantisForYear", "computeSankrantisForYear"),
    ("getFestivalsInRange", "computeFestivalsInRange"),
    ("getEclipsesInRange", "computeEclipsesInRange"),
    ("getFestivalsYearRange", "readFestivalsYearRange"),
    ("getFestivalsForYear", "readFestivalsForYear"),
    ("getFestivalsForDate", "readFestivalsForDate"),
    ("getEclipsesYearRange", "readEclipsesYearRange"),
    ("getEclipsesForYear", "readEclipsesForYear"),
    ("getEclipsesForDate", "readEclipsesForDate"),
    ("getMoonPhasesYearRange", "readMoonPhasesYearRange"),
    ("getMoonPhasesForYear", "readMoonPhasesForYear"),
    ("getMoonPhasesForDate", "readMoonPhasesForDate"),
];

/// A TypeScript function with overloads: the text that asks for the other result, and our function for it.
const ARMS: &[(&str, &str, &str)] = &[
    ("computeArgala", "includeTrikonargala", "argala"),
    ("computeJaiminiKarakas", "'8-jaimini'", "jaimini8_karakas"),
    (
        "computeNarayanDasha",
        "'variable'",
        "Session::narayan_dasha_variable",
    ),
    (
        "computeSripatiLagna",
        "includeCusps",
        "Session::sripati_lagna_with_cusps",
    ),
];

/// The public names that TypeScript does not have.
const OWN: &[(&str, &[&str])] = &[
    (
        "an object TypeScript writes out where it is used",
        &[
            "ArgalaOptions",
            "ArgalaTrikona",
            "AshtakavargaOptions",
            "AshtakavargaReduced",
            "DailyEclipseInfo",
            "DayNightSegment",
            "HinduDateCoords",
            "MuhurtaAxis",
            "SyzygyLongitudes",
            "TableYearRange",
            "YogaBhanga",
        ],
    ),
    (
        "a union that TypeScript writes out in the field that has it",
        &[
            "BhadraLocation",
            "BhadraMode",
            "ChandraBalamQuality",
            "EclipseKind",
            "FestivalType",
            "GandaMulaSeverity",
            "KaranaType",
            "MangalReference",
            "NarayanDirection",
            "NodeAspects",
            "NodeType",
            "Paksha",
            "SpecialYogaType",
            "TarabalaQuality",
            "VaraTithiYogaPolarity",
        ],
    ),
    (
        "an instance of `Unlocalized`",
        &[
            "UnlocalizedDoGhatiSlot",
            "UnlocalizedGowriSlot",
            "UnlocalizedInfo",
        ],
    ),
    ("`number | string`", &["Timezone"]),
    ("the instant, which is `Date` in TypeScript", &["JsDate"]),
    ("a text that is mostly from a fixed table", &["Text"]),
    ("`string | Date`", &["TableDate"]),
    (
        "gives a session, which owns what TypeScript keeps in modules",
        &["Session", "Session::new"],
    ),
    (
        "stops a long calculation, which TypeScript cannot do",
        &["Session::stopping_when"],
    ),
    (
        "`JSON.stringify`, which the standard library lacks",
        &["to_json", "to_json_pretty", "WriteJson"],
    ),
];

fn read(path: &str) -> String {
    let root = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../..");
    std::fs::read_to_string(root.join(path)).unwrap_or_else(|e| panic!("{path}: {e}"))
}

fn without_comments(text: &str) -> String {
    let mut out = String::new();
    let mut rest = text;
    while let Some(start) = rest.find("/*") {
        out.push_str(&rest[..start]);
        rest = &rest[start..];
        rest = &rest[rest.find("*/").expect("a comment ends") + 2..];
    }
    out.push_str(rest);
    let lines = out.lines().map(|line| line.split("//").next().unwrap());
    lines.collect::<Vec<_>>().join("\n")
}

fn first_word(text: &str) -> &str {
    let end = text.find(|c: char| !c.is_alphanumeric() && c != '_');
    &text[..end.unwrap_or(text.len())]
}

/// What a TypeScript file exports: the values and the types.
fn exports(path: &str) -> [BTreeSet<String>; 2] {
    let text = without_comments(&read(path));
    let mut out = [BTreeSet::new(), BTreeSet::new()];
    for part in text
        .split("\nexport ")
        .skip(1)
        .chain(text.strip_prefix("export "))
    {
        let (kind, rest) = match part.strip_prefix("type ") {
            Some(rest) => (1, rest),
            None => (0, part),
        };
        if let Some(list) = rest.strip_prefix('{') {
            for name in list.split('}').next().unwrap().split(',') {
                let name = name.rsplit(" as ").next().unwrap().trim();
                if !name.is_empty() {
                    out[kind].insert(name.to_string());
                }
            }
            continue;
        }
        let (word, after) = rest.split_once(' ').unwrap();
        match (kind, word) {
            (1, name) => out[1].insert(first_word(name).to_string()),
            (_, "interface") => out[1].insert(first_word(after).to_string()),
            (_, "function" | "const" | "class") => out[0].insert(first_word(after).to_string()),
            _ => panic!(
                "{path}: what does this export? {}",
                part.lines().next().unwrap()
            ),
        };
    }
    out
}

/// Of `index.ts` and the entry points for the tables.
fn all_exports() -> [BTreeSet<String>; 2] {
    let mut out = exports("source/ts/src/index.ts");
    let mut entry_points = 0;
    for line in read("source/ts/package.json").lines() {
        let Some((_, file)) = line.split_once(r#""default": "./dist/"#) else {
            continue;
        };
        let Some(file) = file.trim_end_matches([',', '"']).strip_suffix(".js") else {
            continue;
        };
        if file != "index" {
            let [values, types] = exports(&format!("source/ts/src/{file}.ts"));
            out[0].extend(values);
            out[1].extend(types);
            entry_points += 1;
        }
    }
    assert_eq!(entry_points, 4);
    assert!(
        out[0].len() > 150 && out[1].len() > 180,
        "the parser is broken"
    );
    out
}

/// The names of a table, each once.
fn names<T>(rows: &[T], name: impl Fn(&T) -> &'static str) -> BTreeSet<String> {
    let out: BTreeSet<String> = rows.iter().map(|row| name(row).to_string()).collect();
    assert_eq!(out.len(), rows.len(), "a name is there twice");
    out
}

#[test]
fn every_typescript_name_is_ported_or_has_a_reason() {
    let [values, types] = all_exports();
    let exported: BTreeSet<String> = values.union(&types).cloned().collect();
    let groups = [
        names(VALUES, |row| row.0),
        names(METHODS, |row| row.0),
        names(TYPES, |row| row.0),
        names(LEFT_OUT, |row| row.0),
        names(DEPRECATED, |row| row.0),
    ];
    let known: BTreeSet<String> = groups.iter().flatten().cloned().collect();
    let count: usize = groups.iter().map(BTreeSet::len).sum();
    assert_eq!(count, known.len(), "a name is in two tables");
    let missing: Vec<_> = exported.difference(&known).collect();
    assert!(
        missing.is_empty(),
        "exported by TypeScript, not here and without a reason: {missing:?}"
    );
    let gone: Vec<_> = known.difference(&exported).collect();
    assert!(gone.is_empty(), "TypeScript no longer exports: {gone:?}");
    for (old, new) in DEPRECATED {
        assert!(
            groups[0].contains(*new) || groups[1].contains(*new),
            "{old} stands for {new}, which is not ported"
        );
    }
}

#[test]
fn every_function_with_overloads_has_a_function_for_the_other_result() {
    let mut overloaded = BTreeMap::new();
    let mut folders = vec![PathBuf::from("source/ts/src")];
    while let Some(folder) = folders.pop() {
        let root = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../..");
        for entry in std::fs::read_dir(root.join(&folder)).unwrap() {
            let entry = entry.unwrap();
            let path = folder.join(entry.file_name());
            if entry.file_type().unwrap().is_dir() {
                folders.push(path);
                continue;
            }
            let text = read(path.to_str().unwrap());
            let mut count = BTreeMap::new();
            for part in text.split("\nexport function ").skip(1) {
                *count.entry(first_word(part).to_string()).or_insert(0) += 1;
            }
            let more = count.into_iter().filter(|(_, n)| *n > 1);
            overloaded.extend(more.map(|(name, _)| (name, text.clone())));
        }
    }
    let known = names(ARMS, |row| row.0);
    assert_eq!(overloaded.keys().cloned().collect::<BTreeSet<_>>(), known);
    let public = public_names();
    for (name, option, ours) in ARMS {
        assert!(overloaded[*name].contains(option), "{name} has no {option}");
        assert!(public.contains(*ours), "there is no {ours}");
    }
}

/// The public names of the crate, read from its source: the compiler has no list of them.
fn public_names() -> BTreeSet<String> {
    let mut out = BTreeSet::from(["Session".to_string()]);
    let items = |text: &str, indent: &str| -> Vec<String> {
        let mut out = Vec::new();
        for line in text.lines() {
            let Some(item) = line
                .strip_prefix(indent)
                .and_then(|l| l.strip_prefix("pub "))
            else {
                continue;
            };
            let item = item.strip_prefix("const fn ").unwrap_or(item);
            let (kind, name) = item.split_once(' ').unwrap_or((item, ""));
            if ["fn", "struct", "enum", "type", "trait", "const"].contains(&kind) {
                out.push(first_word(name).to_string());
            }
        }
        out
    };
    // `pub use path::{a, b};` and `pub use path::a;`
    let uses = |text: &str| -> Vec<String> {
        let mut out = Vec::new();
        for part in text.split("\npub use ").skip(1) {
            let list = part.split(';').next().unwrap();
            let list = list.rsplit("::").next().unwrap();
            let names = list
                .trim_matches(['{', '}', '\n'])
                .split(',')
                .map(str::trim);
            out.extend(
                names
                    .filter(|n| !n.is_empty() && *n != "*")
                    .map(String::from),
            );
        }
        out
    };
    let session = read("source/rust/src/session.rs");
    out.extend(
        items(&session, "    ")
            .iter()
            .map(|name| format!("Session::{name}")),
    );
    let functions = read("source/rust/src/functions.rs");
    out.extend(items(&functions, "").into_iter().chain(uses(&functions)));
    out.extend(uses(&read("source/rust/src/lib.rs")));
    let tables = uses(&read("source/rust/src/tables.rs"));
    out.extend(tables.iter().map(|name| format!("tables::{name}")));

    let types = read("source/rust/src/types/mod.rs");
    out.extend(uses(&types));
    out.extend(items(&types, ""));
    for line in types.lines() {
        let Some(module) = line
            .strip_prefix("pub use ")
            .and_then(|l| l.strip_suffix("::*;"))
        else {
            continue;
        };
        let file = match module.strip_prefix("crate::") {
            Some(path) => format!("source/rust/src/{}.rs", path.replace("::", "/")),
            None => format!("source/rust/src/types/{module}.rs"),
        };
        let text = read(&file);
        // An enum stands inside `string_enum!`, one step in, and a method is a `fn` there.
        let inside = text
            .lines()
            .filter(|line| line.starts_with("    pub enum "));
        out.extend(inside.map(|line| first_word(&line["    pub enum ".len()..]).to_string()));
        out.extend(items(&text, ""));
    }
    out
}

#[test]
fn every_public_name_is_typescripts_or_has_a_reason() {
    let mut known: BTreeSet<String> = OWN
        .iter()
        .flat_map(|(_, names)| *names)
        .map(|n| n.to_string())
        .collect();
    known.extend(
        VALUES
            .iter()
            .chain(METHODS)
            .chain(TYPES)
            .map(|(_, ours)| ours.replace(' ', "")),
    );
    known.extend(ARMS.iter().map(|(_, _, ours)| ours.to_string()));
    let public = public_names();
    let unknown: Vec<_> = public.difference(&known).collect();
    assert!(
        unknown.is_empty(),
        "public, but no TypeScript name and without a reason: {unknown:?}"
    );
    let gone: Vec<_> = known.difference(&public).collect();
    assert!(
        gone.is_empty(),
        "listed here, but not found in the source: {gone:?}"
    );
}

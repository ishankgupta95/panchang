use std::collections::BTreeMap;

use super::*;
use crate::json::Json;
use crate::json_writer::{JsonKey, JsonObject, JsonWriter, WriteJson};
use crate::testing::{read_golden, repo_root};

fn all<T: JsonObject>() -> Vec<String> {
    T::KEYS.iter().map(|(key, _)| key.to_string()).collect()
}

/// The keys left when every field that can be left out is.
fn least<T: JsonObject>() -> Vec<String> {
    let kept = T::KEYS.iter().filter(|(_, optional)| !optional);
    kept.map(|(key, _)| key.to_string()).collect()
}

fn written(value: &impl WriteJson) -> Vec<String> {
    let mut out = JsonWriter::compact();
    value.write_json(&mut out);
    let json = Json::parse(&out.finish()).unwrap();
    json.entries().iter().map(|(key, _)| key.clone()).collect()
}

fn by_member<K: Copy + Ord + JsonKey>(members: &[K]) -> Vec<String> {
    // Put in backwards: the order must come from the enum.
    let map: BTreeMap<K, i32> = members.iter().rev().map(|&k| (k, 0)).collect();
    written(&map)
}

fn shapes() -> Vec<(&'static str, Vec<String>)> {
    use super::unlocalized::*;
    let grahas = GrahaName::ALL;
    vec![
        ("TithiInfo", all::<TithiInfo>()),
        ("NakshatraInfo", all::<NakshatraInfo>()),
        ("YogaInfo", all::<YogaInfo>()),
        ("KaranaInfo", all::<KaranaInfo>()),
        ("VaraInfo", all::<VaraInfo>()),
        ("RashiInfo", all::<RashiInfo>()),
        ("NakshatraIndexInfo", all::<NakshatraIndexInfo>()),
        ("MasaInfo", all::<MasaInfo>()),
        ("SamvatInfo", all::<SamvatInfo>()),
        (
            "UnlocalizedChoghadiyaSlot",
            all::<UnlocalizedChoghadiyaSlot>(),
        ),
        ("UnlocalizedHoraSlot", all::<UnlocalizedHoraSlot>()),
        ("UnlocalizedGowriSlot", all::<UnlocalizedGowriSlot>()),
        ("UnlocalizedDoGhatiSlot", all::<UnlocalizedDoGhatiSlot>()),
        ("UtcWindow", all::<UtcWindow>()),
        (
            "UnlocalizedDurMuhurtaPeriod",
            all::<UnlocalizedDurMuhurtaPeriod>(),
        ),
        ("AnandadiYogaInfo", all::<AnandadiYogaInfo>()),
        ("GandaMulaInfoInactive", written(&GandaMulaInfo::Inactive)),
        (
            "GandaMulaInfoActive",
            written(&GandaMulaInfo::Active {
                nakshatra_name: "".into(),
                severity: GandaMulaSeverity::Mild,
            }),
        ),
        ("ChandraMasaInfo", all::<ChandraMasaInfo>()),
        ("ChoghadiyaInfo", all::<ChoghadiyaInfo>()),
        ("ChoghadiyaSlot", all::<ChoghadiyaSlot>()),
        ("HoraInfo", all::<HoraInfo>()),
        ("HoraSlot", all::<HoraSlot>()),
        ("GowriInfo", all::<GowriInfo>()),
        ("GowriSlot", all::<GowriSlot>()),
        ("DoGhatiInfo", all::<DoGhatiInfo>()),
        ("DoGhatiSlot", all::<DoGhatiSlot>()),
        ("TimePeriod", all::<TimePeriod>()),
        ("DailyTithiInfo", all::<DailyTithiInfo>()),
        ("DailyNakshatraInfo", all::<DailyNakshatraInfo>()),
        ("DailyYogaInfo", all::<DailyYogaInfo>()),
        ("DailyKaranaInfo", all::<DailyKaranaInfo>()),
        ("DailyPanchangResult", all::<DailyPanchangResult>()),
        ("DailySun", all::<DailySun>()),
        ("DailyMoon", all::<DailyMoon>()),
        ("DailyAngas", all::<DailyAngas>()),
        ("DailyCalendarLabels", all::<DailyCalendarLabels>()),
        ("MuhurtaWindows", all::<MuhurtaWindows>()),
        ("InauspiciousWindows", all::<InauspiciousWindows>()),
        ("DayPeriods", all::<DayPeriods>()),
        ("ResolvedTimezoneOffset", least::<ResolvedTimezone>()),
        ("ResolvedTimezoneNamed", all::<ResolvedTimezone>()),
        ("InstantPanchangResult", all::<InstantPanchangResult>()),
        ("SunPosition", all::<SunPosition>()),
        ("MoonPosition", all::<MoonPosition>()),
        ("InstantAngas", all::<InstantAngas>()),
        ("CalendarLabels", all::<CalendarLabels>()),
        ("InstantInauspicious", all::<InstantInauspicious>()),
        ("DurMuhurtaPeriod", all::<DurMuhurtaPeriod>()),
        ("PanchakaInfoInactive", written(&PanchakaInfo::Inactive)),
        (
            "PanchakaInfoActive",
            written(&PanchakaInfo::Active {
                r#type: PanchakaType::Samanya,
                name: "".into(),
                is_dosha: false,
                onset_vara: 3,
            }),
        ),
        ("PlanetaryPositions", all::<PlanetaryPositions>()),
        ("GrahaPosition", all::<GrahaPosition>()),
        ("LagnaInfo", all::<LagnaInfo>()),
        ("LagnaNakshatra", all::<NakshatraIndexInfo>()),
        ("SripatiLagnaInfo", all::<SripatiLagnaInfo>()),
        ("BhavaChart", all::<BhavaChart>()),
        ("HouseInfo", all::<HouseInfo>()),
        ("BirthChart", all::<BirthChart>()),
        ("PlanetPlacement", all::<PlanetPlacement>()),
        ("PlanetsByGraha", by_member(grahas)),
        ("DivisionalChart", all::<DivisionalChart>()),
        ("AshtakavargaResult", all::<AshtakavargaResult>()),
        (
            "AshtakavargaResultWithoutReduced",
            least::<AshtakavargaResult>(),
        ),
        ("BhinnashtakaByGraha", by_member(&grahas[..7])),
        ("AshtakavargaReduced", all::<AshtakavargaReduced>()),
        ("JaiminiKarakas", by_member(KarakaName::ALL)),
        ("Jaimini8Karakas", by_member(Karaka8Name::ALL)),
        ("ArgalaPerBhava", all::<ArgalaPerBhava>()),
        ("ArgalaPerBhavaWithoutTrikona", least::<ArgalaPerBhava>()),
        ("ArgalaTrikona", all::<ArgalaTrikona>()),
        ("Arudha", all::<Arudha>()),
        ("MangalDoshaInfo", all::<MangalDoshaInfo>()),
        ("MangalReference", all::<MangalReference>()),
        ("MangalCompatibility", all::<MangalCompatibility>()),
        ("KaalSarpDoshaInfo", all::<KaalSarpDoshaInfo>()),
        ("PitruDoshaInfo", all::<PitruDoshaInfo>()),
        ("PlanetShadbala", all::<PlanetShadbala>()),
        ("ShadbalaResult", by_member(&grahas[..7])),
        ("BhavaBalaResult", all::<BhavaBalaResult>()),
        ("BhavaBalaPerHouse", all::<BhavaBalaPerHouse>()),
        ("Yoga", least::<Yoga>()),
        ("YogaWithBhanga", all::<Yoga>()),
        ("YogaBhanga", all::<YogaBhanga>()),
        ("VimshottariDashaResult", all::<VimshottariDashaResult>()),
        ("MahaDasha", all::<MahaDasha>()),
        ("AntarDasha", all::<AntarDasha>()),
        ("PratyantarDasha", all::<PratyantarDasha>()),
        ("SadeSatiInfo", all::<SadeSatiInfo>()),
        ("SadeSatiInfoInactive", least::<SadeSatiInfo>()),
        ("Upagrahas", all::<Upagrahas>()),
        ("UpagrahaPosition", all::<UpagrahaPosition>()),
        ("BhadraInfo", all::<BhadraInfo>()),
        ("BhadraVasaSegment", all::<BhadraVasaSegment>()),
        ("EclipseInfo", all::<EclipseInfo>()),
        ("DailyEclipseInfo", all::<DailyEclipseInfo>()),
        ("FestivalInfo", all::<FestivalInfo>()),
        ("FestivalInfoWithoutDescription", least::<FestivalInfo>()),
        ("SpecialYogaInfo", all::<SpecialYogaInfo>()),
        ("ChandraBalamInfo", all::<ChandraBalamInfo>()),
        ("TarabalaInfo", all::<TarabalaInfo>()),
        ("VarshaphalaChart", all::<VarshaphalaChart>()),
        ("MunthaInfo", all::<MunthaInfo>()),
        ("SahamPosition", all::<SahamPosition>()),
        ("KpCuspalSubLords", all::<KpCuspalSubLords>()),
        ("KpSubLordInfo", all::<KpSubLordInfo>()),
        ("KpSignificators", all::<KpSignificators>()),
        ("TithiPraveshaChart", all::<TithiPraveshaChart>()),
        ("KpByPlanet", by_member(grahas)),
        ("KpByHouse", by_member(&(1..=12).collect::<Vec<i32>>())),
        ("Sahams", by_member(SahamName::ALL)),
        ("AshtakootResult", all::<AshtakootResult>()),
        ("KootScore", all::<KootScore>()),
        ("PathuPoruthamResult", all::<PathuPoruthamResult>()),
        ("PoruthamScore", least::<PoruthamScore>()),
        ("PoruthamScoreWithVeto", all::<PoruthamScore>()),
        ("YoginiDashaResult", all::<YoginiDashaResult>()),
        ("YoginiMahaDasha", all::<YoginiMahaDasha>()),
        ("YoginiAntarDasha", all::<YoginiAntarDasha>()),
        ("CharaDashaResult", all::<CharaDashaResult>()),
        ("CharaMahaDasha", all::<CharaMahaDasha>()),
        ("NarayanDashaResult", all::<NarayanDashaResult>()),
        ("NarayanMahaDasha", all::<NarayanMahaDasha>()),
    ]
}

/// Shapes not checked here: the port does not have them until the TypeScript file named is ported.
const WAITING: &[(&str, &str)] = &[(
    "UnlocalizedChoghadiyaInfo",
    "generic, and never written as JSON",
)];

#[test]
fn keys_come_in_the_order_of_the_typescript() {
    let golden = read_golden("core/keyorder-golden.json");
    let mut wanted: BTreeMap<&str, Vec<&str>> = BTreeMap::new();
    for part in ["unlocalized", "published"] {
        for (name, keys) in golden.get(part).entries() {
            wanted.insert(name, keys.items().iter().map(Json::str).collect());
        }
    }
    let shapes = shapes();
    assert_eq!(shapes.len() + WAITING.len(), wanted.len());
    for (name, keys) in &shapes {
        assert_eq!(keys, &wanted[name], "{name}");
    }
    for (name, why) in WAITING {
        assert!(
            wanted.contains_key(name),
            "{name} ({why}) is not in the golden"
        );
        assert!(
            shapes.iter().all(|(shape, _)| shape != name),
            "{name} is here"
        );
    }
}

/// `export type Name = 'a' | 'b';`: the members, in order.
fn union(source: &str, name: &str) -> Vec<String> {
    let start = format!("export type {name} =");
    let from = source.find(&start).unwrap_or_else(|| panic!("no {name}")) + start.len();
    let body = &source[from..from + source[from..].find(';').unwrap()];
    body.split('\'')
        .skip(1)
        .step_by(2)
        .map(str::to_string)
        .collect()
}

#[test]
fn enums_have_the_members_of_the_typescript() {
    let read = |file: &str| {
        let path = repo_root().join("source/ts/src/types").join(file);
        std::fs::read_to_string(path).unwrap()
    };
    let (elements, errors, jyotish, options) = (
        read("elements.ts"),
        read("errors.ts"),
        read("jyotish.ts"),
        read("options.ts"),
    );
    macro_rules! check {
        ($source:ident: $($name:ident)*) => {$(
            let got: Vec<&str> = $name::ALL.iter().map(|m| m.as_str()).collect();
            assert_eq!(got, union(&$source, stringify!($name)));
        )*};
    }
    check!(elements: ChoghadiyaQuality EclipseSubtype PanchakaType);
    // The ports have one code more: what a caller who stops a long calculation gets.
    let mut codes = union(&errors, "PanchangErrorCode");
    codes.push("CANCELLED".to_string());
    let got: Vec<&str> = { PanchangErrorCode::ALL.iter() }
        .map(|c| c.as_str())
        .collect();
    assert_eq!(got, codes);
    check!(jyotish: GrahaName DashaLord Divisional MangalDoshaSeverity KaalSarpSubtype YogaType);
    check!(jyotish: YogaName KarakaName SpecialLagnaKind);
    check!(options: AyanamsaType Language MasaSystem HouseSystem FestivalRegion);
    check!(options: PanchangSection);
}

#[test]
fn a_missing_value_is_null_or_no_key_as_the_type_says() {
    let mut out = JsonWriter::compact();
    let moon = DailyMoon {
        rise: None,
        set: Some(JsDate::from_ms(0)),
        rise_local: None,
        set_local: Some("x".to_string()),
        sidereal_longitude: 1.5,
        rashi: RashiInfo {
            index: 0,
            name: "Mesha".into(),
        },
    };
    let festival = FestivalInfo {
        key: "k".into(),
        name: "n".into(),
        r#type: FestivalType::SmartaEkadashi,
        description: None,
    };
    out.begin_array();
    moon.write_json(&mut out);
    vec![festival].write_json(&mut out);
    GeoLocation::new(-0.0, 1e-7).write_json(&mut out);
    out.end_array();
    assert_eq!(
        out.finish(),
        concat!(
            r#"[{"rise":null,"set":"1970-01-01T00:00:00.000Z","riseLocal":null,"setLocal":"x","#,
            r#""siderealLongitude":1.5,"rashi":{"index":0,"name":"Mesha"}},"#,
            r#"[{"key":"k","name":"n","type":"smarta_ekadashi"}],"#,
            r#"{"latitude":0,"longitude":1e-7}]"#
        )
    );
}

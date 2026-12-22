//! The goldens of the elements, the time slots and the rules.

use super::anandadi_yoga::compute_anandadi_yoga;
use super::bhadra::{bhadra_vasa_for_rashi, compute_bhadra_kaal, is_vishti_karana};
use super::chandramasa::compute_chandra_masa;
use super::choghadiya::compute_choghadiya;
use super::do_ghati::compute_do_ghati;
use super::dur_muhurta::compute_dur_muhurta;
use super::ganda_mula::compute_ganda_mula;
use super::gowri::compute_gowri_panchangam;
use super::hora::compute_hora;
use super::inauspicious::{compute_gulika_kalam, compute_rahu_kalam, compute_yamaganda};
use super::karana::{compute_karana_from_longitudes, get_karana_index, get_karana_type};
use super::masa::compute_masa;
use super::muhurta::*;
use super::nakshatra::{compute_nakshatra_from_longitude, get_nakshatra_index_at_time};
use super::panchaka::{
    classify_panchaka, compute_panchaka, find_panchaka_onset, is_panchaka_dosha,
};
use super::panchaka_rahita::compute_panchaka_rahita;
use super::rashi::{compute_chandra_rashi, compute_surya_nakshatra};
use super::samvat::{chaitra_new_moon, compute_samvat};
use super::special_yogas::compute_special_yogas;
use super::tithi::{compute_tithi_from_longitudes, get_tithi_index_from_lons};
use super::vara::compute_vara;
use super::varjyam::{compute_varjyam, compute_varjyam_windows};
use super::yoga::{compute_yoga_from_longitudes, get_yoga_index};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon::get_sidereal_moon_longitude;
use crate::astronomy::new_moon::bounding_new_moons;
use crate::astronomy::sun::get_sidereal_sun_longitude;
use crate::i18n::resolver::{
    get_translations, resolve_bhadra_location_name, resolve_chandra_masa_name, resolve_masa_name,
    resolve_nakshatra_name, resolve_quality_name,
};
use crate::json::Json;
use crate::json_writer::WriteJson;
use crate::testing::{as_json, for_each_in_parallel, read_golden, Digest, Sha256, Uniform};
use crate::types::unlocalized::{UnlocalizedInfo, UtcWindow};
use crate::types::{AyanamsaType, KaranaType, Language, MasaSystem};
use crate::utils::constants::VARJYAM_OFFSET_GHATIKAS;

fn language(json: &Json) -> Language {
    let find = |l: &&Language| l.as_str() == json.str();
    *Language::ALL.iter().find(find).unwrap()
}

/// `elementLeaves` of `parity/goldens.src.ts`.
fn element_leaves(moon: f64, sun: f64) -> [f64; 15] {
    let t = compute_tithi_from_longitudes(moon, sun, "".into(), "".into());
    let n = compute_nakshatra_from_longitude(moon, "".into());
    let y = compute_yoga_from_longitudes(moon, sun, "".into());
    let k = compute_karana_from_longitudes(moon, sun, "".into());
    let fixed = i32::from(k.r#type == KaranaType::Fixed);
    [
        t.index.into(),
        t.number.into(),
        t.completion_percentage,
        n.index.into(),
        n.pada.into(),
        n.degrees_in_nakshatra,
        n.completion_percentage,
        y.index.into(),
        y.completion_percentage,
        k.index.into(),
        k.completion_percentage,
        fixed.into(),
        get_tithi_index_from_lons(moon, sun).into(),
        get_yoga_index(moon, sun).into(),
        get_karana_index(moon, sun).into(),
    ]
}

fn element_digest(pairs: impl Iterator<Item = (f64, f64)>) -> String {
    let mut digest = Digest::new();
    for (moon, sun) in pairs {
        for leaf in element_leaves(moon, sun) {
            digest.push(leaf);
        }
    }
    digest.hex()
}

#[test]
fn elements_are_bit_identical_to_typescript() {
    let golden = read_golden("core/elements-golden.json");
    let samples = golden.get("samples").num() as usize;
    let mut draws = Uniform::new(golden.get("seed").num() as u32, 180.0);
    let pairs = std::iter::from_fn(|| {
        let moon = draws.next()?;
        Some((moon + 180.0, draws.next()? + 180.0))
    });
    assert_eq!(
        element_digest(pairs.take(samples)),
        golden.get("digest").str()
    );

    let boundary = golden.get("boundaryPairs").items();
    assert_eq!(boundary.len(), 773);
    let pair = |p: &Json| (p.items()[0].num(), p.items()[1].num());
    assert_eq!(
        element_digest(boundary.iter().map(pair)),
        golden.get("boundaryDigest").str()
    );
    // Here the TypeScript has an index of -0, which is 0 in JSON and in an integer.
    for case in golden.get("signedZeroPairs").items() {
        let got = element_leaves(case.get("moon").num(), case.get("sun").num());
        let want = case.get("leaves").items().iter().map(Json::num);
        assert!(got.into_iter().eq(want), "{case:?}");
    }

    let cases = ["cases", "boundaryCases"].map(|name| golden.get(name).items());
    assert_eq!(cases.map(<[Json]>::len), [40, 24]);
    for case in cases.concat() {
        let (moon, sun) = (case.get("moon").num(), case.get("sun").num());
        let none = || "".into();
        let tithi = compute_tithi_from_longitudes(moon, sun, none(), none());
        let nakshatra = compute_nakshatra_from_longitude(moon, none());
        let yoga = compute_yoga_from_longitudes(moon, sun, none());
        let karana = compute_karana_from_longitudes(moon, sun, none());
        assert_eq!(&as_json(&tithi), case.get("tithi"));
        assert_eq!(&as_json(&nakshatra), case.get("nakshatra"));
        assert_eq!(&as_json(&yoga), case.get("yoga"));
        assert_eq!(&as_json(&karana), case.get("karana"));
    }
    let types = golden.get("resolvers").get("en").get("karanaType").items();
    assert_eq!(types.len(), 60);
    for (index, want) in (0..).zip(types) {
        assert_eq!(get_karana_type(index).as_str(), want.str());
    }
}

#[test]
fn the_calendar_is_that_of_the_typescript() {
    let golden = read_golden("core/calendar-golden.json");
    let (en, hi) = (Language::En, Language::Hi);

    let vara = golden.get("vara").items();
    assert_eq!(vara.len(), 48);
    for case in vara {
        for lang in [en, hi] {
            let names = &get_translations(lang).vara_names;
            let (ms, sunrise) = (case.get("dateMs").whole(), case.get("sunriseMs").whole());
            let want = case.get("byLang").get(lang.as_str());
            assert_eq!(&as_json(&compute_vara(ms, sunrise, names)), want);
        }
    }

    let by_longitude = golden.get("byLongitude").items();
    assert_eq!(by_longitude.len(), 717);
    for case in by_longitude {
        let lon = case.get("lon").num();
        let rashi = compute_chandra_rashi(lon, |i| resolve_masa_name(i, en));
        let nakshatra = compute_surya_nakshatra(lon, |i| resolve_nakshatra_name(i, en));
        let masa = compute_masa(lon, |i| resolve_masa_name(i, en));
        assert_eq!(&as_json(&rashi), case.get("chandraRashi"));
        assert_eq!(&as_json(&nakshatra), case.get("suryaNakshatra"));
        assert_eq!(&as_json(&masa), case.get("masa"));
        let hindi = compute_chandra_rashi(lon, |i| resolve_masa_name(i, hi)).name;
        assert_eq!(hindi, case.get("chandraRashiHi").str());
    }

    let ephemeris = Ephemeris::new();
    let masa = golden.get("chandraMasa").items();
    assert_eq!(masa.len(), 344);
    for_each_in_parallel(masa, |case| {
        let (ms, lang) = (case.get("ms").whole(), language(case.get("lang")));
        let system = match case.get("system").str() {
            "amanta" => MasaSystem::Amanta,
            _ => MasaSystem::Purnimanta,
        };
        let lahiri = AyanamsaType::Lahiri;
        let sun_at = |ms| get_sidereal_sun_longitude(&ephemeris, ms, lahiri).unwrap();
        let got = compute_chandra_masa(
            sun_at(ms),
            get_sidereal_moon_longitude(&ephemeris, ms, lahiri).unwrap(),
            &|index, is_adhika| resolve_chandra_masa_name(index, lang, is_adhika),
            system,
            ms,
            &sun_at,
            &|ms| bounding_new_moons(&ephemeris, ms),
        );
        assert_eq!(&as_json(&got.unwrap()), case.get("result"), "{ms}");
    });

    let samvat = golden.get("samvat").items();
    assert_eq!(samvat.len(), 145);
    for case in samvat {
        let year = case.get("year").num() as i32;
        let chaitra = chaitra_new_moon(&ephemeris, year).unwrap();
        assert_eq!(chaitra, case.get("chaitraMs").whole(), "{year}");
        let got = compute_samvat(&ephemeris, case.get("ms").whole()).unwrap();
        assert_eq!(&as_json(&got), case.get("result"), "{case:?}");
    }
}

fn index_of(case: &Json, key: &str) -> i32 {
    case.get(key).num() as i32
}

/// Sunrise, sunset and the next sunrise.
fn sun_times(case: &Json) -> [i64; 3] {
    ["sunrise", "sunset", "nextSunrise"].map(|key| case.get(key).whole())
}

#[test]
fn slots_are_those_of_the_typescript() {
    let golden = read_golden("core/slots-golden.json");
    let cases = golden.get("cases").items();
    assert_eq!(cases.len(), 98);
    fn check<T: WriteJson>(got: &UnlocalizedInfo<T>, want: &Json) {
        assert_eq!(&as_json(&got.day), want.get("day"));
        assert_eq!(&as_json(&got.night), want.get("night"));
    }
    for case in cases {
        let (vara, lang) = (index_of(case, "vara"), language(case.get("lang")));
        let [rise, set, next] = sun_times(case);
        let t = get_translations(lang);
        let quality = |q| resolve_quality_name(q, lang);
        let choghadiya = |i: i32| t.choghadiya_names[i as usize].into();
        let gowri = |i: i32| t.gowri_names[i as usize].into();
        let do_ghati = |i: i32| t.do_ghati_names[i as usize].into();
        let graha = |i: i32| t.graha_names[i as usize].into();
        check(
            &compute_choghadiya(rise, set, next, vara, &choghadiya, &quality),
            case.get("choghadiya"),
        );
        check(
            &compute_hora(rise, set, next, vara, &graha),
            case.get("hora"),
        );
        check(
            &compute_gowri_panchangam(rise, set, next, vara, &gowri, &quality).unwrap(),
            case.get("gowri"),
        );
        check(
            &compute_do_ghati(rise, set, next, &do_ghati, &quality).unwrap(),
            case.get("doGhati"),
        );
    }
}

/// A window of a golden that has its ends as numbers.
fn ends(window: &UtcWindow) -> [i64; 2] {
    [window.start.ms(), window.end.ms()]
}

fn all_ends(windows: &[UtcWindow]) -> Vec<[i64; 2]> {
    windows.iter().map(ends).collect()
}

fn wanted_ends(window: &Json) -> [i64; 2] {
    ["start", "end"].map(|key| window.get(key).whole())
}

fn all_wanted_ends(windows: &Json) -> Vec<[i64; 2]> {
    windows.items().iter().map(wanted_ends).collect()
}

fn maybe<T>(json: &Json, read: impl Fn(&Json) -> T) -> Option<T> {
    (*json != Json::Null).then(|| read(json))
}

#[test]
fn windows_are_those_of_the_typescript() {
    let golden = read_golden("core/windows-golden.json");
    let cases = |name: &str, count: usize| {
        let cases = golden.get(name).items();
        assert_eq!(cases.len(), count, "{name}");
        cases
    };
    for case in cases("inauspicious", 49) {
        let vara = index_of(case, "vara");
        let [rise, set, next] = sun_times(case);
        let rahu = compute_rahu_kalam(rise, set, vara).unwrap();
        let gulika = compute_gulika_kalam(rise, set, vara).unwrap();
        let yamaganda = compute_yamaganda(rise, set, vara).unwrap();
        let dur_muhurta = compute_dur_muhurta(rise, set, next, vara);
        assert_eq!(&as_json(&rahu), case.get("rahu"));
        assert_eq!(&as_json(&gulika), case.get("gulika"));
        assert_eq!(&as_json(&yamaganda), case.get("yamaganda"));
        assert_eq!(&as_json(&dur_muhurta), case.get("durMuhurta"));
    }
    for case in cases("gandaMula", 54) {
        let lang = language(case.get("lang"));
        let got = compute_ganda_mula(index_of(case, "nakshatra"), lang).unwrap();
        assert_eq!(&as_json(&got), case.get("info"));
    }
    for case in cases("anandadi", 378) {
        let (vara, nakshatra) = (index_of(case, "vara"), index_of(case, "nakshatra"));
        let got = compute_anandadi_yoga(vara, nakshatra, language(case.get("lang"))).unwrap();
        assert_eq!(&as_json(&got), case.get("info"));
    }
    for case in cases("panchakaTypes", 7) {
        let got = classify_panchaka(index_of(case, "vara")).unwrap();
        assert_eq!(got.as_str(), case.get("type").str());
        assert_eq!(&Json::Bool(is_panchaka_dosha(got)), case.get("isDosha"));
    }
    for case in cases("panchakaFlags", 208) {
        let got = compute_panchaka(case.get("lon").num());
        assert_eq!(&Json::Bool(got), case.get("active"), "{case:?}");
    }

    let ephemeris = Ephemeris::new();
    let moon_at = |ms| get_sidereal_moon_longitude(&ephemeris, ms, AyanamsaType::Lahiri).unwrap();
    for case in cases("rahita", 90) {
        let (rise, next) = (case.get("sunrise").whole(), case.get("nextSunrise").whole());
        let got = compute_panchaka_rahita(rise, next, &moon_at).unwrap();
        assert_eq!(all_ends(&got), all_wanted_ends(case.get("windows")));
    }
    for case in cases("onsets", 90) {
        let got = find_panchaka_onset(case.get("sunrise").whole(), &moon_at).unwrap();
        assert_eq!(got, maybe(case.get("onset"), Json::whole));
    }
}

#[test]
fn moon_windows_and_muhurtas_are_those_of_the_typescript() {
    let golden = read_golden("core/bigwindows-golden.json");
    let ephemeris = Ephemeris::new();
    let lahiri = AyanamsaType::Lahiri;
    let moon_at = |ms| get_sidereal_moon_longitude(&ephemeris, ms, lahiri).unwrap();
    let sun_at = |ms| get_sidereal_sun_longitude(&ephemeris, ms, lahiri).unwrap();

    let days = golden.get("days").items();
    assert_eq!(days.len(), 400);
    for_each_in_parallel(days, |day| {
        let (rise, next) = (day.get("sunrise").whole(), day.get("nextSunrise").whole());
        let name = |l| resolve_bhadra_location_name(l, Language::En);
        let bhadra = compute_bhadra_kaal(rise, next, &moon_at, &sun_at, &name);
        let want = day.get("bhadra");
        assert_eq!(bhadra.is_none(), *want == Json::Null, "{rise}");
        if let Some(bhadra) = bhadra {
            let span = [bhadra.start.ms(), bhadra.end.ms()];
            assert_eq!(span, wanted_ends(want));
            assert_eq!(bhadra.location.as_str(), want.get("location").str());
            assert_eq!(bhadra.location_name, want.get("locationName").str());
            assert_eq!(&Json::Bool(bhadra.is_active), want.get("isActive"));
            let vasa = want.get("vasa").items();
            assert_eq!(bhadra.vasa.len(), vasa.len());
            for (got, want) in bhadra.vasa.iter().zip(vasa) {
                assert_eq!([got.start.ms(), got.end.ms()], wanted_ends(want));
                assert_eq!(got.location.as_str(), want.get("location").str());
                assert_eq!(got.location_name, want.get("locationName").str());
            }
        }

        let varjyam = compute_varjyam_windows(rise, next, &moon_at).unwrap();
        assert_eq!(all_ends(&varjyam), all_wanted_ends(day.get("varjyam")));
        let index = get_nakshatra_index_at_time(rise, &moon_at);
        assert_eq!(index, index_of(day, "nakshatraIndex"));
        let single = compute_varjyam(index, rise, next, &moon_at).unwrap();
        let want = maybe(day.get("varjyamSingle"), wanted_ends);
        assert_eq!(single.as_ref().map(ends), want);
        let amrit = compute_amrit_kala_windows(rise, next, &moon_at).unwrap();
        assert_eq!(all_ends(&amrit), all_wanted_ends(day.get("amritKala")));
    });

    let muhurtas = golden.get("muhurtas").items();
    assert_eq!(muhurtas.len(), 56);
    for case in muhurtas {
        let [rise, set, next] = sun_times(case);
        let vara = maybe(case.get("vara"), |v| v.num() as i32);
        let abhijit = compute_abhijit_muhurta(rise, set, vara).unwrap();
        let want = maybe(case.get("abhijit"), wanted_ends);
        assert_eq!(abhijit.as_ref().map(ends), want);
        for (name, got) in [
            ("brahma", compute_brahma_muhurta(rise, set)),
            ("vijaya", compute_vijaya_muhurta(rise, set)),
            ("godhuli", compute_godhuli_muhurta(set)),
            ("nishita", compute_nishita_muhurta(set, next)),
            ("madhyahna", compute_madhyahna(rise, set)),
            ("pratahSandhya", compute_pratah_sandhya(rise, set, next)),
            ("sayahnaSandhya", compute_sayahna_sandhya(set, next)),
        ] {
            assert_eq!(ends(&got.unwrap()), wanted_ends(case.get(name)), "{name}");
        }
    }

    let same = |name: &str, ours: &[i32]| assert_eq!(&as_json(ours), golden.get(name), "{name}");
    same("amritKalaOffsets", &AMRIT_KALA_OFFSET_GHATIKAS);
    same("varjyamOffsets", &VARJYAM_OFFSET_GHATIKAS);
    let vishti: Vec<bool> = (0..60).map(is_vishti_karana).collect();
    assert_eq!(&as_json(&vishti), golden.get("vishti"));
    let vasa: Vec<_> = (0..12).map(bhadra_vasa_for_rashi).collect();
    assert_eq!(&as_json(&vasa), golden.get("vasaByRashi"));
}

#[test]
fn special_yogas_are_those_of_the_typescript_for_every_input() {
    let golden = read_golden("core/bigwindows-golden.json");
    let mut digest = Sha256::default();
    let name = |t: crate::types::SpecialYogaType| format!("name:{t}").into();
    let mut found = 0;
    for vara in 0..7 {
        for tithi in 0..30 {
            for nak in 0..27 {
                for sun_nak in 0..27 {
                    let r = compute_special_yogas(vara, tithi, nak, sun_nak, &name).unwrap();
                    let head = format!("{vara},{tithi},{nak},{sun_nak}|{}|", r.len());
                    digest.update(head.as_bytes());
                    for y in &r {
                        digest.update(format!("{}={};", y.r#type, y.name).as_bytes());
                    }
                    found += r.len();
                }
            }
        }
    }
    assert_eq!(found as i64, golden.get("specialYogaTotal").whole());
    assert_eq!(digest.hex(), golden.get("specialYogaDigest").str());
}

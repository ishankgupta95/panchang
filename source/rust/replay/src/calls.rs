//! Each TypeScript name of the golden as a call of the public API.

use panchang::tables::*;
use panchang::types::*;
use panchang::{to_json, Session, WriteJson};

use crate::args::{member, text, whole, Args};
use crate::json::Json;
use crate::Kept;

pub struct Output {
    pub json: String,
    pub kept: Option<Kept>,
}

type Answer = Result<Output, PanchangError>;

fn plain(value: impl WriteJson) -> Answer {
    let json = to_json(&value);
    Ok(Output { json, kept: None })
}

fn keep<T: WriteJson>(value: T, kept: impl Fn(T) -> Kept) -> Answer {
    let json = to_json(&value);
    let kept = Some(kept(value));
    Ok(Output { json, kept })
}

/// An object with these keys, in this order, whose values are JSON already.
fn object<K: AsRef<str>>(entries: impl IntoIterator<Item = (K, String)>) -> String {
    let entries = entries.into_iter();
    let entries = entries.map(|(key, value)| format!("{}:{value}", to_json(key.as_ref())));
    format!("{{{}}}", entries.collect::<Vec<_>>().join(","))
}

/// The values under the names they belong to, as the TypeScript has them.
fn keyed<K: Copy + AsRef<str>, V: WriteJson>(keys: &[K], values: &[V]) -> Answer {
    assert_eq!(keys.len(), values.len());
    let json = object(keys.iter().zip(values).map(|(k, v)| (*k, to_json(v))));
    Ok(Output { json, kept: None })
}

/// The window of a rule: an empty list of what is allowed stays, for it is not the same as none.
fn window_json(window: &MuhurtaWindowRule) -> String {
    let mut out = Vec::new();
    for (key, of) in [
        ("nakshatras", &window.nakshatras),
        ("tithis", &window.tithis),
        ("varas", &window.varas),
    ] {
        if let Some(of) = of {
            out.push((key, to_json(of)));
        }
    }
    if !window.exclude_yogas.is_empty() {
        out.push(("excludeYogas", to_json(&window.exclude_yogas)));
    }
    for (key, on) in [
        ("excludeVishti", window.exclude_vishti),
        ("excludeFixedKaranas", window.exclude_fixed_karanas),
        ("excludeGandanta", window.exclude_gandanta),
    ] {
        if on {
            out.push((key, to_json(&true)));
        }
    }
    for (key, of) in [
        ("daylightShare", window.daylight_share),
        ("latestStartHours", window.latest_start_hours),
    ] {
        if let Some(of) = of {
            out.push((key, to_json(&of)));
        }
    }
    object(out)
}

/// A rule as TypeScript has it: what is off is left out.
fn rule_json(rule: &MuhurtaRule) -> String {
    let mut out = vec![("occasion", to_json(&rule.occasion))];
    if let Some(name) = &rule.name {
        out.push(("name", to_json(name)));
    }
    for (key, of) in [
        ("auspiciousTithis", &rule.auspicious_tithis),
        ("inauspiciousTithis", &rule.inauspicious_tithis),
        ("auspiciousNakshatras", &rule.auspicious_nakshatras),
        ("inauspiciousNakshatras", &rule.inauspicious_nakshatras),
        ("auspiciousVaras", &rule.auspicious_varas),
        ("inauspiciousVaras", &rule.inauspicious_varas),
        ("auspiciousYogas", &rule.auspicious_yogas),
        ("inauspiciousYogas", &rule.inauspicious_yogas),
    ] {
        if !of.is_empty() {
            out.push((key, to_json(of)));
        }
    }
    if let Some(bhadra) = rule.bhadra {
        out.push(("bhadra", to_json(&bhadra)));
    }
    if let Some(paksha) = rule.require_paksha {
        out.push(("requirePaksha", to_json(&paksha)));
    }
    for (key, on) in [
        ("excludeBhadra", rule.exclude_bhadra),
        ("excludeEkadashi", rule.exclude_ekadashi),
        ("excludeAdhikaMasa", rule.exclude_adhika_masa),
        ("excludeEclipse", rule.exclude_eclipse),
        ("excludeGandaMula", rule.exclude_ganda_mula),
        ("excludePanchaka", rule.exclude_panchaka),
        ("excludeKharmas", rule.exclude_kharmas),
        ("excludeChaturmas", rule.exclude_chaturmas),
        ("excludeAmavasya", rule.exclude_amavasya),
    ] {
        if on {
            out.push((key, to_json(&true)));
        }
    }
    for (key, of) in [
        ("excludeSolarMonths", &rule.exclude_solar_months),
        ("excludeLunarMonths", &rule.exclude_lunar_months),
    ] {
        if !of.is_empty() {
            out.push((key, to_json(of)));
        }
    }
    for (key, on) in [
        ("excludePitruPaksha", rule.exclude_pitru_paksha),
        ("excludeCombustion", rule.exclude_combustion),
    ] {
        if on {
            out.push((key, to_json(&true)));
        }
    }
    if let Some(window) = &rule.window {
        out.push(("window", window_json(window)));
    }
    // This one is on unless it is turned off.
    if !rule.vara_tithi_yogas {
        out.push(("varaTithiYogas", to_json(&false)));
    }
    object(out)
}

fn constant(name: &str) -> Answer {
    let json = match name {
        "ALL_SAHAM_NAMES" => return plain(panchang::ALL_SAHAM_NAMES),
        "ASHTOTTARI_ORDER" => return plain(panchang::ASHTOTTARI_ORDER),
        "ASHTOTTARI_YEARS" => {
            return keyed(&panchang::ASHTOTTARI_ORDER, &panchang::ASHTOTTARI_YEARS)
        }
        "CHARA_RASHI_YEARS" => return plain(panchang::CHARA_RASHI_YEARS),
        "GRAHA_ABBR" => return keyed(GrahaName::ALL, &panchang::GRAHA_ABBR),
        "IST_OFFSET_MINUTES" => return plain(panchang::IST_OFFSET_MINUTES),
        "IST_TIMEZONE" => return plain(panchang::IST_TIMEZONE),
        "MODERN_REFERENCE" => return plain(panchang::MODERN_REFERENCE),
        "SAMA_PADA_RASHIS" => return plain(panchang::SAMA_PADA_RASHIS),
        "TRADITIONAL_REFERENCE" => return plain(panchang::TRADITIONAL_REFERENCE),
        "VISHAMA_PADA_RASHIS" => return plain(panchang::VISHAMA_PADA_RASHIS),
        "YOGINI_ORDER" => return plain(panchang::YOGINI_ORDER),
        "YOGINI_PLANET" => return keyed(&panchang::YOGINI_ORDER, &panchang::YOGINI_PLANET),
        "YOGINI_YEARS" => return keyed(&panchang::YOGINI_ORDER, &panchang::YOGINI_YEARS),
        "STOCK_MUHURTA_RULES" => {
            let rules = panchang::stock_muhurta_rules();
            object(rules.iter().map(|rule| (&rule.occasion, rule_json(rule))))
        }
        _ => {
            // Each stock rule is a constant too, such as `vivahRule`.
            let occasion = name.strip_suffix("Rule").unwrap_or_default();
            let Some(rule) = panchang::stock_muhurta_rule(occasion) else {
                panic!("the replay does not know {name}")
            };
            rule_json(&rule)
        }
    };
    Ok(Output { json, kept: None })
}

/// The functions of a birth, a place and the options of a chart.
fn birth<T: WriteJson>(
    a: &Args<'_, '_>,
    f: impl Fn(&Session, JsDate, &GeoLocation, &BirthChartOptions) -> Result<T, PanchangError>,
) -> Answer {
    plain(f(
        a.replay.session,
        a.date(0),
        &a.location(1),
        &a.birth_options(2),
    )?)
}

fn chart<T>(a: &Args<'_, '_>, i: usize, f: impl Fn(&BirthChart) -> T) -> T {
    match &*a.result(i) {
        Kept::Chart(chart) => f(chart),
        _ => panic!("argument {i} is not a chart"),
    }
}

fn lagna(
    a: &Args<'_, '_>,
    f: impl Fn(
        &Session,
        JsDate,
        &GeoLocation,
        AyanamsaType,
        Language,
    ) -> Result<LagnaInfo, PanchangError>,
) -> Answer {
    let (location, ayanamsa) = (a.location(1), a.ayanamsa(2));
    plain(f(
        a.replay.session,
        a.date(0),
        &location,
        ayanamsa,
        a.language(3),
    )?)
}

/// `dasha` of a kept result, at a path such as `["mahaDashas", 2]` or `["mahaDashas", 2, "antarDashas", 4]`.
fn maha<T>(a: &Args<'_, '_>, i: usize, f: impl Fn(&MahaDasha) -> T) -> T {
    match (&*a.result(i), a.path(i)) {
        (Kept::Dasha(dasha), [Json::String(list), at, ..]) if list == "mahaDashas" => {
            f(&dasha.maha_dashas[whole(at) as usize])
        }
        _ => panic!("argument {i} is not in a dasha"),
    }
}

fn antar<T>(a: &Args<'_, '_>, i: usize, f: impl Fn(&AntarDasha) -> T) -> T {
    match a.path(i) {
        [_, _, Json::String(list), at] if list == "antarDashas" => {
            maha(a, i, |maha| f(&maha.antar_dashas[whole(at) as usize]))
        }
        _ => panic!("argument {i} is not an antardasha"),
    }
}

fn festivals<T>(a: &Args<'_, '_>, f: impl Fn(&AnyFestivalsFile) -> T) -> T {
    let given = a.need(0);
    if given.field("$result").is_none() {
        return f(&AnyFestivalsFile::from_json(&json_text(&with_region(given))).unwrap());
    }
    match &*a.result(0) {
        Kept::Festivals(file) => f(file),
        _ => panic!("not a festivals table"),
    }
}

/// The golden's own file of the first format has no `_meta.region`. TypeScript does not look, but its type
/// demands one, every published file has one, and the library refuses a file without it.
fn with_region(file: &Json) -> Json {
    let mut file = file.clone();
    if let Json::Object(entries) = &mut file {
        for (key, value) in entries {
            if let ("_meta", Json::Object(meta)) = (key.as_str(), value) {
                assert!(meta.iter().all(|(key, _)| key != "region"));
                meta.push(("region".into(), Json::String("all".into())));
            }
        }
    }
    file
}

fn phases<T>(a: &Args<'_, '_>, f: impl Fn(&AnyMoonPhasesFile) -> T) -> T {
    let given = a.need(0);
    if given.field("$result").is_none() {
        return f(&AnyMoonPhasesFile::from_json(&json_text(given)).unwrap());
    }
    match &*a.result(0) {
        Kept::Phases(file) => f(file),
        _ => panic!("not a moon phases table"),
    }
}

fn eclipses<T>(a: &Args<'_, '_>, f: impl Fn(&EclipsesFile) -> T) -> T {
    match &*a.result(0) {
        Kept::Eclipses(file) => f(file),
        _ => panic!("not an eclipses table"),
    }
}

fn muhurta<T>(a: &Args<'_, '_>, f: impl Fn(&MuhurtaFile) -> T) -> T {
    match &*a.result(0) {
        Kept::Muhurta(file) => f(file),
        _ => panic!("not a muhurta table"),
    }
}

/// A table file that stands in the golden, as the text it would have.
fn json_text(value: &Json) -> String {
    match value {
        Json::Null => "null".to_string(),
        Json::Bool(b) => to_json(b),
        Json::Number(n) => to_json(n),
        Json::String(s) => to_json(s),
        Json::Array(items) => {
            let items: Vec<String> = items.iter().map(json_text).collect();
            format!("[{}]", items.join(","))
        }
        Json::Object(entries) => object(entries.iter().map(|(k, v)| (k, json_text(v)))),
    }
}

/// Calls a reader with a `$date` as an instant, and with a text as it stands.
fn with_date<T>(a: &Args<'_, '_>, f: impl Fn(TableDate<'_>) -> T) -> T {
    match a.need(1) {
        Json::String(key) => f(key.as_str().into()),
        _ => f(a.date(1).into()),
    }
}

pub fn run(name: &str, a: &Args<'_, '_>) -> Answer {
    let s = a.replay.session;
    match name {
        "referenceLocation" => plain(panchang::reference_location(member!(
            ReferenceMode,
            a.need(0)
        ))),
        "resolveLocation" => {
            let own = a.get(0).map(|_| a.location(0));
            let mode = member!(ReferenceMode, a.need(1));
            plain(panchang::resolve_location(own.as_ref(), mode)?)
        }
        "formatInZone" => plain(panchang::format_in_zone(a.date(0), a.int(1))?),

        "getDailyPanchang" => {
            plain(s.daily_panchang(a.date(0), &a.location(1), &a.day_options(2))?)
        }
        "getInstantPanchang" => {
            plain(s.instant_panchang(a.date(0), &a.location(1), &a.instant_options(2))?)
        }
        "getSunrise" => plain(s.sunrise(a.date(0), &a.location(1), a.float(2))?),
        "getSunset" => plain(s.sunset(a.date(0), &a.location(1), a.float(2))?),
        "getMoonrise" => plain(s.moonrise(a.date(0), &a.location(1), a.float(2))?),
        "getMoonset" => plain(s.moonset(a.date(0), &a.location(1), a.float(2))?),
        "getAyanamsa" => plain(panchang::ayanamsa(a.date(0), a.ayanamsa(1))?),
        "getSiderealSunLongitude" => plain(s.sidereal_sun_longitude(a.date(0), a.ayanamsa(1))?),
        "getSiderealMoonLongitude" => plain(s.sidereal_moon_longitude(a.date(0), a.ayanamsa(1))?),

        "computeRashiChart" => keep(
            s.rashi_chart(a.date(0), &a.location(1), &a.birth_options(2))?,
            Kept::Chart,
        ),
        "computeNavamsa" => keep(
            s.navamsa(a.date(0), &a.location(1), &a.birth_options(2))?,
            Kept::Varga,
        ),
        "computeBhava" => birth(a, Session::bhava),
        "computeShadbala" => birth(a, Session::shadbala),
        "computeBhavaBala" => birth(a, Session::bhava_bala),
        "computeUpagrahas" => birth(a, Session::upagrahas),
        "computeKpCuspalSubLords" => birth(a, Session::kp_cuspal_sub_lords),
        "computePrashnaChart" => birth(a, Session::prashna_chart),
        "computeDivisionalChart" => {
            let varga = member!(Divisional, a.need(2));
            plain(s.divisional_chart(a.date(0), &a.location(1), varga, &a.birth_options(3))?)
        }
        "computeLagna" => lagna(a, Session::lagna),
        "computeHoraLagna" => lagna(a, Session::hora_lagna),
        "computeGhatiLagna" => lagna(a, Session::ghati_lagna),
        "computeBhavaLagna" => lagna(a, Session::bhava_lagna),
        "computeSripatiLagna" => {
            if !a.flag_option(4, "includeCusps") {
                return lagna(a, Session::sripati_lagna);
            }
            let (location, ayanamsa) = (a.location(1), a.ayanamsa(2));
            plain(s.sripati_lagna_with_cusps(a.date(0), &location, ayanamsa, a.language(3))?)
        }
        "computePlanetaryPositions" => {
            let nakshatra = a
                .prefix(2)
                .map(|p| move |i: i32| Text::from(format!("{p}{i}")));
            let rashi = a
                .prefix(3)
                .map(|p| move |i: i32| Text::from(format!("{p}{i}")));
            let node = a.get(4).map_or(NodeType::Mean, |v| member!(NodeType, v));
            plain(s.planetary_positions(
                a.date(0),
                a.ayanamsa(1),
                nakshatra.as_ref().map(|f| f as &dyn Fn(i32) -> Text),
                rashi.as_ref().map(|f| f as &dyn Fn(i32) -> Text),
                node,
            )?)
        }
        "computeVarshaphala" => {
            plain(s.varshaphala(a.date(0), a.int(1), &a.location(2), &a.birth_options(3))?)
        }
        "computeTithiPravesha" => {
            plain(s.tithi_pravesha(a.date(0), a.int(1), &a.location(2), &a.birth_options(3))?)
        }

        "computeArgala" => {
            let include_trikonargala = a.flag_option(1, "includeTrikonargala");
            let options = ArgalaOptions {
                include_trikonargala,
            };
            plain(chart(a, 0, |c| panchang::argala(c, options)))
        }
        "computeArudhas" => plain(chart(a, 0, |c| panchang::arudhas(c, a.language(1)))?),
        "computeAshtakavarga" => {
            let reductions = a.flag_option(1, "reductions");
            let options = AshtakavargaOptions { reductions };
            plain(chart(a, 0, |c| panchang::ashtakavarga(c, options)))
        }
        "computeAspects" => {
            let mut options = AspectsOptions::default();
            if let Some(value) = a.only_option(1, "nodeAspects") {
                options.node_aspects = member!(NodeAspects, value);
            }
            plain(chart(a, 0, |c| panchang::aspects(c, &options)))
        }
        "computeJaiminiKarakas" => match a.only_option(1, "variant").map(text) {
            None | Some("7-parashara") => plain(chart(a, 0, panchang::jaimini_karakas)?),
            Some("8-jaimini") => plain(chart(a, 0, panchang::jaimini8_karakas)?),
            Some(other) => panic!("no variant is {other}"),
        },
        "computeKaalSarp" => plain(chart(a, 0, panchang::kaal_sarp)?),
        "computeMangalDosha" => plain(chart(a, 0, panchang::mangal_dosha)?),
        "computePitruDosha" => plain(chart(a, 0, panchang::pitru_dosha)?),
        "computeKpSignificators" => plain(chart(a, 0, panchang::kp_significators)?),
        "computeYogas" => {
            let (types, navamsa, nodes) = a.yoga_options(1);
            let mut options = ComputeYogasOptions {
                types: &types,
                navamsa: match navamsa.as_deref() {
                    Some(Kept::Varga(navamsa)) => Some(navamsa),
                    None => None,
                    _ => panic!("not a navamsa"),
                },
                ..ComputeYogasOptions::default()
            };
            if let Some(nodes) = nodes {
                options.node_aspects = nodes;
            }
            plain(chart(a, 0, |c| panchang::yogas(c, &options))?)
        }
        "computeMangalCompatibility" => {
            let both = |boy: &_| chart(a, 1, |girl| panchang::mangal_compatibility(boy, girl));
            plain(chart(a, 0, both)?)
        }

        "computeVimshottariDasha" => keep(
            panchang::vimshottari_dasha(a.date(0), a.float(1), a.date(2))?,
            Kept::Dasha,
        ),
        "computeAshtottariDasha" => plain(panchang::ashtottari_dasha(
            a.date(0),
            a.float(1),
            a.date(2),
        )?),
        "computeYoginiDasha" => plain(panchang::yogini_dasha(a.date(0), a.float(1), a.date(2))?),
        "computeVimshottariDashaFromBirth" => {
            plain(s.vimshottari_dasha_from_birth(a.date(0), a.ayanamsa(1), a.date(2))?)
        }
        "computeVimshottariPratyantar" => plain(antar(a, 0, panchang::vimshottari_pratyantar)?),
        "computeVimshottariPratyantarIn" => {
            let both = |maha: &_| antar(a, 1, |x| panchang::vimshottari_pratyantar_in(maha, x));
            plain(maha(a, 0, both)?)
        }
        "computeCharaDasha" => {
            plain(s.chara_dasha(a.date(0), &a.location(1), a.ayanamsa(2), a.date(3))?)
        }
        "computeNarayanDasha" => {
            let (birth, location, ayanamsa) = (a.date(0), a.location(1), a.ayanamsa(2));
            plain(match a.narayan_options(3) {
                (false, as_of) => s.narayan_dasha(birth, &location, ayanamsa, as_of)?,
                (true, as_of) => s.narayan_dasha_variable(birth, &location, ayanamsa, as_of)?,
            })
        }
        "computeSadeSati" => plain(s.sade_sati(a.int(0), a.date(1), a.ayanamsa(2))?),

        "computeAshtakoot" => {
            let mut options = AshtakootOptions::default();
            if a.get(2).is_some() {
                options.gana_cancellation = a.flag_option(2, "ganaCancellation");
            }
            let (boy, girl) = (a.natal_moon(0), a.natal_moon(1));
            plain(panchang::ashtakoot(&boy, &girl, options)?)
        }
        "computePathuPorutham" => {
            let (boy, girl) = (a.natal_moon(0), a.natal_moon(1));
            plain(panchang::pathu_porutham(&boy, &girl)?)
        }
        "computeKpSubLord" => plain(panchang::kp_sub_lord(a.float(0))?),
        "computeDignity" => plain(panchang::dignity(member!(GrahaName, a.need(0)), a.int(1))?),
        "computeChandraBalam" => plain(panchang::chandra_balam(a.int(0), a.int(1), a.language(2))?),
        "computeTarabala" => plain(panchang::tarabala(a.int(0), a.int(1), a.language(2))?),
        "computeAnandadiYoga" => plain(panchang::anandadi_yoga(a.int(0), a.int(1), a.language(2))?),
        "computeGandaMula" => plain(panchang::ganda_mula(a.int(0), a.language(1))?),
        "computePanchaka" => plain(panchang::panchaka(a.float(0))),
        "classifyPanchaka" => plain(panchang::classify_panchaka(a.int(0))?),
        "isPanchakaDosha" => {
            let kind = member!(PanchakaType, a.need(0));
            plain(panchang::is_panchaka_dosha(kind))
        }
        "computeVaraTithiYogas" => plain(panchang::vara_tithi_yogas(a.int(0), a.int(1))?),

        "computeRahuKalam" => plain(panchang::rahu_kalam(a.date(0), a.date(1), a.int(2))?),
        "computeGulikaKalam" => plain(panchang::gulika_kalam(a.date(0), a.date(1), a.int(2))?),
        "computeYamaganda" => plain(panchang::yamaganda(a.date(0), a.date(1), a.int(2))?),
        "computeAbhijitMuhurta" => {
            let vara = a.get(2).map(whole);
            plain(panchang::abhijit_muhurta(a.date(0), a.date(1), vara)?)
        }
        "computeBrahmaMuhurta" => plain(panchang::brahma_muhurta(a.date(0), a.date(1))?),
        "computeVijayaMuhurta" => plain(panchang::vijaya_muhurta(a.date(0), a.date(1))?),
        "computeMadhyahna" => plain(panchang::madhyahna(a.date(0), a.date(1))?),
        "computeNishitaMuhurta" => plain(panchang::nishita_muhurta(a.date(0), a.date(1))?),
        "computeSayahnaSandhya" => plain(panchang::sayahna_sandhya(a.date(0), a.date(1))?),
        "computeGodhuliMuhurta" => plain(panchang::godhuli_muhurta(a.date(0))?),
        "computePratahSandhya" => plain(panchang::pratah_sandhya(a.date(0), a.date(1), a.date(2))?),
        "computeDoGhati" => {
            let (slot, quality) = (a.prefix(3).unwrap(), a.prefix(4).unwrap());
            plain(panchang::do_ghati(
                a.date(0),
                a.date(1),
                a.date(2),
                &|i| format!("{slot}{i}").into(),
                &|q| format!("{quality}{q}").into(),
            )?)
        }
        "computeGowriPanchangam" => {
            let (slot, quality) = (a.prefix(4).unwrap(), a.prefix(5).unwrap());
            plain(panchang::gowri_panchangam(
                a.date(0),
                a.date(1),
                a.date(2),
                a.int(3),
                &|i| format!("{slot}{i}").into(),
                &|q| format!("{quality}{q}").into(),
            )?)
        }
        "computeAmritKalaWindows" => plain(panchang::amrit_kala_windows(
            a.date(0),
            a.date(1),
            &a.moon(2),
        )?),
        "computeVarjyamWindows" => {
            plain(panchang::varjyam_windows(a.date(0), a.date(1), &a.moon(2))?)
        }
        "computePanchakaRahita" => {
            plain(panchang::panchaka_rahita(a.date(0), a.date(1), &a.moon(2))?)
        }
        "computeVarjyam" => plain(panchang::varjyam(
            a.int(0),
            a.date(1),
            a.date(2),
            &a.moon(3),
        )?),
        "findPanchakaOnset" => plain(panchang::find_panchaka_onset(a.date(0), &a.moon(1))?),

        "getUpcomingSolarEclipse" | "getUpcomingLunarEclipse" => {
            let (from, location, days) = (a.date(0), a.location(1), a.float(2));
            let found = if name == "getUpcomingSolarEclipse" {
                s.upcoming_solar_eclipse(from, &location, days, a.language(3))?
            } else {
                s.upcoming_lunar_eclipse(from, &location, days, a.language(3))?
            };
            match found {
                Some(eclipse) => keep(eclipse, Kept::Eclipse),
                None => plain(found),
            }
        }
        "isEclipseVisibleAnyPhase" => match &*a.result(0) {
            Kept::Eclipse(eclipse) => {
                plain(s.is_eclipse_visible_any_phase(eclipse, &a.location(1)))
            }
            _ => panic!("not an eclipse"),
        },
        "getEclipseDuringDay" => {
            let own = a.longitudes(4);
            let own = own.as_ref().map(|[moon, sun]| SyzygyLongitudes {
                tropical_moon: moon,
                tropical_sun: sun,
            });
            let (sunrise, next, location) = (a.date(0), a.date(1), a.location(2));
            plain(s.eclipse_during_day(sunrise, next, &location, a.language(3), own)?)
        }
        "computeEclipsesInRange" => {
            plain(s.eclipses_in_range(a.date(0), a.date(1), &a.location(2))?)
        }
        "computeEclipsesForYear" => {
            plain(s.eclipses_for_year(a.int(0), &a.location(1), &a.zone_option(2))?)
        }
        "getUpcomingEclipses" => plain(s.upcoming_eclipses(a.date(0), &a.location(1), a.int(2))?),
        // The first is the deprecated name, which is not ported.
        "getMoonPhasesInRange" | "computeMoonPhasesInRange" => {
            plain(s.moon_phases_in_range(a.date(0), a.date(1))?)
        }
        "computeMoonPhasesForYear" => plain(s.moon_phases_for_year(a.int(0), &a.zone_option(1))?),

        "computeEkadashiDatesForYear" => {
            plain(s.ekadashi_dates_for_year(a.int(0), &a.location(1), &a.listing_options(2))?)
        }
        "computeSankrantisForYear" => {
            plain(s.sankrantis_for_year(a.int(0), &a.location(1), &a.listing_options(2))?)
        }
        "computeFestivalsForYear" => {
            plain(s.festivals_for_year(a.int(0), &a.location(1), &a.listing_options(2))?)
        }
        "computeFestivalsInRange" => {
            let options = a.listing_options(3);
            plain(s.festivals_in_range(a.date(0), a.date(1), &a.location(2), &options)?)
        }
        "getHinduNewYear" => {
            let (region, options) = (a.region(1), a.convert_options(3));
            plain(s.hindu_new_year(a.int(0), region, &a.location(2), &options)?)
        }
        "convertGregorianToHindu" => {
            let options = a.convert_options(2);
            plain(s.convert_gregorian_to_hindu(a.date(0), &a.location(1), &options)?)
        }
        "convertHinduToGregorian" => {
            let options = a.convert_options(2);
            plain(s.convert_hindu_to_gregorian(&a.hindu_date(0), &a.location(1), &options)?)
        }
        "getKaliYugaYear" => plain(s.kali_yuga_year(a.date(0))?),
        "computeSamvat" => plain(s.samvat(a.date(0))?),

        "scoreMuhurta" => {
            let (rule, options) = (a.rule(2), a.score_options(3));
            plain(s.score_muhurta(a.date(0), &a.location(1), &rule, &options)?)
        }
        // The first is the deprecated name, which is not ported.
        "findAuspiciousDates" | "computeAuspiciousDatesInRange" => {
            let (rule, location, options) = (a.rule(0), a.location(3), a.score_options(4));
            plain(s.auspicious_dates_in_range(&rule, a.date(1), a.date(2), &location, &options)?)
        }
        "computeAuspiciousDatesForYear" => {
            let (rule, options) = (a.rule(1), a.score_options(3));
            plain(s.auspicious_dates_for_year(a.int(0), &rule, &a.location(2), &options)?)
        }

        "buildFestivalsTable" => {
            let json = to_json(&s.build_festivals_table(&a.festivals_options(0))?);
            let kept = Some(Kept::Festivals(AnyFestivalsFile::from_json(&json)?));
            Ok(Output { json, kept })
        }
        "buildEclipsesTable" => keep(
            s.build_eclipses_table(&a.eclipses_options(0))?,
            Kept::Eclipses,
        ),
        "buildMoonPhasesTable" => {
            let json = to_json(&s.build_moon_phases_table(&a.phases_options(0))?);
            let kept = Some(Kept::Phases(AnyMoonPhasesFile::from_json(&json)?));
            Ok(Output { json, kept })
        }
        "buildMuhurtaTable" => keep(s.build_muhurta_table(&a.muhurta_options(0))?, Kept::Muhurta),

        "readFestivalsYearRange" => plain(festivals(a, read_festivals_year_range)),
        "readFestivalsForYear" => {
            let (year, lang) = (a.int(1), a.language(2));
            plain(festivals(a, |f| read_festivals_for_year(f, year, lang)))
        }
        "readFestivalsForDate" => {
            let lang = a.language(2);
            plain(with_date(a, |d| {
                festivals(a, |f| read_festivals_for_date(f, d, lang))
            }))
        }
        "readEclipsesYearRange" => plain(eclipses(a, read_eclipses_year_range)),
        "readEclipsesForYear" => {
            let (year, lang) = (a.int(1), a.language(2));
            plain(eclipses(a, |f| read_eclipses_for_year(f, year, lang)))
        }
        "readEclipsesForDate" => {
            let lang = a.language(2);
            plain(with_date(a, |d| {
                eclipses(a, |f| read_eclipses_for_date(f, d, lang))
            }))
        }
        "readMoonPhasesYearRange" => plain(phases(a, read_moon_phases_year_range)),
        "readMoonPhasesForYear" => {
            let (year, lang) = (a.int(1), a.language(2));
            plain(phases(a, |f| read_moon_phases_for_year(f, year, lang))?)
        }
        "readMoonPhasesForDate" => {
            let lang = a.language(2);
            plain(with_date(a, |d| {
                phases(a, |f| read_moon_phases_for_date(f, d, lang))
            })?)
        }
        "readMuhurtaYearRange" => plain(muhurta(a, read_muhurta_year_range)),
        "readMuhurtaOccasion" => plain(muhurta(a, |f| read_muhurta_occasion(f).to_string())),
        "readMuhurtaForYear" => plain(muhurta(a, |f| read_muhurta_for_year(f, a.int(1)))),
        "readMuhurtaForDate" => plain(with_date(a, |d| {
            muhurta(a, |f| read_muhurta_for_date(f, d))
        })),
        "readBestMuhurtaDays" => {
            let limit = a.int(1) as usize;
            plain(muhurta(a, |f| read_best_muhurta_days(f, limit)))
        }
        _ => constant(name),
    }
}

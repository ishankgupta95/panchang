use super::charts::{house_from, placed};
use super::matching_tables::RASHI_LORD;
use crate::types::{
    BirthChart, GrahaName, KaalSarpDoshaInfo, KaalSarpSubtype, MangalCompatibility,
    MangalDoshaInfo, MangalDoshaSeverity, MangalReference, PanchangError, PanchangErrorCode,
    PitruDoshaInfo, Text,
};

const MANGAL_HOUSES: [i32; 6] = [1, 2, 4, 7, 8, 12];

/// Mangal Dosha (Manglik) status: Mars in house 1, 2, 4, 7, 8 or 12 from the lagna, the Moon or Venus,
/// less the classical cancellations. `INVALID_INPUT` when the chart lacks one of the grahas it reads.
pub fn compute_mangal_dosha(chart: &BirthChart) -> Result<MangalDoshaInfo, PanchangError> {
    let mars = placed(chart, GrahaName::Mars)?;
    let moon = placed(chart, GrahaName::Moon)?;
    let venus = placed(chart, GrahaName::Venus)?;
    let jupiter = placed(chart, GrahaName::Jupiter)?;

    let mars_rashi = mars.rashi.index;
    let reference = |ref_rashi: i32| {
        let house = house_from(ref_rashi, mars_rashi);
        MangalReference {
            afflicted: MANGAL_HOUSES.contains(&house),
            house,
        }
    };
    let from_lagna = reference(chart.lagna.rashi.index);
    let from_moon = reference(moon.rashi.index);
    let from_venus = reference(venus.rashi.index);

    let flagged = [&from_lagna, &from_moon, &from_venus].map(|r| r.afflicted);
    let severity = match flagged.iter().filter(|&&f| f).count() {
        0 => MangalDoshaSeverity::None,
        3 => MangalDoshaSeverity::Purna,
        _ => MangalDoshaSeverity::Anshik,
    };

    let mut cancellations: Vec<Text> = Vec::new();
    if severity != MangalDoshaSeverity::None {
        match mars_rashi {
            0 => cancellations.push("Mars in own sign Aries".into()),
            7 => cancellations.push("Mars in own sign Scorpio".into()),
            9 => cancellations.push("Mars exalted in Capricorn".into()),
            _ => {}
        }

        for other in [jupiter, moon, venus] {
            if mars.house == other.house {
                let text = format!("Mars conjunct {} in house {}", other.planet, mars.house);
                cancellations.push(text.into());
            }
        }

        let mars_from_jupiter = house_from(jupiter.rashi.index, mars_rashi);
        if matches!(mars_from_jupiter, 5 | 7 | 9) {
            let text = format!("Mars aspected by Jupiter ({mars_from_jupiter}th aspect)");
            cancellations.push(text.into());
        }
    }

    Ok(MangalDoshaInfo {
        // One cancellation is enough.
        afflicted: severity != MangalDoshaSeverity::None && cancellations.is_empty(),
        severity,
        from_lagna,
        from_moon,
        from_venus,
        cancellations,
    })
}

/// Mangal Dosha for a couple: two Manglik natives cancel each other, so only a Manglik matched with a
/// non-Manglik carries the dosha. `INVALID_INPUT` as in [`compute_mangal_dosha`].
pub fn compute_mangal_compatibility(
    boy_chart: &BirthChart,
    girl_chart: &BirthChart,
) -> Result<MangalCompatibility, PanchangError> {
    let boy = compute_mangal_dosha(boy_chart)?;
    let girl = compute_mangal_dosha(girl_chart)?;
    let mut cancellations: Vec<Text> = Vec::new();

    let description = match (boy.afflicted, girl.afflicted) {
        (true, true) => {
            cancellations.push("both natives Manglik, mutual cancellation".into());
            let (boy, girl) = (boy.severity, girl.severity);
            format!("both natives Manglik ({boy} / {girl}), mutually cancelled").into()
        }
        (true, false) => format!("only the boy is Manglik ({}), dosha stands", boy.severity).into(),
        (false, true) => {
            format!("only the girl is Manglik ({}), dosha stands", girl.severity).into()
        }
        (false, false) => "neither native is Manglik".into(),
    };

    Ok(MangalCompatibility {
        afflicted: boy.afflicted != girl.afflicted,
        boy,
        girl,
        cancellations,
        description,
    })
}

/// Kaal Sarp Dosha: all seven visible grahas inside one 180 deg arc bounded by Rahu and Ketu, either
/// direction; `partial` (exactly one graha outside) is informational and sets neither `afflicted` nor
/// `subtype`. `INVALID_INPUT` when the chart lacks a node, or Rahu's house has no subtype.
pub fn compute_kaal_sarp(chart: &BirthChart) -> Result<KaalSarpDoshaInfo, PanchangError> {
    let rahu = placed(chart, GrahaName::Rahu)?;
    let ketu = placed(chart, GrahaName::Ketu)?;

    let mut total = 0;
    let mut in_forward = 0;
    let mut in_backward = 0;
    for p in &chart.planets {
        if matches!(p.planet, GrahaName::Rahu | GrahaName::Ketu) {
            continue;
        }
        total += 1;
        let d = ((p.longitude - rahu.longitude) % 360.0 + 360.0) % 360.0;
        if d > 0.0 && d < 180.0 {
            in_forward += 1;
        } else if d > 180.0 && d < 360.0 {
            in_backward += 1;
        }
    }

    let afflicted = in_forward == total || in_backward == total;
    let partial = !afflicted && (in_forward == total - 1 || in_backward == total - 1);

    // The subtypes are in the order of Rahu's house.
    let subtype = if afflicted {
        let index = usize::try_from(i64::from(rahu.house) - 1).ok();
        let found = index.and_then(|i| KaalSarpSubtype::ALL.get(i));
        Some(*found.ok_or_else(|| {
            PanchangError::new(
                format!("Rahu's house must be in [1, 12], got {}", rahu.house),
                PanchangErrorCode::InvalidInput,
            )
        })?)
    } else {
        None
    };

    Ok(KaalSarpDoshaInfo {
        afflicted,
        subtype,
        partial,
        rahu_house: rahu.house,
        ketu_house: ketu.house,
    })
}

/// The lord of a rashi as a graha. `RASHI_LORD` counts them in the order of [`GrahaName`].
pub(super) fn rashi_lord_name(rashi: i32) -> Result<GrahaName, PanchangError> {
    let lord = usize::try_from(rashi).ok().and_then(|r| RASHI_LORD.get(r));
    let lord = lord.ok_or_else(|| {
        PanchangError::new(
            format!("rashi index must be integer in [0, 11], got {rashi}"),
            PanchangErrorCode::InvalidInput,
        )
    })?;
    Ok(GrahaName::ALL[*lord as usize])
}

/// Pitru Dosha, on the pandit-consensus subset of triggers. `INVALID_INPUT` when the chart lacks a graha
/// it reads or the 9th house.
pub fn compute_pitru_dosha(chart: &BirthChart) -> Result<PitruDoshaInfo, PanchangError> {
    let sun = placed(chart, GrahaName::Sun)?;
    let rahu = placed(chart, GrahaName::Rahu)?;
    let saturn = placed(chart, GrahaName::Saturn)?;

    let ninth = chart.bhava.houses.get(8).ok_or_else(|| {
        PanchangError::new(
            "the chart has no 9th house",
            PanchangErrorCode::InvalidInput,
        )
    })?;
    let ninth_lord = placed(chart, rashi_lord_name(ninth.rashi.index)?)?;

    let mut reasons: Vec<Text> = Vec::new();

    if sun.house == rahu.house {
        reasons.push(format!("Sun + Rahu conjunction in house {}", sun.house).into());
    }
    if sun.house == saturn.house {
        reasons.push(format!("Sun + Saturn conjunction in house {}", sun.house).into());
    }
    if rahu.house == 9 {
        reasons.push("Rahu in the 9th house".into());
    }
    if ninth_lord.planet != GrahaName::Sun && ninth_lord.house == rahu.house {
        let (lord, house) = (ninth_lord.planet, ninth_lord.house);
        reasons.push(format!("9th-lord {lord} conjunct Rahu in house {house}").into());
    }

    Ok(PitruDoshaInfo {
        afflicted: !reasons.is_empty(),
        reasons,
    })
}

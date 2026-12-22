use super::special_yogas_data::{
    to28, AADAL_DISTANCES, AMRIT_SIDDHI_TABLE, DWIPUSHKAR_NAKSHATRAS, JWALAMUKHI_TABLE,
    PUSHKAR_BHADRA_TITHIS, PUSHKAR_VARAS, RAVI_DISTANCES, SARVARTHA_SIDDHI_TABLE,
    TRIPUSHKAR_NAKSHATRAS, VIDAAL_DISTANCES,
};
use crate::types::{PanchangError, SpecialYogaInfo, SpecialYogaType, Text};
use crate::utils::constants::TOTAL_NAKSHATRAS;
use crate::utils::validation::{assert_nakshatra_index, assert_tithi_index, assert_vara_index};

fn has(table: &[(i32, &[i32])], key: i32, value: i32) -> bool {
    table
        .iter()
        .any(|(k, values)| *k == key && values.contains(&value))
}

pub fn compute_special_yogas(
    vara_index: i32,
    tithi_index: i32,
    nakshatra_index: i32,
    surya_nakshatra_index: i32,
    name_resolver: &dyn Fn(SpecialYogaType) -> Text,
) -> Result<Vec<SpecialYogaInfo>, PanchangError> {
    assert_vara_index(vara_index, "vara index")?;
    assert_tithi_index(tithi_index, "tithi index")?;
    assert_nakshatra_index(nakshatra_index, "nakshatra index")?;
    assert_nakshatra_index(surya_nakshatra_index, "suryaNakshatraIndex")?;

    let mut results: Vec<SpecialYogaInfo> = Vec::new();
    let mut push = |applies: bool, r#type: SpecialYogaType| {
        if applies {
            results.push(SpecialYogaInfo {
                name: name_resolver(r#type),
                r#type,
            });
        }
    };

    let tithi_number = (tithi_index % 15) + 1;

    push(
        AMRIT_SIDDHI_TABLE.contains(&(vara_index, nakshatra_index)),
        SpecialYogaType::AmritSiddhi,
    );
    push(
        has(SARVARTHA_SIDDHI_TABLE, vara_index, nakshatra_index),
        SpecialYogaType::SarvarthaSiddhi,
    );
    push(
        vara_index == 0 && nakshatra_index == 7,
        SpecialYogaType::RaviPushya,
    );
    push(
        vara_index == 4 && nakshatra_index == 7,
        SpecialYogaType::GuruPushya,
    );

    let pushkar =
        PUSHKAR_VARAS.contains(&vara_index) && PUSHKAR_BHADRA_TITHIS.contains(&tithi_number);
    push(
        pushkar && DWIPUSHKAR_NAKSHATRAS.contains(&nakshatra_index),
        SpecialYogaType::Dwipushkar,
    );
    push(
        pushkar && TRIPUSHKAR_NAKSHATRAS.contains(&nakshatra_index),
        SpecialYogaType::Tripushkar,
    );

    push(
        has(JWALAMUKHI_TABLE, tithi_number, nakshatra_index),
        SpecialYogaType::Jwalamukhi,
    );

    let moon_nak28 = to28(nakshatra_index);
    let sun_nak28 = to28(surya_nakshatra_index);
    let distance28 = ((moon_nak28 - sun_nak28 + 28) % 28) + 1;
    push(
        AADAL_DISTANCES.contains(&distance28),
        SpecialYogaType::Aadal,
    );
    push(
        VIDAAL_DISTANCES.contains(&distance28),
        SpecialYogaType::Vidaal,
    );

    let distance27 =
        ((nakshatra_index - surya_nakshatra_index + TOTAL_NAKSHATRAS) % TOTAL_NAKSHATRAS) + 1;
    push(RAVI_DISTANCES.contains(&distance27), SpecialYogaType::Ravi);

    Ok(results)
}

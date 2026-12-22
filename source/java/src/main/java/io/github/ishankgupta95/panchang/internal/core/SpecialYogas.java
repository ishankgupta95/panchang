package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.AADAL_DISTANCES;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.AMRIT_SIDDHI_TABLE;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.DWIPUSHKAR_NAKSHATRAS;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.JWALAMUKHI_TABLE;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.PUSHKAR_BHADRA_TITHIS;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.PUSHKAR_VARAS;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.RAVI_DISTANCES;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.SARVARTHA_SIDDHI_TABLE;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.TRIPUSHKAR_NAKSHATRAS;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.VIDAAL_DISTANCES;
import static io.github.ishankgupta95.panchang.internal.core.SpecialYogasData.to28;
import static io.github.ishankgupta95.panchang.internal.utils.Constants.TOTAL_NAKSHATRAS;

import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class SpecialYogas {
    private SpecialYogas() {
    }

    private static boolean has(Map<Integer, List<Integer>> table, int key, int value) {
        List<Integer> values = table.get(key);
        return values != null && values.contains(value);
    }

    public static List<SpecialYogaInfo> computeSpecialYogas(int varaIndex, int tithiIndex, int nakshatraIndex,
        int suryaNakshatraIndex, Function<SpecialYogaType, String> nameResolver) {
        Validation.assertVaraIndex(varaIndex, "vara index");
        Validation.assertTithiIndex(tithiIndex, "tithi index");
        Validation.assertNakshatraIndex(nakshatraIndex, "nakshatra index");
        Validation.assertNakshatraIndex(suryaNakshatraIndex, "suryaNakshatraIndex");

        List<SpecialYogaType> found = new ArrayList<>();

        int tithiNumber = (tithiIndex % 15) + 1;

        if (AMRIT_SIDDHI_TABLE.get(varaIndex) == nakshatraIndex) {
            found.add(SpecialYogaType.AMRIT_SIDDHI);
        }

        if (has(SARVARTHA_SIDDHI_TABLE, varaIndex, nakshatraIndex)) {
            found.add(SpecialYogaType.SARVARTHA_SIDDHI);
        }

        if (varaIndex == 0 && nakshatraIndex == 7) {
            found.add(SpecialYogaType.RAVI_PUSHYA);
        }

        if (varaIndex == 4 && nakshatraIndex == 7) {
            found.add(SpecialYogaType.GURU_PUSHYA);
        }

        boolean pushkar = PUSHKAR_VARAS.contains(varaIndex) && PUSHKAR_BHADRA_TITHIS.contains(tithiNumber);
        if (pushkar && DWIPUSHKAR_NAKSHATRAS.contains(nakshatraIndex)) {
            found.add(SpecialYogaType.DWIPUSHKAR);
        }

        if (pushkar && TRIPUSHKAR_NAKSHATRAS.contains(nakshatraIndex)) {
            found.add(SpecialYogaType.TRIPUSHKAR);
        }

        if (has(JWALAMUKHI_TABLE, tithiNumber, nakshatraIndex)) {
            found.add(SpecialYogaType.JWALAMUKHI);
        }

        int moonNak28 = to28(nakshatraIndex);
        int sunNak28 = to28(suryaNakshatraIndex);
        int distance28 = ((moonNak28 - sunNak28 + 28) % 28) + 1;
        if (AADAL_DISTANCES.contains(distance28)) {
            found.add(SpecialYogaType.AADAL);
        }
        if (VIDAAL_DISTANCES.contains(distance28)) {
            found.add(SpecialYogaType.VIDAAL);
        }

        int distance27 = ((nakshatraIndex - suryaNakshatraIndex + TOTAL_NAKSHATRAS) % TOTAL_NAKSHATRAS) + 1;
        if (RAVI_DISTANCES.contains(distance27)) {
            found.add(SpecialYogaType.RAVI);
        }

        return found.stream().map(type -> new SpecialYogaInfo(nameResolver.apply(type), type)).toList();
    }
}

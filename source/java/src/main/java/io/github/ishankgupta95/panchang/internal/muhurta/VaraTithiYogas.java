package io.github.ishankgupta95.panchang.internal.muhurta;

import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.Muhurta.VaraTithiYoga;
import io.github.ishankgupta95.panchang.types.Muhurta.VaraTithiYogaPolarity;
import io.github.ishankgupta95.panchang.types.Muhurta.VaraTithiYogaType;
import java.util.ArrayList;
import java.util.List;

/**
 * Tables from Ernst Wilhelm's <i>Muhurta Yogas: Combinations of Vara, Tithi &amp; Nakshatra</i>, indexed by tithi
 * number within the paksha (1..15). A few cells form an auspicious <i>and</i> an inauspicious yoga at once; Wilhelm
 * leaves that unresolved, so both are reported.
 */
public final class VaraTithiYogas {
    private record VaraTable(VaraTithiYogaType type, List<List<Integer>> tithis) {
    }

    private static final List<Integer> NONE = List.of();

    private static final List<VaraTable> AUSPICIOUS = List.of(
        new VaraTable(VaraTithiYogaType.SIDDHA, List.of(NONE, NONE, List.of(3, 8, 13), List.of(2, 7, 12),
            List.of(5, 10, 15), List.of(1, 6, 11), List.of(4, 9, 14))),
        new VaraTable(VaraTithiYogaType.AMRITA, List.of(List.of(1, 6, 11), List.of(2, 7, 12), List.of(1, 6, 11),
            List.of(3, 8, 13), List.of(4, 9, 14), List.of(2, 7, 12), List.of(5, 10, 15))));

    private static final List<VaraTable> INAUSPICIOUS = List.of(
        new VaraTable(VaraTithiYogaType.DAGDHA, List.of(List.of(12), List.of(11), List.of(5), List.of(2, 3),
            List.of(6), List.of(8), List.of(9))),
        new VaraTable(VaraTithiYogaType.VISHA, List.of(List.of(4), List.of(6), List.of(7), List.of(2),
            List.of(8), List.of(9), List.of(7))),
        new VaraTable(VaraTithiYogaType.HUTASANA, List.of(List.of(12), List.of(6), List.of(7), List.of(8),
            List.of(9), List.of(10), List.of(11))),
        new VaraTable(VaraTithiYogaType.KRAKACHA, List.of(List.of(12), List.of(11), List.of(10), List.of(9),
            List.of(8), List.of(7), List.of(6))),
        new VaraTable(VaraTithiYogaType.SAMVARTAKA, List.of(List.of(7), NONE, NONE, List.of(1), NONE, NONE, NONE)));

    private VaraTithiYogas() {
    }

    /**
     * Every Vara x Tithi yoga formed by a weekday and a tithi, auspicious first.
     *
     * @param varaIndex 0 = Sunday … 6 = Saturday
     * @param tithiIndex 0..29 (0 = Shukla Pratipada … 29 = Amavasya)
     */
    public static List<VaraTithiYoga> computeVaraTithiYogas(int varaIndex, int tithiIndex) {
        Validation.assertVaraIndex(varaIndex, "vara index");
        Validation.assertTithiIndex(tithiIndex, "tithi index");

        int tithiNumber = tithiIndex % 15 + 1;
        List<VaraTithiYoga> out = new ArrayList<>();
        for (VaraTable table : AUSPICIOUS) {
            if (table.tithis.get(varaIndex).contains(tithiNumber)) {
                out.add(new VaraTithiYoga(table.type, VaraTithiYogaPolarity.AUSPICIOUS));
            }
        }
        for (VaraTable table : INAUSPICIOUS) {
            if (table.tithis.get(varaIndex).contains(tithiNumber)) {
                out.add(new VaraTithiYoga(table.type, VaraTithiYogaPolarity.INAUSPICIOUS));
            }
        }
        return out;
    }
}

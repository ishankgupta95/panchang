package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.i18n.PanchangTranslations.ChandraBalamNames;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.types.Jyotish.ChandraBalamInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.ChandraBalamQuality;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.Set;

public final class ChandraBalam {
    /** Shubha houses from janma rashi; the rest are Ashubha. */
    private static final Set<Integer> STRONG_HOUSES = Set.of(1, 3, 6, 7, 10, 11);

    private ChandraBalam() {
    }

    private static void assertRashiIndex(int value, String name) {
        if (value < 0 || value > 11) {
            throw new PanchangException(
                name + " must be integer in [0, 11], got " + value, PanchangErrorCode.INVALID_INPUT);
        }
    }

    /**
     * The transit Moon's favorability from the native's janma rashi; both rashi indices are 0 = Mesha … 11 = Meena, and
     * any other is an error.
     */
    public static ChandraBalamInfo computeChandraBalam(int janmaRashiIndex, int transitMoonRashiIndex, Language lang) {
        assertRashiIndex(janmaRashiIndex, "janmaRashiIndex");
        assertRashiIndex(transitMoonRashiIndex, "transitMoonRashiIndex");

        int house = ((transitMoonRashiIndex - janmaRashiIndex + 12) % 12) + 1;
        ChandraBalamNames names = Resolver.getTranslations(lang).chandraBalamNames();
        return STRONG_HOUSES.contains(house)
            ? new ChandraBalamInfo(house, ChandraBalamQuality.STRONG, "Shubha", names.shubha())
            : new ChandraBalamInfo(house, ChandraBalamQuality.WEAK, "Ashubha", names.ashubha());
    }
}

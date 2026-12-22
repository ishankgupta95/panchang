package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.Elements.AnandadiYogaInfo;
import io.github.ishankgupta95.panchang.types.Options.Language;

public final class AnandadiYoga {
    private AnandadiYoga() {
    }

    /**
     * Anandadi Yoga: the 28-name weekday × nakshatra cycle of Muhurta-chintamani Ch. 4, reduced to 27 nakshatras in
     * {@link Constants#ANANDADI_TABLE} by eliding Abhijit.
     */
    public static AnandadiYogaInfo computeAnandadiYoga(int varaIndex, int nakshatraIndex, Language lang) {
        Validation.assertVaraIndex(varaIndex, "vara index");
        Validation.assertNakshatraIndex(nakshatraIndex, "nakshatra index");

        int index = Constants.ANANDADI_TABLE.get(varaIndex).get(nakshatraIndex);
        return new AnandadiYogaInfo(
            index, Resolver.resolveAnandadiYogaName(index, lang), Constants.ANANDADI_QUALITY.get(index));
    }
}

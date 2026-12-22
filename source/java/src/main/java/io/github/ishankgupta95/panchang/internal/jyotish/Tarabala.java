package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.i18n.PanchangTranslations.TarabalaNames;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.Jyotish.TarabalaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.TarabalaQuality;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.List;
import java.util.Set;

public final class Tarabala {
    private static final List<String> TARA_ENGLISH_NAMES = List.of(
        "Janma", "Sampat", "Vipat", "Kshema", "Pratyari", "Sadhaka", "Vadha", "Mitra", "Ati-Mitra");

    /** Vipat, Pratyari and Vadha: the inauspicious taras of the Smarta listing. */
    private static final Set<Integer> INAUSPICIOUS_TARAS = Set.of(2, 4, 6);

    private Tarabala() {
    }

    /**
     * The transit Moon's tara relative to the native's janma nakshatra. Both indices are 0 = Ashwini … 26 = Revati, and
     * any other is an error.
     */
    public static TarabalaInfo computeTarabala(int janmaNakshatraIndex, int transitNakshatraIndex, Language lang) {
        Validation.assertNakshatraIndex(janmaNakshatraIndex, "janmaNakshatraIndex");
        Validation.assertNakshatraIndex(transitNakshatraIndex, "transitNakshatraIndex");

        int taraIndex = (transitNakshatraIndex - janmaNakshatraIndex + Constants.TOTAL_NAKSHATRAS) % 9;
        TarabalaQuality quality =
            INAUSPICIOUS_TARAS.contains(taraIndex) ? TarabalaQuality.INAUSPICIOUS : TarabalaQuality.AUSPICIOUS;
        return new TarabalaInfo(taraIndex, TARA_ENGLISH_NAMES.get(taraIndex),
            nameOf(Resolver.getTranslations(lang).tarabalaNames(), taraIndex), quality);
    }

    private static String nameOf(TarabalaNames names, int taraIndex) {
        return switch (taraIndex) {
            case 0 -> names.janma();
            case 1 -> names.sampat();
            case 2 -> names.vipat();
            case 3 -> names.kshema();
            case 4 -> names.pratyari();
            case 5 -> names.sadhaka();
            case 6 -> names.vadha();
            case 7 -> names.mitra();
            default -> names.atiMitra();
        };
    }
}

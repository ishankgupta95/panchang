package io.github.ishankgupta95.panchang.internal.i18n;

import io.github.ishankgupta95.panchang.types.Elements.BhadraLocation;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaType;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaType;
import io.github.ishankgupta95.panchang.types.Options.Language;

public final class Resolver {
    private Resolver() {
    }

    /** The TypeScript gives English for any other language; here there is no other. */
    public static PanchangTranslations getTranslations(Language lang) {
        return switch (lang) {
            case EN -> En.EN;
            case HI -> Hi.HI;
        };
    }

    public static String resolvePakshaName(int index, Language lang) {
        PanchangTranslations t = getTranslations(lang);
        return index < 15 ? t.pakshaNames().shukla() : t.pakshaNames().krishna();
    }

    public static String resolveTithiName(int index, Language lang) {
        PanchangTranslations t = getTranslations(lang);
        if (index == 14) {
            return t.misc().purnima();
        }
        if (index == 29) {
            return t.misc().amavasya();
        }
        String paksha = index < 15 ? t.pakshaNames().shukla() : t.pakshaNames().krishna();
        int nameIndex = index < 15 ? index : index - 15;
        return paksha + " " + t.tithiNames().get(nameIndex);
    }

    public static String resolveNakshatraName(int index, Language lang) {
        return getTranslations(lang).nakshatraNames().get(index);
    }

    public static String resolveYogaName(int index, Language lang) {
        return getTranslations(lang).yogaNames().get(index);
    }

    public static String resolveAnandadiYogaName(int index, Language lang) {
        return getTranslations(lang).anandadiYogaNames().get(index);
    }

    public static String resolveKaranaName(int index, Language lang) {
        PanchangTranslations t = getTranslations(lang);
        if (index == 0) {
            return t.karanaNames().fixed().get(0); // Kimstughna
        }
        if (index >= 57) {
            return t.karanaNames().fixed().get(index - 56); // Shakuni=1, Chatushpada=2, Naga=3
        }
        return t.karanaNames().movable().get((index - 1) % 7);
    }

    public static String resolveMasaName(int index, Language lang) {
        return getTranslations(lang).masaNames().get(index);
    }

    public static String resolveChandraMasaName(int index, Language lang, boolean adhika) {
        PanchangTranslations t = getTranslations(lang);
        String name = t.chandraMasaNames().get(index);
        return adhika ? t.misc().adhika() + " " + name : name;
    }

    /** The name of a festival, or a text about one; a key without either comes back itself. */
    public static String resolveFestivalName(String key, Language lang) {
        PanchangTranslations t = getTranslations(lang);
        String name = t.festivalNames().get(key);
        if (name != null) {
            return name;
        }
        return switch (key) {
            case "purnima" -> t.misc().purnima();
            case "amavasya" -> t.misc().amavasya();
            case "adhika" -> t.misc().adhika();
            case "ekadashi" -> t.misc().ekadashi();
            case "pradosha" -> t.misc().pradosha();
            case "sankranti" -> t.misc().sankranti();
            default -> key;
        };
    }

    /** {@code qualityNames[quality]}: a record cannot be asked by a member. */
    public static String resolveQualityName(ChoghadiyaQuality quality, Language lang) {
        PanchangTranslations.QualityNames names = getTranslations(lang).qualityNames();
        return switch (quality) {
            case AUSPICIOUS -> names.auspicious();
            case INAUSPICIOUS -> names.inauspicious();
            case NEUTRAL -> names.neutral();
        };
    }

    /** {@code specialYogaNames[type]}. */
    public static String resolveSpecialYogaName(SpecialYogaType type, Language lang) {
        PanchangTranslations.SpecialYogaNames names = getTranslations(lang).specialYogaNames();
        return switch (type) {
            case AMRIT_SIDDHI -> names.amritSiddhi();
            case SARVARTHA_SIDDHI -> names.sarvarthaSiddhi();
            case RAVI_PUSHYA -> names.raviPushya();
            case GURU_PUSHYA -> names.guruPushya();
            case DWIPUSHKAR -> names.dwipushkar();
            case TRIPUSHKAR -> names.tripushkar();
            case JWALAMUKHI -> names.jwalamukhi();
            case AADAL -> names.aadal();
            case VIDAAL -> names.vidaal();
            case RAVI -> names.ravi();
        };
    }

    /** {@code bhadraLocationNames[location]}. */
    public static String resolveBhadraLocationName(BhadraLocation location, Language lang) {
        PanchangTranslations.BhadraLocationNames names = getTranslations(lang).bhadraLocationNames();
        return switch (location) {
            case EARTH -> names.earth();
            case HEAVEN -> names.heaven();
            case PAATAL -> names.paatal();
        };
    }

    /** {@code panchakaTypeNames[type]}. */
    public static String resolvePanchakaTypeName(PanchakaType type, Language lang) {
        PanchangTranslations.PanchakaTypeNames names = getTranslations(lang).panchakaTypeNames();
        return switch (type) {
            case ROGA -> names.roga();
            case RAJA -> names.raja();
            case AGNI -> names.agni();
            case CHORA -> names.chora();
            case MRITYU -> names.mrityu();
            case SAMANYA -> names.samanya();
        };
    }
}

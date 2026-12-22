package io.github.ishankgupta95.panchang.internal.i18n;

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
}

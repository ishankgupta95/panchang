package io.github.ishankgupta95.panchang.internal.i18n;

import java.util.List;
import java.util.Map;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/i18n/types.ts` by
 * `bash generate/tables/tables.sh`.
 *
 * @param doGhatiNames 30 entries: 0-14 daytime, 15-29 nighttime.
 * @param grahaNames Chaldean order: Sun, Venus, Mercury, Moon, Saturn, Jupiter, Mars
 * @param anandadiYogaNames 28 entries, 0 = Ananda … 27 = Vardhamana.
 */
public record PanchangTranslations(
        List<String> tithiNames,
        List<String> nakshatraNames,
        List<String> yogaNames,
        KaranaNames karanaNames,
        List<VaraName> varaNames,
        PakshaNames pakshaNames,
        List<String> masaNames,
        List<String> chandraMasaNames,
        List<String> choghadiyaNames,
        List<String> gowriNames,
        List<String> doGhatiNames,
        List<String> grahaNames,
        SpecialYogaNames specialYogaNames,
        List<String> anandadiYogaNames,
        ChandraBalamNames chandraBalamNames,
        TarabalaNames tarabalaNames,
        QualityNames qualityNames,
        BhadraLocationNames bhadraLocationNames,
        PanchakaTypeNames panchakaTypeNames,
        EclipseTranslations eclipse,
        Map<String, String> festivalNames,
        MiscNames misc
) {
    public record KaranaNames(
            List<String> movable,
            List<String> fixed
    ) {}

    public record VaraName(
            String name,
            String shortName
    ) {}

    public record PakshaNames(
            String shukla,
            String krishna
    ) {}

    public record SpecialYogaNames(
            String amritSiddhi,
            String sarvarthaSiddhi,
            String raviPushya,
            String guruPushya,
            String dwipushkar,
            String tripushkar,
            String jwalamukhi,
            String aadal,
            String vidaal,
            String ravi
    ) {}

    public record ChandraBalamNames(
            String shubha,
            String ashubha
    ) {}

    public record TarabalaNames(
            String janma,
            String sampat,
            String vipat,
            String kshema,
            String pratyari,
            String sadhaka,
            String vadha,
            String mitra,
            String atiMitra
    ) {}

    public record QualityNames(
            String auspicious,
            String inauspicious,
            String neutral
    ) {}

    public record BhadraLocationNames(
            String earth,
            String heaven,
            String paatal
    ) {}

    public record PanchakaTypeNames(
            String roga,
            String raja,
            String agni,
            String chora,
            String mrityu,
            String samanya
    ) {}

    public record EclipseKindNames(
            String solar,
            String lunar
    ) {}

    public record EclipseSubtypeNames(
            String partial,
            String total,
            String annular,
            String penumbral
    ) {}

    public record EclipseVisibilityNames(
            String visible,
            String notVisible
    ) {}

    /** @param template `{subtype}`, `{kind}`, `{percent}`, `{visibility}` are substituted. */
    public record EclipseTranslations(
            String template,
            EclipseKindNames kind,
            EclipseSubtypeNames subtype,
            EclipseVisibilityNames visibility
    ) {}

    public record MiscNames(
            String purnima,
            String amavasya,
            String adhika,
            String ekadashi,
            String pradosha,
            String sankranti
    ) {}
}

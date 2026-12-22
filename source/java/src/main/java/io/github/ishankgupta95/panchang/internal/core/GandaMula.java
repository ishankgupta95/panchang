package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.Elements.GandaMulaInfo;
import io.github.ishankgupta95.panchang.types.Elements.GandaMulaSeverity;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.Map;

public final class GandaMula {
    /**
     * The 6 "root" (gaṇḍānta-mūla) nakshatras classed inauspicious for new beginnings (Muhurta-chintamani Ch. 4 / BPHS
     * Ch. 71).
     */
    private static final Map<Integer, GandaMulaSeverity> GANDA_MULA_SEVERITY = Map.of(
        0, GandaMulaSeverity.MILD, // Ashwini
        8, GandaMulaSeverity.MILD, // Ashlesha
        9, GandaMulaSeverity.MILD, // Magha
        17, GandaMulaSeverity.SEVERE, // Jyeshtha
        18, GandaMulaSeverity.SEVERE, // Mula
        26, GandaMulaSeverity.MILD); // Revati

    private GandaMula() {
    }

    /** Whether the Moon sits in a Ganda Mula nakshatra, with its severity. */
    public static GandaMulaInfo computeGandaMula(int currentNakshatraIndex, Language lang) {
        Validation.assertNakshatraIndex(currentNakshatraIndex, "currentNakshatraIndex");

        GandaMulaSeverity severity = GANDA_MULA_SEVERITY.get(currentNakshatraIndex);
        if (severity == null) {
            return new GandaMulaInfo.Inactive();
        }

        return new GandaMulaInfo.Active(Resolver.resolveNakshatraName(currentNakshatraIndex, lang), severity);
    }
}

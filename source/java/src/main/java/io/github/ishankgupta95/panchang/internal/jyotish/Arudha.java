package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.types.Jyotish;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Arudha {
    private Arudha() {
    }

    /**
     * The 12 Arudha padas, one per bhava (Jaimini <i>Upadesa Sutras</i> Ch. 1, Rath commentary). A lagna rashi index of
     * 12 or more wraps modulo 12; a negative one gives {@code INVALID_INPUT}, and so does a chart that lacks one of the
     * seven visible grahas, or has it at a negative index from which a pada gets no rashi. There the TypeScript gives
     * padas without one.
     */
    public static List<Jyotish.Arudha> computeArudhas(BirthChart chart, Language lang) {
        int lagnaRashi = chart.lagna().rashi().index();
        if (lagnaRashi < 0) {
            throw new PanchangException(
                "lagna rashi must be a non-negative integer, got " + lagnaRashi, PanchangErrorCode.INVALID_INPUT);
        }

        Map<GrahaName, Integer> planetRashi = new EnumMap<>(GrahaName.class);
        for (PlanetPlacement p : chart.planets()) {
            planetRashi.put(p.planet(), p.rashi().index());
        }

        List<Jyotish.Arudha> out = new ArrayList<>(12);
        for (int bhava = 1; bhava <= 12; bhava++) {
            int bhavaRashi = (lagnaRashi % 12 + bhava - 1) % 12;
            GrahaName bhavaLord = Doshas.rashiLordName(bhavaRashi);
            Integer lordRashi = planetRashi.get(bhavaLord);
            if (lordRashi == null) {
                throw new PanchangException(
                    "the chart has no " + bhavaLord.value(), PanchangErrorCode.INVALID_INPUT);
            }

            // The remainders of a negative index are negative, as in the TypeScript.
            long d = ((long) lordRashi - bhavaRashi + 12) % 12 + 1;

            int arudhaRashi = (int) ((lordRashi + d - 1) % 12);

            int offsetFromBhava = (arudhaRashi - bhavaRashi + 12) % 12;
            if (offsetFromBhava == 0) {
                arudhaRashi = (arudhaRashi + 9) % 12;
            } else if (offsetFromBhava == 6) {
                arudhaRashi = (arudhaRashi + 3) % 12;
            }
            if (arudhaRashi < 0) {
                throw new PanchangException(
                    bhavaLord.value() + " at rashi " + lordRashi + " gives bhava " + bhava + " no arudha",
                    PanchangErrorCode.INVALID_INPUT);
            }

            out.add(new Jyotish.Arudha(
                bhava, arudhaRashi, Resolver.resolveMasaName(arudhaRashi, lang), Doshas.rashiLordName(arudhaRashi)));
        }
        return List.copyOf(out);
    }
}

package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.Karaka8Name;
import io.github.ishankgupta95.panchang.types.Jyotish.KarakaName;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Karakas {
    private Karakas() {
    }

    /**
     * Chara (movable) Jaimini Karakas, the 7-Karaka Parashara variant of BPHS Ch. 32: grahas ranked by descending
     * {@code degreeInRashi}, highest first; Rahu and Ketu are not in it. {@code INVALID_INPUT} when the chart lacks one
     * of the seven.
     */
    public static Map<KarakaName, GrahaName> computeJaiminiKarakas(BirthChart chart) {
        return byRole(KarakaName.class, rank(chart, 7));
    }

    /**
     * The 8-Karaka variant (Upadesa Sutras Ch. 1, per Sanjay Rath): what the TypeScript does for
     * {@code { variant: '8-jaimini' }}. It adds Rahu with its degree reversed, 30 - deg, for its permanent
     * retrogression, and makes Pitrukaraka the 5th role.
     */
    public static Map<Karaka8Name, GrahaName> computeJaimini8Karakas(BirthChart chart) {
        return byRole(Karaka8Name.class, rank(chart, 8));
    }

    private static <K extends Enum<K>> Map<K, GrahaName> byRole(Class<K> type, List<Ranked> ranked) {
        Map<K, GrahaName> out = new EnumMap<>(type);
        K[] roles = type.getEnumConstants();
        for (int i = 0; i < roles.length; i++) {
            out.put(roles[i], ranked.get(i).graha());
        }
        return Collections.unmodifiableMap(out);
    }

    private record Ranked(GrahaName graha, double degree) {
    }

    /**
     * The first {@code count} grahas in Parashara order, which doubles as the tie-break of the stable sort on equal
     * degrees. Rahu is last, so it loses every tie.
     */
    private static List<Ranked> rank(BirthChart chart, int count) {
        double[] degrees = new double[9];
        Arrays.fill(degrees, Double.NaN);
        for (PlanetPlacement p : chart.planets()) {
            degrees[p.planet().ordinal()] = p.degreeInRashi();
        }

        List<Ranked> ranked = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            GrahaName graha = GrahaName.values()[i];
            // No order has a place for NaN.
            if (Double.isNaN(degrees[i])) {
                throw new PanchangException(
                    "the chart has no degree for " + graha.value(), PanchangErrorCode.INVALID_INPUT);
            }
            ranked.add(new Ranked(graha, graha == GrahaName.RAHU ? 30 - degrees[i] : degrees[i]));
        }
        // Not Double.compare, which puts 0 above -0.
        ranked.sort((a, b) -> a.degree() > b.degree() ? -1 : a.degree() < b.degree() ? 1 : 0);
        return ranked;
    }
}

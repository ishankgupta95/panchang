package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.types.Jyotish.AspectsOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.NodeAspects;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

public final class Aspects {
    private Aspects() {
    }

    /** 0-based house offsets, beyond the universal 7th. BPHS Ch. 26. */
    private static int[] specialOffsets(GrahaName graha) {
        return switch (graha) {
            case MARS -> new int[] {3, 7};
            case JUPITER -> new int[] {4, 8};
            case SATURN -> new int[] {2, 9};
            default -> new int[0];
        };
    }

    /** Node 5th/9th aspects: BV Raman / KP convention, not BPHS. */
    private static final int[] NODE_5_9_OFFSETS = {4, 8};

    /**
     * Houses aspected by each graha: the universal 7th plus the special BPHS Ch. 26 aspects. Counted from the graha's
     * own house, not from the lagna.
     */
    public static Map<GrahaName, List<Integer>> computeAspects(BirthChart chart, AspectsOptions options) {
        Map<GrahaName, List<Integer>> out = new EnumMap<>(GrahaName.class);
        for (PlanetPlacement planet : chart.planets()) {
            out.put(planet.planet(), housesAspected(planet, options.nodeAspects()));
        }
        return Collections.unmodifiableMap(out);
    }

    private static List<Integer> housesAspected(PlanetPlacement planet, NodeAspects nodeAspects) {
        IntStream offsets = IntStream.concat(IntStream.of(6), IntStream.of(specialOffsets(planet.planet())));

        boolean isNode = planet.planet() == GrahaName.RAHU || planet.planet() == GrahaName.KETU;
        if (nodeAspects == NodeAspects.FIVE_AND_NINE && isNode) {
            offsets = IntStream.concat(offsets, IntStream.of(NODE_5_9_OFFSETS));
        }

        return offsets.map(o -> ((planet.house() - 1 + o) % 12) + 1).distinct().sorted().boxed().toList();
    }
}

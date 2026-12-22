package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.jyotish.YogasCatalog.YogaContext;
import io.github.ishankgupta95.panchang.internal.jyotish.YogasCatalog.YogaMatch;
import io.github.ishankgupta95.panchang.internal.jyotish.YogasCatalog.YogaRule;
import io.github.ishankgupta95.panchang.types.Jyotish;
import io.github.ishankgupta95.panchang.types.Jyotish.AspectsOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.ComputeYogasOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import io.github.ishankgupta95.panchang.types.Jyotish.Yoga;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Yogas {
    private Yogas() {
    }

    /**
     * Named classical yogas present in a natal D1 chart; names are transliterated proper nouns, not locale-resolved. A
     * chart that lacks a graha, or a rashi index outside 0..11, gives {@code INVALID_INPUT}.
     */
    public static List<Yoga> computeYogas(BirthChart chart, ComputeYogasOptions options) {
        YogaContext ctx = buildContext(chart, options);

        List<Yoga> out = new ArrayList<>();
        for (YogaRule rule : YogasCatalog.YOGA_CATALOG) {
            if (!options.types().isEmpty() && !options.types().contains(rule.type())) {
                continue;
            }
            YogaMatch match = rule.evaluate().apply(ctx);
            if (match != null) {
                out.add(new Yoga(rule.name(), rule.type(), match.reasons(), match.bhanga()));
            }
        }
        return List.copyOf(out);
    }

    private static YogaContext buildContext(BirthChart chart, ComputeYogasOptions options) {
        Map<GrahaName, PlanetPlacement> planets = new EnumMap<>(GrahaName.class);
        for (PlanetPlacement p : chart.planets()) {
            planets.put(p.planet(), p);
        }

        Map<GrahaName, Jyotish.Dignity> dignity = new EnumMap<>(GrahaName.class);
        for (GrahaName g : GrahaName.values()) {
            PlanetPlacement p = planets.get(g);
            if (p == null) {
                throw new PanchangException("the chart has no " + g.value(), PanchangErrorCode.INVALID_INPUT);
            }
            dignity.put(g, Dignity.computeDignity(g, p.rashi().index()));
        }
        int lagnaRashi = chart.lagna().rashi().index();
        if (lagnaRashi < 0 || lagnaRashi > 11) {
            throw new PanchangException(
                "lagna rashi must be integer in [0, 11], got " + lagnaRashi, PanchangErrorCode.INVALID_INPUT);
        }

        Map<GrahaName, List<Integer>> aspects =
            Aspects.computeAspects(chart, new AspectsOptions(options.nodeAspects()));
        return new YogaContext(chart, dignity, aspects, options.navamsa(), planets, lagnaRashi);
    }
}

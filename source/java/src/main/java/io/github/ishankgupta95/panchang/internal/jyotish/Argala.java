package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaPerBhava;
import io.github.ishankgupta95.panchang.types.Jyotish.ArgalaTrikona;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

public final class Argala {
    private Argala() {
    }

    /**
     * Per-bhava Argala (planets in the 2nd / 4th / 11th) and Virodhargala (3rd / 10th / 12th), primary form only, per
     * Jaimini <i>Upadesa Sutras</i> Ch. 1 and BPHS Ch. 51; all 9 grahas participate, with no benefic / malefic filter.
     *
     * <p>{@code includeTrikonargala} also fills {@code trikona} from the 5th (sources) and 9th (virodhakas), Ketu's
     * role reversed; the 5/9 trine, not Rath's competing 5/8 "Secondary Argala".
     */
    public static List<ArgalaPerBhava> computeArgala(BirthChart chart, ArgalaOptions options) {
        return IntStream.rangeClosed(1, 12)
            .mapToObj(bhava -> argalaOf(bhava, chart, options.includeTrikonargala()))
            .toList();
    }

    private static ArgalaPerBhava argalaOf(int bhava, BirthChart chart, boolean includeTrikona) {
        List<PlanetPlacement> argala = new ArrayList<>();
        List<PlanetPlacement> virodhargala = new ArrayList<>();
        List<PlanetPlacement> sources = new ArrayList<>();
        List<PlanetPlacement> virodhakas = new ArrayList<>();

        for (PlanetPlacement p : chart.planets()) {
            boolean isKetu = p.planet() == GrahaName.KETU;
            switch (Charts.houseFrom(bhava, p.house())) {
                case 2, 4, 11 -> argala.add(p);
                case 3, 10, 12 -> virodhargala.add(p);
                case 5 -> (isKetu ? virodhakas : sources).add(p);
                case 9 -> (isKetu ? sources : virodhakas).add(p);
                default -> { }
            }
        }

        return new ArgalaPerBhava(bhava, List.copyOf(argala), List.copyOf(virodhargala),
            includeTrikona ? new ArgalaTrikona(List.copyOf(sources), List.copyOf(virodhakas)) : null);
    }
}

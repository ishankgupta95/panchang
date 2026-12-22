package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.jyotish.AshtakavargaTables.AshtakavargaContributor;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaReduced;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakavargaResult;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetPlacement;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class Ashtakavarga {
    private Ashtakavarga() {
    }

    /**
     * The per-graha Bhinnashtaka grids and their Sarvashtaka sum (BPHS Ch. 66); Rahu and Ketu neither receive nor
     * contribute.
     *
     * <p>{@code reductions} adds the Trikona- and Ekadhipatya-Sodhana grids (BPHS Ch. 67, Santhanam recension). A graha
     * that the chart lacks contributes nothing.
     */
    public static AshtakavargaResult computeAshtakavarga(BirthChart chart, AshtakavargaOptions options) {
        Integer[] contributorRashi = collectContributorRashis(chart);

        int[][] grids = new int[7][];
        for (int receiver = 0; receiver < 7; receiver++) {
            grids[receiver] = bhinnashtakaFor(receiver, contributorRashi);
        }

        AshtakavargaReduced reduced = null;
        if (options.reductions()) {
            Set<Integer> occupied = visible(chart).map(p -> p.rashi().index()).collect(Collectors.toSet());
            int[][] reducedGrids =
                Stream.of(grids).map(grid -> applyReductions(grid, occupied)).toArray(int[][]::new);
            reduced = new AshtakavargaReduced(sumGrids(reducedGrids), byReceiver(reducedGrids));
        }

        return new AshtakavargaResult(sumGrids(grids), byReceiver(grids), reduced);
    }

    private static List<Integer> cells(int[] grid) {
        return IntStream.of(grid).boxed().toList();
    }

    private static Map<GrahaName, List<Integer>> byReceiver(int[][] grids) {
        Map<GrahaName, List<Integer>> out = new EnumMap<>(GrahaName.class);
        for (int i = 0; i < 7; i++) {
            out.put(AshtakavargaTables.ASHTAKAVARGA_RECEIVERS.get(i), cells(grids[i]));
        }
        return Collections.unmodifiableMap(out);
    }

    private static Stream<PlanetPlacement> visible(BirthChart chart) {
        return chart.planets().stream().filter(p -> p.planet() != GrahaName.RAHU && p.planet() != GrahaName.KETU);
    }

    /**
     * The rashi of each {@link AshtakavargaContributor}, which are the seven visible grahas and the lagna. Null for one
     * that the chart lacks.
     */
    private static Integer[] collectContributorRashis(BirthChart chart) {
        Integer[] out = new Integer[8];
        out[AshtakavargaContributor.LAGNA.ordinal()] = chart.lagna().rashi().index();
        visible(chart).forEach(p -> out[p.planet().ordinal()] = p.rashi().index());
        return out;
    }

    /** {@code receiver} is a place in {@code ASHTAKAVARGA_RECEIVERS}. */
    static int[] bhinnashtakaFor(int receiver, Integer[] contributorRashi) {
        int[] grid = new int[12];
        List<List<Integer>> lookup = AshtakavargaTables.BENEFIC_OFFSETS.get(receiver);
        for (int contributor = 0; contributor < 8; contributor++) {
            if (contributorRashi[contributor] == null) {
                continue;
            }
            long baseRashi = contributorRashi[contributor];
            for (int offset : lookup.get(contributor)) {
                int target = (int) ((baseRashi + offset - 1) % 12);
                // Below zero for a negative index, which has no cell in the TypeScript either.
                if (target >= 0) {
                    grid[target]++;
                }
            }
        }
        return grid;
    }

    private static List<Integer> sumGrids(int[][] grids) {
        int[] out = new int[12];
        for (int[] g : grids) {
            for (int i = 0; i < 12; i++) {
                out[i] += g[i];
            }
        }
        return cells(out);
    }

    private static int[] applyReductions(int[] grid, Set<Integer> occupied) {
        return applyEkadhipatyaSodhana(applyTrikonaSodhana(grid), occupied);
    }

    static int[] applyTrikonaSodhana(int[] grid) {
        int[] out = grid.clone();
        for (int[] triad : AshtakavargaTables.TRIKONA_TRIADS) {
            int m = Math.min(out[triad[0]], Math.min(out[triad[1]], out[triad[2]]));
            out[triad[0]] -= m;
            out[triad[1]] -= m;
            out[triad[2]] -= m;
        }
        return out;
    }

    static int[] applyEkadhipatyaSodhana(int[] grid, Set<Integer> occupied) {
        int[] out = grid.clone();
        for (int[] pair : AshtakavargaTables.EKADHIPATYA_PAIRS) {
            int a = pair[0];
            int b = pair[1];
            boolean aOcc = occupied.contains(a);
            boolean bOcc = occupied.contains(b);

            if (out[a] == 0 || out[b] == 0) {
                continue;
            }
            if (aOcc && bOcc) {
                continue;
            }

            if (!aOcc && !bOcc) {
                int m = out[a] != out[b] ? Math.min(out[a], out[b]) : 0;
                out[a] = m;
                out[b] = m;
                continue;
            }

            int occIdx = aOcc ? a : b;
            int vacIdx = aOcc ? b : a;
            out[vacIdx] = out[vacIdx] <= out[occIdx] ? 0 : out[occIdx];
        }
        return out;
    }
}

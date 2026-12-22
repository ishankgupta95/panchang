package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.types.Jyotish;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The result is the public {@link Jyotish.Dignity}, which this class hides by its name. */
public final class Dignity {
    private Dignity() {
    }

    // These four are in the order of GrahaName.

    /** BPHS ch. 3. */
    private static final int[] EXALTATION = {
        0, 1, 9, 5, 3, 11, 6,
        1, // Rahu; some traditions: Gemini
        7, // Ketu; some traditions: Sagittarius
    };

    private static final int[] DEBILITATION = {6, 7, 3, 11, 9, 5, 0, 7, 1};

    /** BPHS ch. 3. */
    private static final List<Integer> MOOLATRIKONA =
        Collections.unmodifiableList(Arrays.asList(4, 1, 0, 5, 8, 6, 10, null, null));

    private static final List<List<Integer>> OWN_RASHIS = List.of(
        List.of(4), List.of(3), List.of(0, 7), List.of(2, 5), List.of(8, 11), List.of(1, 6), List.of(9, 10),
        // Rahu/Ketu have no own sign in classical Vedic
        List.of(), List.of());

    /**
     * Dignity of a graha in a rashi (0 = Mesha … 11 = Meena, and any other is an error); friend / neutral / enemy come
     * from the rashi lord's Naisargika Maitri (BPHS ch. 4).
     */
    public static Jyotish.Dignity computeDignity(GrahaName graha, int rashi) {
        if (rashi < 0 || rashi >= 12) {
            throw new PanchangException(
                "rashi must be integer in [0, 11], got " + rashi, PanchangErrorCode.INVALID_INPUT);
        }

        int grahaIdx = graha.ordinal();
        if (EXALTATION[grahaIdx] == rashi) {
            return Jyotish.Dignity.EXALTED;
        }
        if (DEBILITATION[grahaIdx] == rashi) {
            return Jyotish.Dignity.DEBILITATED;
        }
        Integer moolatrikona = MOOLATRIKONA.get(grahaIdx);
        if (moolatrikona != null && moolatrikona == rashi) {
            return Jyotish.Dignity.MOOLATRIKONA;
        }
        if (OWN_RASHIS.get(grahaIdx).contains(rashi)) {
            return Jyotish.Dignity.OWN;
        }

        // Rahu and Ketu have no row in the 7-planet table.
        if (grahaIdx >= MatchingTables.NAISARGIKA_MAITRI.length) {
            return Jyotish.Dignity.NEUTRAL;
        }
        int lordIdx = MatchingTables.RASHI_LORD[rashi];
        if (grahaIdx == lordIdx) {
            return Jyotish.Dignity.OWN;
        }
        return switch (MatchingTables.NAISARGIKA_MAITRI[grahaIdx][lordIdx]) {
            case 1 -> Jyotish.Dignity.FRIEND;
            case -1 -> Jyotish.Dignity.ENEMY;
            default -> Jyotish.Dignity.NEUTRAL;
        };
    }
}

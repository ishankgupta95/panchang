package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Gana;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Nadi;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Varna;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Vashya;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.YoniAnimal;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootResult;
import io.github.ishankgupta95.panchang.types.Jyotish.KootName;
import io.github.ishankgupta95.panchang.types.Jyotish.KootScore;
import io.github.ishankgupta95.panchang.types.Jyotish.NatalMoon;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

public final class Matching {
    private Matching() {
    }

    /**
     * Ashtakoot Guna Milan: the 36-point compatibility test between groom (vara) and bride (vadhu), scored from each
     * native's natal Moon rashi and nakshatra. {@code INVALID_INPUT} for an index out of its range.
     */
    public static AshtakootResult computeAshtakoot(NatalMoon boy, NatalMoon girl, AshtakootOptions options) {
        validateNatalMoon(boy, "boy");
        validateNatalMoon(girl, "girl");

        List<String> cancellations = new ArrayList<>();

        List<KootScore> koots = List.of(
            scoreVarna(boy, girl),
            scoreVashya(boy, girl),
            scoreTara(boy, girl),
            scoreYoni(boy, girl),
            scoreGrahaMaitri(boy, girl),
            scoreGana(boy, girl, cancellations, options.ganaCancellation()),
            scoreBhakoot(boy, girl, cancellations),
            scoreNadi(boy, girl, cancellations));

        double totalScore = 0;
        for (KootScore k : koots) {
            totalScore += k.score();
        }
        return new AshtakootResult(totalScore, koots, List.copyOf(cancellations));
    }

    /** {@code label} is what the error calls the native. The TypeScript has this in {@code pathuPorutham.ts} too. */
    static void validateNatalMoon(NatalMoon m, String label) {
        assertWithin(m.rashi(), 0, 11, label + ".rashi");
        Validation.assertNakshatraIndex(m.nakshatra(), label + ".nakshatra");
        assertWithin(m.lagnaRashi(), 0, 11, label + ".lagnaRashi");
        assertWithin(m.navamsaRashi(), 0, 11, label + ".navamsaRashi");
        assertWithin(m.nakshatraPada(), 1, 4, label + ".nakshatraPada");
    }

    private static void assertWithin(Integer value, int low, int high, String name) {
        if (value != null && (value < low || value > high)) {
            throw new PanchangException(name + " must be integer in [" + low + ", " + high + "], got " + value,
                PanchangErrorCode.INVALID_INPUT);
        }
    }

    private static KootScore scoreVarna(NatalMoon boy, NatalMoon girl) {
        Varna boyVarna = MatchingTables.RASHI_VARNA.get(boy.rashi());
        Varna girlVarna = MatchingTables.RASHI_VARNA.get(girl.rashi());
        int boyRank = MatchingTables.VARNA_RANK[boyVarna.ordinal()];
        int girlRank = MatchingTables.VARNA_RANK[girlVarna.ordinal()];
        return new KootScore(KootName.VARNA, boyRank >= girlRank ? 1 : 0, 1,
            "Boy's varna (" + boyVarna.value() + ") vs girl's (" + girlVarna.value() + ")");
    }

    private static KootScore scoreVashya(NatalMoon boy, NatalMoon girl) {
        Vashya b = MatchingTables.RASHI_VASHYA.get(boy.rashi());
        Vashya g = MatchingTables.RASHI_VASHYA.get(girl.rashi());
        double score = MatchingTables.VASHYA_SCORE[MatchingTables.vashyaIndex(b)][MatchingTables.vashyaIndex(g)];
        return new KootScore(KootName.VASHYA, score, 2, b.value() + " ↔ " + g.value());
    }

    /** Which nakshatra {@code nakshatra} is when {@code from} is the first. */
    static int nakshatraDistance(int from, int nakshatra) {
        return ((nakshatra - from + 27) % 27) + 1;
    }

    static boolean contains(int[] items, int value) {
        return IntStream.of(items).anyMatch(item -> item == value);
    }

    private static KootScore scoreTara(NatalMoon boy, NatalMoon girl) {
        int remBoyToGirl = nakshatraDistance(boy.nakshatra(), girl.nakshatra()) % 9;
        int remGirlToBoy = nakshatraDistance(girl.nakshatra(), boy.nakshatra()) % 9;
        boolean auspiciousBoyToGirl = !contains(MatchingTables.INAUSPICIOUS_TARA_REMAINDERS, remBoyToGirl);
        boolean auspiciousGirlToBoy = !contains(MatchingTables.INAUSPICIOUS_TARA_REMAINDERS, remGirlToBoy);
        double score = (auspiciousBoyToGirl ? 1.5 : 0) + (auspiciousGirlToBoy ? 1.5 : 0);
        return new KootScore(KootName.TARA, score, 3,
            "Boy→Girl rem " + remBoyToGirl + " (" + (auspiciousBoyToGirl ? "auspicious" : "inauspicious")
                + "); Girl→Boy rem " + remGirlToBoy + " (" + (auspiciousGirlToBoy ? "auspicious" : "inauspicious")
                + ")");
    }

    private static KootScore scoreYoni(NatalMoon boy, NatalMoon girl) {
        YoniAnimal b = MatchingTables.NAKSHATRA_YONI.get(boy.nakshatra());
        YoniAnimal g = MatchingTables.NAKSHATRA_YONI.get(girl.nakshatra());
        int score = MatchingTables.YONI_SCORE[MatchingTables.yoniIndex(b)][MatchingTables.yoniIndex(g)];
        return new KootScore(KootName.YONI, score, 4, b.value() + " ↔ " + g.value());
    }

    private static KootScore scoreGrahaMaitri(NatalMoon boy, NatalMoon girl) {
        int boyLord = MatchingTables.RASHI_LORD[boy.rashi()];
        int girlLord = MatchingTables.RASHI_LORD[girl.rashi()];
        if (boyLord == girlLord) {
            // The number and not the name, as in the TypeScript.
            return new KootScore(
                KootName.GRAHA_MAITRI, 5, 5, "Same rashi-lord (graha " + boyLord + "), full marks");
        }
        int boyView = MatchingTables.NAISARGIKA_MAITRI[boyLord][girlLord];
        int girlView = MatchingTables.NAISARGIKA_MAITRI[girlLord][boyLord];
        double score = MatchingTables.GRAHA_MAITRI_SCORE
            [MatchingTables.maitriIdx(boyView)][MatchingTables.maitriIdx(girlView)];
        return new KootScore(KootName.GRAHA_MAITRI, score, 5, lordsViewsText(boyView, girlView));
    }

    static String lordsViewsText(int boyView, int girlView) {
        return "Boy lord views girl lord as " + maitriLabel(boyView)
            + "; girl lord views boy lord as " + maitriLabel(girlView);
    }

    private static String maitriLabel(int v) {
        return v == 1 ? "friend" : v == -1 ? "enemy" : "neutral";
    }

    /** Why the lords of the two rashis cancel a dosha, or null when they do not. */
    private static String lordsCancellation(NatalMoon boy, NatalMoon girl) {
        int boyLord = MatchingTables.RASHI_LORD[boy.rashi()];
        int girlLord = MatchingTables.RASHI_LORD[girl.rashi()];
        if (boyLord == girlLord) {
            return "same rashi-lord";
        }
        boolean mutualFriend = MatchingTables.NAISARGIKA_MAITRI[boyLord][girlLord] == 1
            && MatchingTables.NAISARGIKA_MAITRI[girlLord][boyLord] == 1;
        return mutualFriend ? "mutual friendship of rashi-lords" : null;
    }

    private static KootScore scoreGana(
        NatalMoon boy, NatalMoon girl, List<String> cancellations, boolean applyCancellation) {
        Gana b = MatchingTables.NAKSHATRA_GANA.get(boy.nakshatra());
        Gana g = MatchingTables.NAKSHATRA_GANA.get(girl.nakshatra());
        int score = MatchingTables.GANA_SCORE[MatchingTables.ganaIdx(b)][MatchingTables.ganaIdx(g)];
        String description = b.value() + " ↔ " + g.value();

        if (applyCancellation && score <= 1) {
            String reason = lordsCancellation(boy, girl);
            if (reason != null) {
                score = 6;
                description += ", cancelled by " + reason;
                cancellations.add("Gana: " + reason);
            }
        }

        return new KootScore(KootName.GANA, score, 6, description);
    }

    /** Whether two rashis are this far apart, counted from the boy's and from the girl's. */
    static boolean areApart(int[][] pairs, int boyToGirl, int girlToBoy) {
        for (int[] pair : pairs) {
            if (pair[0] == boyToGirl && pair[1] == girlToBoy) {
                return true;
            }
        }
        return false;
    }

    private static KootScore scoreBhakoot(NatalMoon boy, NatalMoon girl, List<String> cancellations) {
        int boyToGirl = Charts.houseFrom(boy.rashi(), girl.rashi());
        int girlToBoy = Charts.houseFrom(girl.rashi(), boy.rashi());
        String distance = "istance (" + boyToGirl + ", " + girlToBoy + ")";

        if (!areApart(MatchingTables.BHAKOOT_DOSHIC_DISTANCES, boyToGirl, girlToBoy)) {
            return new KootScore(KootName.BHAKOOT, 7, 7, "D" + distance);
        }
        String reason = bhakootCancellation(boy, girl);
        if (reason == null) {
            return new KootScore(KootName.BHAKOOT, 0, 7, "Doshic d" + distance);
        }
        cancellations.add("Bhakoot: " + reason);
        return new KootScore(KootName.BHAKOOT, 7, 7, "Doshic d" + distance + ", cancelled by " + reason);
    }

    private static String bhakootCancellation(NatalMoon boy, NatalMoon girl) {
        String reason = lordsCancellation(boy, girl);
        if (reason != null) {
            return reason;
        }
        if (boy.lagnaRashi() != null && girl.lagnaRashi() != null) {
            if (sameLord(boy.lagnaRashi(), girl.lagnaRashi())) {
                return "same lagna-lord";
            }
            if (sameLord(boy.lagnaRashi() + 6, girl.lagnaRashi() + 6)) {
                return "same 7th-house lord";
            }
        }
        if (boy.navamsaRashi() != null && girl.navamsaRashi() != null
            && sameLord(boy.navamsaRashi(), girl.navamsaRashi())) {
            return "same Navamsa lord";
        }
        return null;
    }

    private static boolean sameLord(int rashiA, int rashiB) {
        return MatchingTables.RASHI_LORD[rashiA % 12] == MatchingTables.RASHI_LORD[rashiB % 12];
    }

    private static KootScore scoreNadi(NatalMoon boy, NatalMoon girl, List<String> cancellations) {
        Nadi b = MatchingTables.NAKSHATRA_NADI.get(boy.nakshatra());
        Nadi g = MatchingTables.NAKSHATRA_NADI.get(girl.nakshatra());
        int score = b == g ? 0 : 8;
        String description = b.value() + " ↔ " + g.value();

        if (b == g) {
            boolean sameNakshatra = boy.nakshatra() == girl.nakshatra();
            if (sameNakshatra || boy.rashi() == girl.rashi()) {
                score = 8;
                String reason = sameNakshatra ? "same nakshatra" : "same rashi";
                description += ", cancelled by " + reason;
                cancellations.add("Nadi: " + reason);
            }
        }
        return new KootScore(KootName.NADI, score, 8, description);
    }
}

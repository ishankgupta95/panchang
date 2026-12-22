package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Gana;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.Vashya;
import io.github.ishankgupta95.panchang.internal.jyotish.MatchingTables.YoniAnimal;
import io.github.ishankgupta95.panchang.internal.jyotish.PathuPoruthamTables.Rajju;
import io.github.ishankgupta95.panchang.types.Jyotish.NatalMoon;
import io.github.ishankgupta95.panchang.types.Jyotish.PathuPoruthamResult;
import io.github.ishankgupta95.panchang.types.Jyotish.PoruthamName;
import io.github.ishankgupta95.panchang.types.Jyotish.PoruthamScore;
import java.util.List;

public final class PathuPorutham {
    private PathuPorutham() {
    }

    /**
     * Pathu Porutham, the Tamil 10-fold pass/fail marriage compatibility test; Dina, Mahendra and Sthree Deergha count
     * nakshatra distance girl to boy, per Tamil convention. {@code INVALID_INPUT} for an index out of its range.
     */
    public static PathuPoruthamResult computePathuPorutham(NatalMoon boy, NatalMoon girl) {
        Matching.validateNatalMoon(boy, "boy");
        Matching.validateNatalMoon(girl, "girl");

        List<PoruthamScore> poruthams = List.of(
            scoreDina(boy, girl),
            scoreGana(boy, girl),
            scoreMahendra(boy, girl),
            scoreSthreeDeergha(boy, girl),
            scoreYoni(boy, girl),
            scoreRashi(boy, girl),
            scoreRashyathipathi(boy, girl),
            scoreVasya(boy, girl),
            scoreRajju(boy, girl),
            scoreVedha(boy, girl));

        int totalPasses = (int) poruthams.stream().filter(PoruthamScore::passes).count();
        boolean vetoFailed = poruthams.stream().anyMatch(k -> k.veto() != null);
        boolean recommended = !vetoFailed && totalPasses >= 5;

        return new PathuPoruthamResult(totalPasses, recommended, poruthams);
    }

    private static PoruthamScore porutham(PoruthamName name, boolean passes, String description) {
        return new PoruthamScore(name, passes, description, null);
    }

    /** One of the three that decide the match by failing. */
    private static PoruthamScore vetoPorutham(PoruthamName name, boolean passes, String description) {
        return new PoruthamScore(name, passes, description, passes ? null : Boolean.TRUE);
    }

    private static PoruthamScore scoreDina(NatalMoon boy, NatalMoon girl) {
        int distance = Matching.nakshatraDistance(girl.nakshatra(), boy.nakshatra());
        int remainder = distance % 9;
        boolean passes = Matching.contains(PathuPoruthamTables.DINA_AUSPICIOUS_REMAINDERS, remainder);
        return porutham(PoruthamName.DINA, passes, "Girl→Boy nakshatra distance " + distance + " (mod 9 = " + remainder
            + "), " + (passes ? "auspicious" : "inauspicious"));
    }

    private static PoruthamScore scoreGana(NatalMoon boy, NatalMoon girl) {
        Gana boyGana = MatchingTables.NAKSHATRA_GANA.get(boy.nakshatra());
        Gana girlGana = MatchingTables.NAKSHATRA_GANA.get(girl.nakshatra());
        boolean fails = boyGana == Gana.MANUSHYA && girlGana == Gana.RAKSHASA
            || boyGana == Gana.RAKSHASA && girlGana == Gana.MANUSHYA;
        return porutham(PoruthamName.GANA, !fails,
            "Boy " + boyGana.value() + " ↔ Girl " + girlGana.value() + (fails ? ", clash" : ""));
    }

    private static PoruthamScore scoreMahendra(NatalMoon boy, NatalMoon girl) {
        int distance = Matching.nakshatraDistance(girl.nakshatra(), boy.nakshatra());
        boolean passes = Matching.contains(PathuPoruthamTables.MAHENDRA_AUSPICIOUS_DISTANCES, distance);
        return porutham(PoruthamName.MAHENDRA, passes, "Girl→Boy nakshatra distance " + distance + ", "
            + (passes ? "in Mahendra set {4,7,10,13,16,19,22,25}" : "not in Mahendra set"));
    }

    private static PoruthamScore scoreSthreeDeergha(NatalMoon boy, NatalMoon girl) {
        int distance = Matching.nakshatraDistance(girl.nakshatra(), boy.nakshatra());
        boolean passes = distance > 13;
        return porutham(PoruthamName.STHREE_DEERGHA, passes, "Girl→Boy nakshatra distance " + distance + ", "
            + (passes ? "longevity favorable (> 13)" : "longevity weak (≤ 13)"));
    }

    /**
     * The animal's enemy. The Tamil Yoni porutham fails only on enemy animals, not on a low Ashtakoot score: the seven
     * mahavaira pairs. Some Tamil lists add snake-rat; it is left out.
     */
    private static YoniAnimal enemyOf(YoniAnimal animal) {
        return switch (animal) {
            case HORSE -> YoniAnimal.BUFFALO;
            case BUFFALO -> YoniAnimal.HORSE;
            case ELEPHANT -> YoniAnimal.LION;
            case LION -> YoniAnimal.ELEPHANT;
            case SHEEP -> YoniAnimal.MONKEY;
            case MONKEY -> YoniAnimal.SHEEP;
            case SNAKE -> YoniAnimal.MONGOOSE;
            case MONGOOSE -> YoniAnimal.SNAKE;
            case DOG -> YoniAnimal.DEER;
            case DEER -> YoniAnimal.DOG;
            case CAT -> YoniAnimal.RAT;
            case RAT -> YoniAnimal.CAT;
            case COW -> YoniAnimal.TIGER;
            case TIGER -> YoniAnimal.COW;
        };
    }

    private static PoruthamScore scoreYoni(NatalMoon boy, NatalMoon girl) {
        YoniAnimal boyYoni = MatchingTables.NAKSHATRA_YONI.get(boy.nakshatra());
        YoniAnimal girlYoni = MatchingTables.NAKSHATRA_YONI.get(girl.nakshatra());
        boolean enemies = enemyOf(boyYoni) == girlYoni;
        return vetoPorutham(PoruthamName.YONI, !enemies,
            boyYoni.value() + " ↔ " + girlYoni.value() + ", " + (enemies ? "enemies" : "not enemies"));
    }

    private static PoruthamScore scoreRashi(NatalMoon boy, NatalMoon girl) {
        int boyToGirl = Charts.houseFrom(boy.rashi(), girl.rashi());
        int girlToBoy = Charts.houseFrom(girl.rashi(), boy.rashi());
        boolean isDoshic = Matching.areApart(PathuPoruthamTables.RASHI_DOSHIC_DISTANCES, boyToGirl, girlToBoy);
        return porutham(PoruthamName.RASHI, !isDoshic,
            "Rashi distance (" + boyToGirl + ", " + girlToBoy + ")" + (isDoshic ? ", doshic" : ""));
    }

    private static PoruthamScore scoreRashyathipathi(NatalMoon boy, NatalMoon girl) {
        int boyLord = MatchingTables.RASHI_LORD[boy.rashi()];
        int girlLord = MatchingTables.RASHI_LORD[girl.rashi()];
        if (boyLord == girlLord) {
            return porutham(PoruthamName.RASHYATHIPATHI, true,
                "Same rashi-lord (graha index " + boyLord + "), full compatibility");
        }
        int boyView = MatchingTables.NAISARGIKA_MAITRI[boyLord][girlLord];
        int girlView = MatchingTables.NAISARGIKA_MAITRI[girlLord][boyLord];
        return porutham(PoruthamName.RASHYATHIPATHI, boyView != -1 && girlView != -1,
            Matching.lordsViewsText(boyView, girlView));
    }

    private static PoruthamScore scoreVasya(NatalMoon boy, NatalMoon girl) {
        Vashya boyVashya = MatchingTables.RASHI_VASHYA.get(boy.rashi());
        Vashya girlVashya = MatchingTables.RASHI_VASHYA.get(girl.rashi());
        double score = MatchingTables.VASHYA_SCORE
            [MatchingTables.vashyaIndex(boyVashya)][MatchingTables.vashyaIndex(girlVashya)];
        return porutham(PoruthamName.VASYA, score > 0, boyVashya.value() + " ↔ " + girlVashya.value()
            + " (Ashtakoot Vashya score " + JsNum.toText(score) + "/2)");
    }

    private static PoruthamScore scoreRajju(NatalMoon boy, NatalMoon girl) {
        Rajju boyRajju = PathuPoruthamTables.NAKSHATRA_RAJJU.get(boy.nakshatra());
        Rajju girlRajju = PathuPoruthamTables.NAKSHATRA_RAJJU.get(girl.nakshatra());
        boolean sameRajju = boyRajju == girlRajju;
        return vetoPorutham(PoruthamName.RAJJU, !sameRajju, sameRajju
            ? "Both in " + boyRajju.value() + " Rajju, strong veto (longevity threat)"
            : "Boy " + boyRajju.value() + " ↔ Girl " + girlRajju.value() + ", different rajju");
    }

    private static PoruthamScore scoreVedha(NatalMoon boy, NatalMoon girl) {
        Integer partner = PathuPoruthamTables.vedhaOf(boy.nakshatra());
        boolean isVedha = partner != null && partner == girl.nakshatra();
        return vetoPorutham(PoruthamName.VEDHA, !isVedha, isVedha
            ? "Boy nakshatra " + boy.nakshatra() + " ↔ Girl nakshatra " + girl.nakshatra()
                + " are vedha partners, strong veto"
            : "No Vedha obstruction");
    }
}

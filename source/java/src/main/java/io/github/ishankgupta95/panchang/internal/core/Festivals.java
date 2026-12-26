package io.github.ishankgupta95.panchang.internal.core;

import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.ALL;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.ANDHRA_PRADESH;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.ASSAM;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.BIHAR;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.GOA;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.GUJARAT;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.HARYANA;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.HIMACHAL_PRADESH;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.JHARKHAND;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.KARNATAKA;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.KERALA;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.MADHYA_PRADESH;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.MAHARASHTRA;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.NEPAL;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.ODISHA;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.PUNJAB;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.RAJASTHAN;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.TAMIL_NADU;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.TELANGANA;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.UTTARAKHAND;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.UTTAR_PRADESH;
import static io.github.ishankgupta95.panchang.types.Options.FestivalRegion.WEST_BENGAL;

import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.Elements.FestivalType;
import io.github.ishankgupta95.panchang.types.Elements.UtcWindow;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.StringEnum;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.LongPredicate;
import java.util.function.LongToIntFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class Festivals {
    private Festivals() {
    }

    /** The part of the day a rule samples. */
    public enum FestivalDateRule implements StringEnum {
        SUNRISE("sunrise"),
        MADHYAHNA("madhyahna"),
        APARAHNA("aparahna"),
        APARAHNA_FULL("aparahna-full"),
        PRADOSHA("pradosha"),
        NISHITA("nishita"),
        JANMASHTAMI_NISHITA("janmashtami-nishita"),
        CHANDRODAYA("chandrodaya");

        private final String value;

        FestivalDateRule(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * How the day is chosen when a {@link DayGeometry} is supplied; {@code dateRule} is the sample test used without
     * one. Windows: madhyahna is the third fifth of the daytime, pradosha the first fifth of the night, nishita the 8th
     * of 15 night muhurtas, arunodaya the 96 minutes before sunrise. A sunrise rule with no {@code select} takes the
     * first of two udaya days.
     */
    private enum TithiSelection {
        /** Every day whose sunrise holds the tithi, vriddhi days included (Phagli, pending a regional capture). */
        UDAYA_EACH,
        /**
         * The later of two udaya days (Tritiya vratas joined with Chaturthi, Rath Yatra's Dwitiya with Tritiya).
         */
        UDAYA_LAST,
        /** The first udaya day with 3 muhurtas of the tithi after sunrise, else the day the tithi begins. */
        TRIMUHURTA,
        /**
         * The day whose window holds more of the tithi, the earlier on a tie; no overlap falls back to udaya.
         */
        MADHYAHNA,
        PRADOSHA,
        DAYTIME,
        /** The last day whose window touches the tithi (Rama Navami rejects Ashtami-viddha Navami). */
        MADHYAHNA_LAST,
        /**
         * The first full aparahna, else the larger overlap; none, udaya. Then {@code udayaNakshatra} may move it a day.
         */
        APARAHNA,
        /** One full nishita wins, two full the later, else the larger overlap; none, the civil day it begins. */
        NISHITA,
        /** The first day whose arunodaya touches the tithi, else the day it begins. */
        ARUNODAYA,
        /** The first day whose midday follows the tithi's start. */
        MIDDAY_START,
        /** The first day whose aparahna starts after the tithi does (the Savitri vratas join the tithi before). */
        APARAHNA_START,
        /** The first day whose sunset less 2 muhurtas follows the tithi's start. */
        NAVAMI_START,
        /** The Holika Dahan ladder on Phalguna Purnima: pradosha free of Bhadra, else Bhadra-puchha. */
        HOLIKA,
        /**
         * The first udaya day, unless that is the tenth from the Amavasya's and the tithi had begun by sunset on the
         * ninth: then the ninth (Saddula Bathukamma, fitted to the dates kept; no source states it).
         */
        UDAYA_BY_NINTH,
        /**
         * The last udaya day if it has 6 muhurtas of the tithi after sunrise, else the day before it. When
         * {@code upakarmaBarred} rejects that day, the {@code fallbackNakshatra} day of the same paksha, by 3 muhurtas.
         */
        UPAKARMA
    }

    /** {@code SKIP} and {@code SHIFT_TO_NIJA} are deliberately identical: one Nija per masa index per year. */
    private enum AdhikaBehaviour {
        SKIP,
        SHIFT_TO_NIJA,
        OBSERVE_IN_BOTH,
        /**
         * Ties the rule to the month after its own: when that one has an adhika month in front, the rule falls in it
         * instead.
         */
        BEFORE_NEXT_NIJA
    }

    /**
     * Keyed by exactly one of: masa+tithi, solarMasa+nakshatra, masa+nakshatra, masa+vara. Null is a key the TypeScript
     * leaves out. Written only while the registry is built.
     */
    private static final class FestivalRule {
        private final String key;
        private final FestivalType type;
        private Integer masa;
        private Integer tithi;
        private Integer solarMasa;
        private Integer nakshatra;
        private Integer vara;
        private FestivalDateRule dateRule = FestivalDateRule.SUNRISE;
        private boolean bhadraExclude;
        private AdhikaBehaviour adhikaBehaviour = AdhikaBehaviour.SKIP;
        /** Naming only. Diwali is "Kartika Amavasya" Purnimanta, "Ashwin" Amanta. */
        private boolean purnimantaNaming;
        /** Allow-list; null is pan-Indian. {@code ALL} marks a listed rule universal. */
        private List<FestivalRegion> regions;
        private int[] tithiRange;
        /** Kshaya anchor: {@code false} gives it to the day that holds it, {@code true} drops it. */
        private boolean excludesKshaya;
        /** Confine the anchor to Shukla paksha, judged on the sunrise tithi. */
        private boolean shuklaOnly;
        /** The later day wins when the anchor pervades the kala on two consecutive days. */
        private boolean prefersLast;
        /** Kala the anchor NAKSHATRA must pervade. Sama Upakarma is aparahna. */
        private FestivalDateRule nakshatraDateRule = FestivalDateRule.SUNRISE;
        /**
         * Second choice, used only when the anchor is absent from the rest of the paksha or {@code upakarmaBarred}
         * rejects its day. Touching no sunrise, it takes the day that contains it.
         */
        private Integer fallbackNakshatra;
        /** Day choice with a day geometry. */
        private TithiSelection select;
        /** Regions whose almanac ignores {@code select} and takes the first udaya day. */
        private List<FestivalRegion> udayaRegions = List.of();
        /** The festival falls {@code anchorOffset} days after the day chosen for this (default {@code tithi}). */
        private Integer anchorTithi;
        private int anchorOffset;
        /** A later udaya day holding this nakshatra at sunrise and in the kala takes over from a day without it. */
        private Integer udayaNakshatra;
        /** The {@code vara} falls in the 7 days ending on this tithi's udaya day. */
        private Integer varaBeforeTithi;
        /**
         * masa+vara only: judge the month in the caller's masa system (Nepal: the solar month), not always amanta.
         */
        private boolean followsMasaSystem;

        FestivalRule(String key, FestivalType type) {
            this.key = key;
            this.type = type;
        }

        FestivalRule tithi(int masa, int tithi) {
            this.masa = masa;
            this.tithi = tithi;
            return this;
        }

        FestivalRule vara(int masa, int vara) {
            this.masa = masa;
            this.vara = vara;
            return this;
        }

        FestivalRule nakshatra(int masa, int nakshatra) {
            this.masa = masa;
            this.nakshatra = nakshatra;
            return this;
        }

        FestivalRule solarNakshatra(int solarMasa, int nakshatra) {
            this.solarMasa = solarMasa;
            this.nakshatra = nakshatra;
            return this;
        }

        FestivalRule tithiRange(int first, int last) {
            this.tithiRange = new int[] {first, last};
            return this;
        }

        FestivalRule dateRule(FestivalDateRule value) {
            this.dateRule = value;
            return this;
        }

        FestivalRule adhikaBehaviour(AdhikaBehaviour value) {
            this.adhikaBehaviour = value;
            return this;
        }

        FestivalRule regions(FestivalRegion... value) {
            this.regions = List.of(value);
            return this;
        }

        FestivalRule nakshatraDateRule(FestivalDateRule value) {
            this.nakshatraDateRule = value;
            return this;
        }

        FestivalRule fallbackNakshatra(int value) {
            this.fallbackNakshatra = value;
            return this;
        }

        FestivalRule select(TithiSelection value) {
            this.select = value;
            return this;
        }

        FestivalRule udayaRegions(FestivalRegion... value) {
            this.udayaRegions = List.of(value);
            return this;
        }

        FestivalRule anchorTithi(int value) {
            this.anchorTithi = value;
            return this;
        }

        FestivalRule anchorOffset(int value) {
            this.anchorOffset = value;
            return this;
        }

        FestivalRule udayaNakshatra(int value) {
            this.udayaNakshatra = value;
            return this;
        }

        FestivalRule varaBeforeTithi(int value) {
            this.varaBeforeTithi = value;
            return this;
        }

        FestivalRule bhadraExclude() {
            this.bhadraExclude = true;
            return this;
        }

        FestivalRule purnimantaNaming() {
            this.purnimantaNaming = true;
            return this;
        }

        FestivalRule excludesKshaya() {
            this.excludesKshaya = true;
            return this;
        }

        FestivalRule shuklaOnly() {
            this.shuklaOnly = true;
            return this;
        }

        FestivalRule prefersLast() {
            this.prefersLast = true;
            return this;
        }

        FestivalRule followsMasaSystem() {
            this.followsMasaSystem = true;
            return this;
        }
    }

    private static FestivalRule major(String key) {
        return new FestivalRule(key, FestivalType.MAJOR);
    }

    private static FestivalRule minor(String key) {
        return new FestivalRule(key, FestivalType.MINOR);
    }

    /** The TypeScript's rules also have a {@code type}, which nothing reads. */
    private record SankrantiRegionalRule(String key, List<FestivalRegion> regions) {
        SankrantiRegionalRule(String key, FestivalRegion... regions) {
            this(key, List.of(regions));
        }
    }

    private static final Map<Integer, List<SankrantiRegionalRule>> SANKRANTI_REGIONAL = Map.of(
        3, List.of(
            new SankrantiRegionalRule("dakshinayana", ALL),
            new SankrantiRegionalRule("harela", UTTARAKHAND)),
        4, List.of(new SankrantiRegionalRule("singh_sankranti", ODISHA, BIHAR, JHARKHAND, NEPAL)),
        5, List.of(new SankrantiRegionalRule("sair", HIMACHAL_PRADESH)),
        9, List.of(
            new SankrantiRegionalRule("makar_sankranti", ALL),
            new SankrantiRegionalRule("pongal", TAMIL_NADU),
            new SankrantiRegionalRule("uttarayan", GUJARAT),
            new SankrantiRegionalRule("magh_bihu", ASSAM),
            new SankrantiRegionalRule("ayyappa_makara_jyothi", KERALA)));

    /** Those that keep the sunset rule of Tamil Nadu's calendar: a transit after sunset is the next day's. */
    private static final Map<Integer, List<SankrantiRegionalRule>> SUNSET_SANKRANTI_REGIONAL = Map.of(
        0, List.of(
            new SankrantiRegionalRule("puthandu", TAMIL_NADU),
            new SankrantiRegionalRule("bohag_bihu", ASSAM)),
        6, List.of(new SankrantiRegionalRule("kati_bihu", ASSAM)));

    private static final List<FestivalRegion> LOHRI_REGIONS = List.of(PUNJAB, HARYANA, HIMACHAL_PRADESH);

    /** Raja Parba: the days before, of and after Mithuna Sankranti; no 4th day. */
    private static final List<FestivalRegion> RAJA_REGIONS = List.of(ODISHA);

    /** Karthigai Deepam replaces that day's Masik Karthigai; elsewhere the day stays Masik Karthigai. */
    private static final List<FestivalRegion> KARTHIGAI_DEEPAM_REGIONS = List.of(TAMIL_NADU);

    /**
     * Chandra masa (Amanta) 0=Chaitra … 11=Phalguna; tithi 0=Shukla Pratipada … 14=Purnima … 15=Krishna Pratipada …
     * 29=Amavasya; nakshatra 0=Ashwini … 26=Revati; solar masa 0=Mesha … 11=Meena.
     */
    private static final List<FestivalRule> FESTIVAL_REGISTRY = List.of(
        major("ugadi").tithi(0, 0),
        major("rama_navami").tithi(0, 8).dateRule(FestivalDateRule.MADHYAHNA)
            .adhikaBehaviour(AdhikaBehaviour.SHIFT_TO_NIJA).select(TithiSelection.MADHYAHNA_LAST),
        major("hanuman_jayanti").tithi(0, 14),
        major("akshaya_tritiya").tithi(1, 2).dateRule(FestivalDateRule.MADHYAHNA).select(TithiSelection.TRIMUHURTA),
        major("parashurama_jayanti").tithi(1, 2).dateRule(FestivalDateRule.MADHYAHNA).select(TithiSelection.PRADOSHA),
        major("guru_purnima").tithi(3, 14),
        minor("nag_panchami").tithi(4, 4).select(TithiSelection.TRIMUHURTA),
        major("raksha_bandhan").tithi(4, 14).bhadraExclude().select(TithiSelection.TRIMUHURTA),
        major("krishna_janmashtami").tithi(4, 22).dateRule(FestivalDateRule.JANMASHTAMI_NISHITA)
            .adhikaBehaviour(AdhikaBehaviour.SHIFT_TO_NIJA),
        major("ganesh_chaturthi").tithi(5, 3).dateRule(FestivalDateRule.MADHYAHNA).select(TithiSelection.MADHYAHNA),
        major("anant_chaturdashi").tithi(5, 13),
        major("navaratri").tithi(6, 0),
        major("durga_ashtami").tithi(6, 7),
        major("maha_navami").tithi(6, 8).select(TithiSelection.NAVAMI_START).udayaRegions(KERALA),
        major("dussehra").tithi(6, 9).dateRule(FestivalDateRule.APARAHNA_FULL).select(TithiSelection.APARAHNA)
            .udayaNakshatra(21).udayaRegions(KERALA),
        major("sharad_purnima").tithi(6, 14).select(TithiSelection.NISHITA),
        major("karva_chauth").tithi(6, 18).dateRule(FestivalDateRule.CHANDRODAYA).purnimantaNaming(),
        major("dhanteras").tithi(6, 27).dateRule(FestivalDateRule.PRADOSHA).purnimantaNaming()
            .select(TithiSelection.PRADOSHA),
        major("narak_chaturdashi").tithi(6, 28).purnimantaNaming().select(TithiSelection.ARUNODAYA),
        major("diwali").tithi(6, 29).dateRule(FestivalDateRule.PRADOSHA).purnimantaNaming()
            .select(TithiSelection.PRADOSHA),
        minor("kartika_purnima").tithi(7, 14),
        major("vasant_panchami").tithi(10, 4).dateRule(FestivalDateRule.MADHYAHNA)
            .select(TithiSelection.MIDDAY_START),
        major("maha_shivaratri").tithi(10, 28).dateRule(FestivalDateRule.NISHITA).select(TithiSelection.NISHITA),
        major("holika_dahan").tithi(11, 14).select(TithiSelection.HOLIKA),
        major("holi").tithi(11, 14).select(TithiSelection.HOLIKA).anchorOffset(1),
        major("mahalaya_amavasya").tithi(5, 29).dateRule(FestivalDateRule.APARAHNA).select(TithiSelection.APARAHNA),
        major("chhath_nahay_khay").tithi(7, 3).anchorTithi(5).anchorOffset(-2),
        major("chhath_kharna").tithi(7, 4).anchorTithi(5).anchorOffset(-1),
        major("chhath_sandhya_arghya").tithi(7, 5),
        major("chhath_usha_arghya").tithi(7, 6).anchorTithi(5).anchorOffset(1),
        major("vat_savitri_amavasya").tithi(1, 29).dateRule(FestivalDateRule.APARAHNA).prefersLast()
            .select(TithiSelection.APARAHNA_START),
        major("vat_savitri_purnima").tithi(2, 14).select(TithiSelection.APARAHNA_START),
        major("yajur_upakarma").tithi(4, 14).select(TithiSelection.UPAKARMA).fallbackNakshatra(12),
        minor("shravan_somvar").vara(4, 1).adhikaBehaviour(AdhikaBehaviour.OBSERVE_IN_BOTH).followsMasaSystem(),
        minor("mangala_gauri").vara(4, 2).adhikaBehaviour(AdhikaBehaviour.OBSERVE_IN_BOTH).followsMasaSystem(),
        minor("kartik_somvar").vara(7, 1).adhikaBehaviour(AdhikaBehaviour.OBSERVE_IN_BOTH).followsMasaSystem(),
        minor("magha_shanivar").vara(10, 6).adhikaBehaviour(AdhikaBehaviour.OBSERVE_IN_BOTH).followsMasaSystem(),
        major("onam").solarNakshatra(4, 21).adhikaBehaviour(AdhikaBehaviour.OBSERVE_IN_BOTH),
        major("rig_upakarma").nakshatra(4, 21).shuklaOnly().fallbackNakshatra(12),
        major("sama_upakarma").nakshatra(5, 12).shuklaOnly().nakshatraDateRule(FestivalDateRule.APARAHNA),
        major("gudi_padwa").tithi(0, 0).regions(MAHARASHTRA, GOA),
        major("gangaur").tithi(0, 2).regions(RAJASTHAN).select(TithiSelection.UDAYA_LAST),
        major("karaga").tithi(0, 14).regions(KARNATAKA),
        minor("bonalu").vara(3, 0).adhikaBehaviour(AdhikaBehaviour.OBSERVE_IN_BOTH).regions(TELANGANA),
        major("hariyali_teej").tithi(4, 2).regions(RAJASTHAN, UTTAR_PRADESH, BIHAR, HARYANA, MADHYA_PRADESH)
            .select(TithiSelection.UDAYA_LAST),
        major("kajari_teej").tithi(4, 17).regions(RAJASTHAN, UTTAR_PRADESH, MADHYA_PRADESH)
            .select(TithiSelection.UDAYA_LAST),
        major("hartalika_teej").tithi(5, 2)
            .regions(RAJASTHAN, UTTAR_PRADESH, BIHAR, MAHARASHTRA, MADHYA_PRADESH)
            .select(TithiSelection.UDAYA_LAST),
        major("govardhan_puja").tithi(7, 0)
            .regions(UTTAR_PRADESH, BIHAR, HARYANA, RAJASTHAN, GUJARAT, MADHYA_PRADESH, PUNJAB, JHARKHAND)
            .select(TithiSelection.DAYTIME),
        major("bhai_dooj").tithi(7, 1)
            .regions(UTTAR_PRADESH, BIHAR, HARYANA, MAHARASHTRA, GUJARAT, RAJASTHAN, MADHYA_PRADESH, WEST_BENGAL,
                JHARKHAND, NEPAL)
            .select(TithiSelection.APARAHNA),
        minor("phagli").tithi(11, 14).regions(HIMACHAL_PRADESH).excludesKshaya().select(TithiSelection.UDAYA_EACH),
        major("jagannath_rath_yatra").tithi(3, 1).select(TithiSelection.UDAYA_LAST),
        major("varamahalakshmi").vara(4, 5).regions(KARNATAKA, ANDHRA_PRADESH, TELANGANA, TAMIL_NADU)
            .tithiRange(7, 13).varaBeforeTithi(14),
        major("bathukamma_start").tithi(5, 29).adhikaBehaviour(AdhikaBehaviour.BEFORE_NEXT_NIJA)
            .regions(TELANGANA),
        major("bathukamma_saddula").tithi(6, 7).select(TithiSelection.UDAYA_BY_NINTH).regions(TELANGANA),
        major("ayudha_puja").tithi(6, 8).regions(TAMIL_NADU, KARNATAKA, ANDHRA_PRADESH, TELANGANA, KERALA));

    /**
     * Named by (amanta masa, paksha): paksha 0 = Shukla (tithi 10), 1 = Krishna (tithi 25). Almanacs file the
     * Krishna names under the purnimanta month, one later: amanta Chaitra Krishna is purnimanta Vaishakha Krishna.
     */
    private static final List<List<String>> EKADASHI_NAMES = List.of(
        List.of("kamada", "varuthini"),
        List.of("mohini", "apara"),
        List.of("nirjala", "yogini"),
        List.of("devshayani", "kamika"),
        List.of("putrada", "aja"), // Putrada = Pavitra
        List.of("parivartini", "indira"),
        List.of("pashankusha", "rama"),
        List.of("prabodhini", "utpanna"),
        List.of("mokshada", "saphala"),
        List.of("pausha_putrada", "shattila"),
        List.of("jaya", "vijaya"),
        List.of("amalaki", "papamochani"));

    private static final List<String> ADHIKA_EKADASHI_NAMES = List.of("padmini", "parama");

    /** Named Pradosha by vara; sources disagree on paksha, so vara alone names it. */
    private static final List<String> PRADOSHA_NAMES = List.of(
        "ravi_pradosha",
        "som_pradosha",
        "bhauma_pradosha",
        "saumya_pradosha",
        "guru_pradosha",
        "bhrigu_pradosha",
        "shani_pradosha");

    /** One Hindu day, epoch milliseconds. */
    public record KalaDay(long sunrise, long sunset, long nextSunrise) {
    }

    /** The days around today and the instants the tithi-selection rules measure kala windows against. */
    public interface DayGeometry {
        KalaDay today();

        /** Hindu day {@code k} days from today ({@code day(0)} is {@code today}); null past a polar gap. */
        KalaDay day(int k);

        int tithiAt(long ms);

        int nakshatraAt(long ms);

        /**
         * The instant, to 1 s, at which the Moon-Sun elongation reaches {@code deg} for the crossing nearest
         * {@code nearMs}. Bracketed on a fixed 6 h grid, so every day that asks gets the same instant.
         */
        long elongationReaches(int deg, long nearMs);

        /** Local civil day number of an instant (days since 1970-01-01 local). */
        long localDay(long ms);
    }

    /** The samples at the start and at the end of each kala of another day. */
    public record KalaSamples(Map<FestivalDateRule, Integer> start, Map<FestivalDateRule, Integer> end) {
        public static final KalaSamples NONE = new KalaSamples(Map.of(), Map.of());

        private boolean has(FestivalDateRule rule, int value) {
            return is(start.get(rule), value) || is(end.get(rule), value);
        }
    }

    /** An amanta month. */
    public record MonthOfDay(int index, boolean isAdhika) {
    }

    /**
     * @param nextDayClaims Tomorrow is the udaya-Ashtami day and its nishita has Ashtami or Rohini
     * @param prevDayClaimed Yesterday was an udaya-Ashtami day that already claimed (vriddha)
     * @param ashtamiBetweenNishitas Udaya Ashtami that touches neither last night's nishita nor tonight's: no other day
     *     can claim it
     */
    public record JanmashtamiNishita(boolean ashtamiAtNishita, boolean rohiniAtNishita, boolean nextDayClaims,
        boolean prevDayClaimed, boolean ashtamiBetweenNishitas) {
    }

    /**
     * Index fields are taken at sunrise. Null is a key the TypeScript leaves out. The caller fills one in and hands it
     * over; nothing here writes to it.
     */
    public static final class FestivalComputeContext {
        public int tithiIndex;
        public int nakshatraIndex;
        /**
         * Krittika's day: the first day it holds a sunset, else the day it holds a sunrise. Absent: Krittika at
         * sunrise.
         */
        public Boolean masikKarthigaiToday;
        /**
         * Of the Masik Karthigai days in Tamil Karthigai (Sun in Vrischika at sunset), the one nearest that month's
         * full moon. Lazy.
         */
        public BooleanSupplier karthigaiDeepamToday;
        /** Nakshatra at each kala's opening and closing instant, mirroring the tithi ladder. */
        public Map<FestivalDateRule, Integer> nakshatraByRule = Map.of();
        public Map<FestivalDateRule, Integer> nakshatraByRuleStart = Map.of();
        /** Nakshatra at YESTERDAY's sunrise, for the vriddha guard. */
        public Integer priorDayNakshatraIndex;
        /** Nakshatra at TOMORROW's sunrise: a solar-month nakshatra touching neither sunrise is kshaya today. */
        public Integer nextDayNakshatraIndex;
        /**
         * Solar masa at YESTERDAY's sunrise, so a vriddha pair straddling the month start keeps its in-month day.
         */
        public Integer priorDaySolarMasaIndex;
        /**
         * Another transit of the nakshatra gets a day later in today's solar month. Lazy: only a solar-month rule asks.
         */
        public IntPredicate nakshatraLaterInSolarMonth;
        /** Nakshatras on a sunrise in the rest of this paksha. Lazy: only {@code fallbackNakshatra} asks. */
        public Supplier<Set<Integer>> remainingPakshaSunriseNakshatras;
        /** Tithi at TOMORROW's kala samples. Lazy: only a {@code prefersLast} rule asks. */
        public Supplier<KalaSamples> nextDayTithiByRule;
        /** Nakshatra at TOMORROW's kala samples, for the later-day dedupe. Lazy. */
        public Supplier<KalaSamples> nextDayNakshatraByRule;
        /** Nakshatra at YESTERDAY's kala samples, for a transit that falls between two kalas. Lazy. */
        public Supplier<KalaSamples> priorDayNakshatraByRule;
        /** Tithis current at neither sunrise. Empty at the location-free call site in {@code Panchang}. */
        public Set<Integer> kshayaTithiIndices = Set.of();
        /** Amanta masa at the NEXT sunrise. Read only for a kshaya Shukla Pratipada. */
        public Integer nextDayMasaIndex;
        public Boolean nextDayIsAdhika;
        /** Lazy amanta masa at the NEXT sunrise, for a span that opens a month after today's sunrise. */
        public Supplier<MonthOfDay> nextDayMasa;
        /** Lazy: the amanta month today's lunation swallows (kshaya), or null. */
        public Supplier<Integer> lostMasaIndex;
        /** Lazy: whether the lunation after today's is adhika. Null: it is not. */
        public Supplier<Boolean> isNextMasaAdhika;
        /**
         * Lazy: Simha Sankranti, or an umbral lunar eclipse seen here, begins on this day before the middle of its
         * night. Absent: never.
         */
        public Predicate<KalaDay> upakarmaBarred;
        /** Absent (the instant path), every rule falls back to its {@code dateRule} samples. */
        public DayGeometry dayGeometry;
        /** Amanta. */
        public int chandraMasaIndex;
        /**
         * Month for {@code followsMasaSystem} rules: the caller's masa system, or the Nepali solar month. Absent:
         * amanta.
         */
        public Integer varaMasaIndex;
        public String amantaMasaName;
        public String purnimantaMasaName;
        public boolean isAdhika;
        public int varaIndex;
        public int solarMasaIndex;
        /** Missing entries fall back to {@code tithiIndex}. */
        public Map<FestivalDateRule, Integer> tithiByRule = Map.of();
        /** Kala START tithi; {@code tithiByRule} holds the end. */
        public Map<FestivalDateRule, Integer> tithiByRuleStart = Map.of();
        public Map<FestivalDateRule, Integer> priorDayTithiByRule = Map.of();
        public Map<FestivalDateRule, Integer> priorDayTithiByRuleStart = Map.of();
        /** Absent, {@code JANMASHTAMI_NISHITA} degrades to plain nishita prevalence. */
        public JanmashtamiNishita janmashtamiNishita;
        /**
         * The sign the Sun enters between the middle of last night and of tonight; Makara goes by the sunsets.
         * In Odisha the cut is 22:00 local mean time, Makara included.
         */
        public Integer sankrantiRashi;
        /** The sign it enters between yesterday's sunset and today's. */
        public Integer sunsetSankrantiRashi;
        public Integer nextDaySankrantiRashi;
        /** The key of the day of Raja Parba this is, by Odisha's own Mithuna Sankranti, or null. */
        public String rajaParbaDay;
        public boolean vaisakhiToday;
        public boolean vishuToday;
        public boolean pohelaBoishakhToday;
        /** Dashami still active at arunodaya (~96 min before sunrise). */
        public boolean ekadashiDashamiViddha;
        public boolean vaishnavaDwadashiToday;
        /** The whole Ekadashi tithi falls between two sunrises. */
        public boolean ekadashiKshayaToday;
        /** Day after a kshaya Ekadashi: the Vaishnava ("Gauna") fast. */
        public boolean ekadashiGaunaToday;
        public boolean ekadashiVriddhaDwadashiToday;
        public boolean ekadashiVriddhaDwadashiTomorrow;
        /** Trisprisha: no sunrise inside Dwadashi, so the fast advances to day 1. */
        public boolean ekadashiTrisprishaToday;
        public boolean ekadashiTrisprishaYesterday;
        /**
         * Ekadashi at today's AND tomorrow's sunrise: the fast is tomorrow, unless {@code ekadashiVriddhaTrisprisha}.
         */
        public boolean ekadashiVriddhaFirstDay;
        /**
         * Vriddha day 1 whose Dwadashi touches no sunrise: the Smarta fast is today, the Vaishnava tomorrow.
         */
        public boolean ekadashiVriddhaTrisprisha;
        public UtcWindow bhadra;
        /** Already offset-adjusted for local display. */
        public Function<Instant, String> formatClock;
        /** Absent: {@code ALL}. */
        public FestivalRegion region;

        /** The nakshatra begins and ends between today's sunrise and tomorrow's. */
        private boolean isKshayaNakshatra(int n) {
            return nakshatraIndex == (n + 26) % 27 && is(nextDayNakshatraIndex, (n + 1) % 27);
        }

        private boolean nakshatraPrevails(FestivalRule rule, int nakshatra) {
            FestivalDateRule dateRule = rule.nakshatraDateRule;
            if (dateRule == FestivalDateRule.SUNRISE) {
                return nakshatraIndex == nakshatra && !is(priorDayNakshatraIndex, nakshatra);
            }
            boolean prevailsToday = is(nakshatraByRuleStart.get(dateRule), nakshatra)
                || is(nakshatraByRule.get(dateRule), nakshatra);
            if (!prevailsToday) {
                // A transit that falls between two kalas keeps the day whose sunrise holds it.
                return nakshatraIndex == nakshatra && priorDayNakshatraByRule != null
                    && !priorDayNakshatraByRule.get().has(dateRule, nakshatra);
            }
            return nextDayNakshatraByRule == null || !nextDayNakshatraByRule.get().has(dateRule, nakshatra);
        }

        private boolean isUpakarmaBarred(KalaDay d) {
            return upakarmaBarred != null && upakarmaBarred.test(d);
        }

        /** {@code upakarmaBarred} rejects the first day from today whose sunrise has the nakshatra. */
        private boolean nakshatraDayBarred(int nakshatra) {
            if (dayGeometry == null) {
                return false;
            }
            for (int k = 0; k <= 15; k++) {
                KalaDay d = dayGeometry.day(k);
                if (d == null) {
                    return false;
                }
                if (dayGeometry.nakshatraAt(d.sunrise) == nakshatra) {
                    return isUpakarmaBarred(d);
                }
            }
            return false;
        }

        private int tithiForRule(FestivalDateRule rule) {
            Integer tithi = rule == FestivalDateRule.SUNRISE ? null : tithiByRule.get(rule);
            return orElse(tithi, tithiIndex);
        }

        private Integer tithiForRuleStart(FestivalDateRule rule) {
            return rule == FestivalDateRule.SUNRISE ? (Integer) tithiIndex : tithiByRuleStart.get(rule);
        }

        private Integer priorDayTithiForRule(FestivalDateRule rule) {
            return rule == FestivalDateRule.SUNRISE ? null : priorDayTithiByRule.get(rule);
        }

        /** Vyapini test: EITHER end of the kala counts, so the dedupes below prevent both days. */
        private boolean prevailsInKala(int targetTithi, FestivalDateRule dateRule, boolean prefersLast) {
            if (dateRule == FestivalDateRule.JANMASHTAMI_NISHITA) {
                JanmashtamiNishita jn = janmashtamiNishita;
                if (jn == null) {
                    return prevailsInKala(targetTithi, FestivalDateRule.NISHITA, false);
                }
                if (tithiIndex == targetTithi) {
                    return (jn.ashtamiAtNishita || jn.rohiniAtNishita || jn.ashtamiBetweenNishitas)
                        && !jn.prevDayClaimed;
                }
                return jn.ashtamiAtNishita && !jn.nextDayClaims;
            }
            if (dateRule == FestivalDateRule.APARAHNA_FULL) {
                boolean startsToday = is(tithiByRuleStart.get(FestivalDateRule.APARAHNA), targetTithi);
                boolean endsToday = is(tithiByRule.get(FestivalDateRule.APARAHNA), targetTithi);
                boolean fullToday = startsToday && endsToday;
                boolean fullYesterday = is(priorDayTithiByRuleStart.get(FestivalDateRule.APARAHNA), targetTithi)
                    && is(priorDayTithiByRule.get(FestivalDateRule.APARAHNA), targetTithi);
                if (fullToday) {
                    return !fullYesterday;
                }
                if (fullYesterday) {
                    return false;
                }
                boolean currentToday = tithiIndex == targetTithi || startsToday
                    || is(tithiByRule.get(FestivalDateRule.MADHYAHNA), targetTithi);
                return currentToday && !endsToday;
            }
            int endTithi = tithiForRule(dateRule);
            Integer startTithi = tithiForRuleStart(dateRule);
            boolean priorEndMatches = is(priorDayTithiForRule(dateRule), targetTithi);
            if (prefersLast && dateRule != FestivalDateRule.SUNRISE && nextDayTithiByRule != null
                && nextDayTithiByRule.get().has(dateRule, targetTithi)) {
                return false;
            }

            if (dateRule == FestivalDateRule.CHANDRODAYA) {
                return (endTithi == targetTithi || tithiIndex == targetTithi) && !priorEndMatches;
            }

            boolean matchedByEnd = endTithi == targetTithi;
            boolean matchedByStart =
                dateRule != FestivalDateRule.SUNRISE && is(startTithi, targetTithi) && endTithi != targetTithi;
            if (!matchedByEnd && !matchedByStart) {
                return false;
            }

            if (!prefersLast && dateRule != FestivalDateRule.SUNRISE && startTithi != null
                && startTithi != targetTithi && priorEndMatches) {
                return false;
            }

            return prefersLast || !matchedByStart || !priorEndMatches;
        }

        /** A lost month's dated festivals are kept in the kshaya lunation that swallowed it. */
        private boolean isLostMasa(int masa) {
            if (isAdhika || masa != (chandraMasaIndex + 1) % 12) {
                return false;
            }
            return lostMasaIndex != null && is(lostMasaIndex.get(), masa);
        }

        /** Today's lunation is the last before the nija month that follows {@code masa}. */
        private boolean isBeforeNextNija(int masa) {
            if (isAdhika) {
                return chandraMasaIndex == (masa + 1) % 12;
            }
            return chandraMasaIndex == masa && (isNextMasaAdhika == null || !isNextMasaAdhika.get());
        }

        private boolean isInRegion(List<FestivalRegion> regions) {
            return region == null || region == ALL || regions.contains(region);
        }
    }

    private static boolean is(Integer value, int wanted) {
        return value != null && value == wanted;
    }

    private static int orElse(Integer value, int other) {
        return value != null ? value : other;
    }

    private static final long ARUNODAYA_MS = 96 * 60_000;

    /** {@code Math.trunc(from + (span * num) / den)}. */
    private static long part(long from, long span, long num, long den) {
        return (long) (from + (double) (span * num) / den);
    }

    private record Window(long start, long end) {
    }

    private interface KalaWindow {
        Window of(KalaDay day);
    }

    private static Window ofDay(KalaDay d, int first, int last) {
        long daytime = d.sunset - d.sunrise;
        return new Window(part(d.sunrise, daytime, first, 5), part(d.sunrise, daytime, last, 5));
    }

    /** Pradosha is three night muhurtas, nishita the 8th of fifteen. */
    private static final KalaWindow MADHYAHNA = d -> ofDay(d, 2, 3);
    private static final KalaWindow APARAHNA = d -> ofDay(d, 3, 4);
    private static final KalaWindow PRADOSHA =
        d -> new Window(d.sunset, part(d.sunset, d.nextSunrise - d.sunset, 1, 5));
    private static final KalaWindow NISHITA = d -> {
        long night = d.nextSunrise - d.sunset;
        return new Window(part(d.sunset, night, 7, 15), part(d.sunset, night, 8, 15));
    };
    private static final KalaWindow DAYTIME = d -> new Window(d.sunrise, d.sunset);
    private static final KalaWindow ARUNODAYA = d -> new Window(d.sunrise - ARUNODAYA_MS, d.sunrise);

    /** The day given to each question may be null, past a polar gap. */
    private record TithiSpan(long start, long end) {
        long overlap(KalaWindow w, KalaDay d) {
            if (d == null) {
                return 0;
            }
            Window window = w.of(d);
            return Math.max(0, Math.min(window.end, end) - Math.max(window.start, start));
        }

        boolean fills(KalaWindow w, KalaDay d) {
            if (d == null) {
                return false;
            }
            Window window = w.of(d);
            return start <= window.start && window.end <= end;
        }

        boolean isUdayaIn(KalaDay d) {
            return d != null && start <= d.sunrise && d.sunrise < end;
        }

        boolean startsIn(KalaDay d) {
            return d != null && d.sunrise <= start && start < d.nextSunrise;
        }
    }

    /**
     * Day choice for the tithi rules, measured on the anchor tithi's span against today's and its neighbours' windows.
     */
    private static final class TithiSelector {
        private final FestivalComputeContext ctx;
        private final DayGeometry g;
        private final KalaDay today;
        private final Map<Integer, Integer> sunriseTithis = new HashMap<>();
        private final Map<Integer, TithiSpan> spans = new HashMap<>();
        private boolean holikaKnown;
        private Integer holikaDay;

        TithiSelector(FestivalComputeContext ctx, DayGeometry g) {
            this.ctx = ctx;
            this.g = g;
            this.today = g.today();
        }

        private Integer sunriseTithi(int k) {
            if (!sunriseTithis.containsKey(k)) {
                KalaDay d = g.day(k);
                sunriseTithis.put(k, d == null ? null : (Integer) g.tithiAt(d.sunrise));
            }
            return sunriseTithis.get(k);
        }

        private TithiSpan spanOf(int tithi) {
            TithiSpan known = spans.get(tithi);
            if (known == null) {
                long start = g.elongationReaches(tithi * 12, today.sunrise);
                long end = g.elongationReaches(((tithi + 1) % 30) * 12, today.sunrise);
                known = new TithiSpan(start, end);
                spans.put(tithi, known);
            }
            return known;
        }

        /** Today's sunrise tithi less {@code tithi}, in [-15, 14]. */
        private int offset(int tithi) {
            return ((ctx.tithiIndex - tithi + 45) % 30) - 15;
        }

        /** Day {@code k} is the first whose sunrise the span holds, else the day holding the whole span. */
        private boolean udayaFirstAt(TithiSpan sp, int k) {
            KalaDay d = g.day(k);
            if (sp.isUdayaIn(d)) {
                return !sp.isUdayaIn(g.day(k - 1));
            }
            return sp.startsIn(d) && !sp.isUdayaIn(g.day(k + 1));
        }

        /** Sunrise samples at day {@code k}: the tithi at its sunrise, or a kshaya tithi that day holds. */
        private boolean udayaAt(int tithi, int k, boolean last) {
            Integer t = sunriseTithi(k);
            if (t == null) {
                return false;
            }
            if (t == tithi) {
                return !is(sunriseTithi(last ? k + 1 : k - 1), tithi);
            }
            Integer next = sunriseTithi(k + 1);
            return next != null && (tithi - t + 30) % 30 == 1 && (next - tithi + 30) % 30 == 1;
        }

        private boolean maxOverlap(int tithi, KalaWindow w, boolean fallback) {
            TithiSpan sp = spanOf(tithi);
            KalaDay yesterday = g.day(-1);
            KalaDay tomorrow = g.day(1);
            long o0 = sp.overlap(w, today);
            long oPrev = sp.overlap(w, yesterday);
            long oNext = sp.overlap(w, tomorrow);
            if (o0 > 0) {
                boolean f0 = sp.fills(w, today);
                boolean beatsPrev = !(f0 && sp.fills(w, yesterday)) && o0 > oPrev;
                boolean beatsNext = (f0 && sp.fills(w, tomorrow)) || o0 >= oNext;
                return beatsPrev && beatsNext;
            }
            return fallback && oPrev == 0 && oNext == 0 && udayaFirstAt(sp, 0);
        }

        private boolean lastOverlap(int tithi, KalaWindow w) {
            TithiSpan sp = spanOf(tithi);
            long oNext = sp.overlap(w, g.day(1));
            if (sp.overlap(w, today) > 0) {
                return oNext == 0;
            }
            return oNext == 0 && sp.overlap(w, g.day(-1)) == 0 && udayaFirstAt(sp, 0);
        }

        /**
         * Day {@code k}'s claim: the first full aparahna, else the larger overlap (earlier on a tie), else udaya.
         */
        private boolean aparahnaLadder(TithiSpan sp, int k) {
            KalaDay d = g.day(k);
            KalaDay prev = g.day(k - 1);
            KalaDay next = g.day(k + 1);
            if (d == null) {
                return false;
            }
            if (sp.fills(APARAHNA, d)) {
                return !sp.fills(APARAHNA, prev);
            }
            if (sp.fills(APARAHNA, prev) || sp.fills(APARAHNA, next)) {
                return false;
            }
            long o = sp.overlap(APARAHNA, d);
            long oPrev = sp.overlap(APARAHNA, prev);
            long oNext = sp.overlap(APARAHNA, next);
            if (o > 0) {
                return o > oPrev && o >= oNext;
            }
            return oPrev == 0 && oNext == 0 && udayaFirstAt(sp, k);
        }

        private boolean aparahnaHas(KalaDay d, LongPredicate at) {
            Window window = APARAHNA.of(d);
            return at.test(window.start) || at.test(window.end);
        }

        private boolean vijayaMoves(TithiSpan sp, LongPredicate at, int k) {
            KalaDay d = g.day(k);
            KalaDay next = g.day(k + 1);
            return d != null && next != null && sp.isUdayaIn(next) && at.test(next.sunrise) && !aparahnaHas(d, at)
                && aparahnaHas(next, at);
        }

        /**
         * Vijayadashami: a next day with Dashami and the nakshatra at sunrise, and the nakshatra in its aparahna, takes
         * over from a ladder day whose aparahna lacks the nakshatra (Nirnaya Sindhu: udaye dasami kimcit ...
         * sravanarksam yada kale sa tithir vijayabhidha).
         */
        private boolean vijaya(int tithi, Integer nakshatra) {
            TithiSpan sp = spanOf(tithi);
            if (nakshatra == null) {
                return aparahnaLadder(sp, 0);
            }
            int wanted = nakshatra;
            LongPredicate at = ms -> g.nakshatraAt(ms) == wanted;
            if (aparahnaLadder(sp, 0)) {
                return !vijayaMoves(sp, at, 0);
            }
            return aparahnaLadder(sp, -1) && vijayaMoves(sp, at, -1);
        }

        private boolean nishitaLadder(int tithi) {
            TithiSpan sp = spanOf(tithi);
            KalaDay yesterday = g.day(-1);
            KalaDay tomorrow = g.day(1);
            if (sp.fills(NISHITA, today)) {
                return !sp.fills(NISHITA, tomorrow);
            }
            if (sp.fills(NISHITA, yesterday) || sp.fills(NISHITA, tomorrow)) {
                return false;
            }
            long o0 = sp.overlap(NISHITA, today);
            long oPrev = sp.overlap(NISHITA, yesterday);
            long oNext = sp.overlap(NISHITA, tomorrow);
            if (o0 > 0) {
                return o0 > oPrev && o0 >= oNext;
            }
            return oPrev == 0 && oNext == 0 && g.localDay(sp.start) == g.localDay(today.sunrise);
        }

        private boolean arunodayaFirst(int tithi) {
            TithiSpan sp = spanOf(tithi);
            long oPrev = sp.overlap(ARUNODAYA, g.day(-1));
            if (sp.overlap(ARUNODAYA, today) > 0) {
                return oPrev == 0;
            }
            return oPrev == 0 && sp.overlap(ARUNODAYA, g.day(1)) == 0 && sp.startsIn(today);
        }

        private static boolean lastsThreeMuhurtas(TithiSpan sp, KalaDay d) {
            return (sp.end - d.sunrise) * 15 >= (d.sunset - d.sunrise) * 3;
        }

        private boolean trimuhurta(int tithi) {
            TithiSpan sp = spanOf(tithi);
            if (sp.isUdayaIn(today)) {
                return !sp.isUdayaIn(g.day(-1)) && lastsThreeMuhurtas(sp, today);
            }
            if (!sp.startsIn(today)) {
                return false;
            }
            KalaDay tomorrow = g.day(1);
            return !(sp.isUdayaIn(tomorrow) && lastsThreeMuhurtas(sp, tomorrow));
        }

        /**
         * Day {@code k} is the ninth from the Amavasya's udaya day, the eve of the tithi's, and saw the tithi begin by
         * sunset.
         */
        private boolean isNinthDay(int tithi, int k) {
            KalaDay d = g.day(k);
            return d != null && spanOf(tithi).start <= d.sunset && udayaAt(tithi, k + 1, false)
                && udayaAt(29, k - 8, false);
        }

        private static boolean lasts(int muhurtas, LongToIntFunction indexAt, int target, KalaDay d) {
            return indexAt.applyAsInt(part(d.sunrise, d.sunset - d.sunrise, muhurtas, 15)) == target;
        }

        /**
         * Day {@code k} is the last whose sunrise has {@code target}, if it still holds that many of the daytime's 15
         * muhurtas later, else the day before that one. Touching no sunrise, the day that contains it.
         */
        private boolean lastUdayaFor(int muhurtas, LongToIntFunction indexAt, int target, int size, int k) {
            KalaDay d = g.day(k);
            KalaDay next = g.day(k + 1);
            if (d == null || next == null) {
                return false;
            }
            int here = indexAt.applyAsInt(d.sunrise);
            int after = indexAt.applyAsInt(next.sunrise);
            if (after != target) {
                return here == target ? lasts(muhurtas, indexAt, target, d)
                    : here == (target + size - 1) % size && after == (target + 1) % size;
            }
            KalaDay second = g.day(k + 2);
            return second != null && indexAt.applyAsInt(second.sunrise) != target
                && !lasts(muhurtas, indexAt, target, next);
        }

        /** The month is judged first: the rest looks up to 15 days ahead. */
        private boolean upakarma(FestivalRule rule, int tithi) {
            if (rule.masa != ctx.chandraMasaIndex || ctx.isAdhika || ctx.tithiIndex > tithi) {
                return false;
            }
            IntPredicate isDay = k -> lastUdayaFor(6, g::tithiAt, tithi, 30, k);
            IntPredicate barred = k -> {
                KalaDay d = g.day(k);
                return d != null && ctx.isUpakarmaBarred(d);
            };
            if (isDay.test(0)) {
                return !barred.test(0);
            }
            if (rule.fallbackNakshatra == null || !lastUdayaFor(3, g::nakshatraAt, rule.fallbackNakshatra, 27, 0)) {
                return false;
            }
            for (int k = 1; k <= 15; k++) {
                if (isDay.test(k)) {
                    return barred.test(k);
                }
            }
            return false;
        }

        /** Cut at sunrise + num/den of the daytime: the first day whose cut follows the tithi's start. */
        private boolean startsBefore(int tithi, int num, int den) {
            TithiSpan sp = spanOf(tithi);
            if (sp.start >= part(today.sunrise, today.sunset - today.sunrise, num, den)) {
                return false;
            }
            KalaDay d = g.day(-1);
            return d == null || sp.start >= part(d.sunrise, d.sunset - d.sunrise, num, den);
        }

        /**
         * Holika Dahan's day relative to today, or null: Nirnaya Sindhu's pradosha, Bhadra and prahara ladder.
         */
        private Integer holikaDay() {
            if (!holikaKnown) {
                holikaDay = findHolikaDay();
                holikaKnown = true;
            }
            return holikaDay;
        }

        private static boolean isBhadraFree(KalaDay d, long bhadraEnd, TithiSpan sp) {
            if (d == null) {
                return false;
            }
            Window window = PRADOSHA.of(d);
            return Math.max(window.start, bhadraEnd) < Math.min(window.end, sp.end);
        }

        private Integer findHolikaDay() {
            TithiSpan sp = spanOf(14);
            int k0 = -3;
            while (!sp.startsIn(g.day(k0))) {
                k0++;
                if (k0 > 2) {
                    return null;
                }
            }
            long bhadraEnd = g.elongationReaches(174, today.sunrise);
            KalaDay first = g.day(k0);
            KalaDay second = g.day(k0 + 1);
            boolean hit = sp.overlap(PRADOSHA, first) > 0;
            boolean hitNext = sp.overlap(PRADOSHA, second) > 0;
            if (hit && hitNext) {
                boolean moves = !isBhadraFree(first, bhadraEnd, sp) && isBhadraFree(second, bhadraEnd, sp);
                return moves ? k0 + 1 : k0;
            }
            if (!hit && !hitNext) {
                return sp.start < first.sunset ? k0 : k0 + 1;
            }
            int h = hit ? k0 : k0 + 1;
            KalaDay d = hit ? first : second;
            KalaDay next = g.day(h + 1);
            if (next != null) {
                long midnight = part(d.sunset, d.nextSunrise - d.sunset, 1, 2);
                if (!isBhadraFree(d, bhadraEnd, sp) && bhadraEnd >= midnight) {
                    long remaining = sp.end - next.sunrise;
                    long daytime = next.sunset - next.sunrise;
                    if (remaining * 8 >= daytime * 7 || (remaining * 4 >= daytime * 3
                        && g.elongationReaches(192, today.sunrise) - sp.end > sp.end - sp.start)) {
                        return h + 1;
                    }
                }
            }
            return h;
        }

        private boolean isNear(int tithi, int lo, int hi) {
            int o = offset(tithi);
            return o >= lo && o <= hi;
        }

        /** Whether today is the rule's day; masa and adhika are the caller's. */
        boolean selects(FestivalRule rule, int tithi) {
            int k = -rule.anchorOffset;
            if (rule.select == null || (ctx.region != null && rule.udayaRegions.contains(ctx.region))) {
                return isNear(tithi, -k - 2, -k + 2) && udayaAt(tithi, k, false);
            }
            return switch (rule.select) {
                case UDAYA_LAST -> isNear(tithi, -1, 0) && udayaAt(tithi, 0, true);
                case TRIMUHURTA -> isNear(tithi, -1, 0) && trimuhurta(tithi);
                case MADHYAHNA -> isNear(tithi, -1, 0) && maxOverlap(tithi, MADHYAHNA, true);
                case PRADOSHA -> isNear(tithi, -1, 0) && maxOverlap(tithi, PRADOSHA, true);
                case DAYTIME -> isNear(tithi, -1, 0) && maxOverlap(tithi, DAYTIME, true);
                case MADHYAHNA_LAST -> isNear(tithi, -1, 0) && lastOverlap(tithi, MADHYAHNA);
                case APARAHNA -> isNear(tithi, -1, 0) && vijaya(tithi, rule.udayaNakshatra);
                case NISHITA -> isNear(tithi, -2, 0) && nishitaLadder(tithi);
                case ARUNODAYA -> isNear(tithi, -1, 1) && arunodayaFirst(tithi);
                case MIDDAY_START -> isNear(tithi, -1, 0) && startsBefore(tithi, 1, 2);
                case APARAHNA_START -> isNear(tithi, -1, 0) && startsBefore(tithi, 3, 5);
                case NAVAMI_START -> isNear(tithi, -1, 0) && startsBefore(tithi, 13, 15);
                case HOLIKA -> isNear(tithi, -1, 2) && is(holikaDay(), k);
                case UDAYA_BY_NINTH -> isNear(tithi, -2, 0)
                    && (udayaAt(tithi, 0, false) ? !isNinthDay(tithi, -1) : isNinthDay(tithi, 0));
                case UPAKARMA -> upakarma(rule, tithi);
                case UDAYA_EACH -> ctx.tithiIndex == tithi;
            };
        }

        /** Masa of a span that opens the next month after today's sunrise. */
        MonthOfDay nextMonth() {
            if (ctx.nextDayMasa != null) {
                return ctx.nextDayMasa.get();
            }
            return new MonthOfDay(orElse(ctx.nextDayMasaIndex, ctx.chandraMasaIndex),
                ctx.nextDayIsAdhika != null ? ctx.nextDayIsAdhika : ctx.isAdhika);
        }

        /** Masik Shivaratri and Pradosh vrat: one day per span; a Trayodashi touching no pradosha has none. */
        boolean shivaratri() {
            return isNear(28, -2, 0) && nishitaLadder(28);
        }

        boolean vinayaka() {
            return isNear(3, -1, 0) && maxOverlap(3, MADHYAHNA, true);
        }

        boolean pradosh(int tithi) {
            return isNear(tithi, -1, 0) && maxOverlap(tithi, PRADOSHA, false);
        }

        /** The Friday (or any {@code vara}) in the 7 days that end on the tithi's udaya day. */
        boolean varaBefore(int tithi) {
            if (!isNear(tithi, -9, 0)) {
                return false;
            }
            for (int k = 0; k < 7; k++) {
                if (udayaAt(tithi, k, false)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static String ekadashiNameKey(int masaIndex, int paksha, boolean isAdhika) {
        if (isAdhika) {
            return "ekadashi_" + ADHIKA_EKADASHI_NAMES.get(paksha);
        }
        if (masaIndex < 0 || masaIndex >= EKADASHI_NAMES.size()) {
            return "ekadashi";
        }
        return "ekadashi_" + EKADASHI_NAMES.get(masaIndex).get(paksha);
    }

    /** The list being built. */
    private record Results(List<FestivalInfo> list, Function<String, String> nameResolver) {
        void push(String key, FestivalType type, String description) {
            list.add(new FestivalInfo(key, nameResolver.apply(key), type, description));
        }

        void push(FestivalComputeContext ctx, FestivalRule rule) {
            if (rule.regions != null && !rule.regions.contains(ALL) && !ctx.isInRegion(rule.regions)) {
                return;
            }

            String description = null;

            // JavaScript's replace with a text takes the first occurrence. There is only one, and Java's replace,
            // unlike its replaceFirst, reads neither text as a pattern.
            if (rule.purnimantaNaming && ctx.amantaMasaName != null && ctx.purnimantaMasaName != null) {
                description = nameResolver.apply("desc_purnimanta_krishna_paksha")
                    .replace("{masa}", ctx.purnimantaMasaName);
            }

            if (rule.bhadraExclude && ctx.bhadra != null && ctx.formatClock != null) {
                String bhadraEnd = ctx.formatClock.apply(ctx.bhadra.end());
                description = nameResolver.apply("desc_bhadra_observe_after").replace("{time}", bhadraEnd);
            }

            push(rule.key, rule.type, description);
        }
    }

    /** Whether a rule without a selector's answer matches the context's samples. */
    private static boolean matches(FestivalComputeContext ctx, TithiSelector selector, FestivalRule rule,
        boolean kshaya, int masaIndex) {
        boolean notShifted = rule.adhikaBehaviour != AdhikaBehaviour.SHIFT_TO_NIJA || !ctx.isAdhika;
        if (rule.nakshatra != null && rule.solarMasa != null) {
            // One day per solar month: vriddha takes the first sunrise, kshaya the day holding it, two transits the
            // later.
            int n = rule.nakshatra;
            if (rule.solarMasa != ctx.solarMasaIndex) {
                return false;
            }
            boolean vriddhaSecondDay = is(ctx.priorDayNakshatraIndex, n)
                && orElse(ctx.priorDaySolarMasaIndex, ctx.solarMasaIndex) == rule.solarMasa;
            boolean firstSunrise = ctx.nakshatraIndex == n && !vriddhaSecondDay;
            return (firstSunrise || ctx.isKshayaNakshatra(n))
                && !(ctx.nakshatraLaterInSolarMonth != null && ctx.nakshatraLaterInSolarMonth.test(n));
        }
        if (rule.nakshatra != null && rule.masa != null) {
            int n = rule.nakshatra;
            if (rule.masa != ctx.chandraMasaIndex || !notShifted || (rule.shuklaOnly && ctx.tithiIndex >= 15)) {
                return false;
            }
            Integer fallback = rule.fallbackNakshatra;
            if (ctx.nakshatraPrevails(rule, n)) {
                return fallback == null || !ctx.nakshatraDayBarred(n);
            }
            return fallback != null && (ctx.nakshatraPrevails(rule, fallback) || ctx.isKshayaNakshatra(fallback))
                && (ctx.remainingPakshaSunriseNakshatras != null
                    && !ctx.remainingPakshaSunriseNakshatras.get().contains(n)
                    || ctx.nakshatraDayBarred(n));
        }
        if (rule.vara != null && rule.masa != null) {
            int varaMasa =
                rule.followsMasaSystem ? orElse(ctx.varaMasaIndex, ctx.chandraMasaIndex) : ctx.chandraMasaIndex;
            boolean inTithiRange = true;
            if (selector != null && rule.varaBeforeTithi != null) {
                inTithiRange = rule.vara == ctx.varaIndex && selector.varaBefore(rule.varaBeforeTithi);
            } else if (rule.tithiRange != null) {
                int tithi = ctx.tithiForRule(rule.dateRule);
                inTithiRange = tithi >= rule.tithiRange[0] && tithi <= rule.tithiRange[1];
            }
            return rule.masa == varaMasa && notShifted && rule.vara == ctx.varaIndex && inTithiRange;
        }
        if (rule.masa != null && rule.tithi != null) {
            // Its adhika guards have passed by here.
            boolean useNextDayMasa = kshaya && rule.tithi == 0;
            return (rule.masa == masaIndex || (!useNextDayMasa && ctx.isLostMasa(rule.masa)))
                && (kshaya || ctx.prevailsInKala(rule.tithi, rule.dateRule, rule.prefersLast));
        }
        return false;
    }

    /** Festivals for a Hindu day (sunrise to next sunrise). */
    public static List<FestivalInfo> computeFestivals(
        FestivalComputeContext ctx, Function<String, String> nameResolver, IntFunction<String> rashiNameResolver) {
        Results results = new Results(new ArrayList<>(), nameResolver);
        TithiSelector selector = ctx.dayGeometry == null ? null : new TithiSelector(ctx, ctx.dayGeometry);

        for (FestivalRule rule : FESTIVAL_REGISTRY) {
            boolean observedInBoth = rule.adhikaBehaviour == AdhikaBehaviour.OBSERVE_IN_BOTH;
            if (selector != null && rule.masa != null && rule.tithi != null
                && rule.select != TithiSelection.UDAYA_EACH
                && (rule.select != null || rule.dateRule == FestivalDateRule.SUNRISE)) {
                int anchor = orElse(rule.anchorTithi, rule.tithi);
                if (!selector.selects(rule, anchor)) {
                    continue;
                }
                if (rule.adhikaBehaviour == AdhikaBehaviour.BEFORE_NEXT_NIJA) {
                    if (ctx.isBeforeNextNija(rule.masa)) {
                        results.push(ctx, rule);
                    }
                    continue;
                }
                boolean opensNextMonth = ctx.tithiIndex - anchor > 15;
                MonthOfDay masa =
                    opensNextMonth ? selector.nextMonth() : new MonthOfDay(ctx.chandraMasaIndex, ctx.isAdhika);
                if (masa.isAdhika && !observedInBoth) {
                    continue;
                }
                if (masa.index != rule.masa && (opensNextMonth || !ctx.isLostMasa(rule.masa))) {
                    continue;
                }
                results.push(ctx, rule);
                continue;
            }
            boolean kshaya = rule.masa != null && rule.nakshatra == null && rule.vara == null && rule.tithi != null
                && rule.dateRule == FestivalDateRule.SUNRISE && !rule.excludesKshaya
                && ctx.kshayaTithiIndices.size() == 1 && ctx.kshayaTithiIndices.contains(rule.tithi);
            // A kshaya Shukla Pratipada belongs to the month it opens, tomorrow's, so the adhika guards judge that
            // one.
            boolean useNextDayMasa = kshaya && rule.tithi == 0;
            int masaIndex =
                useNextDayMasa ? orElse(ctx.nextDayMasaIndex, ctx.chandraMasaIndex) : ctx.chandraMasaIndex;
            boolean isAdhika =
                useNextDayMasa && ctx.nextDayIsAdhika != null ? ctx.nextDayIsAdhika : ctx.isAdhika;

            if (rule.adhikaBehaviour == AdhikaBehaviour.BEFORE_NEXT_NIJA) {
                if (rule.masa != null && rule.tithi != null
                    && (kshaya || ctx.prevailsInKala(rule.tithi, rule.dateRule, rule.prefersLast))
                    && ctx.isBeforeNextNija(rule.masa)) {
                    results.push(ctx, rule);
                }
                continue;
            }
            if (isAdhika && !observedInBoth) {
                continue;
            }

            if (matches(ctx, selector, rule, kshaya, masaIndex)) {
                results.push(ctx, rule);
            }
        }

        pushEkadashi(results, ctx);

        if (ctx.prevailsInKala(18, FestivalDateRule.CHANDRODAYA, false)) {
            results.push("sankashti_chaturthi", FestivalType.MAJOR, null);
        }

        boolean isMahaShivaratriMonth = !ctx.isAdhika && ctx.chandraMasaIndex == 10;
        if (!isMahaShivaratriMonth
            && (selector != null ? selector.shivaratri() : ctx.prevailsInKala(28, FestivalDateRule.NISHITA, false))
            && !ctx.isLostMasa(10)) {
            results.push("masik_shivaratri", FestivalType.MINOR, null);
        }

        boolean isGaneshChaturthiMonth = !ctx.isAdhika && ctx.chandraMasaIndex == 5;
        if (!isGaneshChaturthiMonth
            && (selector != null ? selector.vinayaka() : ctx.prevailsInKala(3, FestivalDateRule.MADHYAHNA, false))) {
            results.push("vinayaka_chaturthi", FestivalType.MINOR, null);
        }

        if (ctx.nakshatraIndex == 7 && ctx.varaIndex == 0) {
            results.push("ravi_pushya", FestivalType.MINOR, null);
        }
        if (ctx.nakshatraIndex == 7 && ctx.varaIndex == 4) {
            results.push("guru_pushya", FestivalType.MINOR, null);
        }

        if (ctx.masikKarthigaiToday != null ? ctx.masikKarthigaiToday : ctx.nakshatraIndex == 2) {
            boolean deepam = ctx.isInRegion(KARTHIGAI_DEEPAM_REGIONS) && ctx.karthigaiDeepamToday != null
                && ctx.karthigaiDeepamToday.getAsBoolean();
            if (deepam) {
                results.push("karthigai_deepam", FestivalType.MAJOR, null);
            } else {
                results.push("masik_karthigai", FestivalType.MINOR, null);
            }
        }

        int pradoshaTithi = ctx.tithiForRule(FestivalDateRule.PRADOSHA);
        if (selector != null ? selector.pradosh(12) || selector.pradosh(27)
            : pradoshaTithi == 12 || pradoshaTithi == 27) {
            boolean named = ctx.varaIndex >= 0 && ctx.varaIndex < PRADOSHA_NAMES.size();
            String variantKey = named ? PRADOSHA_NAMES.get(ctx.varaIndex) : "pradosha";
            results.push("pradosha", FestivalType.PRADOSHA, nameResolver.apply(variantKey));
        }

        if (ctx.sankrantiRashi != null) {
            results.push("sankranti", FestivalType.SANKRANTI, rashiNameResolver.apply(ctx.sankrantiRashi));
            for (SankrantiRegionalRule r : SANKRANTI_REGIONAL.getOrDefault(ctx.sankrantiRashi, List.of())) {
                if (r.regions.contains(ALL) || ctx.isInRegion(r.regions)) {
                    results.push(r.key, FestivalType.SANKRANTI, rashiNameResolver.apply(ctx.sankrantiRashi));
                }
            }
        }
        if (ctx.sunsetSankrantiRashi != null) {
            for (SankrantiRegionalRule r
                : SUNSET_SANKRANTI_REGIONAL.getOrDefault(ctx.sunsetSankrantiRashi, List.of())) {
                if (ctx.isInRegion(r.regions)) {
                    results.push(r.key, FestivalType.SANKRANTI, rashiNameResolver.apply(ctx.sunsetSankrantiRashi));
                }
            }
        }

        if (ctx.vaisakhiToday && ctx.isInRegion(List.of(PUNJAB, HARYANA))) {
            results.push("baisakhi", FestivalType.SANKRANTI, rashiNameResolver.apply(0));
        }
        if (ctx.vishuToday && ctx.isInRegion(List.of(KERALA))) {
            results.push("vishu", FestivalType.SANKRANTI, rashiNameResolver.apply(0));
        }
        if (ctx.pohelaBoishakhToday && ctx.isInRegion(List.of(WEST_BENGAL))) {
            results.push("pohela_boishakh", FestivalType.SANKRANTI, rashiNameResolver.apply(0));
        }

        if (is(ctx.nextDaySankrantiRashi, 9) && ctx.isInRegion(LOHRI_REGIONS)) {
            results.push("lohri", FestivalType.MAJOR, null);
        }

        if (ctx.rajaParbaDay != null && ctx.isInRegion(RAJA_REGIONS)) {
            if (ctx.rajaParbaDay.equals("raja_sankranti")) {
                results.push(ctx.rajaParbaDay, FestivalType.SANKRANTI, rashiNameResolver.apply(2));
            } else {
                results.push(ctx.rajaParbaDay, FestivalType.MAJOR, null);
            }
        }

        return Collections.unmodifiableList(results.list);
    }

    private static void pushEkadashi(Results results, FestivalComputeContext ctx) {
        Function<String, String> nameResolver = results.nameResolver;
        // The name for the paksha of the Ekadashi whose Shukla neighbour is the tithi given.
        IntFunction<String> named = shuklaTithi -> nameResolver.apply(
            ekadashiNameKey(ctx.chandraMasaIndex, ctx.tithiIndex == shuklaTithi ? 0 : 1, ctx.isAdhika));
        boolean isEkadashiAtSunrise = ctx.tithiIndex == 10 || ctx.tithiIndex == 25;

        if (isEkadashiAtSunrise) {
            String description = named.apply(10);
            if (ctx.ekadashiVriddhaTrisprisha) {
                results.push("smarta_ekadashi", FestivalType.SMARTA_EKADASHI, description);
                results.push("ekadashi", FestivalType.EKADASHI, description);
            } else if (ctx.ekadashiVriddhaFirstDay) {
                // The fast is tomorrow.
                return;
            } else if (ctx.ekadashiTrisprishaYesterday) {
                results.push("vaishnava_ekadashi", FestivalType.VAISHNAVA_EKADASHI, description);
            } else {
                boolean vaishnavaTomorrow = ctx.ekadashiDashamiViddha || ctx.ekadashiVriddhaDwadashiTomorrow;
                if (!vaishnavaTomorrow) {
                    results.push("vaishnava_ekadashi", FestivalType.VAISHNAVA_EKADASHI, description);
                }
                results.push("smarta_ekadashi", FestivalType.SMARTA_EKADASHI, description);
                if (ctx.ekadashiDashamiViddha) {
                    description = nameResolver.apply("desc_ekadashi_viddha_vaishnava_next");
                } else if (ctx.ekadashiVriddhaDwadashiTomorrow) {
                    description = nameResolver.apply("desc_ekadashi_vriddha_dwadashi_next");
                }
                results.push("ekadashi", FestivalType.EKADASHI, description);
            }
        } else if (ctx.ekadashiTrisprishaToday || ctx.ekadashiKshayaToday) {
            String description = named.apply(9);
            results.push("smarta_ekadashi", FestivalType.SMARTA_EKADASHI, description);
            results.push("ekadashi", FestivalType.EKADASHI, description);
        } else if (ctx.ekadashiGaunaToday) {
            results.push("vaishnava_ekadashi", FestivalType.VAISHNAVA_EKADASHI, named.apply(11));
        } else if (ctx.vaishnavaDwadashiToday) {
            results.push("vaishnava_ekadashi", FestivalType.VAISHNAVA_EKADASHI,
                nameResolver.apply("desc_ekadashi_viddha_vaishnava_today"));
        } else if (ctx.ekadashiVriddhaDwadashiToday) {
            results.push("vaishnava_ekadashi", FestivalType.VAISHNAVA_EKADASHI,
                nameResolver.apply("desc_ekadashi_vriddha_dwadashi_vaishnava"));
        }
    }
}

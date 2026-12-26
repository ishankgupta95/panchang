package io.github.ishankgupta95.panchang.internal.muhurta;

import io.github.ishankgupta95.panchang.internal.astronomy.Asta;
import io.github.ishankgupta95.panchang.internal.astronomy.Asta.AstaBody;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.calendar.Yearly;
import io.github.ishankgupta95.panchang.internal.core.Panchang;
import io.github.ishankgupta95.panchang.internal.muhurta.Rules.StockMuhurtaRule;
import io.github.ishankgupta95.panchang.internal.muhurta.Rules.StockWindowRule;
import io.github.ishankgupta95.panchang.internal.utils.Cancel;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Calendar.Paksha;
import io.github.ishankgupta95.panchang.types.Elements.DailyNakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyTithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.GandaMulaInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaInfo;
import io.github.ishankgupta95.panchang.types.Elements.SpecialYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.TimePeriod;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Muhurta.BhadraMode;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaDay;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScore;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaWindowRule;
import io.github.ishankgupta95.panchang.types.Muhurta.VaraTithiYoga;
import io.github.ishankgupta95.panchang.types.Muhurta.VaraTithiYogaPolarity;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaAxis;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFactor;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangSection;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.LongSupplier;

public final class Engine {
    /**
     * Everything {@link #scoreFromPanchang} reads beyond the sections every day computes: the eclipse, and the Bhadra
     * that {@code LUNAR_WINDOWS} brings. No value depends on which sections were asked for ({@code INTERPOLATE_ALWAYS}
     * in {@code Panchang}), so these score a day as a full one does.
     */
    private static final List<PanchangSection> SCORED_SECTIONS =
        List.of(PanchangSection.ECLIPSE, PanchangSection.LUNAR_WINDOWS);

    private Engine() {
    }

    /** A stock rule as one that can be changed. */
    public static MuhurtaRule ruleOf(StockMuhurtaRule stock) {
        return MuhurtaRule.of(stock.occasion())
            .withName(stock.name())
            .withAuspiciousTithis(stock.auspiciousTithis())
            .withInauspiciousTithis(stock.inauspiciousTithis())
            .withAuspiciousNakshatras(stock.auspiciousNakshatras())
            .withAuspiciousVaras(stock.auspiciousVaras())
            .withInauspiciousVaras(stock.inauspiciousVaras())
            .withExcludeAdhikaMasa(Boolean.TRUE.equals(stock.excludeAdhikaMasa()))
            .withExcludeEclipse(Boolean.TRUE.equals(stock.excludeEclipse()))
            .withExcludeKharmas(Boolean.TRUE.equals(stock.excludeKharmas()))
            .withExcludeChaturmas(Boolean.TRUE.equals(stock.excludeChaturmas()))
            .withExcludeAmavasya(Boolean.TRUE.equals(stock.excludeAmavasya()))
            .withExcludeSolarMonths(stock.excludeSolarMonths())
            .withExcludeLunarMonths(stock.excludeLunarMonths())
            .withExcludePitruPaksha(Boolean.TRUE.equals(stock.excludePitruPaksha()))
            .withExcludeCombustion(Boolean.TRUE.equals(stock.excludeCombustion()))
            .withWindow(stock.window() == null ? null : windowOf(stock.window()));
    }

    private static MuhurtaWindowRule windowOf(StockWindowRule stock) {
        return new MuhurtaWindowRule(
            stock.nakshatras(), stock.tithis(), stock.varas(), stock.excludeYogas(),
            Boolean.TRUE.equals(stock.excludeVishti()), Boolean.TRUE.equals(stock.excludeFixedKaranas()),
            Boolean.TRUE.equals(stock.excludeGandanta()), stock.daylightShare(), stock.latestStartHours());
    }

    private static PanchangOptions dayOptions(MuhurtaScoreOptions options) {
        return PanchangOptions.of(options.timezone())
            .withAyanamsa(options.ayanamsa())
            .withLanguage(options.language())
            .withMasaSystem(options.masaSystem());
    }

    /**
     * Score one day against a muhurta rule; baseline 50, exclusions zero it outright.
     *
     * @param ms Any instant within the local calendar day to evaluate
     */
    public static MuhurtaScore scoreMuhurta(Ephemeris ephemeris, Zones zones, long ms, GeoLocation location,
        MuhurtaRule rule, MuhurtaScoreOptions options) {
        Validation.validateDate(ms, Years.SUPPORTED);
        Validation.validateLocation(location);
        DailyPanchangResult panchang = Panchang.getDailyPanchang(
            ephemeris, zones, ms, location, dayOptions(options).withSections(SCORED_SECTIONS));
        if (panchang == null) {
            return zero(rule, Instant.ofEpochMilli(ms), "polar location with no sunrise, Hindu day undefined",
                "no_sunrise");
        }
        return scoreFromPanchang(ephemeris, panchang, rule, options.ayanamsa());
    }

    /**
     * Every civil day of {@code options.timezone()} from {@code startMs} to {@code endMs} inclusive, each at start's
     * local time of day, best score first; failures omitted unless asked for.
     */
    public static List<MuhurtaDay> computeAuspiciousDatesInRange(Ephemeris ephemeris, Zones zones, MuhurtaRule rule,
        long startMs, long endMs, GeoLocation location, MuhurtaScoreOptions options, BooleanSupplier shouldStop) {
        Validation.validateDate(startMs, Years.SUPPORTED);
        Validation.validateDate(endMs, Years.SUPPORTED);
        Validation.validateLocation(location);
        Yearly.validateOrder(startMs, endMs);
        return scoreCivilDays(ephemeris, zones, rule, startMs, endMs, location, options, shouldStop);
    }

    public static List<MuhurtaDay> scoreCivilDays(Ephemeris ephemeris, Zones zones, MuhurtaRule rule,
        long startMs, long endMs, GeoLocation location, MuhurtaScoreOptions options, BooleanSupplier shouldStop) {
        PanchangOptions dayOptions = dayOptions(options);
        List<MuhurtaDay> out = new ArrayList<>();
        LongSupplier next = Timezones.civilDayStepper(startMs, options.timezone(), zones);
        while (true) {
            Cancel.checkStop(shouldStop);
            long t = next.getAsLong();
            if (t > endMs) {
                break;
            }
            DailyPanchangResult panchang = Panchang.getDailyPanchang(
                ephemeris, zones, Timezones.clampToSupported(t), location, dayOptions);
            if (panchang == null) {
                continue;
            }
            MuhurtaScore result = scoreFromPanchang(ephemeris, panchang, rule, options.ayanamsa());
            if (result.passes() || options.includeFailures()) {
                out.add(new MuhurtaDay(result.date(), result.score(), result.passes(), result.reasons(),
                    result.factors(), result.windows(), panchang));
            }
        }

        out.sort(Comparator.comparingInt(MuhurtaDay::score).reversed());
        return out;
    }

    /**
     * {@link #scoreCivilDays} for a caller that keeps only the scores, as {@code buildMuhurtaTable} does: each day is
     * built with {@link #SCORED_SECTIONS}, and with anga end times only for a rule with a window (the special yogas are
     * found from the tithi and nakshatra spans either way), which scores it exactly as the full day does, and no
     * panchang is kept. The same days in the same order.
     */
    public static List<MuhurtaScore> scoreOnlyCivilDays(Ephemeris ephemeris, Zones zones, MuhurtaRule rule,
        long startMs, long endMs, GeoLocation location, MuhurtaScoreOptions options, BooleanSupplier shouldStop) {
        PanchangOptions dayOptions =
            dayOptions(options).withSections(SCORED_SECTIONS).withComputeEndTimes(rule.window() != null);
        List<MuhurtaScore> out = new ArrayList<>();
        LongSupplier next = Timezones.civilDayStepper(startMs, options.timezone(), zones);
        while (true) {
            Cancel.checkStop(shouldStop);
            long t = next.getAsLong();
            if (t > endMs) {
                break;
            }
            DailyPanchangResult panchang = Panchang.getDailyPanchang(
                ephemeris, zones, Timezones.clampToSupported(t), location, dayOptions);
            if (panchang == null) {
                continue;
            }
            MuhurtaScore result = scoreFromPanchang(ephemeris, panchang, rule, options.ayanamsa());
            if (result.passes() || options.includeFailures()) {
                out.add(result);
            }
        }

        out.sort(Comparator.comparingInt(MuhurtaScore::score).reversed());
        return out;
    }

    /** What a day is scored for, as it is found. */
    private static final class Tally {
        final List<String> reasons = new ArrayList<>();
        final List<MuhurtaFactor> factors = new ArrayList<>();
        int score = 50;

        void add(String reason, String code, MuhurtaAxis axis, Integer index, int delta) {
            score += delta;
            reasons.add(reason);
            factors.add(new MuhurtaFactor(code, axis, index, delta));
        }
    }

    private static final int DHANU = 8;
    private static final int MEENA = 11;
    private static final int ASHADHA = 3;
    private static final int KARTIKA = 7;

    private static boolean isChaturmas(int amantaMasa, boolean isAdhika, int tithi) {
        return switch (amantaMasa) {
            case ASHADHA -> !isAdhika && tithi >= 10;
            case KARTIKA -> isAdhika || tithi < 10;
            default -> amantaMasa > ASHADHA && amantaMasa < KARTIKA;
        };
    }

    /** The Sun's signs at sunrise and at the next one: two on the Hindu day of a Sankranti. */
    private static List<Integer> solarMonthsOf(Ephemeris ephemeris, DailyPanchangResult p, AyanamsaType ayanamsa) {
        double sun = Sun.getSiderealSunLongitude(ephemeris, p.sun().nextRise().toEpochMilli(), ayanamsa);
        return List.of(p.calendar().masa().index(), (int) Math.floor(sun / 30) % 12);
    }

    private static final int BHADRAPADA = 5;
    /** Further into a window than the search for the end of a tithi can be out, and well inside the shortest one. */
    private static final long INSIDE_MS = 60_000;

    /** The last of these to have begun by {@code at}. */
    private static <T> T runningAt(List<T> list, Function<T, Instant> startOf, Instant at) {
        T found = list.get(0);
        for (T element : list) {
            Instant start = startOf.apply(element);
            if (start != null && !start.isAfter(at)) {
                found = element;
            }
        }
        return found;
    }

    private static TimePeriod longest(List<TimePeriod> windows) {
        TimePeriod best = windows.get(0);
        for (TimePeriod w : windows) {
            if (lengthMs(w) > lengthMs(best)) {
                best = w;
            }
        }
        return best;
    }

    private static long lengthMs(TimePeriod w) {
        return w.end().toEpochMilli() - w.start().toEpochMilli();
    }

    private static MuhurtaScore scoreFromPanchang(Ephemeris ephemeris, DailyPanchangResult p, MuhurtaRule rule,
        AyanamsaType ayanamsa) {
        int tithiAtSunrise = p.angas().tithis().get(0).index();
        int nakAtSunrise = p.angas().nakshatras().get(0).index();
        int yogaAtSunrise = p.angas().yogas().get(0).index();
        int varaIdx = p.angas().vara().index();

        BhadraMode bhadraMode = rule.bhadra();
        if (bhadraMode == null) {
            bhadraMode = rule.excludeBhadra() ? BhadraMode.EXCLUDE : BhadraMode.IGNORE;
        }

        if (bhadraMode == BhadraMode.EXCLUDE && p.inauspicious().bhadra() != null) {
            return zero(rule, p.date(), "Bhadra Kala active on this day", "bhadra");
        }
        if (rule.excludeEkadashi() && (tithiAtSunrise == 10 || tithiAtSunrise == 25)) {
            return zero(rule, p.date(), "Ekadashi tithi at sunrise", "ekadashi");
        }
        if (rule.excludeEclipse() && p.eclipse() != null) {
            return zero(rule, p.date(), "Eclipse overlap (" + p.eclipse().subtype().value() + ")", "eclipse");
        }
        if (rule.excludeAdhikaMasa() && p.calendar().chandramasa().isAdhika()) {
            return zero(rule, p.date(), "Adhika (intercalary) lunar month", "adhika_masa");
        }
        if (rule.excludeGandaMula() && p.inauspicious().gandaMula() instanceof GandaMulaInfo.Active gandaMula) {
            return zero(rule, p.date(), "Ganda Mula nakshatra (" + gandaMula.severity().value() + ")", "ganda_mula");
        }
        if (rule.excludePanchaka() && p.inauspicious().panchakaInfo() instanceof PanchakaInfo.Active pk
            && pk.isDosha()) {
            return zero(rule, p.date(), "Panchaka active (" + pk.type().value() + ")", "panchaka");
        }
        if (rule.requirePaksha() != null) {
            Paksha paksha = tithiAtSunrise < 15 ? Paksha.SHUKLA : Paksha.KRISHNA;
            if (paksha != rule.requirePaksha()) {
                return zero(rule, p.date(),
                    "paksha is " + paksha.value() + ", rule requires " + rule.requirePaksha().value(), "paksha");
            }
        }

        List<Integer> solarMonths = rule.excludeKharmas() || !rule.excludeSolarMonths().isEmpty()
            ? solarMonthsOf(ephemeris, p, ayanamsa) : List.of();
        int lunarMonth = p.calendar().chandramasa().amantaIndex();
        for (int month : solarMonths) {
            if (rule.excludeKharmas() && (month == DHANU || month == MEENA)) {
                return zero(rule, p.date(), "Kharmas (Sun in " + (month == DHANU ? "Dhanu" : "Meena") + ")", "kharmas");
            }
        }
        if (rule.excludeChaturmas()
            && isChaturmas(lunarMonth, p.calendar().chandramasa().isAdhika(), tithiAtSunrise)) {
            return zero(rule, p.date(), "Chaturmas", "chaturmas");
        }
        for (int month : solarMonths) {
            if (rule.excludeSolarMonths().contains(month)) {
                return zero(rule, p.date(), "excluded solar month (" + month + ")", "solar_month");
            }
        }
        if (rule.excludeLunarMonths().contains(lunarMonth)) {
            return zero(rule, p.date(), "excluded lunar month (" + lunarMonth + ")", "lunar_month");
        }
        if (rule.excludeAmavasya() && tithiAtSunrise == 29) {
            return zero(rule, p.date(), "Amavasya tithi at sunrise", "amavasya");
        }

        if (rule.excludePitruPaksha() && lunarMonth == BHADRAPADA && !p.calendar().chandramasa().isAdhika()
            && tithiAtSunrise >= 15) {
            return zero(rule, p.date(), "Pitru Paksha", "pitru_paksha");
        }

        if (rule.excludeCombustion()) {
            long sunset = p.sun().set().toEpochMilli();
            long nextSunrise = p.sun().nextRise().toEpochMilli();
            if (Asta.isAstaDay(ephemeris, AstaBody.VENUS, sunset, nextSunrise, p.location())) {
                return zero(rule, p.date(), "Venus is combust, or was or will be within three days", "venus_combust");
            }
            if (Asta.isAstaDay(ephemeris, AstaBody.JUPITER, sunset, nextSunrise, p.location())) {
                return zero(
                    rule, p.date(), "Jupiter is combust, or was or will be within three days", "jupiter_combust");
            }
        }

        MuhurtaWindowRule window = rule.window();
        List<TimePeriod> windows = null;
        int tithi = tithiAtSunrise;
        int nakshatra = nakAtSunrise;
        int yoga = yogaAtSunrise;
        if (window != null) {
            if (window.varas() != null && !window.varas().contains(varaIdx)) {
                return zero(rule, p.date(), "weekday not allowed (" + varaIdx + ")", "weekday");
            }
            windows = Windows.muhurtaWindows(ephemeris, p, window, ayanamsa);
            if (windows.isEmpty()) {
                return zero(rule, p.date(), "no time of the day suits", "no_window");
            }
            Instant inside = longest(windows).start().plusMillis(INSIDE_MS);
            tithi = runningAt(p.angas().tithis(), DailyTithiInfo::startTime, inside).index();
            nakshatra = runningAt(p.angas().nakshatras(), DailyNakshatraInfo::startTime, inside).index();
            yoga = runningAt(p.angas().yogas(), DailyYogaInfo::startTime, inside).index();
        }

        Tally tally = new Tally();

        if (rule.auspiciousTithis().contains(tithi)) {
            tally.add("auspicious tithi (" + tithi + ")",
                "auspicious_tithi", MuhurtaAxis.TITHI, tithi, 10);
        } else if (rule.inauspiciousTithis().contains(tithi)) {
            tally.add("inauspicious tithi (" + tithi + ")",
                "inauspicious_tithi", MuhurtaAxis.TITHI, tithi, -15);
        }

        if (rule.auspiciousNakshatras().contains(nakshatra)) {
            tally.add("auspicious nakshatra (" + nakshatra + ")",
                "auspicious_nakshatra", MuhurtaAxis.NAKSHATRA, nakshatra, 10);
        } else if (rule.inauspiciousNakshatras().contains(nakshatra)) {
            tally.add("inauspicious nakshatra (" + nakshatra + ")",
                "inauspicious_nakshatra", MuhurtaAxis.NAKSHATRA, nakshatra, -15);
        }

        if (rule.auspiciousVaras().contains(varaIdx)) {
            tally.add("auspicious vara (" + varaIdx + ")", "auspicious_vara", MuhurtaAxis.VARA, varaIdx, 10);
        } else if (rule.inauspiciousVaras().contains(varaIdx)) {
            tally.add("inauspicious vara (" + varaIdx + ")", "inauspicious_vara", MuhurtaAxis.VARA, varaIdx, -15);
        }

        if (rule.auspiciousYogas().contains(yoga)) {
            tally.add("auspicious yoga (" + yoga + ")",
                "auspicious_yoga", MuhurtaAxis.YOGA, yoga, 10);
        } else if (rule.inauspiciousYogas().contains(yoga)) {
            tally.add("inauspicious yoga (" + yoga + ")",
                "inauspicious_yoga", MuhurtaAxis.YOGA, yoga, -15);
        }

        if (rule.varaTithiYogas()) {
            for (VaraTithiYoga vty : VaraTithiYogas.computeVaraTithiYogas(varaIdx, tithi)) {
                String type = vty.type().value();
                int delta = vty.polarity() == VaraTithiYogaPolarity.AUSPICIOUS ? 10 : -15;
                tally.add(type + " yoga (vara x tithi, " + vty.polarity().value() + ")",
                    "vara_tithi_" + type, MuhurtaAxis.VARA_TITHI_YOGA, null, delta);
            }
        }

        if (bhadraMode == BhadraMode.PENALIZE && p.inauspicious().bhadra() != null
            && !(window != null && window.excludeVishti())) {
            tally.add("Bhadra Kala active during part of the day", "bhadra", MuhurtaAxis.KARANA, null, -15);
        }

        for (SpecialYogaInfo sy : p.specialYogas()) {
            String type = sy.type().value();
            switch (sy.type()) {
                case AMRIT_SIDDHI, SARVARTHA_SIDDHI, RAVI_PUSHYA, GURU_PUSHYA ->
                    tally.add(type + " bonus", type, MuhurtaAxis.SPECIAL_YOGA, null, 5);
                case JWALAMUKHI ->
                    tally.add("Jwalamukhi yoga penalty", "jwalamukhi", MuhurtaAxis.SPECIAL_YOGA, null, -10);
                default -> {
                }
            }
        }

        int score = Math.max(windows == null ? 0 : 50, Math.min(100, tally.score));
        return new MuhurtaScore(p.date(), score, score >= 50, tally.reasons, tally.factors, windows);
    }

    private static MuhurtaScore zero(MuhurtaRule rule, Instant date, String reason, String code) {
        return new MuhurtaScore(date, 0, false, List.of(reason),
            List.of(new MuhurtaFactor(code, MuhurtaAxis.EXCLUSION, null, 0)), rule.window() == null ? null : List.of());
    }

    /** Every scored day in the local calendar year {@code year}, each queried at its local midnight. */
    public static List<MuhurtaDay> computeAuspiciousDatesForYear(Ephemeris ephemeris, Zones zones, int year,
        MuhurtaRule rule, GeoLocation location, MuhurtaScoreOptions options, BooleanSupplier shouldStop) {
        Timezones.Window window = Timezones.localYearWindow(year, options.timezone(), zones);
        Validation.validateLocalYearWindow(year, window.startMs(), window.endMs());
        Validation.validateLocation(location);
        return scoreCivilDays(
            ephemeris, zones, rule, window.startMs(), window.endMs(), location, options, shouldStop);
    }
}

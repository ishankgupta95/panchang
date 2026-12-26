package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Calendar.Paksha;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFactor;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import java.time.Instant;
import java.util.List;

/** What the muhurta engine and its table builder take and return. */
public final class Muhurta {
    private Muhurta() {
    }

    /** What the karana Vishti does to a day. */
    public enum BhadraMode implements StringEnum {
        /**
         * Leaves the score untouched; the default when {@code MuhurtaRule.bhadra} is null and {@code excludeBhadra}
         * is false.
         */
        IGNORE("ignore"),
        /** 15 points off. */
        PENALIZE("penalize"),
        /** Vetoes seven whole tithis. */
        EXCLUDE("exclude");

        private final String value;

        BhadraMode(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * What makes a day fit for an occasion. Start from {@link #of}, which asks for nothing.
     *
     * <p>Rule indices: tithi 0..29 (0 = Shukla Pratipada, 29 = Amavasya), nakshatra 0..26 (Ashwini = 0), vara 0..6
     * (Sunday = 0), yoga 0..26 (Vishkambha = 0). An index outside these never matches. An empty list is the same as
     * none.
     *
     * @param occasion the name of the rule, such as "vivah". {@code Session.buildMuhurtaTable} refuses an empty one
     *     and writes it into the file
     * @param name A name to show, such as "Vivah (wedding)"; it goes into the file of a table
     * @param auspiciousTithis lists tithi indices (0 to 29) that add 10 when the tithi at sunrise is one of them
     * @param inauspiciousTithis lists tithi indices (0 to 29) that subtract 15 when the tithi at sunrise is one of
     *     them and {@code auspiciousTithis} did not match
     * @param auspiciousNakshatras lists nakshatra indices (0 = Ashwini to 26 = Revati) that add 10 when the nakshatra
     *     at sunrise is one of them
     * @param inauspiciousNakshatras lists nakshatra indices (0 to 26) that subtract 15 when the nakshatra at sunrise
     *     is one of them and the auspicious list did not match
     * @param auspiciousVaras lists vara indices (0 = Sunday to 6 = Saturday) that add 10 when the day's vara is one
     *     of them
     * @param inauspiciousVaras lists vara indices (0 to 6) that subtract 15 when the day's vara is one of them and
     *     {@code auspiciousVaras} did not match
     * @param auspiciousYogas lists yoga indices (0 = Vishkambha to 26) that add 10 when the yoga at sunrise is one of
     *     them
     * @param inauspiciousYogas lists yoga indices (0 to 26) that subtract 15 when the yoga at sunrise is one of them
     *     and {@code auspiciousYogas} did not match
     * @param bhadra Null is {@code IGNORE}, unless {@code excludeBhadra} is set
     * @param excludeBhadra The older way to say {@code BhadraMode.EXCLUDE}; when both are set, {@code bhadra} wins
     * @param excludeEkadashi Tithi 10 / 25 at sunrise
     * @param requirePaksha Null for either
     * @param excludeAdhikaMasa zeroes a day in an intercalary lunar month, read from the daily panchang's
     *     {@code calendar.chandramasa.isAdhika}; factor code adhika_masa
     * @param excludeEclipse zeroes a day whose daily panchang eclipse is there; factor code eclipse
     * @param excludeGandaMula zeroes a day whose nakshatra at sunrise is a Ganda Mula one
     *     ({@code inauspicious.gandaMula.active}); factor code ganda_mula
     * @param excludePanchaka Only a Panchaka carrying a dosha vetoes; a Wednesday or Thursday spell ("Samanya") has
     *     none
     * @param excludeKharmas Kharmas: the Sun in sidereal Dhanu or Meena at sunrise or at sunset, so the day of a
     *     Sankranti in daylight counts; factor code kharmas
     * @param excludeChaturmas Chaturmas by the tithi at sunrise: from the first sunrise in Ashadha Shukla Ekadashi or
     *     later, up to but not including the first in Kartika Shukla Ekadashi or later. An adhika month inside it
     *     counts; Adhika Ashadha does not. Factor code chaturmas
     * @param excludeAmavasya Amavasya at sunrise; factor code amavasya
     * @param excludeSolarMonths the Sun's sidereal sign at sunrise or at sunset, 0 = Mesha to 11 = Meena; factor
     *     code solar_month
     * @param excludeLunarMonths amanta lunar month at sunrise whatever the masa system, 0 = Chaitra to 11 = Phalguna;
     *     factor code lunar_month
     * @param varaTithiYogas Score the classical Vara x Tithi yogas at +10 / −15. Defaults to {@code true}
     */
    public record MuhurtaRule(
        String occasion,
        String name,
        List<Integer> auspiciousTithis,
        List<Integer> inauspiciousTithis,
        List<Integer> auspiciousNakshatras,
        List<Integer> inauspiciousNakshatras,
        List<Integer> auspiciousVaras,
        List<Integer> inauspiciousVaras,
        List<Integer> auspiciousYogas,
        List<Integer> inauspiciousYogas,
        BhadraMode bhadra,
        boolean excludeBhadra,
        boolean excludeEkadashi,
        Paksha requirePaksha,
        boolean excludeAdhikaMasa,
        boolean excludeEclipse,
        boolean excludeGandaMula,
        boolean excludePanchaka,
        boolean excludeKharmas,
        boolean excludeChaturmas,
        boolean excludeAmavasya,
        List<Integer> excludeSolarMonths,
        List<Integer> excludeLunarMonths,
        boolean varaTithiYogas) {
        /** Checks what is given. */
        public MuhurtaRule {
            if (occasion == null) {
                throw new PanchangException(
                    "a rule must have an occasion", PanchangException.PanchangErrorCode.INVALID_INPUT);
            }
            auspiciousTithis = auspiciousTithis == null ? List.of() : List.copyOf(auspiciousTithis);
            inauspiciousTithis = inauspiciousTithis == null ? List.of() : List.copyOf(inauspiciousTithis);
            auspiciousNakshatras = auspiciousNakshatras == null ? List.of() : List.copyOf(auspiciousNakshatras);
            inauspiciousNakshatras = inauspiciousNakshatras == null ? List.of() : List.copyOf(inauspiciousNakshatras);
            auspiciousVaras = auspiciousVaras == null ? List.of() : List.copyOf(auspiciousVaras);
            inauspiciousVaras = inauspiciousVaras == null ? List.of() : List.copyOf(inauspiciousVaras);
            auspiciousYogas = auspiciousYogas == null ? List.of() : List.copyOf(auspiciousYogas);
            inauspiciousYogas = inauspiciousYogas == null ? List.of() : List.copyOf(inauspiciousYogas);
            excludeSolarMonths = excludeSolarMonths == null ? List.of() : List.copyOf(excludeSolarMonths);
            excludeLunarMonths = excludeLunarMonths == null ? List.of() : List.copyOf(excludeLunarMonths);
        }

        /**
         * Without the exclusions that came later, which are off.
         *
         * @param occasion see {@link #occasion}
         * @param name see {@link #name}
         * @param auspiciousTithis see {@link #auspiciousTithis}
         * @param inauspiciousTithis see {@link #inauspiciousTithis}
         * @param auspiciousNakshatras see {@link #auspiciousNakshatras}
         * @param inauspiciousNakshatras see {@link #inauspiciousNakshatras}
         * @param auspiciousVaras see {@link #auspiciousVaras}
         * @param inauspiciousVaras see {@link #inauspiciousVaras}
         * @param auspiciousYogas see {@link #auspiciousYogas}
         * @param inauspiciousYogas see {@link #inauspiciousYogas}
         * @param bhadra see {@link #bhadra}
         * @param excludeBhadra see {@link #excludeBhadra}
         * @param excludeEkadashi see {@link #excludeEkadashi}
         * @param requirePaksha see {@link #requirePaksha}
         * @param excludeAdhikaMasa see {@link #excludeAdhikaMasa}
         * @param excludeEclipse see {@link #excludeEclipse}
         * @param excludeGandaMula see {@link #excludeGandaMula}
         * @param excludePanchaka see {@link #excludePanchaka}
         * @param varaTithiYogas see {@link #varaTithiYogas}
         */
        public MuhurtaRule(
            String occasion, String name, List<Integer> auspiciousTithis, List<Integer> inauspiciousTithis,
            List<Integer> auspiciousNakshatras, List<Integer> inauspiciousNakshatras, List<Integer> auspiciousVaras,
            List<Integer> inauspiciousVaras, List<Integer> auspiciousYogas, List<Integer> inauspiciousYogas,
            BhadraMode bhadra, boolean excludeBhadra, boolean excludeEkadashi, Paksha requirePaksha,
            boolean excludeAdhikaMasa, boolean excludeEclipse, boolean excludeGandaMula, boolean excludePanchaka,
            boolean varaTithiYogas) {
            this(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                false, false, false, List.of(), List.of(), varaTithiYogas);
        }

        /**
         * With the defaults for everything else.
         *
         * @param occasion the name of the rule, such as "vivah". {@code Session.buildMuhurtaTable} refuses an empty
         *     one and writes it into the file
         * @return the rule
         */
        public static MuhurtaRule of(String occasion) {
            return new MuhurtaRule(
                occasion, null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                null, false, false, null, false, false, false, false, true);
        }

        /**
         * {@return a copy with another value of {@link #occasion}}
         *
         * @param value the new value
         */
        public MuhurtaRule withOccasion(String value) {
            return new MuhurtaRule(
                value, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #name}}
         *
         * @param value the new value
         */
        public MuhurtaRule withName(String value) {
            return new MuhurtaRule(
                occasion, value, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #auspiciousTithis}}
         *
         * @param value the new value
         */
        public MuhurtaRule withAuspiciousTithis(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, value, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #inauspiciousTithis}}
         *
         * @param value the new value
         */
        public MuhurtaRule withInauspiciousTithis(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, value, auspiciousNakshatras, inauspiciousNakshatras, auspiciousVaras,
                inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #auspiciousNakshatras}}
         *
         * @param value the new value
         */
        public MuhurtaRule withAuspiciousNakshatras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, value, inauspiciousNakshatras, auspiciousVaras,
                inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #inauspiciousNakshatras}}
         *
         * @param value the new value
         */
        public MuhurtaRule withInauspiciousNakshatras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, value, auspiciousVaras,
                inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #auspiciousVaras}}
         *
         * @param value the new value
         */
        public MuhurtaRule withAuspiciousVaras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                value, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #inauspiciousVaras}}
         *
         * @param value the new value
         */
        public MuhurtaRule withInauspiciousVaras(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, value, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #auspiciousYogas}}
         *
         * @param value the new value
         */
        public MuhurtaRule withAuspiciousYogas(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, value, inauspiciousYogas, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #inauspiciousYogas}}
         *
         * @param value the new value
         */
        public MuhurtaRule withInauspiciousYogas(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, value, bhadra, excludeBhadra, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #bhadra}}
         *
         * @param value the new value
         */
        public MuhurtaRule withBhadra(BhadraMode value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, value, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeBhadra}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeBhadra(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, value, excludeEkadashi,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeEkadashi}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeEkadashi(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra, value,
                requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka, excludeKharmas,
                excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #requirePaksha}}
         *
         * @param value the new value
         */
        public MuhurtaRule withRequirePaksha(Paksha value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, value, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeAdhikaMasa}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeAdhikaMasa(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, value, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeEclipse}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeEclipse(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, value, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeGandaMula}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeGandaMula(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, value, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludePanchaka}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludePanchaka(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, value,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths,
                varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeKharmas}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeKharmas(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                value, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeChaturmas}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeChaturmas(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, value, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeAmavasya}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeAmavasya(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, value, excludeSolarMonths, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeSolarMonths}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeSolarMonths(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, value, excludeLunarMonths, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #excludeLunarMonths}}
         *
         * @param value the new value
         */
        public MuhurtaRule withExcludeLunarMonths(List<Integer> value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, value, varaTithiYogas);
        }

        /**
         * {@return a copy with another value of {@link #varaTithiYogas}}
         *
         * @param value the new value
         */
        public MuhurtaRule withVaraTithiYogas(boolean value) {
            return new MuhurtaRule(
                occasion, name, auspiciousTithis, inauspiciousTithis, auspiciousNakshatras, inauspiciousNakshatras,
                auspiciousVaras, inauspiciousVaras, auspiciousYogas, inauspiciousYogas, bhadra, excludeBhadra,
                excludeEkadashi, requirePaksha, excludeAdhikaMasa, excludeEclipse, excludeGandaMula, excludePanchaka,
                excludeKharmas, excludeChaturmas, excludeAmavasya, excludeSolarMonths, excludeLunarMonths, value);
        }
    }

    /**
     * One day's verdict against a {@code MuhurtaRule}, returned by {@code Session.scoreMuhurta} and embedded in every
     * {@code MuhurtaDay}.
     *
     * @param date the day, as the instant it was asked for
     * @param score 0..100
     * @param passes Clears every hard exclusion and scores ≥ 50
     * @param reasons English diagnostics: unlocalized, not a stable format, branch on {@code factors}
     * @param factors every input to the score, in the order applied; a zeroed day has exactly one
     */
    public record MuhurtaScore(
        Instant date, int score, boolean passes, List<String> reasons, List<MuhurtaFactor> factors) {
    }

    /**
     * A {@link MuhurtaScore} and the day it was found from.
     *
     * @param date the day, as the instant it was asked for
     * @param score 0 to 100
     * @param passes whether the day clears every hard exclusion and scores 50 or more
     * @param reasons the factors in English, for a person to read. The texts can change: a program should go by the
     *     factors.
     * @param factors every input to the score, in the order applied; a zeroed day has exactly one
     * @param panchang the whole panchang of the day
     */
    public record MuhurtaDay(
        Instant date,
        int score,
        boolean passes,
        List<String> reasons,
        List<MuhurtaFactor> factors,
        DailyPanchangResult panchang) {
    }

    /**
     * Start from {@link #of}: lahiri, English and purnimanta. A day has no default time zone.
     *
     * @param timezone fixes the local calendar day and the year boundaries. It has no default.
     * @param ayanamsa selects the sidereal zero point; empty means {@code AyanamsaType.LAHIRI}
     * @param language the language of the panchang of each day. The reasons are English either way.
     * @param masaSystem selects the lunar month reckoning; empty means {@code MasaSystem.PURNIMANTA}
     * @param includeFailures Also list the days that do not pass. The score of one day does not look at it
     */
    public record MuhurtaScoreOptions(
        Timezone timezone,
        AyanamsaType ayanamsa,
        Language language,
        MasaSystem masaSystem,
        boolean includeFailures) {
        /** Checks what is given. */
        public MuhurtaScoreOptions {
            if (timezone == null) {
                throw new PanchangException("a time zone is required: minutes east of UTC or an IANA name",
                    PanchangException.PanchangErrorCode.INVALID_TIMEZONE);
            }
        }

        /**
         * With the defaults for everything else.
         *
         * @param timezone fixes the local calendar day and the year boundaries. It has no default.
         * @return the options
         */
        public static MuhurtaScoreOptions of(Timezone timezone) {
            return new MuhurtaScoreOptions(timezone, AyanamsaType.LAHIRI, Language.EN, MasaSystem.PURNIMANTA, false);
        }

        /**
         * {@return a copy with another value of {@link #timezone}}
         *
         * @param value the new value
         */
        public MuhurtaScoreOptions withTimezone(Timezone value) {
            return new MuhurtaScoreOptions(value, ayanamsa, language, masaSystem, includeFailures);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public MuhurtaScoreOptions withAyanamsa(AyanamsaType value) {
            return new MuhurtaScoreOptions(timezone, value, language, masaSystem, includeFailures);
        }

        /**
         * {@return a copy with another value of {@link #language}}
         *
         * @param value the new value
         */
        public MuhurtaScoreOptions withLanguage(Language value) {
            return new MuhurtaScoreOptions(timezone, ayanamsa, value, masaSystem, includeFailures);
        }

        /**
         * {@return a copy with another value of {@link #masaSystem}}
         *
         * @param value the new value
         */
        public MuhurtaScoreOptions withMasaSystem(MasaSystem value) {
            return new MuhurtaScoreOptions(timezone, ayanamsa, language, value, includeFailures);
        }

        /**
         * {@return a copy with another value of {@link #includeFailures}}
         *
         * @param value the new value
         */
        public MuhurtaScoreOptions withIncludeFailures(boolean value) {
            return new MuhurtaScoreOptions(timezone, ayanamsa, language, masaSystem, value);
        }
    }

    /** One of the seven classical yogas of a weekday and a tithi. */
    public enum VaraTithiYogaType implements StringEnum {
        /** Auspicious. */
        SIDDHA("siddha"),
        /** Auspicious. */
        AMRITA("amrita"),
        /** Inauspicious. */
        DAGDHA("dagdha"),
        /** Inauspicious. */
        VISHA("visha"),
        /** Inauspicious. */
        HUTASANA("hutasana"),
        /** Inauspicious. */
        KRAKACHA("krakacha"),
        /** Inauspicious. */
        SAMVARTAKA("samvartaka");

        private final String value;

        VaraTithiYogaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Whether a yoga of a weekday and a tithi helps or hurts. */
    public enum VaraTithiYogaPolarity implements StringEnum {
        /** The day gains by it. */
        AUSPICIOUS("auspicious"),
        /** The day suffers by it. */
        INAUSPICIOUS("inauspicious");

        private final String value;

        VaraTithiYogaPolarity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One combination yoga firing for a vara (0 = Sunday) and tithi pair, from {@code Panchang.varaTithiYogas}. The
     * tithi is taken by number, index mod 15 plus 1, so both pakshas match alike.
     *
     * @param type the yoga
     * @param polarity auspicious for Siddha and Amrita, inauspicious otherwise
     */
    public record VaraTithiYoga(VaraTithiYogaType type, VaraTithiYogaPolarity polarity) {
    }

    /**
     * Start from {@link #of}: only the days that pass, lahiri, purnimanta and English.
     *
     * @param rule the rule to score. Its occasion must not be empty.
     * @param location the place every day is scored for, validated the same way the daily panchang validates its
     *     location
     * @param timezoneOffsetMinutes Minutes east of UTC, e.g. 330 for IST; also groups days into local dates
     * @param startYear Inclusive
     * @param endYear Inclusive
     * @param includeFailures Also store the days that do not pass
     * @param ayanamsa selects the sidereal zero point; empty means {@code AyanamsaType.LAHIRI}
     * @param masaSystem selects the lunar month reckoning; empty means {@code MasaSystem.PURNIMANTA}
     * @param language the language to score in. A table has no such texts, so this does not change it.
     * @param referenceLocation A name for the place, copied into the file
     * @param generatedAt Copied into the file. The library does not read the clock, so it stays empty unless it is set
     * @param note Null is the text that explains the table
     */
    public record BuildMuhurtaTableOptions(
        MuhurtaRule rule,
        GeoLocation location,
        int timezoneOffsetMinutes,
        int startYear,
        int endYear,
        boolean includeFailures,
        AyanamsaType ayanamsa,
        MasaSystem masaSystem,
        Language language,
        String referenceLocation,
        String generatedAt,
        String note) {
        /** Checks what is given. */
        public BuildMuhurtaTableOptions {
            if (rule == null) {
                throw new PanchangException(
                    "a table must have a rule", PanchangException.PanchangErrorCode.INVALID_INPUT);
            }
        }

        /**
         * With the defaults for everything else.
         *
         * @param rule the rule to score. Its occasion must not be empty.
         * @param location the place every day is scored for, validated the same way the daily panchang validates its
         *     location
         * @param timezoneOffsetMinutes Minutes east of UTC, e.g. 330 for IST; also groups days into local dates
         * @param startYear Inclusive
         * @param endYear Inclusive
         * @return the options
         */
        public static BuildMuhurtaTableOptions of(
            MuhurtaRule rule, GeoLocation location, int timezoneOffsetMinutes, int startYear, int endYear) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, false, AyanamsaType.LAHIRI,
                MasaSystem.PURNIMANTA, Language.EN, "", "", null);
        }

        /**
         * {@return a copy with another value of {@link #rule}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withRule(MuhurtaRule value) {
            return new BuildMuhurtaTableOptions(
                value, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #location}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withLocation(GeoLocation value) {
            return new BuildMuhurtaTableOptions(
                rule, value, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #timezoneOffsetMinutes}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withTimezoneOffsetMinutes(int value) {
            return new BuildMuhurtaTableOptions(
                rule, location, value, startYear, endYear, includeFailures, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #startYear}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withStartYear(int value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, value, endYear, includeFailures, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #endYear}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withEndYear(int value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, value, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #includeFailures}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withIncludeFailures(boolean value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, value, ayanamsa, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #ayanamsa}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withAyanamsa(AyanamsaType value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, value, masaSystem, language,
                referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #masaSystem}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withMasaSystem(MasaSystem value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, value, language,
                referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #language}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withLanguage(Language value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem, value,
                referenceLocation, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #referenceLocation}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withReferenceLocation(String value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, value, generatedAt, note);
        }

        /**
         * {@return a copy with another value of {@link #generatedAt}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withGeneratedAt(String value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, value, note);
        }

        /**
         * {@return a copy with another value of {@link #note}}
         *
         * @param value the new value
         */
        public BuildMuhurtaTableOptions withNote(String value) {
            return new BuildMuhurtaTableOptions(
                rule, location, timezoneOffsetMinutes, startYear, endYear, includeFailures, ayanamsa, masaSystem,
                language, referenceLocation, generatedAt, value);
        }
    }
}

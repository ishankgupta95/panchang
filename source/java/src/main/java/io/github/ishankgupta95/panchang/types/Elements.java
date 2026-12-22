package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Options.MasaSystem;
import java.time.Instant;
import java.util.List;

/** The parts of a day: angas, periods, yogas, festivals, eclipses. Lists are unmodifiable. */
public final class Elements {
    private Elements() {
    }

    /** {@code startLocal} / {@code endLocal} are offset-carrying ISO 8601 in the result's timezone. */
    public record TimePeriod(
        Instant start,
        Instant end,
        String startLocal,
        String endLocal) {
    }

    public enum DayNightSegment implements StringEnum {
        DAY("day"),
        NIGHT("night");

        private final String value;

        DayNightSegment(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** {@code segment} names the half the ordinal counts in (15 each). Only Tuesday's second window is a night one. */
    public record DurMuhurtaPeriod(
        Instant start,
        Instant end,
        String startLocal,
        String endLocal,
        DayNightSegment segment) {
    }

    public record TithiInfo(
        int index,
        String name,
        String paksha,
        int number,
        double completionPercentage,
        Instant endTime) {
    }

    public record NakshatraInfo(
        int index,
        String name,
        int pada,
        double degreesInNakshatra,
        double completionPercentage,
        Instant endTime) {
    }

    public record YogaInfo(
        int index,
        String name,
        double completionPercentage,
        Instant endTime) {
    }

    public enum KaranaType implements StringEnum {
        FIXED("fixed"),
        MOVABLE("movable");

        private final String value;

        KaranaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public record KaranaInfo(
        int index,
        String name,
        KaranaType type,
        double completionPercentage,
        Instant endTime) {
    }

    public record VaraInfo(
        int index,
        String name,
        String shortName,
        String englishName) {
    }

    /**
     * The first {@code startTime} is the true boundary instant however far before sunrise; a trailing {@code endTime}
     * is clamped to next sunrise so the segments tile [sunrise, nextSunrise].
     */
    public record DailyTithiInfo(
        int index,
        String name,
        String paksha,
        int number,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /** Its times are bounded as in {@link DailyTithiInfo}. */
    public record DailyNakshatraInfo(
        int index,
        String name,
        int pada,
        double degreesInNakshatra,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /** Its times are bounded as in {@link DailyTithiInfo}. */
    public record DailyYogaInfo(
        int index,
        String name,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /** Its times are bounded as in {@link DailyTithiInfo}. */
    public record DailyKaranaInfo(
        int index,
        String name,
        KaranaType type,
        double completionPercentage,
        Instant endTime,
        Instant startTime,
        boolean isActiveAtSunrise,
        String startTimeLocal,
        String endTimeLocal) {
    }

    /**
     * @param index 0 = Mesha … 11 = Meena
     */
    public record RashiInfo(
        int index,
        String name) {
    }

    /**
     * @param index 0 = Ashwini … 26 = Revati
     */
    public record NakshatraIndexInfo(
        int index,
        String name) {
    }

    /**
     * @param index 0 = Chaitra … 11 = Phalguna, in the active system
     * @param isAdhika Leap month: two new moons fall in the same solar month
     */
    public record ChandraMasaInfo(
        int index,
        String name,
        boolean isAdhika,
        MasaSystem system,
        int amantaIndex,
        String amantaName,
        int purnimantaIndex,
        String purnimantaName) {
    }

    public enum ChoghadiyaQuality implements StringEnum {
        AUSPICIOUS("auspicious"),
        INAUSPICIOUS("inauspicious"),
        NEUTRAL("neutral");

        private final String value;

        ChoghadiyaQuality(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param index 0-6 within the 7-name Choghadiya cycle
     */
    public record ChoghadiyaSlot(
        Instant start,
        Instant end,
        int index,
        String name,
        ChoghadiyaQuality quality,
        String qualityName,
        String startLocal,
        String endLocal) {
    }

    /**
     * @param day 8 equal slots from sunrise to sunset
     */
    public record ChoghadiyaInfo(
        List<ChoghadiyaSlot> day,
        List<ChoghadiyaSlot> night) {
    }

    /**
     * @param index 0-29 global slot index: 0-14 daytime (Rudra…Bhaga), 15-29 night (Ishwara…Samirana)
     */
    public record DoGhatiSlot(
        Instant start,
        Instant end,
        int index,
        String name,
        ChoghadiyaQuality quality,
        String qualityName,
        String startLocal,
        String endLocal) {
    }

    public record DoGhatiInfo(
        List<DoGhatiSlot> day,
        List<DoGhatiSlot> night) {
    }

    /**
     * @param index 0-7 within the 8-name Gowri cycle
     */
    public record GowriSlot(
        Instant start,
        Instant end,
        int index,
        String name,
        ChoghadiyaQuality quality,
        String qualityName,
        String startLocal,
        String endLocal) {
    }

    /**
     * @param day 8 equal slots from sunrise to sunset
     */
    public record GowriInfo(
        List<GowriSlot> day,
        List<GowriSlot> night) {
    }

    /**
     * @param planetIndex 0-6 in Chaldean order: Sun, Venus, Mercury, Moon, Saturn, Jupiter, Mars
     */
    public record HoraSlot(
        Instant start,
        Instant end,
        int planetIndex,
        String planet,
        String startLocal,
        String endLocal) {
    }

    /**
     * @param day 12 equal horas from sunrise to sunset
     */
    public record HoraInfo(
        List<HoraSlot> day,
        List<HoraSlot> night) {
    }

    /**
     * @param vikramSamvat Increments at Chaitra Shukla Pratipada
     * @param shakaSamvat Same new-year point, 135 years behind Vikram
     * @param vikramSamvatsara 60-year Jovian cycle name
     */
    public record SamvatInfo(
        int vikramSamvat,
        int shakaSamvat,
        String vikramSamvatsara,
        String shakaSamvatsara) {
    }

    public enum SpecialYogaType implements StringEnum {
        AMRIT_SIDDHI("amrit_siddhi"),
        SARVARTHA_SIDDHI("sarvartha_siddhi"),
        RAVI_PUSHYA("ravi_pushya"),
        GURU_PUSHYA("guru_pushya"),
        DWIPUSHKAR("dwipushkar"),
        TRIPUSHKAR("tripushkar"),
        JWALAMUKHI("jwalamukhi"),
        AADAL("aadal"),
        VIDAAL("vidaal"),
        RAVI("ravi");

        private final String value;

        SpecialYogaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public record SpecialYogaInfo(
        String name,
        SpecialYogaType type) {
    }

    public enum FestivalType implements StringEnum {
        MAJOR("major"),
        MINOR("minor"),
        EKADASHI("ekadashi"),
        SMARTA_EKADASHI("smarta_ekadashi"),
        VAISHNAVA_EKADASHI("vaishnava_ekadashi"),
        PRADOSHA("pradosha"),
        SANKRANTI("sankranti"),
        ECLIPSE("eclipse");

        private final String value;

        FestivalType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * @param key Stable language-independent id; match on this, not the localized {@code name}
     * @param description No key in JSON when there is none
     */
    public record FestivalInfo(
        String key,
        String name,
        FestivalType type,
        @OmittedWhenNull String description) {
    }

    /** The four principal lunar phases: precise instants, not the ~24 h tithi windows. */
    public enum MoonPhaseName implements StringEnum {
        NEW("new"),
        FIRST_QUARTER("first_quarter"),
        FULL("full"),
        LAST_QUARTER("last_quarter");

        private final String value;

        MoonPhaseName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** @param time UTC instant; only the calendar date it lands on is local */
    public record MoonPhaseEvent(MoonPhaseName phase, Instant time) {
    }

    public enum EclipseKind implements StringEnum {
        SOLAR("solar"),
        LUNAR("lunar");

        private final String value;

        EclipseKind(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    public enum EclipseSubtype implements StringEnum {
        PARTIAL("partial"),
        TOTAL("total"),
        ANNULAR("annular"),
        PENUMBRAL("penumbral");

        private final String value;

        EclipseSubtype(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * An eclipse by itself. {@link DailyEclipseInfo} is one in a day's result, with local times.
     *
     * @param subtype Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
     *     entirely below the horizon reads {@code PARTIAL}
     * @param visibleFromLocation Body above the horizon at peak
     * @param obscuration Fraction of the disc's <b>area</b> covered at peak, [0, 1], even when the body is below the
     *     horizon then; umbral, so penumbral lunar reads 0
     * @param magnitude Fraction of the <b>diameter</b> covered at peak, horizon or not: &gt;1 for a total peak,
     *     negative for a penumbral lunar
     * @param sutakStart Pre-eclipse impurity window start; null when no sutak applies (penumbral lunar)
     * @param sutakEnd Umbral last contact (moksha); null for penumbral lunar
     * @param description Subtype, kind, obscuration and visibility; a solar eclipse whose peak is below the horizon is
     *     described at the deepest phase seen, at sunrise or sunset
     */
    public record EclipseInfo(
        EclipseKind kind,
        EclipseSubtype subtype,
        Instant start,
        Instant peak,
        Instant end,
        boolean visibleFromLocation,
        double obscuration,
        double magnitude,
        Instant sutakStart,
        Instant sutakEnd,
        String description) {
    }

    /**
     * {@link EclipseInfo} with the times in the result's timezone.
     *
     * @param subtype Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
     *     entirely below the horizon reads {@code PARTIAL}
     * @param visibleFromLocation Body above the horizon at peak
     * @param obscuration Fraction of the disc's <b>area</b> covered at peak, [0, 1], even when the body is below the
     *     horizon then; umbral, so penumbral lunar reads 0
     * @param magnitude Fraction of the <b>diameter</b> covered at peak, horizon or not: &gt;1 for a total peak,
     *     negative for a penumbral lunar
     * @param sutakStart Pre-eclipse impurity window start; null when no sutak applies (penumbral lunar)
     * @param sutakEnd Umbral last contact (moksha); null for penumbral lunar
     * @param description Subtype, kind, obscuration and visibility; a solar eclipse whose peak is below the horizon is
     *     described at the deepest phase seen, at sunrise or sunset
     */
    public record DailyEclipseInfo(
        EclipseKind kind,
        EclipseSubtype subtype,
        Instant start,
        Instant peak,
        Instant end,
        String startLocal,
        String peakLocal,
        String endLocal,
        boolean visibleFromLocation,
        double obscuration,
        double magnitude,
        Instant sutakStart,
        Instant sutakEnd,
        String sutakStartLocal,
        String sutakEndLocal,
        String description) {
    }

    public enum BhadraLocation implements StringEnum {
        EARTH("earth"),
        HEAVEN("heaven"),
        PAATAL("paatal");

        private final String value;

        BhadraLocation(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** The vasa follows the Moon's rashi, so a rashi transition splits the Bhadra window. */
    public record BhadraVasaSegment(
        Instant start,
        Instant end,
        BhadraLocation location,
        String locationName,
        String startLocal,
        String endLocal) {
    }

    /**
     * @param location Keyed on the Moon's rashi <b>at the window's start</b>; {@code vasa} has the breakdown
     * @param vasa One segment per Moon rashi the window spans, in time order, tiling [start, end]
     */
    public record BhadraInfo(
        Instant start,
        Instant end,
        String startLocal,
        String endLocal,
        BhadraLocation location,
        String locationName,
        List<BhadraVasaSegment> vasa,
        boolean isActive) {
    }

    public enum GandaMulaSeverity implements StringEnum {
        MILD("mild"),
        SEVERE("severe");

        private final String value;

        GandaMulaSeverity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Ashwini (0), Ashlesha (8), Magha (9), Jyeshtha (17), Mula (18), Revati (26), per Muhurta-chintamani / BPHS. Mula
     * and Jyeshtha, spanning the Vrischika/Dhanus boundary, are severe.
     */
    public sealed interface GandaMulaInfo {
        /** In the JSON the first key, and the only one when it is false. */
        boolean active();

        record Inactive() implements GandaMulaInfo {
            @Override
            public boolean active() {
                return false;
            }
        }

        record Active(String nakshatraName, GandaMulaSeverity severity) implements GandaMulaInfo {
            @Override
            public boolean active() {
                return true;
            }
        }
    }

    /** {@code SAMANYA} covers a spell begun on a Wednesday or Thursday, which carries no affliction. */
    public enum PanchakaType implements StringEnum {
        ROGA("roga"),
        RAJA("raja"),
        AGNI("agni"),
        CHORA("chora"),
        MRITYU("mrityu"),
        SAMANYA("samanya");

        private final String value;

        PanchakaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Moon from Dhanishtha 3rd pada through Revati; the type is fixed by the weekday the spell <i>began</i> on and
     * holds for the whole spell.
     */
    public sealed interface PanchakaInfo {
        /** In the JSON the first key, and the only one when it is false. */
        boolean active();

        record Inactive() implements PanchakaInfo {
            @Override
            public boolean active() {
                return false;
            }
        }

        /**
         * A spell.
         *
         * @param onsetVara 0 = Sunday; the vara that fixed the type
         */
        record Active(PanchakaType type, String name, boolean isDosha, int onsetVara) implements PanchakaInfo {
            @Override
            public boolean active() {
                return true;
            }
        }
    }

    /**
     * The 28-name vara × nakshatra cycle, per Muhurta-chintamani Ch. 4.
     *
     * @param index 0 = Ananda … 27 = Vardhamana
     */
    public record AnandadiYogaInfo(
        int index,
        String name,
        ChoghadiyaQuality quality) {
    }
}

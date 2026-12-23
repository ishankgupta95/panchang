package io.github.ishankgupta95.panchang.types;

import io.github.ishankgupta95.panchang.types.Elements.NakshatraIndexInfo;
import io.github.ishankgupta95.panchang.types.Elements.NakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.RashiInfo;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Birth charts and what is read off them. Lists and maps are unmodifiable; a map is in the order of its key's enum. */
public final class Jyotish {
    private Jyotish() {
    }

    /** A graha, in the order that lists of all nine have. */
    public enum GrahaName implements StringEnum {
        /** {@code "Sun"} in results. */
        SUN("Sun"),
        /** {@code "Moon"} in results. */
        MOON("Moon"),
        /** {@code "Mars"} in results. */
        MARS("Mars"),
        /** {@code "Mercury"} in results. */
        MERCURY("Mercury"),
        /** {@code "Jupiter"} in results. */
        JUPITER("Jupiter"),
        /** {@code "Venus"} in results. */
        VENUS("Venus"),
        /** {@code "Saturn"} in results. */
        SATURN("Saturn"),
        /** {@code "Rahu"} in results. */
        RAHU("Rahu"),
        /** {@code "Ketu"} in results. */
        KETU("Ketu");

        private final String value;

        GrahaName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * The sidereal position of one graha at one instant, one of the nine entries of {@code PlanetaryPositions} that
     * {@code Session.planetaryPositions} returns.
     *
     * @param planet the graha
     * @param siderealLongitude the geocentric ecliptic longitude in degrees, 0 inclusive to 360 exclusive, with the
     *     ayanamsa already subtracted
     * @param rashi the sign holding the longitude: 0 = Mesha to 11 = Meena. Its name is the index as text when no
     *     names were given.
     * @param degreeInRashi the longitude within the sign, in degrees, 0 inclusive to 30 exclusive
     * @param nakshatra the nakshatra and quarter holding the longitude. It has no end time.
     * @param isRetrograde true when the tropical longitude one hour after the instant is behind the longitude one
     *     hour before it. Always false for the Sun and Moon and always true for Rahu and Ketu.
     */
    public record GrahaPosition(
        GrahaName planet,
        double siderealLongitude,
        RashiInfo rashi,
        double degreeInRashi,
        NakshatraInfo nakshatra,
        boolean isRetrograde) {
    }

    /**
     * The {@code GrahaPosition} of all nine grahas at one instant, as returned by {@code Session.planetaryPositions}
     * and used as the natal basis of every birth chart.
     *
     * @param sun the position of the Sun; {@code Panchang.isRetrograde} is always false
     * @param moon the position of the Moon; {@code Panchang.isRetrograde} is always false
     * @param mars the position of Mars
     * @param mercury the position of Mercury
     * @param jupiter the position of Jupiter
     * @param venus the position of Venus
     * @param saturn the position of Saturn
     * @param rahu the ascending node, mean or true per the requested {@code NodeType}; {@code Panchang.isRetrograde}
     *     is always true
     * @param ketu the descending node, opposite Rahu: 180 degrees away up to floating-point rounding, since the
     *     ayanamsa is subtracted from each separately. {@code Panchang.isRetrograde} is always true
     */
    public record PlanetaryPositions(
        GrahaPosition sun,
        GrahaPosition moon,
        GrahaPosition mars,
        GrahaPosition mercury,
        GrahaPosition jupiter,
        GrahaPosition venus,
        GrahaPosition saturn,
        GrahaPosition rahu,
        GrahaPosition ketu) {
    }

    /**
     * One of the nine Vimshottari dasha lords, numbered in Vimshottari order: 0 Ketu, 1 Venus, 2 Sun, 3 Moon, 4 Mars,
     * 5 Rahu, 6 Jupiter, 7 Saturn, 8 Mercury.
     */
    public enum DashaLord implements StringEnum {
        /** {@code "Ketu"} in results. */
        KETU("Ketu"),
        /** {@code "Venus"} in results. */
        VENUS("Venus"),
        /** {@code "Sun"} in results. */
        SUN("Sun"),
        /** {@code "Moon"} in results. */
        MOON("Moon"),
        /** {@code "Mars"} in results. */
        MARS("Mars"),
        /** {@code "Rahu"} in results. */
        RAHU("Rahu"),
        /** {@code "Jupiter"} in results. */
        JUPITER("Jupiter"),
        /** {@code "Saturn"} in results. */
        SATURN("Saturn"),
        /** {@code "Mercury"} in results. */
        MERCURY("Mercury");

        private final String value;

        DashaLord(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One sub-period (antardasha, bhukti) of a {@code MahaDasha}.
     *
     * @param lord the lord of the antardasha
     * @param startDate the UTC instant the antardasha begins
     * @param endDate the UTC instant the antardasha ends and the next begins
     */
    public record AntarDasha(
        DashaLord lord,
        Instant startDate,
        Instant endDate) {
    }

    /**
     * One of the sub-periods of an {@code AntarDasha} that {@code Panchang.vimshottariPratyantar} and
     * {@code Panchang.vimshottariPratyantarIn} return.
     *
     * @param lord the lord of the pratyantardasha
     * @param startDate the UTC instant the pratyantardasha begins
     * @param endDate the UTC instant the pratyantardasha ends and the next begins
     */
    public record PratyantarDasha(
        DashaLord lord,
        Instant startDate,
        Instant endDate) {
    }

    /**
     * One major period of a {@code VimshottariDashaResult}, with its antardashas. The first mahadasha of a result is
     * the one running at birth, so its dates cover only the balance remaining at birth.
     *
     * @param lord the lord of the mahadasha
     * @param startDate when the mahadasha begins; for the first one, the birth
     * @param endDate the UTC instant the mahadasha ends and the next begins
     * @param years the lord's full mahadasha length in years (Vimshottari 6 to 20, Ashtottari 6 to 21). It stays the
     *     full length for the first entry, whose {@code startDate} to {@code endDate} span is only the balance at
     *     birth.
     * @param antarDashas the sub-periods in order, the last ending exactly at {@code endDate}
     */
    public record MahaDasha(
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years,
        List<AntarDasha> antarDashas) {
    }

    /**
     * The mahadasha sequence from birth that {@code Panchang.vimshottariDasha},
     * {@code Session.vimshottariDashaFromBirth} and {@code Panchang.ashtottariDasha} return: nine Vimshottari
     * mahadashas covering 120 years, or eight Ashtottari ones covering 108.
     *
     * @param currentMahaDashaLord the lord of the current mahadasha
     * @param currentIndex the 0-based position in {@code mahaDashas} of the period holding the as-of instant
     *     (not before its {@code startDate}, and before its {@code endDate}). It is 0 when the instant falls outside
     *     every mahadasha.
     * @param mahaDashas 120 years from birth; the first entry may start mid-cycle
     */
    public record VimshottariDashaResult(
        DashaLord currentMahaDashaLord,
        int currentIndex,
        List<MahaDasha> mahaDashas) {
    }

    /** Whether the transiting Moon is strong or weak from the Moon sign of the birth. */
    public enum ChandraBalamQuality implements StringEnum {
        /** Shubha: the transit Moon in house 1, 3, 6, 7, 10 or 11 from the janma rashi. */
        STRONG("strong"),
        /** Ashubha: the transit Moon in any other house. */
        WEAK("weak");

        private final String value;

        ChandraBalamQuality(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * BPHS Ch. 3: Shubha in houses 1, 3, 6, 7, 10, 11 from the janma rashi.
     *
     * @param house the transit Moon rashi counted from the janma rashi, 1 when they coincide through 12
     * @param quality strong for {@code house} 1, 3, 6, 7, 10 or 11, otherwise weak
     * @param englishName "Shubha" when {@code quality} is strong and "Ashubha" when weak, regardless of the requested
     *     language
     * @param name the same label in the requested language (Hindi gives "शुभ" or "अशुभ")
     */
    public record ChandraBalamInfo(
        int house,
        ChandraBalamQuality quality,
        String englishName,
        String name) {
    }

    /**
     * A lagna (ascendant) at the birth instant: the rising point {@code Session.lagna} returns, and the special
     * lagnas {@code Session.horaLagna}, {@code Session.ghatiLagna}, {@code Session.bhavaLagna} and
     * {@code Session.sripatiLagna} return.
     *
     * @param siderealLongitude the lagna's sidereal ecliptic longitude in degrees, 0 (inclusive) to 360
     * @param rashi the sign holding the lagna; index is 0 for Mesha through 11 for Meena and name is localized
     * @param degreeInRashi the lagna's offset into {@code rashi} in degrees, 0 to 30
     * @param nakshatra the nakshatra holding the lagna, index and name only; its pada is in {@code pada}
     * @param pada the lagna's quarter of its nakshatra, 1 to 4
     */
    public record LagnaInfo(
        double siderealLongitude,
        RashiInfo rashi,
        double degreeInRashi,
        NakshatraIndexInfo nakshatra,
        int pada) {
    }

    /**
     * {@link LagnaInfo} and the twelve cusps.
     *
     * @param siderealLongitude the lagna's sidereal longitude in degrees, 0 to 360
     * @param rashi the sign holding the lagna
     * @param degreeInRashi the lagna's offset into its sign, 0 to 30
     * @param nakshatra the nakshatra holding the lagna
     * @param pada the lagna's quarter of the nakshatra, 1 to 4
     * @param cusps {@code cusps[i]} is the bhava madhya of bhava {@code i+1}
     */
    public record SripatiLagnaInfo(
        double siderealLongitude,
        RashiInfo rashi,
        double degreeInRashi,
        NakshatraIndexInfo nakshatra,
        int pada,
        List<Double> cusps) {
    }

    /**
     * One house of a {@code BhavaChart}: its cusp longitude and the rashi that longitude falls in.
     *
     * @param house the house number, 1 to 12
     * @param cuspLongitude the cusp's sidereal ecliptic longitude in degrees, 0 (inclusive) to 360, under the chart's
     *     ayanamsa
     * @param rashi the sign holding the cusp; index is 0 for Mesha through 11 for Meena and name is localized
     * @param degreeInRashi the cusp's offset into {@code rashi} in degrees, 0 to 30
     */
    public record HouseInfo(
        int house,
        double cuspLongitude,
        RashiInfo rashi,
        double degreeInRashi) {
    }

    /**
     * The twelve house cusps {@code Session.bhava} returns, and the bhava of a {@code BirthChart}. Angles are
     * sidereal degrees under the chart ayanamsa.
     *
     * @param system the house system the cusps were drawn with
     * @param houses the twelve houses in order, Houses0 being house 1
     * @param ascendantLongitude Equals {@code houses[0].cuspLongitude} under {@code EQUAL} only
     * @param mcLongitude The true MC, the same under all three systems; the 10th cusp only under {@code PLACIDUS_KP}
     */
    public record BhavaChart(
        HouseSystem system,
        List<HouseInfo> houses,
        double ascendantLongitude,
        double mcLongitude) {
    }

    /**
     * In a divisional chart the longitude/degree fields are the transformed ones.
     *
     * @param planet the graha placed
     * @param longitude the sidereal ecliptic longitude in degrees, 0 (inclusive) to 360: the natal longitude in D1,
     *     the varga longitude in a divisional chart
     * @param rashi the sign holding Longitude; index is 0 for Mesha through 11 for Meena and name is localized
     * @param degreeInRashi the offset of Longitude into {@code rashi} in degrees, 0 to 30
     * @param house the house holding the graha, 1 to 12. In D1 it is found from the cusps of the chart's house
     *     system; in a divisional chart it is counted whole-sign from the divisional lagna rashi.
     * @param isRetrograde reports retrograde motion at birth, copied from the natal position in every chart
     */
    public record PlanetPlacement(
        GrahaName planet,
        double longitude,
        RashiInfo rashi,
        double degreeInRashi,
        int house,
        boolean isRetrograde) {
    }

    /**
     * The natal D1 (rashi) chart: the sidereal lagna, the bhava cusps under a house system and all nine grahas placed
     * in houses. It is what the dosha, aspect and yoga functions take.
     *
     * @param divisional Always {@code D1}
     * @param lagna the ascendant at birth, sidereal under the chart's ayanamsa
     * @param bhava the twelve house cusps that the placements' house numbers are measured against
     * @param planets one placement per graha, all nine, with house 1 to 12 found from the bhava cusps
     * @param byPlanet The same placements as {@code planets}
     */
    public record BirthChart(
        String divisional,
        LagnaInfo lagna,
        BhavaChart bhava,
        List<PlanetPlacement> planets,
        Map<GrahaName, PlanetPlacement> byPlanet) {
    }

    /** A varga (divisional) chart that {@code Session.divisionalChart} can draw. */
    public enum Divisional implements StringEnum {
        /** The Hora chart, two halves per rashi. */
        D2("D2"),
        /** The Drekkana chart, three parts of 10 degrees per rashi. */
        D3("D3"),
        /** The Saptamsa chart, seven parts per rashi. */
        D7("D7"),
        /** The Navamsa chart, nine parts per rashi. */
        D9("D9"),
        /** The Dasamsa chart, ten parts of 3 degrees per rashi. */
        D10("D10"),
        /** The Dwadasamsa chart, twelve parts per rashi. */
        D12("D12"),
        /** The Trimsamsa chart, five unequal parts per rashi. */
        D30("D30");

        private final String value;

        Divisional(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Always whole-sign anchored to the divisional lagna: vargas are not cuspal.
     *
     * @param divisional the varga this chart was computed for
     * @param lagnaRashi the rashi of the transformed lagna: index 0 is Mesha, name is localized in the chart's
     *     language
     * @param planets one placement per graha, all nine. Longitude and {@code degreeInRashi} are in the divisional
     *     frame, and house is 1 to 12 counted whole-sign from {@code lagnaRashi}.
     */
    public record DivisionalChart(
        Divisional divisional,
        RashiInfo lagnaRashi,
        List<PlanetPlacement> planets) {
    }

    /** How many of Lagna, Moon and Venus flag Mars: {@code ANSHIK} = 1 or 2, {@code PURNA} = 3. */
    public enum MangalDoshaSeverity implements StringEnum {
        /** No reference flags Mars. */
        NONE("none"),
        /** Partial: one or two references flag Mars. */
        ANSHIK("anshik"),
        /** Full: all three references flag Mars. */
        PURNA("purna");

        private final String value;

        MangalDoshaSeverity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Mars counted from one of the three references.
     *
     * @param afflicted true when {@code house} is 1, 2, 4, 7, 8 or 12
     * @param house mars's house, 1 to 12, counted by rashi from the reference's rashi rather than from the D1 cusps
     */
    public record MangalReference(
        boolean afflicted,
        int house) {
    }

    /**
     * Mars in houses 1, 2, 4, 7, 8 or 12 from lagna, Moon or Venus, unless a cancellation applies.
     *
     * @param afflicted true when at least one reference flags Mars and no cancellation applies
     * @param severity Independent of cancellations, so {@code ANSHIK} can pair with {@code afflicted: false}
     * @param fromLagna mars counted from the lagna's rashi
     * @param fromMoon mars counted from the Moon's rashi
     * @param fromVenus mars counted from Venus's rashi
     * @param cancellations lists , in English, each rule that cleared the dosha: Mars in its own sign (Aries or
     *     Scorpio) or exalted in Capricorn, Mars in the same D1 house as Jupiter, the Moon or Venus, or Mars in the
     *     5th, 7th or 9th rashi from Jupiter
     */
    public record MangalDoshaInfo(
        boolean afflicted,
        MangalDoshaSeverity severity,
        MangalReference fromLagna,
        MangalReference fromMoon,
        MangalReference fromVenus,
        List<String> cancellations) {
    }

    /**
     * The pairwise Manglik verdict {@code Panchang.mangalCompatibility} returns: each native's own
     * {@code MangalDoshaInfo} plus the mutual cancellation rule, under which two Manglik natives cancel each other.
     *
     * @param boy the first chart's own verdict
     * @param girl the second chart's own verdict
     * @param afflicted True only when exactly one native is Manglik
     * @param cancellations the single entry "both natives Manglik, mutual cancellation" when both are afflicted, else
     *     empty
     * @param description A one-line English summary: which natives are Manglik, with their severity when any is, or
     *     that neither is
     */
    public record MangalCompatibility(
        MangalDoshaInfo boy,
        MangalDoshaInfo girl,
        boolean afflicted,
        List<String> cancellations,
        String description) {
    }

    /**
     * Transit Saturn through the 12th (phase 1), 1st (2) and 2nd (3) rashis from the natal Moon.
     *
     * @param active true while Saturn's rashi at the instant is one of the three arc rashis
     * @param phase null when not active. Otherwise 1 is Saturn in the rashi before the Moon's (the 12th), 2 in the
     *     Moon's rashi, 3 in the rashi after it (the 2nd).
     * @param currentArcStart when Saturn entered the current arc, found to one day resolution. It is null when not
     *     active, and also null if the scan (12 years back in 7 day steps) finds no exit stable for 90 days.
     * @param currentArcEnd when Saturn leaves the current arc, found to one day resolution. It is null when not
     *     active, and also null if the scan (30 years forward in 7 day steps) finds no exit stable for 90 days.
     * @param nextArcStart Only set when not currently active: Saturn's next entry into any of the three arc rashis, a
     *     retrograde return into the 2nd from the Moon included
     */
    public record SadeSatiInfo(
        boolean active,
        Integer phase,
        Instant currentArcStart,
        Instant currentArcEnd,
        Instant nextArcStart) {
    }

    /**
     * Says whether a tara is favourable. Vipat (2), Pratyari (4) and Vadha (6) are inauspicious; the other six are
     * auspicious.
     */
    public enum TarabalaQuality implements StringEnum {
        /** The six favourable taras. */
        AUSPICIOUS("auspicious"),
        /** Vipat, Pratyari and Vadha. */
        INAUSPICIOUS("inauspicious");

        private final String value;

        TarabalaQuality(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * The tara {@code Panchang.tarabala} returns for a transit nakshatra counted from the janma nakshatra, both given
     * 0-based (0 is Ashwini).
     *
     * @param taraIndex 0..8 from the janma nakshatra, the 9-tara cycle repeating over the 27
     * @param englishName the fixed English name for {@code taraIndex}: Janma, Sampat, Vipat, Kshema, Pratyari,
     *     Sadhaka, Vadha, mitra, Ati-mitra
     * @param name the same tara in the requested language
     * @param quality 'inauspicious' for Vipat (2) / Pratyari (4) / Vadha (6); 'auspicious' otherwise
     */
    public record TarabalaInfo(
        int taraIndex,
        String englishName,
        String name,
        TarabalaQuality quality) {
    }

    /** Planetary dignity, strongest to weakest. */
    public enum Dignity implements StringEnum {
        /** A graha in its exaltation rashi. */
        EXALTED("exalted"),
        /** A graha in its moolatrikona rashi. */
        MOOLATRIKONA("moolatrikona"),
        /** A graha in a rashi it rules. */
        OWN("own"),
        /** A graha in a rashi ruled by a friend. */
        FRIEND("friend"),
        /**
         * A graha in a rashi ruled by a neutral, and Rahu or Ketu anywhere they are neither exalted nor debilitated.
         */
        NEUTRAL("neutral"),
        /** A graha in a rashi ruled by an enemy. */
        ENEMY("enemy"),
        /** A graha in its debilitation rashi. */
        DEBILITATED("debilitated");

        private final String value;

        Dignity(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Which houses Rahu and Ketu aspect: {@code SEVEN_ONLY} as in BPHS, {@code FIVE_AND_NINE} as BV Raman and KP. */
    public enum NodeAspects implements StringEnum {
        /** The nodes have only the 7th house aspect that every graha has (BPHS). The default. */
        SEVEN_ONLY("7-only"),
        /** The nodes also aspect the 5th and 9th houses, as in KP. */
        FIVE_AND_NINE("5-and-9");

        private final String value;

        NodeAspects(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Start from {@link #defaults()}: {@code SEVEN_ONLY}.
     *
     * @param nodeAspects picks the aspect rule for Rahu and Ketu. Empty means {@code NodeAspects.SEVEN_ONLY}; any
     *     value other than the two constants makes {@code Panchang.aspects} return {@code INVALID_INPUT}.
     */
    public record AspectsOptions(NodeAspects nodeAspects) {
        /** {@return the defaults} */
        public static AspectsOptions defaults() {
            return new AspectsOptions(NodeAspects.SEVEN_ONLY);
        }

        /**
         * {@return a copy with another value of {@link #nodeAspects}}
         *
         * @param value the new value
         */
        public AspectsOptions withNodeAspects(NodeAspects value) {
            return new AspectsOptions(value);
        }
    }

    /**
     * BPHS Ch. 27, in Virupas (1 Rupa = 60 Virupas).
     *
     * @param sthana positional strength: uchcha (exaltation arc) plus saptavargaja (dignity in D1, D2, D3, D7, D9,
     *     D12 and D30) plus ojha-yugma (odd or even rashi and navamsa) plus drekkana
     * @param dig directional strength, 0 to 60, from the graha's arc to the cusp of its strong house (the 1st, 4th,
     *     7th or 10th, whole-sign from the lagna)
     * @param kala temporal strength: nathonatha plus paksha
     * @param chesta motional strength: 30 for the Sun and Moon, 60 when retrograde, 15 within 10 degrees of the Sun,
     *     otherwise 30
     * @param naisargika the fixed natural strength: Sun 60, Moon 51.43, Venus 42.86, Jupiter 34.29, Mercury 25.71,
     *     Mars 17.14, Saturn 8.57
     * @param drik net aspectual strength from the other visible grahas, benefic aspects positive and malefic
     *     negative, so it can be below zero. Its weights are 60 for the 7th and 45, 30 or 15 for the special aspects.
     * @param total the sum of the six components with a negative {@code drik} counted as zero, so {@code total} can
     *     exceed the raw sum by |{@code drik}|
     */
    public record PlanetShadbala(
        double sthana,
        double dig,
        double kala,
        double chesta,
        double naisargika,
        double drik,
        double total) {
    }

    /** The variant of a Kaal Sarp dosha, decided by the house Rahu occupies, 1 to 12 in this order. */
    public enum KaalSarpSubtype implements StringEnum {
        /** The subtype for Rahu in house 1. */
        ANANT("anant"),
        /** The subtype for Rahu in house 2. */
        KULIK("kulik"),
        /** The subtype for Rahu in house 3. */
        VASUKI("vasuki"),
        /** The subtype for Rahu in house 4. */
        SHANKHPAL("shankhpal"),
        /** The subtype for Rahu in house 5. */
        PADMA("padma"),
        /** The subtype for Rahu in house 6. */
        MAHAPADMA("mahapadma"),
        /** The subtype for Rahu in house 7. */
        TAKSHAK("takshak"),
        /** The subtype for Rahu in house 8. */
        KARKOTAK("karkotak"),
        /** The subtype for Rahu in house 9. */
        SHANKHACHUD("shankhachud"),
        /** The subtype for Rahu in house 10. */
        GHATAK("ghatak"),
        /** The subtype for Rahu in house 11. */
        VISHDHAR("vishdhar"),
        /** The subtype for Rahu in house 12. */
        SHESHNAG("sheshnag");

        private final String value;

        KaalSarpSubtype(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * What {@code Panchang.kaalSarp} reports for a D1 birth chart: whether every visible graha lies inside one 180
     * degree arc bounded by Rahu and Ketu, in either direction, and which variant that makes it.
     *
     * @param afflicted True only when all 7 visible planets are between Rahu and Ketu
     * @param subtype the variant, decided by Rahu's house; null when there is no dosha
     * @param partial Paritha: exactly one planet outside the axis
     * @param rahuHouse the bhava Rahu occupies in the chart, 1 to 12
     * @param ketuHouse the bhava Ketu occupies in the chart, 1 to 12
     */
    public record KaalSarpDoshaInfo(
        boolean afflicted,
        KaalSarpSubtype subtype,
        boolean partial,
        int rahuHouse,
        int ketuHouse) {
    }

    /**
     * Triggers: Sun conjunct Rahu or Saturn, Rahu in the 9th, or the 9th lord conjunct Rahu.
     *
     * @param afflicted true when at least one trigger matched
     * @param reasons one English line for each trigger that matched, in the order Sun with Rahu, Sun with Saturn,
     *     Rahu in the 9th, 9th lord with Rahu
     */
    public record PitruDoshaInfo(
        boolean afflicted,
        List<String> reasons) {
    }

    /**
     * The grids after Trikona and Ekadhipatya Sodhana.
     *
     * @param sarvashtaka the cell-wise sum of the seven reduced {@code bhinnashtaka} grids; index 0 is Mesha
     * @param bhinnashtaka each receiving graha's grid after both reductions
     */
    public record AshtakavargaReduced(
        List<Integer> sarvashtaka,
        Map<GrahaName, List<Integer>> bhinnashtaka) {
    }

    /**
     * What {@code Panchang.ashtakavarga} returns for a D1 birth chart (BPHS Ch. 66): the seven {@code bhinnashtaka}
     * grids, their {@code sarvashtaka} sum, and the reduced grids when they were requested.
     *
     * @param sarvashtaka Cell-wise sum of the 7 Bhinnashtakas, 0..56
     * @param bhinnashtaka 12 cells (0 = Mesha … 11 = Meena) for each of Sun to Saturn, 0..8 bindus each from the 8
     *     contributors
     * @param reduced Trikona + Ekadhipatya Sodhana (BPHS Ch. 67); only with {@code { reductions: true }}, and else no
     *     key in JSON
     */
    public record AshtakavargaResult(
        List<Integer> sarvashtaka,
        Map<GrahaName, List<Integer>> bhinnashtaka,
        @OmittedWhenNull AshtakavargaReduced reduced) {
    }

    /** The family a yoga of the catalog belongs to. */
    public enum YogaType implements StringEnum {
        /** The Pancha Mahapurusha family: Ruchaka, Bhadra, Hamsa, Malavya and Sasha. */
        MAHAPURUSHA("mahapurusha"),
        /** The Moon-anchored yogas: Gajakesari, Sunapha, Anapha, Durudhura and Kemadruma. */
        LUNAR("lunar"),
        /** The Sun-anchored yogas: Budha-Aditya, Veshi, Vasi and Ubhayachari. */
        SOLAR("solar"),
        /** Raja Yoga, dharma-Karmadhipati, Vipareeta raja Yoga and Lakshmi Yoga. */
        RAJA("raja"),
        /** The wealth yogas: Dhana Yoga (2-11), Dhana Yoga (5-9) and Vasumati Yoga. */
        DHANA("dhana"),
        /** Vargottama and Yogakaraka. */
        SPECIAL("special"),
        /** Neecha bhanga. */
        CANCELLATION("cancellation"),
        /** Daridra Yoga. */
        NEGATIVE("negative");

        private final String value;

        YogaType(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Transliterated proper nouns, intentionally not locale-resolved. */
    public enum YogaName implements StringEnum {
        /** Mars own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10). */
        RUCHAKA("Ruchaka"),
        /** Mercury own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10). */
        BHADRA("Bhadra"),
        /** Jupiter own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10). */
        HAMSA("Hamsa"),
        /** Venus own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10). */
        MALAVYA("Malavya"),
        /** Saturn own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10). */
        SASHA("Sasha"),
        /** Jupiter in a kendra (1st, 4th, 7th or 10th) from the Moon. */
        GAJAKESARI("Gajakesari"),
        /** Mars, Mercury, Jupiter, Venus or Saturn in the 2nd rashi from the Moon. */
        SUNAPHA("Sunapha"),
        /** Mars, Mercury, Jupiter, Venus or Saturn in the 12th rashi from the Moon. */
        ANAPHA("Anapha"),
        /**
         * Sunapha and Anapha at once: one of Mars, Mercury, Jupiter, Venus or Saturn in each of the 2nd and 12th
         * rashis from the Moon.
         */
        DURUDHURA("Durudhura"),
        /**
         * The Moon with no visible graha other than the Sun conjunct, 2nd or 12th from it: the case where none of
         * Sunapha, Anapha and Durudhura forms.
         */
        KEMADRUMA("Kemadruma"),
        /** The Sun and Mercury in the same rashi. */
        BUDHA_ADITYA("Budha-Aditya"),
        /** Mars, Mercury, Jupiter, Venus or Saturn in the 2nd rashi from the Sun. */
        VESHI("Veshi"),
        /** Mars, Mercury, Jupiter, Venus or Saturn in the 12th rashi from the Sun. */
        VASI("Vasi"),
        /**
         * Veshi and Vasi at once: one of Mars, Mercury, Jupiter, Venus or Saturn in each of the 2nd and 12th rashis
         * from the Sun.
         */
        UBHAYACHARI("Ubhayachari"),
        /** A kendra lord and a trikona lord conjunct or in mutual aspect. */
        RAJA_YOGA("Raja Yoga"),
        /** The 9th and 10th lords, when distinct, conjunct or in mutual aspect. */
        DHARMA_KARMADHIPATI("Dharma-Karmadhipati"),
        /**
         * The distinct lords of houses 6, 8 and 12 all in one rashi, with the first of those lords placed in house 6,
         * 8 or 12.
         */
        VIPAREETA_RAJA_YOGA("Vipareeta Raja Yoga"),
        /** The 9th lord and Venus both own, moolatrikona or exalted. */
        LAKSHMI_YOGA("Lakshmi Yoga"),
        /** The 2nd and 11th lords, when distinct, in one rashi. */
        DHANA_YOGA_2_TO_11("Dhana Yoga (2-11)"),
        /** The 5th and 9th lords, when distinct, in one rashi. */
        DHANA_YOGA_5_TO_9("Dhana Yoga (5-9)"),
        /** Every natural benefic in an upachaya house (3, 6, 10 or 11) from the lagna. */
        VASUMATI_YOGA("Vasumati Yoga"),
        /**
         * A graha in the same rashi in D1 and D9. It needs {@code ComputeYogasOptions.navamsa} and is skipped
         * silently without it.
         */
        VARGOTTAMA("Vargottama"),
        /** The lagna's Yogakaraka graha, reported for lagnas that have one. */
        YOGAKARAKA("Yogakaraka"),
        /** A debilitated graha whose debility is cancelled; type cancellation. */
        NEECHA_BHANGA("Neecha Bhanga"),
        /** The 11th lord in house 12, or the 2nd lord in house 6, 8 or 12. */
        DARIDRA_YOGA("Daridra Yoga");

        private final String value;

        YogaName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * What cancels a yoga.
     *
     * @param applies true when at least one cancelling condition holds
     * @param reasons one English line per cancelling condition: the yoga's graha conjunct the Sun or Moon
     *     (Mahapurusha), or Jupiter combust within 10 degrees of the Sun or debilitated (Gajakesari). Empty.
     */
    public record YogaBhanga(
        boolean applies,
        List<String> reasons) {
    }

    /**
     * One matched entry of the yoga catalog, as {@code Panchang.yogas} returns them for a D1 birth chart.
     *
     * @param name the catalog yoga that matched
     * @param type the family of {@code name}
     * @param reasons holds at least one English line saying which placements satisfied the rule
     * @param bhanga Only on the Mahapurusha yogas and Gajakesari; a matched yoga can still have {@code applies: true}.
     *     No key in JSON on the others
     */
    public record Yoga(
        YogaName name,
        YogaType type,
        List<String> reasons,
        @OmittedWhenNull YogaBhanga bhanga) {
    }

    /** The 7 Chara Karakas, Parashara variant, ranked from the highest degree-in-rashi down. */
    public enum KarakaName implements StringEnum {
        /** Rank 1, the graha with the highest degree in rashi. */
        ATMAKARAKA("Atmakaraka"),
        /** Rank 2, the graha with the second highest degree in rashi. */
        AMATYAKARAKA("Amatyakaraka"),
        /** Rank 3, the graha with the third highest degree in rashi. */
        BHRATRUKARAKA("Bhratrukaraka"),
        /** Rank 4, the graha with the fourth highest degree in rashi. */
        MATRUKARAKA("Matrukaraka"),
        /** Rank 5, the graha with the fifth highest degree in rashi. */
        PUTRAKARAKA("Putrakaraka"),
        /** Rank 6, the graha with the sixth highest degree in rashi. */
        GNATIKARAKA("Gnatikaraka"),
        /** Rank 7, the graha with the lowest degree in rashi. */
        DARAKARAKA("Darakaraka");

        private final String value;

        KarakaName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /** Jaimini variant: Pitrukaraka inserted at rank 5, between Matrukaraka and Putrakaraka. */
    public enum Karaka8Name implements StringEnum {
        /** {@code "Atmakaraka"} in results. */
        ATMAKARAKA("Atmakaraka"),
        /** {@code "Amatyakaraka"} in results. */
        AMATYAKARAKA("Amatyakaraka"),
        /** {@code "Bhratrukaraka"} in results. */
        BHRATRUKARAKA("Bhratrukaraka"),
        /** {@code "Matrukaraka"} in results. */
        MATRUKARAKA("Matrukaraka"),
        /** {@code "Pitrukaraka"} in results. */
        PITRUKARAKA("Pitrukaraka"),
        /** {@code "Putrakaraka"} in results. */
        PUTRAKARAKA("Putrakaraka"),
        /** {@code "Gnatikaraka"} in results. */
        GNATIKARAKA("Gnatikaraka"),
        /** {@code "Darakaraka"} in results. */
        DARAKARAKA("Darakaraka");

        private final String value;

        Karaka8Name(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * BPHS Ch. 27 house strength in Virupas; {@code drik} is clamped to ≥ 0.
     *
     * @param bhavadhipati the Shadbala total of the lord of the rashi on the house cusp
     * @param dik A fixed value for the house number: 60, 40, 20, 0, 5, 10, 15, 20, 25, 30, 40 and 50 for houses 1 to
     *     12
     * @param drik sums the aspects of the seven visible grahas on the house, benefics positive and malefics negative,
     *     then floors the sum at 0
     * @param sthana sums the naisargika bala of the visible grahas occupying the house, benefics positive and
     *     malefics negative. It is not floored, so it can be negative.
     * @param total bhavadhipati + {@code dik} + {@code drik} + {@code sthana}
     */
    public record BhavaBalaPerHouse(
        double bhavadhipati,
        double dik,
        double drik,
        double sthana,
        double total) {
    }

    /**
     * What {@code Session.bhavaBala} returns.
     *
     * @param houses twelve entries, house 1 first (index 0 is house 1)
     */
    public record BhavaBalaResult(
        List<BhavaBalaPerHouse> houses) {
    }

    /**
     * Upadesa Sutras Ch. 1: count from the bhava as many houses as the bhava is from its lord.
     *
     * @param bhava the house number, 1 to 12
     * @param arudhaRashi the pada's rashi as a 0-based index, 0 = Mesha
     * @param arudhaRashiName that rashi's name in the language passed to {@code Panchang.arudhas}
     * @param arudhaLord Never Rahu or Ketu
     */
    public record Arudha(
        int bhava,
        int arudhaRashi,
        String arudhaRashiName,
        GrahaName arudhaLord) {
    }

    /** Rates from sunrise: {@code HORA} 30°/h, {@code GHATI} 75°/h, {@code BHAVA} 15°/h. */
    public enum SpecialLagnaKind implements StringEnum {
        /** {@code "hora"} in results. */
        HORA("hora"),
        /** {@code "ghati"} in results. */
        GHATI("ghati"),
        /** {@code "bhava"} in results. */
        BHAVA("bhava"),
        /** {@code "sripati"} in results. */
        SRIPATI("sripati");

        private final String value;

        SpecialLagnaKind(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Places one of the seven Upagrahas.
     *
     * @param longitude the sidereal longitude in degrees, 0 inclusive to 360 exclusive
     * @param rashi the 0-based rashi index, 0 = Mesha
     * @param rashiName the rashi's name in the request's language
     * @param house Whole-sign house 1..12 from the natal lagna
     */
    public record UpagrahaPosition(
        double longitude,
        int rashi,
        String rashiName,
        int house) {
    }

    /**
     * The seven shadowy sub-planets of a birth, which {@code Session.upagrahas} returns.
     *
     * @param gulika Start of Saturn's eighth of the day or of the night (BPHS Ch. 5)
     * @param mandi Midpoint of that same eighth
     * @param dhuma the Sun's sidereal longitude plus 133 degrees 20 minutes
     * @param vyatipata 360 degrees minus Dhuma
     * @param parivesha vyatipata plus 180 degrees
     * @param indrachapa 360 degrees minus {@code parivesha}
     * @param upaketu indrachapa plus 16 degrees 40 minutes
     */
    public record Upagrahas(
        UpagrahaPosition gulika,
        UpagrahaPosition mandi,
        UpagrahaPosition dhuma,
        UpagrahaPosition vyatipata,
        UpagrahaPosition parivesha,
        UpagrahaPosition indrachapa,
        UpagrahaPosition upaketu) {
    }

    /**
     * Argala from the trines.
     *
     * @param sources the placements in the 5th from the bhava, except Ketu, which counts here from the 9th instead
     * @param virodhakas the placements in the 9th from the bhava, plus Ketu when it is in the 5th
     */
    public record ArgalaTrikona(
        List<PlanetPlacement> sources,
        List<PlanetPlacement> virodhakas) {
    }

    /**
     * The primary Argala of one bhava (Upadesa Sutras Ch. 1, BPHS Ch. 51). All nine grahas take part, with no benefic
     * or malefic filter, listed in the order of the chart's planets.
     *
     * @param bhava the house number, 1 to 12
     * @param argala the planets in the 2nd, 4th and 11th houses from the bhava
     * @param virodhargala the planets in the 3rd, 10th and 12th houses from the bhava
     * @param trikona The 5/9 trine variant, only under {@code { includeTrikonargala: true }}, and else no key in JSON;
     *     Ketu's role is reversed
     */
    public record ArgalaPerBhava(
        int bhava,
        List<PlanetPlacement> argala,
        List<PlanetPlacement> virodhargala,
        @OmittedWhenNull ArgalaTrikona trikona) {
    }

    /** The 8 Yoginis, in classical order. */
    public enum YoginiName implements StringEnum {
        /** Ruled by the Moon, 1 year. */
        MANGALA("Mangala"),
        /** Ruled by the Sun, 2 years. */
        PINGALA("Pingala"),
        /** Ruled by Jupiter, 3 years. */
        DHANYA("Dhanya"),
        /** Ruled by Mars, 4 years. */
        BHRAMARI("Bhramari"),
        /** Ruled by Mercury, 5 years. */
        BHADRIKA("Bhadrika"),
        /** Ruled by Saturn, 6 years. */
        ULKA("Ulka"),
        /** Ruled by Venus, 7 years. */
        SIDDHA("Siddha"),
        /** Ruled by Rahu, 8 years. */
        SANKATA("Sankata");

        private final String value;

        YoginiName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One sub-period inside a {@code YoginiMahaDasha}.
     *
     * @param yogini the sub-period's Yogini
     * @param lord that Yogini's planet, as in {@code YoginiMahaDasha.lord}
     * @param startDate the sub-period's start as a UTC instant; the first one starts with its mahadasha, at birth in
     *     the first mahadasha
     * @param endDate the sub-period's end, the next sub-period's {@code startDate}
     */
    public record YoginiAntarDasha(
        YoginiName yogini,
        DashaLord lord,
        Instant startDate,
        Instant endDate) {
    }

    /**
     * One of the eight mahadashas of a Yogini dasha.
     *
     * @param yogini the ruling Yogini
     * @param lord the Yogini's planet: Moon, Sun, Jupiter, Mars, Mercury, Saturn, Venus and Rahu for the eight
     *     Yoginis in cycle order
     * @param startDate the period's start as a UTC instant; the first period starts at birth
     * @param endDate the period's end, which is the next period's {@code startDate}
     * @param years the Yogini's full table length, 1 for Mangala through 8 for Sankata, even for the first period,
     *     whose dates only span the unexpired balance at birth
     * @param antarDashas the sub-periods cycling onward from this Yogini, each lasting its own {@code years}/36 of
     *     the full period, the last ending exactly at {@code endDate}
     */
    public record YoginiMahaDasha(
        YoginiName yogini,
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years,
        List<YoginiAntarDasha> antarDashas) {
    }

    /**
     * What {@code Panchang.yoginiDasha} returns.
     *
     * @param currentYogini the yogini of the current period
     * @param currentIndex the index in {@code mahaDashas} of the period whose {@code startDate} is at or before the
     *     as-of instant and whose {@code endDate} is after it, or 0 when no period holds it
     * @param mahaDashas holds eight periods, the first being the Yogini running at birth (chosen from the Moon's
     *     nakshatra) and starting at birth
     */
    public record YoginiDashaResult(
        YoginiName currentYogini,
        int currentIndex,
        List<YoginiMahaDasha> mahaDashas) {
    }

    /**
     * One rashi period of the Jaimini Chara dasha.
     *
     * @param rashi 0 = Mesha … 11 = Meena
     * @param lord the rashi's ruling planet as a {@code DashaLord}: Mars for Mesha and Vrischika, Venus for Vrishabha
     *     and Tula, Mercury for Mithuna and Kanya, Moon for Karka, Sun for Simha, Jupiter for Dhanus and Meena,
     *     Saturn for Makara and Kumbha
     * @param startDate the period's start as a UTC instant; the first period starts at birth
     * @param endDate the period's end, the next period's {@code startDate}
     * @param years fixed by the rashi's modality whatever the chart: 9 for a movable, 8 for a fixed and 7 for a dual
     *     sign, not the Jaimini count to the sign's lord. The dates span {@code years} times 365.25 days.
     */
    public record CharaMahaDasha(
        int rashi,
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years) {
    }

    /**
     * What {@code Session.charaDasha} returns.
     *
     * @param currentIndex the index in {@code mahaDashas} of the period holding the as-of instant ({@code startDate}
     *     at or before it, {@code endDate} after it), or 0 when none does
     * @param currentRashi the rashi of the current period, 0-based
     * @param mahaDashas twelve periods, forward from the lagna rashi
     */
    public record CharaDashaResult(
        int currentIndex,
        int currentRashi,
        List<CharaMahaDasha> mahaDashas) {
    }

    /** Which way round the zodiac the dashas run. */
    public enum NarayanDirection implements StringEnum {
        /** Chosen when the lagna rashi is vishama pada: Mesha, Vrishabha, Mithuna, Tula, Vrischika or Dhanus. */
        FORWARD("forward"),
        /** Chosen for the sama pada rashis: Karka, Simha, Kanya, Makara, Kumbha or Meena. */
        BACKWARD("backward");

        private final String value;

        NarayanDirection(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One rashi period of a Narayan dasha.
     *
     * @param rashi 0 = Mesha … 11 = Meena
     * @param lord the rashi's ruling planet as a {@code DashaLord}, the same table as {@code CharaMahaDasha.lord}
     * @param startDate the period's start as a UTC instant; the first period starts at birth
     * @param endDate the period's end, the next period's {@code startDate}
     * @param years 9, 8 or 7 by the rashi's modality (movable, fixed, dual) from {@code Session.narayanDasha}, or the
     *     variable-duration value from {@code Session.narayanDashaVariable}. The dates span {@code years} times
     *     365.25 days.
     */
    public record NarayanMahaDasha(
        int rashi,
        DashaLord lord,
        Instant startDate,
        Instant endDate,
        double years) {
    }

    /**
     * What {@code Session.narayanDasha} and {@code Session.narayanDashaVariable} return.
     *
     * @param direction the walk chosen from the lagna rashi's pada, see {@code NarayanDirection.FORWARD} and
     *     {@code NarayanDirection.BACKWARD}
     * @param startingRashi Lagna's rashi: the first dasha begins here.
     * @param currentIndex the index in {@code mahaDashas} of the period holding the as-of instant ({@code startDate}
     *     at or before it, {@code endDate} after it), or 0 when none does
     * @param currentRashi the rashi of the current period, 0-based
     * @param mahaDashas twelve periods, one per rashi, walked in {@code direction} from {@code startingRashi}
     */
    public record NarayanDashaResult(
        NarayanDirection direction,
        int startingRashi,
        int currentIndex,
        int currentRashi,
        List<NarayanMahaDasha> mahaDashas) {
    }

    /**
     * A native's Moon at birth, for matching. The last three are null when not known.
     *
     * @param rashi Moon's rashi at birth (0 = Mesha … 11 = Meena)
     * @param nakshatra Moon's nakshatra at birth (0 = Ashwini … 26 = Revati)
     * @param lagnaRashi Lagna rashi, 0..11. Enables the same-lagna-lord and same-7th-lord Bhakoot cancellations when
     *     BOTH natives carry it.
     * @param navamsaRashi Moon's Navamsa (D9) rashi, 0..11. Enables the same-Navamsa-lord Bhakoot cancellation when
     *     BOTH natives carry it.
     * @param nakshatraPada nakshatra pada, 1..4. Checked but not used in scoring.
     */
    public record NatalMoon(
        int rashi,
        int nakshatra,
        Integer lagnaRashi,
        Integer navamsaRashi,
        Integer nakshatraPada) {
        /**
         * The Moon alone. The cancellations that need the lagna, the Navamsa or the quarter are not looked for.
         *
         * @param rashi the Moon's rashi, 0 to 11
         * @param nakshatra the Moon's nakshatra, 0 to 26
         */
        public NatalMoon(int rashi, int nakshatra) {
            this(rashi, nakshatra, null, null, null);
        }
    }

    /**
     * Start from {@link #defaults()}: every flag off.
     *
     * @param ganaCancellation restore a doshic Gana score (≤ 1) to 6 when the rashi-lords are the same graha or mutual
     *     friends; the reference almanac applies no Gana cancellation
     */
    public record AshtakootOptions(boolean ganaCancellation) {
        /** {@return the defaults} */
        public static AshtakootOptions defaults() {
            return new AshtakootOptions(false);
        }

        /**
         * {@return a copy with another value of {@link #ganaCancellation}}
         *
         * @param value the new value
         */
        public AshtakootOptions withGanaCancellation(boolean value) {
            return new AshtakootOptions(value);
        }
    }

    /** One of the eight Ashtakoot kootas, in scoring order: their full scores are 1 to 8, 36 in all. */
    public enum KootName implements StringEnum {
        /** Compares the varna rank of the two Moon rashis, worth 0 or 1. */
        VARNA("Varna"),
        /** Scores the vashya classes of the Moon rashis, at most 2. */
        VASHYA("Vashya"),
        /** Awards 1.5 per auspicious nakshatra-count direction, at most 3. */
        TARA("Tara"),
        /** Scores the yoni animals of the Moon nakshatras, at most 4. */
        YONI("Yoni"),
        /** Scores the friendship of the Moon rashi lords, at most 5. */
        GRAHA_MAITRI("Graha Maitri"),
        /** Scores the gana classes of the Moon nakshatras, at most 6. */
        GANA("Gana"),
        /** 7, or 0 for a doshic rashi distance unless cancelled. */
        BHAKOOT("Bhakoot"),
        /** 8, or 0 when both nadis match unless cancelled. */
        NADI("Nadi");

        private final String value;

        KootName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One koota's line in an {@code AshtakootResult}.
     *
     * @param name the koota this score belongs to
     * @param score float64 because three kootas award halves or one-and-a-halves: Vashya and Graha Maitri have 0.5
     *     entries in their tables, and Tara awards 1.5 per auspicious direction. Yoni and Gana score whole numbers.
     * @param maxScore the koota's full score, 1 to 8 by koota
     * @param description explains the score in English; it is not localized and ends with the cancellation reason
     *     when one fired
     */
    public record KootScore(
        KootName name,
        double score,
        int maxScore,
        String description) {
    }

    /**
     * The 36-point Ashtakoot Guna Milan that {@code Panchang.ashtakoot} returns.
     *
     * @param totalScore Sum of the 8 koot scores, 0..36.
     * @param koots In canonical Brihat-Samhita order.
     * @param cancellations Cancellations that were <i>applied</i> (raised a 0 to full marks).
     */
    public record AshtakootResult(
        double totalScore,
        List<KootScore> koots,
        List<String> cancellations) {
    }

    /** One of the ten Tamil poruthams, in scoring order. */
    public enum PoruthamName implements StringEnum {
        /** Passes when the girl-to-boy nakshatra count modulo 9 is 0, 2, 4, 6 or 8. */
        DINA("Dina"),
        /** Fails only for a Manushya and Rakshasa pairing. */
        GANA("Gana"),
        /** Passes when the girl-to-boy nakshatra count is 4, 7, 10, 13, 16, 19, 22 or 25. */
        MAHENDRA("Mahendra"),
        /** Passes when the girl-to-boy nakshatra count exceeds 13. */
        STHREE_DEERGHA("SthreeDeergha"),
        /**
         * Fails, as a veto, only when the yoni animals are one of the seven enemy pairs; it does not read the
         * Ashtakoot Yoni score.
         */
        YONI("Yoni"),
        /** Fails on a doshic pair of rashi distances. */
        RASHI("Rashi"),
        /** Fails when either Moon rashi lord holds the other as an enemy. */
        RASHYATHIPATHI("Rashyathipathi"),
        /** Passes on an Ashtakoot Vashya score above 0. */
        VASYA("Vasya"),
        /** Fails, as a veto, when both nakshatras share a rajju. */
        RAJJU("Rajju"),
        /** Fails, as a veto, when the nakshatras are vedha partners. */
        VEDHA("Vedha");

        private final String value;

        PoruthamName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * One porutham's line in a {@code PathuPoruthamResult}.
     *
     * @param name the porutham this line scores
     * @param passes reports whether the porutham is satisfied
     * @param description explains the outcome in English; it is not localized
     * @param veto Present only when this koot is a strong veto (Yoni / Rajju / Vedha) and failed.
     */
    public record PoruthamScore(
        PoruthamName name,
        boolean passes,
        String description,
        @OmittedWhenNull Boolean veto) {
    }

    /**
     * The ten-fold pass/fail match that {@code Panchang.pathuPorutham} returns.
     *
     * @param totalPasses counts the poruthams that passed, 0 to 10
     * @param recommended True iff no veto-level koot failed and at least 5 pass.
     * @param poruthams the ten poruthams in scoring order, Dina first and Vedha last
     */
    public record PathuPoruthamResult(
        int totalPasses,
        boolean recommended,
        List<PoruthamScore> poruthams) {
    }

    /**
     * Start from {@link #defaults()}.
     *
     * @param reductions Add the Trikona- and Ekadhipatya-Sodhana grids. Default false.
     */
    public record AshtakavargaOptions(boolean reductions) {
        /** {@return the defaults} */
        public static AshtakavargaOptions defaults() {
            return new AshtakavargaOptions(false);
        }

        /**
         * {@return a copy with another value of {@link #reductions}}
         *
         * @param value the new value
         */
        public AshtakavargaOptions withReductions(boolean value) {
            return new AshtakavargaOptions(value);
        }
    }

    /**
     * Start from {@link #defaults()}.
     *
     * @param includeTrikonargala Add the 5/9 trine variant. Default false.
     */
    public record ArgalaOptions(boolean includeTrikonargala) {
        /** {@return the defaults} */
        public static ArgalaOptions defaults() {
            return new ArgalaOptions(false);
        }

        /**
         * {@return a copy with another value of {@link #includeTrikonargala}}
         *
         * @param value the new value
         */
        public ArgalaOptions withIncludeTrikonargala(boolean value) {
            return new ArgalaOptions(value);
        }
    }

    /**
     * Start from {@link #defaults()}, which evaluates the whole catalog, without Vargottama.
     *
     * @param types Leave empty to evaluate the whole catalog
     * @param navamsa D9 chart for the Vargottama rule; without it, null, Vargottama is silently skipped
     * @param nodeAspects Defaults to BPHS-literal {@code SEVEN_ONLY}
     */
    public record ComputeYogasOptions(Set<YogaType> types, DivisionalChart navamsa, NodeAspects nodeAspects) {
        /** Checks what is given. */
        public ComputeYogasOptions {
            types = Set.copyOf(types);
        }

        /** {@return the defaults} */
        public static ComputeYogasOptions defaults() {
            return new ComputeYogasOptions(Set.of(), null, NodeAspects.SEVEN_ONLY);
        }

        /**
         * {@return a copy with another value of {@link #types}}
         *
         * @param value the new value
         */
        public ComputeYogasOptions withTypes(Set<YogaType> value) {
            return new ComputeYogasOptions(value, navamsa, nodeAspects);
        }

        /**
         * {@return a copy with another value of {@link #navamsa}}
         *
         * @param value the new value
         */
        public ComputeYogasOptions withNavamsa(DivisionalChart value) {
            return new ComputeYogasOptions(types, value, nodeAspects);
        }

        /**
         * {@return a copy with another value of {@link #nodeAspects}}
         *
         * @param value the new value
         */
        public ComputeYogasOptions withNodeAspects(NodeAspects value) {
            return new ComputeYogasOptions(types, navamsa, value);
        }
    }

    /** Tajik Sahams, as in Neelakantha's Tajika Neelakanthi (1587). */
    public enum SahamName implements StringEnum {
        /** {@code "Punya"} in results. */
        PUNYA("Punya"),
        /** {@code "Vidya"} in results. */
        VIDYA("Vidya"),
        /** {@code "Yasas"} in results. */
        YASAS("Yasas"),
        /** {@code "Mitra"} in results. */
        MITRA("Mitra"),
        /** {@code "Karma"} in results. */
        KARMA("Karma"),
        /** {@code "Vivaha"} in results. */
        VIVAHA("Vivaha"),
        /** {@code "Putra"} in results. */
        PUTRA("Putra"),
        /** {@code "Roga"} in results. */
        ROGA("Roga"),
        /** {@code "Marana"} in results. */
        MARANA("Marana"),
        /** {@code "Rajya"} in results. */
        RAJYA("Rajya"),
        /** {@code "Raja"} in results. */
        RAJA("Raja"),
        /** {@code "Bandhu"} in results. */
        BANDHU("Bandhu"),
        /** {@code "Dharma"} in results. */
        DHARMA("Dharma"),
        /** {@code "Gnati"} in results. */
        GNATI("Gnati"),
        /** {@code "Apamrityu"} in results. */
        APAMRITYU("Apamrityu"),
        /** {@code "Bhratri"} in results. */
        BHRATRI("Bhratri"),
        /** {@code "Matri"} in results. */
        MATRI("Matri"),
        /** {@code "Pitri"} in results. */
        PITRI("Pitri"),
        /** {@code "Sama"} in results. */
        SAMA("Sama"),
        /** {@code "Bandhana"} in results. */
        BANDHANA("Bandhana"),
        /** {@code "Karyasiddhi"} in results. */
        KARYASIDDHI("Karyasiddhi"),
        /** {@code "Vyapara"} in results. */
        VYAPARA("Vyapara"),
        /** {@code "Sastra"} in results. */
        SASTRA("Sastra"),
        /** {@code "Asha"} in results. */
        ASHA("Asha"),
        /** {@code "Labha"} in results. */
        LABHA("Labha"),
        /** {@code "Susha"} in results. */
        SUSHA("Susha"),
        /** {@code "Tapas"} in results. */
        TAPAS("Tapas");

        private final String value;

        SahamName(String value) {
            this.value = value;
        }

        @Override
        public String value() {
            return value;
        }
    }

    /**
     * Places one saham in a {@code VarshaphalaChart}.
     *
     * @param longitude the saham's sidereal longitude in degrees, 0 to 360
     * @param rashi 0..11.
     * @param rashiName rashi's name in the chart's language
     * @param house 1..12, whole-sign from the varsha lagna.
     */
    public record SahamPosition(
        double longitude,
        int rashi,
        String rashiName,
        int house) {
    }

    /**
     * Muntha: anchored at the natal lagna's rashi, advanced one rashi per year of age.
     *
     * @param rashi 0..11.
     * @param lord the lord of the muntha's rashi
     * @param house 1..12, whole-sign from the varsha lagna.
     */
    public record MunthaInfo(
        int rashi,
        GrahaName lord,
        int house) {
    }

    /**
     * Varshaphala (Tajik annual) chart, cast at the solar-return instant.
     *
     * @param solarReturnInstant when the sidereal Sun returns to its natal longitude
     * @param varshaLagna the lagna at {@code solarReturnInstant} for the given location
     * @param muntha the Muntha for the year; see {@code MunthaInfo}
     * @param yearLord Varsha Pati: strongest of the four classical candidates by Shadbala.
     * @param sahams the 27 sahams computed from this chart
     * @param isDayBirth true when the Sun is above the horizon at {@code solarReturnInstant} at the location. A night
     *     return picks the night Triraashi Pati and swaps X and Y in the sahams flagged for it.
     * @param planets the D1 placements at the return, all nine
     * @param bhava the house chart at {@code solarReturnInstant} in the requested house system
     */
    public record VarshaphalaChart(
        Instant solarReturnInstant,
        LagnaInfo varshaLagna,
        MunthaInfo muntha,
        GrahaName yearLord,
        Map<SahamName, SahamPosition> sahams,
        boolean isDayBirth,
        List<PlanetPlacement> planets,
        BhavaChart bhava) {
    }

    /**
     * Tithi-Pravesha (annual soli-lunar return) chart, cast at the PVR Narasimha Rao redefinition moment: the Sun-Moon
     * separation back at its natal value, at the match near the solar return that has the sidereal Sun in its natal
     * sign. When two matches qualify the one nearer the solar return is taken; when neither does (the Sun can stay in
     * a sign for less than the ~29.5 days between matches, e.g. Vrischika, Dhanu, Makara), the nearer one is taken and
     * the Sun is in an adjacent sign.
     *
     * @param praveshInstant the instant of the return
     * @param natalTithi 0..29: Shukla 1..15 → 0..14, Krishna 1..15 → 15..29.
     * @param praveshTithi Equals {@code natalTithi} except when the natal separation lies within about 1e-4° (under a
     *     second of time) of a tithi boundary, the tolerance the match is found to.
     * @param varshaLagna the lagna at {@code praveshInstant} for the given location
     * @param planets the D1 placements at the return, all nine
     * @param bhava the house chart at {@code praveshInstant} in the requested house system
     */
    public record TithiPraveshaChart(
        Instant praveshInstant,
        int natalTithi,
        int praveshTithi,
        LagnaInfo varshaLagna,
        List<PlanetPlacement> planets,
        BhavaChart bhava) {
    }

    /**
     * Sign lord, star (nakshatra) lord and KP sub-lord of one longitude.
     *
     * @param longitude Sidereal longitude in degrees, [0, 360).
     * @param rashi Rashi index 0..11.
     * @param nakshatra Nakshatra index 0..26.
     * @param signLord the visible graha ruling {@code rashi}
     * @param starLord the Vimshottari lord of Nakshatra
     * @param subLord rules the part of the nakshatra that holds the longitude: nine parts sized by the Vimshottari
     *     years, starting from {@code starLord} and following the Vimshottari order
     */
    public record KpSubLordInfo(
        double longitude,
        int rashi,
        int nakshatra,
        GrahaName signLord,
        DashaLord starLord,
        DashaLord subLord) {
    }

    /**
     * What {@code Session.kpCuspalSubLords} returns.
     *
     * @param cusps 12 cusps in order: index 0 = cusp 1 = ascendant.
     */
    public record KpCuspalSubLords(
        List<KpSubLordInfo> cusps) {
    }

    /**
     * Houses each planet signifies: the union of the houses occupied and owned by the planet and by its star-lord.
     *
     * @param byPlanet each graha's signified houses
     * @param byHouse By house, 1..12.
     */
    public record KpSignificators(
        Map<GrahaName, List<Integer>> byPlanet,
        Map<Integer, List<GrahaName>> byHouse) {
    }
}

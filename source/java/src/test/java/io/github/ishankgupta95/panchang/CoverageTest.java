package io.github.ishankgupta95.panchang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.testing.TestData;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every name the npm package exports has a public one here or a written reason, and every public name here that
 * TypeScript lacks has one too.
 */
class CoverageTest {
    /** The functions and constants, by their TypeScript names. */
    private static final Map<String, String> VALUES = table("""
        getDailyPanchang Session.dailyPanchang
        getInstantPanchang Session.instantPanchang
        TRADITIONAL_REFERENCE Panchang.TRADITIONAL_REFERENCE
        MODERN_REFERENCE Panchang.MODERN_REFERENCE
        IST_TIMEZONE Panchang.IST_TIMEZONE
        IST_OFFSET_MINUTES Panchang.IST_OFFSET_MINUTES
        referenceLocation Panchang.referenceLocation
        resolveLocation Panchang.resolveLocation
        computePlanetaryPositions Session.planetaryPositions
        GRAHA_ABBR Panchang.GRAHA_ABBR
        computeVimshottariDasha Panchang.vimshottariDasha
        computeVimshottariDashaFromBirth Session.vimshottariDashaFromBirth
        computeAshtottariDasha Panchang.ashtottariDasha
        computeYoginiDasha Panchang.yoginiDasha
        computeCharaDasha Session.charaDasha
        computeNarayanDasha Session.narayanDasha
        ASHTOTTARI_ORDER Panchang.ASHTOTTARI_ORDER
        ASHTOTTARI_YEARS Panchang.ASHTOTTARI_YEARS
        YOGINI_ORDER Panchang.YOGINI_ORDER
        YOGINI_YEARS Panchang.YOGINI_YEARS
        YOGINI_PLANET Panchang.YOGINI_PLANET
        CHARA_RASHI_YEARS Panchang.CHARA_RASHI_YEARS
        VISHAMA_PADA_RASHIS Panchang.VISHAMA_PADA_RASHIS
        SAMA_PADA_RASHIS Panchang.SAMA_PADA_RASHIS
        computeChandraBalam Panchang.chandraBalam
        computeTarabala Panchang.tarabala
        computeLagna Session.lagna
        computeBhava Session.bhava
        computeRashiChart Session.rashiChart
        computeNavamsa Session.navamsa
        computeDivisionalChart Session.divisionalChart
        computeAshtakoot Panchang.ashtakoot
        computeMangalDosha Panchang.mangalDosha
        computeMangalCompatibility Panchang.mangalCompatibility
        computeKaalSarp Panchang.kaalSarp
        computePitruDosha Panchang.pitruDosha
        computeSadeSati Session.sadeSati
        computeDignity Panchang.dignity
        computeVimshottariPratyantar Panchang.vimshottariPratyantar
        computeVimshottariPratyantarIn Panchang.vimshottariPratyantarIn
        computeAspects Panchang.aspects
        computeShadbala Session.shadbala
        computeBhavaBala Session.bhavaBala
        computeAshtakavarga Panchang.ashtakavarga
        computeYogas Panchang.yogas
        computeJaiminiKarakas Panchang.jaiminiKarakas
        computeVarshaphala Session.varshaphala
        ALL_SAHAM_NAMES Panchang.ALL_SAHAM_NAMES
        computeTithiPravesha Session.tithiPravesha
        computeArudhas Panchang.arudhas
        computeHoraLagna Session.horaLagna
        computeGhatiLagna Session.ghatiLagna
        computeBhavaLagna Session.bhavaLagna
        computeSripatiLagna Session.sripatiLagna
        computeUpagrahas Session.upagrahas
        computeArgala Panchang.argala
        computePathuPorutham Panchang.pathuPorutham
        computeKpSubLord Panchang.kpSubLord
        computeKpCuspalSubLords Session.kpCuspalSubLords
        computeKpSignificators Panchang.kpSignificators
        computePrashnaChart Session.prashnaChart
        getSunrise Session.sunrise
        getSunset Session.sunset
        getMoonrise Session.moonrise
        getMoonset Session.moonset
        getSiderealSunLongitude Session.siderealSunLongitude
        getSiderealMoonLongitude Session.siderealMoonLongitude
        getAyanamsa Panchang.ayanamsa
        formatInZone Panchang.formatInZone
        computeRahuKalam Panchang.rahuKalam
        computeGulikaKalam Panchang.gulikaKalam
        computeYamaganda Panchang.yamaganda
        computeVarjyam Panchang.varjyam
        computeVarjyamWindows Panchang.varjyamWindows
        computeGandaMula Panchang.gandaMula
        computeAnandadiYoga Panchang.anandadiYoga
        computePanchakaRahita Panchang.panchakaRahita
        computeDoGhati Panchang.doGhati
        computeAbhijitMuhurta Panchang.abhijitMuhurta
        computeBrahmaMuhurta Panchang.brahmaMuhurta
        computeVijayaMuhurta Panchang.vijayaMuhurta
        computeGodhuliMuhurta Panchang.godhuliMuhurta
        computeNishitaMuhurta Panchang.nishitaMuhurta
        computeAmritKalaWindows Panchang.amritKalaWindows
        computeMadhyahna Panchang.madhyahna
        computePratahSandhya Panchang.pratahSandhya
        computeSayahnaSandhya Panchang.sayahnaSandhya
        computeGowriPanchangam Panchang.gowriPanchangam
        getUpcomingSolarEclipse Session.upcomingSolarEclipse
        getUpcomingLunarEclipse Session.upcomingLunarEclipse
        getEclipseDuringDay Session.eclipseDuringDay
        isEclipseVisibleAnyPhase Session.isEclipseVisibleAnyPhase
        computeMoonPhasesInRange Session.moonPhasesInRange
        computeMoonPhasesForYear Session.moonPhasesForYear
        scoreMuhurta Session.scoreMuhurta
        computeAuspiciousDatesInRange Session.auspiciousDatesInRange
        computeAuspiciousDatesForYear Session.auspiciousDatesForYear
        computePanchaka Panchang.panchaka
        classifyPanchaka Panchang.classifyPanchaka
        isPanchakaDosha Panchang.isPanchakaDosha
        findPanchakaOnset Panchang.findPanchakaOnset
        computeVaraTithiYogas Panchang.varaTithiYogas
        buildMuhurtaTable Session.buildMuhurtaTable
        vivahRule Panchang.stockMuhurtaRule
        grihaPraveshRule Panchang.stockMuhurtaRule
        namakaranaRule Panchang.stockMuhurtaRule
        vidyarambhRule Panchang.stockMuhurtaRule
        vahanKharidiRule Panchang.stockMuhurtaRule
        annaprashanRule Panchang.stockMuhurtaRule
        mundanRule Panchang.stockMuhurtaRule
        upanayanamRule Panchang.stockMuhurtaRule
        karnavedhaRule Panchang.stockMuhurtaRule
        aksharabhyasamRule Panchang.stockMuhurtaRule
        seemanthamRule Panchang.stockMuhurtaRule
        shopOpeningRule Panchang.stockMuhurtaRule
        travelStartRule Panchang.stockMuhurtaRule
        STOCK_MUHURTA_RULES Panchang.stockMuhurtaRules
        convertGregorianToHindu Session.convertGregorianToHindu
        convertHinduToGregorian Session.convertHinduToGregorian
        getKaliYugaYear Session.kaliYugaYear
        getHinduNewYear Session.hinduNewYear
        computeSamvat Session.samvat
        computeEkadashiDatesForYear Session.ekadashiDatesForYear
        computeSankrantisForYear Session.sankrantisForYear
        computeFestivalsInRange Session.festivalsInRange
        computeFestivalsForYear Session.festivalsForYear
        computeEclipsesInRange Session.eclipsesInRange
        computeEclipsesForYear Session.eclipsesForYear
        getUpcomingEclipses Session.upcomingEclipses
        buildFestivalsTable Session.buildFestivalsTable
        buildEclipsesTable Session.buildEclipsesTable
        buildMoonPhasesTable Session.buildMoonPhasesTable
        readFestivalsYearRange Tables.readFestivalsYearRange
        readFestivalsForYear Tables.readFestivalsForYear
        readFestivalsForDate Tables.readFestivalsForDate
        readEclipsesYearRange Tables.readEclipsesYearRange
        readEclipsesForYear Tables.readEclipsesForYear
        readEclipsesForDate Tables.readEclipsesForDate
        readMoonPhasesYearRange Tables.readMoonPhasesYearRange
        readMoonPhasesForYear Tables.readMoonPhasesForYear
        readMoonPhasesForDate Tables.readMoonPhasesForDate
        readMuhurtaYearRange Tables.readMuhurtaYearRange
        readMuhurtaOccasion Tables.readMuhurtaOccasion
        readMuhurtaForYear Tables.readMuhurtaForYear
        readMuhurtaForDate Tables.readMuhurtaForDate
        readBestMuhurtaDays Tables.readBestMuhurtaDays
        """);

    /** The types. */
    private static final Map<String, String> TYPES = table("""
        PanchangError PanchangException
        PanchangReference References.PanchangReference
        ReferenceMode References.ReferenceMode
        ResolvedLocation References.ResolvedLocation
        YoginiName Jyotish.YoginiName
        YoginiMahaDasha Jyotish.YoginiMahaDasha
        YoginiAntarDasha Jyotish.YoginiAntarDasha
        YoginiDashaResult Jyotish.YoginiDashaResult
        CharaMahaDasha Jyotish.CharaMahaDasha
        CharaDashaResult Jyotish.CharaDashaResult
        NarayanMahaDasha Jyotish.NarayanMahaDasha
        NarayanDashaResult Jyotish.NarayanDashaResult
        NatalMoon Jyotish.NatalMoon
        KootName Jyotish.KootName
        KootScore Jyotish.KootScore
        AshtakootResult Jyotish.AshtakootResult
        AshtakootOptions Jyotish.AshtakootOptions
        Dignity Jyotish.Dignity
        AspectsOptions Jyotish.AspectsOptions
        ComputeYogasOptions Jyotish.ComputeYogasOptions
        VarshaphalaChart Jyotish.VarshaphalaChart
        MunthaInfo Jyotish.MunthaInfo
        SahamPosition Jyotish.SahamPosition
        SahamName Jyotish.SahamName
        TithiPraveshaChart Jyotish.TithiPraveshaChart
        PoruthamName Jyotish.PoruthamName
        PoruthamScore Jyotish.PoruthamScore
        PathuPoruthamResult Jyotish.PathuPoruthamResult
        KpSubLordInfo Jyotish.KpSubLordInfo
        KpCuspalSubLords Jyotish.KpCuspalSubLords
        KpSignificators Jyotish.KpSignificators
        MoonPhaseName Elements.MoonPhaseName
        MoonPhaseEvent Elements.MoonPhaseEvent
        MuhurtaRule Muhurta.MuhurtaRule
        MuhurtaWindowRule Muhurta.MuhurtaWindowRule
        MuhurtaScore Muhurta.MuhurtaScore
        MuhurtaDay Muhurta.MuhurtaDay
        MuhurtaScoreOptions Muhurta.MuhurtaScoreOptions
        MuhurtaFactor MuhurtaTables.MuhurtaFactor
        VaraTithiYoga Muhurta.VaraTithiYoga
        VaraTithiYogaType Muhurta.VaraTithiYogaType
        BuildMuhurtaTableOptions Muhurta.BuildMuhurtaTableOptions
        MuhurtaFile MuhurtaTables.MuhurtaFile
        MuhurtaTableMeta MuhurtaTables.MuhurtaTableMeta
        MuhurtaTableDay MuhurtaTables.MuhurtaTableDay
        MuhurtaTableLanguage Options.Language
        PackedMuhurtaTableDay MuhurtaTables.PackedMuhurtaTableDay
        HinduCalendarCoords Calendar.HinduCalendarCoords
        ConvertOptions Calendar.ConvertOptions
        YearlyListingOptions Calendar.YearlyListingOptions
        FestivalDay Calendar.FestivalDay
        SankrantiEvent Calendar.SankrantiEvent
        BuildFestivalsTableOptions Calendar.BuildFestivalsTableOptions
        FestivalsFile FestivalTables.FestivalsFile
        FestivalsTableLanguage Options.Language
        FestivalsTableType Elements.FestivalType
        FestivalTableMeta FestivalTables.FestivalTableMeta
        FestivalTableDay FestivalTables.FestivalTableDay
        FestivalTableEntry FestivalTables.FestivalTableEntry
        FestivalDictEntry FestivalTables.FestivalDictEntry
        PackedFestivalTableDay FestivalTables.PackedFestivalTableDay
        AnyFestivalsFile FestivalTables.AnyFestivalsFile
        FestivalsFileV1 FestivalTables.FestivalsFileV1
        FestivalTableEntryRaw FestivalTables.FestivalTableEntryRaw
        RawFestivalTableDay FestivalTables.RawFestivalTableDay
        BuildEclipsesTableOptions Calendar.BuildEclipsesTableOptions
        EclipsesFile EclipseTables.EclipsesFile
        EclipsesTableLanguage Options.Language
        EclipseTableKind Elements.EclipseKind
        EclipseTableSubtype Elements.EclipseSubtype
        EclipseTableMeta EclipseTables.EclipseTableMeta
        EclipseTableDay EclipseTables.EclipseTableDay
        EclipseTableEntry EclipseTables.EclipseTableEntry
        EclipseTableEntryRaw EclipseTables.EclipseTableEntryRaw
        RawEclipseTableDay EclipseTables.RawEclipseTableDay
        EclipseSutak EclipseTables.EclipseSutak
        BuildMoonPhasesTableOptions Calendar.BuildMoonPhasesTableOptions
        MoonPhasesFile MoonPhaseTables.MoonPhasesFile
        MoonPhasesTableLanguage Options.Language
        MoonPhaseTableName Elements.MoonPhaseName
        MoonPhaseTableMeta MoonPhaseTables.MoonPhaseTableMeta
        MoonPhaseTableDay MoonPhaseTables.MoonPhaseTableDay
        MoonPhaseTableEntry MoonPhaseTables.MoonPhaseTableEntry
        MoonPhaseDictEntry MoonPhaseTables.MoonPhaseDictEntry
        PackedMoonPhaseEvent MoonPhaseTables.PackedMoonPhaseEvent
        PackedMoonPhaseTableDay MoonPhaseTables.PackedMoonPhaseTableDay
        AnyMoonPhasesFile MoonPhaseTables.AnyMoonPhasesFile
        MoonPhasesFileV1 MoonPhaseTables.MoonPhasesFileV1
        MoonPhaseTableEntryRaw MoonPhaseTables.MoonPhaseTableEntryRaw
        RawMoonPhaseTableDay MoonPhaseTables.RawMoonPhaseTableDay
        GeoLocation GeoLocation
        PanchangOptions Options.PanchangOptions
        InstantPanchangOptions Options.InstantPanchangOptions
        BirthChartOptions Options.BirthChartOptions
        AyanamsaType Options.AyanamsaType
        Language Options.Language
        MasaSystem Options.MasaSystem
        FestivalRegion Options.FestivalRegion
        HouseSystem Options.HouseSystem
        PanchangSection Options.PanchangSection
        DailyPanchangResult Results.DailyPanchangResult
        InstantPanchangResult Results.InstantPanchangResult
        ResolvedTimezone Results.ResolvedTimezone
        SunPosition Results.SunPosition
        MoonPosition Results.MoonPosition
        DailySun Results.DailySun
        DailyMoon Results.DailyMoon
        DailyAngas Results.DailyAngas
        InstantAngas Results.InstantAngas
        CalendarLabels Results.CalendarLabels
        DailyCalendarLabels Results.DailyCalendarLabels
        MuhurtaWindows Results.MuhurtaWindows
        InauspiciousWindows Results.InauspiciousWindows
        InstantInauspicious Results.InstantInauspicious
        DayPeriods Results.DayPeriods
        TithiInfo Elements.TithiInfo
        NakshatraInfo Elements.NakshatraInfo
        YogaInfo Elements.YogaInfo
        KaranaInfo Elements.KaranaInfo
        VaraInfo Elements.VaraInfo
        MasaInfo Results.MasaInfo
        DailyTithiInfo Elements.DailyTithiInfo
        DailyNakshatraInfo Elements.DailyNakshatraInfo
        DailyYogaInfo Elements.DailyYogaInfo
        DailyKaranaInfo Elements.DailyKaranaInfo
        ChandraMasaInfo Elements.ChandraMasaInfo
        SamvatInfo Elements.SamvatInfo
        RashiInfo Elements.RashiInfo
        NakshatraIndexInfo Elements.NakshatraIndexInfo
        ChoghadiyaSlot Elements.ChoghadiyaSlot
        ChoghadiyaInfo Elements.ChoghadiyaInfo
        ChoghadiyaQuality Elements.ChoghadiyaQuality
        DoGhatiSlot Elements.DoGhatiSlot
        DoGhatiInfo Elements.DoGhatiInfo
        HoraSlot Elements.HoraSlot
        HoraInfo Elements.HoraInfo
        GowriSlot Elements.GowriSlot
        GowriInfo Elements.GowriInfo
        SpecialYogaInfo Elements.SpecialYogaInfo
        FestivalInfo Elements.FestivalInfo
        BhadraInfo Elements.BhadraInfo
        BhadraVasaSegment Elements.BhadraVasaSegment
        EclipseInfo Elements.EclipseInfo
        EclipseSubtype Elements.EclipseSubtype
        GandaMulaInfo Elements.GandaMulaInfo
        PanchakaInfo Elements.PanchakaInfo
        PanchakaType Elements.PanchakaType
        AnandadiYogaInfo Elements.AnandadiYogaInfo
        TimePeriod Elements.TimePeriod
        UtcWindow Elements.UtcWindow
        DurMuhurtaPeriod Elements.DurMuhurtaPeriod
        PanchangErrorCode PanchangException.PanchangErrorCode
        GrahaName Jyotish.GrahaName
        GrahaPosition Jyotish.GrahaPosition
        PlanetaryPositions Jyotish.PlanetaryPositions
        DashaLord Jyotish.DashaLord
        AntarDasha Jyotish.AntarDasha
        PratyantarDasha Jyotish.PratyantarDasha
        MahaDasha Jyotish.MahaDasha
        VimshottariDashaResult Jyotish.VimshottariDashaResult
        ChandraBalamInfo Jyotish.ChandraBalamInfo
        TarabalaInfo Jyotish.TarabalaInfo
        LagnaInfo Jyotish.LagnaInfo
        SripatiLagnaInfo Jyotish.SripatiLagnaInfo
        HouseInfo Jyotish.HouseInfo
        BhavaChart Jyotish.BhavaChart
        PlanetPlacement Jyotish.PlanetPlacement
        BirthChart Jyotish.BirthChart
        DivisionalChart Jyotish.DivisionalChart
        Divisional Jyotish.Divisional
        MangalDoshaInfo Jyotish.MangalDoshaInfo
        MangalDoshaSeverity Jyotish.MangalDoshaSeverity
        MangalCompatibility Jyotish.MangalCompatibility
        SadeSatiInfo Jyotish.SadeSatiInfo
        PlanetShadbala Jyotish.PlanetShadbala
        KaalSarpDoshaInfo Jyotish.KaalSarpDoshaInfo
        KaalSarpSubtype Jyotish.KaalSarpSubtype
        PitruDoshaInfo Jyotish.PitruDoshaInfo
        AshtakavargaResult Jyotish.AshtakavargaResult
        Yoga Jyotish.Yoga
        YogaName Jyotish.YogaName
        YogaType Jyotish.YogaType
        KarakaName Jyotish.KarakaName
        Karaka8Name Jyotish.Karaka8Name
        BhavaBalaPerHouse Jyotish.BhavaBalaPerHouse
        BhavaBalaResult Jyotish.BhavaBalaResult
        Arudha Jyotish.Arudha
        SpecialLagnaKind Jyotish.SpecialLagnaKind
        UpagrahaPosition Jyotish.UpagrahaPosition
        Upagrahas Jyotish.Upagrahas
        ArgalaPerBhava Jyotish.ArgalaPerBhava
        """);

    /** The TypeScript names that are not here, but for the deprecated ones, with the reason. */
    private static final Map<String, String> LEFT_OUT = table("""
        LegacyFestivalRegion the three region names that were deprecated in TypeScript
        SahamOperand a part of a Saham formula, which no public function takes or returns
        SahamFormula the same
        Unlocalized a type without its `name`, which Java cannot compute: the two that are needed are written out
        LocalizedString a map from Language to String
        AspectMap a map from GrahaName to houses
        ShadbalaResult a map from GrahaName to PlanetShadbala
        BhinnashtakaGrid a list of twelve numbers
        JaiminiKarakas a map from KarakaName to GrahaName
        Jaimini8Karakas a map from Karaka8Name to GrahaName
        """);

    /** The deprecated names, which were not ported, and the names that replaced them. */
    private static final Map<String, String> DEPRECATED = table("""
        getMoonPhasesInRange computeMoonPhasesInRange
        findAuspiciousDates computeAuspiciousDatesInRange
        getEkadashiDatesForYear computeEkadashiDatesForYear
        getSankrantisForYear computeSankrantisForYear
        getFestivalsInRange computeFestivalsInRange
        getEclipsesInRange computeEclipsesInRange
        getFestivalsYearRange readFestivalsYearRange
        getFestivalsForYear readFestivalsForYear
        getFestivalsForDate readFestivalsForDate
        getEclipsesYearRange readEclipsesYearRange
        getEclipsesForYear readEclipsesForYear
        getEclipsesForDate readEclipsesForDate
        getMoonPhasesYearRange readMoonPhasesYearRange
        getMoonPhasesForYear readMoonPhasesForYear
        getMoonPhasesForDate readMoonPhasesForDate
        """);

    /** A TypeScript function with overloads: the text that asks for the other result, and our method for it. */
    private static final Map<String, String> ARMS = table("""
        computeArgala includeTrikonargala Panchang.argala
        computeJaiminiKarakas '8-jaimini' Panchang.jaimini8Karakas
        computeNarayanDasha 'variable' Session.narayanDashaVariable
        computeSripatiLagna includeCusps Session.sripatiLagnaWithCusps
        """);

    /** The public names that TypeScript does not have, with the reason. */
    private static final Map<String, String> OWN = table("""
        Jyotish.ArgalaOptions an object TypeScript writes out where it is used
        Jyotish.ArgalaTrikona an object TypeScript writes out where it is used
        Jyotish.AshtakavargaOptions an object TypeScript writes out where it is used
        Jyotish.AshtakavargaReduced an object TypeScript writes out where it is used
        Elements.DailyEclipseInfo an object TypeScript writes out where it is used
        Elements.DayNightSegment an object TypeScript writes out where it is used
        Calendar.HinduDateCoords an object TypeScript writes out where it is used
        MuhurtaTables.MuhurtaAxis an object TypeScript writes out where it is used
        Elements.SyzygyLongitudes an object TypeScript writes out where it is used
        Calendar.TableYearRange an object TypeScript writes out where it is used
        Jyotish.YogaBhanga an object TypeScript writes out where it is used
        Elements.BhadraLocation a union that TypeScript writes out in the field that has it
        Muhurta.BhadraMode a union that TypeScript writes out in the field that has it
        Jyotish.ChandraBalamQuality a union that TypeScript writes out in the field that has it
        Elements.EclipseKind a union that TypeScript writes out in the field that has it
        Elements.FestivalType a union that TypeScript writes out in the field that has it
        Elements.GandaMulaSeverity a union that TypeScript writes out in the field that has it
        Elements.KaranaType a union that TypeScript writes out in the field that has it
        Jyotish.MangalReference a union that TypeScript writes out in the field that has it
        Jyotish.NarayanDirection a union that TypeScript writes out in the field that has it
        Jyotish.NodeAspects a union that TypeScript writes out in the field that has it
        Options.NodeType a union that TypeScript writes out in the field that has it
        Calendar.Paksha a union that TypeScript writes out in the field that has it
        Elements.SpecialYogaType a union that TypeScript writes out in the field that has it
        Jyotish.TarabalaQuality a union that TypeScript writes out in the field that has it
        Muhurta.VaraTithiYogaPolarity a union that TypeScript writes out in the field that has it
        Elements.UnlocalizedDoGhatiSlot an instance of `Unlocalized`
        Elements.UnlocalizedGowriSlot an instance of `Unlocalized`
        Elements.UnlocalizedInfo an instance of `Unlocalized`
        Timezone `number | string`
        Timezone.Name the string
        Timezone.Offset the number
        Elements.GandaMulaInfo.Active one form of a union that TypeScript writes out
        Elements.GandaMulaInfo.Inactive the other
        Elements.PanchakaInfo.Active one form of a union that TypeScript writes out
        Elements.PanchakaInfo.Inactive the other
        Calendar holds types that belong together
        EclipseTables holds types that belong together
        Elements holds types that belong together
        FestivalTables holds types that belong together
        Jyotish holds types that belong together
        MoonPhaseTables holds types that belong together
        Muhurta holds types that belong together
        MuhurtaTables holds types that belong together
        Options holds types that belong together
        References holds types that belong together
        Results holds types that belong together
        StringEnum what the enums for unions of strings have in common
        JsonName marks a component whose name in JSON is another
        OmittedWhenNull marks a component that is `undefined` rather than `null`
        Panchang holds the functions that need no session
        Tables holds the readers of the table files
        Session owns what TypeScript keeps in modules
        Session.stoppingWhen stops a long calculation, which TypeScript cannot do
        Panchang.toJson `JSON.stringify`, which the JDK lacks
        Panchang.toJsonPretty the same, with line breaks
        """);

    /** A name and what belongs to it on each line. */
    private static Map<String, String> table(String rows) {
        return rows.lines().map(row -> row.split(" ", 2))
            .collect(Collectors.toMap(row -> row[0], row -> row[1], (a, b) -> {
                throw new IllegalStateException("a name is there twice, with " + a + " and " + b);
            }, TreeMap::new));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Stream<MatchResult> find(String pattern, String text) {
        return Pattern.compile(pattern, Pattern.MULTILINE).matcher(text).results();
    }

    /** What a TypeScript file exports, values and types together. */
    private static Set<String> exports(Path file) {
        String text = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL).matcher(read(file)).replaceAll("")
            .replaceAll("//.*", "");
        Set<String> out = find("^export (?:type )?\\{([^}]*)\\}", text)
            .flatMap(list -> Arrays.stream(list.group(1).split(",")))
            .map(name -> name.replaceFirst(".* as ", "").strip())
            .filter(name -> !name.isEmpty()).collect(Collectors.toCollection(TreeSet::new));
        find("^export (?:function|const|class|interface|type) (\\w+)", text).forEach(name -> out.add(name.group(1)));
        assertEquals(find("^export ", text).count(),
            find("^export (?:(?:type )?\\{|(?:function|const|class|interface|type) \\w)", text).count(),
            () -> file + " exports something this does not understand");
        return out;
    }

    /** Of {@code index.ts} and the entry points for the tables. */
    private static Set<String> allExports() {
        Path typescript = TestData.repoRoot().resolve("source/ts");
        Set<String> out = exports(typescript.resolve("src/index.ts"));
        List<String> entryPoints = find("\"default\": \"./dist/(calendar|muhurta)/(\\w+)\\.js\"",
            read(typescript.resolve("package.json"))).map(file -> file.group(1) + "/" + file.group(2) + ".ts").toList();
        assertEquals(4, entryPoints.size());
        entryPoints.forEach(file -> out.addAll(exports(typescript.resolve("src").resolve(file))));
        assertTrue(out.size() > 330, "the parser is broken");
        return out;
    }

    /** The public classes, and the public methods and constants of the three that have the functions. */
    private static Set<String> publicNames() throws Exception {
        Set<String> out = new TreeSet<>();
        for (Class<?> holder : List.of(Session.class, Panchang.class, Tables.class)) {
            Stream.concat(Arrays.stream(holder.getDeclaredMethods()), Arrays.stream(holder.getDeclaredFields()))
                .filter(member -> Modifier.isPublic(member.getModifiers()))
                .forEach(member -> out.add(holder.getSimpleName() + "." + member.getName()));
        }
        Path classes = Path.of(Session.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        for (String folder : List.of("", "types")) {
            Path directory = classes.resolve(Session.class.getPackageName().replace('.', '/')).resolve(folder);
            try (Stream<Path> files = Files.list(directory)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                    String name = classes.relativize(file).toString().replaceAll("[/\\\\]", ".");
                    Class<?> type = Class.forName(name.substring(0, name.length() - ".class".length()));
                    if (isPublic(type)) {
                        out.add(type.getCanonicalName().substring(type.getPackageName().length() + 1));
                    }
                }
            }
        }
        return out;
    }

    private static boolean isPublic(Class<?> type) {
        return Modifier.isPublic(type.getModifiers())
            && (type.getDeclaringClass() == null || isPublic(type.getDeclaringClass()));
    }

    private static Set<String> without(Set<String> all, Set<String> known) {
        Set<String> out = new TreeSet<>(all);
        out.removeAll(known);
        return out;
    }

    @Test
    void everyTypescriptNameIsPortedOrHasAReason() {
        Set<String> known = new TreeSet<>();
        for (Map<String, String> table : List.of(VALUES, TYPES, LEFT_OUT, DEPRECATED)) {
            table.keySet().forEach(name -> assertTrue(known.add(name), () -> name + " is in two tables"));
        }
        Set<String> exported = allExports();
        assertEquals(Set.of(), without(exported, known), "exported by TypeScript, not here and without a reason");
        assertEquals(Set.of(), without(known, exported), "TypeScript no longer exports");
        assertEquals(Set.of(), without(new TreeSet<>(DEPRECATED.values()), VALUES.keySet()), "not ported");
    }

    @Test
    void everyPublicNameIsTypescriptsOrHasAReason() throws Exception {
        Set<String> known = new TreeSet<>(OWN.keySet());
        known.addAll(VALUES.values());
        known.addAll(TYPES.values());
        ARMS.values().forEach(arm -> known.add(arm.split(" ")[1]));
        Set<String> exists = publicNames();
        assertEquals(Set.of(), without(exists, known), "public, but no TypeScript name and without a reason");
        assertEquals(Set.of(), without(known, exists), "listed here, but not public");
    }

    @Test
    void everyFunctionWithOverloadsHasAMethodForTheOtherResult() throws IOException {
        Map<String, String> overloaded = new TreeMap<>();
        try (Stream<Path> files = Files.walk(TestData.repoRoot().resolve("source/ts/src"))) {
            files.filter(file -> file.toString().endsWith(".ts")).map(CoverageTest::read).forEach(text ->
                find("^export function (\\w+)", text).collect(
                    Collectors.groupingBy(name -> name.group(1), Collectors.counting())).forEach((name, count) -> {
                        if (count > 1) {
                            overloaded.put(name, text);
                        }
                    }));
        }
        assertEquals(ARMS.keySet(), overloaded.keySet());
        ARMS.forEach((name, arm) -> assertTrue(
            overloaded.get(name).contains(arm.split(" ")[0]), () -> name + " has no " + arm));
    }
}

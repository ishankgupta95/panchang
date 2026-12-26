package io.github.ishankgupta95.panchang.internal.json;

import io.github.ishankgupta95.panchang.internal.types.Unlocalized;
import io.github.ishankgupta95.panchang.types.Calendar;
import io.github.ishankgupta95.panchang.types.EclipseTables;
import io.github.ishankgupta95.panchang.types.Elements;
import io.github.ishankgupta95.panchang.types.FestivalTables;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables;
import io.github.ishankgupta95.panchang.types.Muhurta;
import io.github.ishankgupta95.panchang.types.MuhurtaTables;
import io.github.ishankgupta95.panchang.types.Options;
import io.github.ishankgupta95.panchang.types.References;
import io.github.ishankgupta95.panchang.types.Results;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.util.HashMap;
import java.util.Map;

/**
 * Writes the components of each record of a result, in their order. GENERATED FILE: do not edit. Written from the
 * records by {@code java generate/java/RecordWriters.java}.
 *
 * <p>Android has no {@link Class#getRecordComponents}, and R8 renames what a program looks up by name. Calls like
 * these it understands.
 */
final class RecordWriters {
    private static final Class<?>[] CLASSES = {
        Calendar.BuildEclipsesTableOptions.class,
        Calendar.BuildFestivalsTableOptions.class,
        Calendar.BuildMoonPhasesTableOptions.class,
        Calendar.ConvertOptions.class,
        Calendar.FestivalDay.class,
        Calendar.HinduCalendarCoords.class,
        Calendar.HinduDateCoords.class,
        Calendar.SankrantiEvent.class,
        Calendar.TableYearRange.class,
        Calendar.YearlyListingOptions.class,
        EclipseTables.EclipseSutak.class,
        EclipseTables.EclipseTableDay.class,
        EclipseTables.EclipseTableEntry.class,
        EclipseTables.EclipseTableEntryRaw.class,
        EclipseTables.EclipseTableMeta.class,
        EclipseTables.EclipsesFile.class,
        EclipseTables.RawEclipseTableDay.class,
        Elements.AnandadiYogaInfo.class,
        Elements.BhadraInfo.class,
        Elements.BhadraVasaSegment.class,
        Elements.ChandraMasaInfo.class,
        Elements.ChoghadiyaInfo.class,
        Elements.ChoghadiyaSlot.class,
        Elements.DailyEclipseInfo.class,
        Elements.DailyKaranaInfo.class,
        Elements.DailyNakshatraInfo.class,
        Elements.DailyTithiInfo.class,
        Elements.DailyYogaInfo.class,
        Elements.DoGhatiInfo.class,
        Elements.DoGhatiSlot.class,
        Elements.DurMuhurtaPeriod.class,
        Elements.EclipseInfo.class,
        Elements.FestivalInfo.class,
        Elements.GandaMulaInfo.Active.class,
        Elements.GandaMulaInfo.Inactive.class,
        Elements.GowriInfo.class,
        Elements.GowriSlot.class,
        Elements.HoraInfo.class,
        Elements.HoraSlot.class,
        Elements.KaranaInfo.class,
        Elements.MoonPhaseEvent.class,
        Elements.NakshatraIndexInfo.class,
        Elements.NakshatraInfo.class,
        Elements.PanchakaInfo.Active.class,
        Elements.PanchakaInfo.Inactive.class,
        Elements.RashiInfo.class,
        Elements.SamvatInfo.class,
        Elements.SpecialYogaInfo.class,
        Elements.SyzygyLongitudes.class,
        Elements.TimePeriod.class,
        Elements.TithiInfo.class,
        Elements.UnlocalizedDoGhatiSlot.class,
        Elements.UnlocalizedGowriSlot.class,
        Elements.UnlocalizedInfo.class,
        Elements.UtcWindow.class,
        Elements.VaraInfo.class,
        Elements.YogaInfo.class,
        FestivalTables.FestivalDictEntry.class,
        FestivalTables.FestivalTableDay.class,
        FestivalTables.FestivalTableEntry.class,
        FestivalTables.FestivalTableEntryRaw.class,
        FestivalTables.FestivalTableMeta.class,
        FestivalTables.FestivalsFile.class,
        FestivalTables.FestivalsFileV1.class,
        FestivalTables.PackedFestivalTableDay.class,
        FestivalTables.RawFestivalTableDay.class,
        GeoLocation.class,
        Jyotish.AntarDasha.class,
        Jyotish.ArgalaOptions.class,
        Jyotish.ArgalaPerBhava.class,
        Jyotish.ArgalaTrikona.class,
        Jyotish.Arudha.class,
        Jyotish.AshtakavargaOptions.class,
        Jyotish.AshtakavargaReduced.class,
        Jyotish.AshtakavargaResult.class,
        Jyotish.AshtakootOptions.class,
        Jyotish.AshtakootResult.class,
        Jyotish.AspectsOptions.class,
        Jyotish.BhavaBalaPerHouse.class,
        Jyotish.BhavaBalaResult.class,
        Jyotish.BhavaChart.class,
        Jyotish.BirthChart.class,
        Jyotish.ChandraBalamInfo.class,
        Jyotish.CharaDashaResult.class,
        Jyotish.CharaMahaDasha.class,
        Jyotish.ComputeYogasOptions.class,
        Jyotish.DivisionalChart.class,
        Jyotish.GrahaPosition.class,
        Jyotish.HouseInfo.class,
        Jyotish.KaalSarpDoshaInfo.class,
        Jyotish.KootScore.class,
        Jyotish.KpCuspalSubLords.class,
        Jyotish.KpSignificators.class,
        Jyotish.KpSubLordInfo.class,
        Jyotish.LagnaInfo.class,
        Jyotish.MahaDasha.class,
        Jyotish.MangalCompatibility.class,
        Jyotish.MangalDoshaInfo.class,
        Jyotish.MangalReference.class,
        Jyotish.MunthaInfo.class,
        Jyotish.NarayanDashaResult.class,
        Jyotish.NarayanMahaDasha.class,
        Jyotish.NatalMoon.class,
        Jyotish.PathuPoruthamResult.class,
        Jyotish.PitruDoshaInfo.class,
        Jyotish.PlanetPlacement.class,
        Jyotish.PlanetShadbala.class,
        Jyotish.PlanetaryPositions.class,
        Jyotish.PoruthamScore.class,
        Jyotish.PratyantarDasha.class,
        Jyotish.SadeSatiInfo.class,
        Jyotish.SahamPosition.class,
        Jyotish.SripatiLagnaInfo.class,
        Jyotish.TarabalaInfo.class,
        Jyotish.TithiPraveshaChart.class,
        Jyotish.UpagrahaPosition.class,
        Jyotish.Upagrahas.class,
        Jyotish.VarshaphalaChart.class,
        Jyotish.VimshottariDashaResult.class,
        Jyotish.Yoga.class,
        Jyotish.YogaBhanga.class,
        Jyotish.YoginiAntarDasha.class,
        Jyotish.YoginiDashaResult.class,
        Jyotish.YoginiMahaDasha.class,
        MoonPhaseTables.MoonPhaseDictEntry.class,
        MoonPhaseTables.MoonPhaseTableDay.class,
        MoonPhaseTables.MoonPhaseTableEntry.class,
        MoonPhaseTables.MoonPhaseTableEntryRaw.class,
        MoonPhaseTables.MoonPhaseTableMeta.class,
        MoonPhaseTables.MoonPhasesFile.class,
        MoonPhaseTables.MoonPhasesFileV1.class,
        MoonPhaseTables.PackedMoonPhaseEvent.class,
        MoonPhaseTables.PackedMoonPhaseTableDay.class,
        MoonPhaseTables.RawMoonPhaseTableDay.class,
        Muhurta.BuildMuhurtaTableOptions.class,
        Muhurta.MuhurtaDay.class,
        Muhurta.MuhurtaRule.class,
        Muhurta.MuhurtaScore.class,
        Muhurta.MuhurtaScoreOptions.class,
        Muhurta.MuhurtaWindowRule.class,
        Muhurta.VaraTithiYoga.class,
        MuhurtaTables.MuhurtaFactor.class,
        MuhurtaTables.MuhurtaFile.class,
        MuhurtaTables.MuhurtaTableDay.class,
        MuhurtaTables.MuhurtaTableMeta.class,
        MuhurtaTables.PackedMuhurtaTableDay.class,
        Options.BirthChartOptions.class,
        Options.InstantPanchangOptions.class,
        Options.PanchangOptions.class,
        References.ResolvedLocation.class,
        Results.CalendarLabels.class,
        Results.DailyAngas.class,
        Results.DailyCalendarLabels.class,
        Results.DailyMoon.class,
        Results.DailyPanchangResult.class,
        Results.DailySun.class,
        Results.DayPeriods.class,
        Results.InauspiciousWindows.class,
        Results.InstantAngas.class,
        Results.InstantInauspicious.class,
        Results.InstantPanchangResult.class,
        Results.MasaInfo.class,
        Results.MoonPosition.class,
        Results.MuhurtaWindows.class,
        Results.ResolvedTimezone.class,
        Results.SunPosition.class,
        Timezone.Name.class,
        Timezone.Offset.class,
        Unlocalized.UnlocalizedBhadraInfo.class,
        Unlocalized.UnlocalizedBhadraVasaSegment.class,
        Unlocalized.UnlocalizedChoghadiyaSlot.class,
        Unlocalized.UnlocalizedDurMuhurtaPeriod.class,
        Unlocalized.UnlocalizedHoraSlot.class,
    };

    private static final Map<Class<?>, Integer> INDEX = new HashMap<>();

    static {
        for (int i = 0; i < CLASSES.length; i++) {
            INDEX.put(CLASSES[i], i);
        }
    }

    private RecordWriters() {
    }

    /** False for a record that is not the library's. */
    static boolean write(JsonWriter out, Record value) {
        Integer index = INDEX.get(value.getClass());
        if (index == null) {
            return false;
        }
        switch (index) {
            case 0 -> calendarBuildEclipsesTableOptions(out, (Calendar.BuildEclipsesTableOptions) value);
            case 1 -> calendarBuildFestivalsTableOptions(out, (Calendar.BuildFestivalsTableOptions) value);
            case 2 -> calendarBuildMoonPhasesTableOptions(out, (Calendar.BuildMoonPhasesTableOptions) value);
            case 3 -> calendarConvertOptions(out, (Calendar.ConvertOptions) value);
            case 4 -> calendarFestivalDay(out, (Calendar.FestivalDay) value);
            case 5 -> calendarHinduCalendarCoords(out, (Calendar.HinduCalendarCoords) value);
            case 6 -> calendarHinduDateCoords(out, (Calendar.HinduDateCoords) value);
            case 7 -> calendarSankrantiEvent(out, (Calendar.SankrantiEvent) value);
            case 8 -> calendarTableYearRange(out, (Calendar.TableYearRange) value);
            case 9 -> calendarYearlyListingOptions(out, (Calendar.YearlyListingOptions) value);
            case 10 -> eclipseTablesEclipseSutak(out, (EclipseTables.EclipseSutak) value);
            case 11 -> eclipseTablesEclipseTableDay(out, (EclipseTables.EclipseTableDay) value);
            case 12 -> eclipseTablesEclipseTableEntry(out, (EclipseTables.EclipseTableEntry) value);
            case 13 -> eclipseTablesEclipseTableEntryRaw(out, (EclipseTables.EclipseTableEntryRaw) value);
            case 14 -> eclipseTablesEclipseTableMeta(out, (EclipseTables.EclipseTableMeta) value);
            case 15 -> eclipseTablesEclipsesFile(out, (EclipseTables.EclipsesFile) value);
            case 16 -> eclipseTablesRawEclipseTableDay(out, (EclipseTables.RawEclipseTableDay) value);
            case 17 -> elementsAnandadiYogaInfo(out, (Elements.AnandadiYogaInfo) value);
            case 18 -> elementsBhadraInfo(out, (Elements.BhadraInfo) value);
            case 19 -> elementsBhadraVasaSegment(out, (Elements.BhadraVasaSegment) value);
            case 20 -> elementsChandraMasaInfo(out, (Elements.ChandraMasaInfo) value);
            case 21 -> elementsChoghadiyaInfo(out, (Elements.ChoghadiyaInfo) value);
            case 22 -> elementsChoghadiyaSlot(out, (Elements.ChoghadiyaSlot) value);
            case 23 -> elementsDailyEclipseInfo(out, (Elements.DailyEclipseInfo) value);
            case 24 -> elementsDailyKaranaInfo(out, (Elements.DailyKaranaInfo) value);
            case 25 -> elementsDailyNakshatraInfo(out, (Elements.DailyNakshatraInfo) value);
            case 26 -> elementsDailyTithiInfo(out, (Elements.DailyTithiInfo) value);
            case 27 -> elementsDailyYogaInfo(out, (Elements.DailyYogaInfo) value);
            case 28 -> elementsDoGhatiInfo(out, (Elements.DoGhatiInfo) value);
            case 29 -> elementsDoGhatiSlot(out, (Elements.DoGhatiSlot) value);
            case 30 -> elementsDurMuhurtaPeriod(out, (Elements.DurMuhurtaPeriod) value);
            case 31 -> elementsEclipseInfo(out, (Elements.EclipseInfo) value);
            case 32 -> elementsFestivalInfo(out, (Elements.FestivalInfo) value);
            case 33 -> elementsGandaMulaInfoActive(out, (Elements.GandaMulaInfo.Active) value);
            case 34 -> elementsGandaMulaInfoInactive(out, (Elements.GandaMulaInfo.Inactive) value);
            case 35 -> elementsGowriInfo(out, (Elements.GowriInfo) value);
            case 36 -> elementsGowriSlot(out, (Elements.GowriSlot) value);
            case 37 -> elementsHoraInfo(out, (Elements.HoraInfo) value);
            case 38 -> elementsHoraSlot(out, (Elements.HoraSlot) value);
            case 39 -> elementsKaranaInfo(out, (Elements.KaranaInfo) value);
            case 40 -> elementsMoonPhaseEvent(out, (Elements.MoonPhaseEvent) value);
            case 41 -> elementsNakshatraIndexInfo(out, (Elements.NakshatraIndexInfo) value);
            case 42 -> elementsNakshatraInfo(out, (Elements.NakshatraInfo) value);
            case 43 -> elementsPanchakaInfoActive(out, (Elements.PanchakaInfo.Active) value);
            case 44 -> elementsPanchakaInfoInactive(out, (Elements.PanchakaInfo.Inactive) value);
            case 45 -> elementsRashiInfo(out, (Elements.RashiInfo) value);
            case 46 -> elementsSamvatInfo(out, (Elements.SamvatInfo) value);
            case 47 -> elementsSpecialYogaInfo(out, (Elements.SpecialYogaInfo) value);
            case 48 -> elementsSyzygyLongitudes(out, (Elements.SyzygyLongitudes) value);
            case 49 -> elementsTimePeriod(out, (Elements.TimePeriod) value);
            case 50 -> elementsTithiInfo(out, (Elements.TithiInfo) value);
            case 51 -> elementsUnlocalizedDoGhatiSlot(out, (Elements.UnlocalizedDoGhatiSlot) value);
            case 52 -> elementsUnlocalizedGowriSlot(out, (Elements.UnlocalizedGowriSlot) value);
            case 53 -> elementsUnlocalizedInfo(out, (Elements.UnlocalizedInfo<?>) value);
            case 54 -> elementsUtcWindow(out, (Elements.UtcWindow) value);
            case 55 -> elementsVaraInfo(out, (Elements.VaraInfo) value);
            case 56 -> elementsYogaInfo(out, (Elements.YogaInfo) value);
            case 57 -> festivalTablesFestivalDictEntry(out, (FestivalTables.FestivalDictEntry) value);
            case 58 -> festivalTablesFestivalTableDay(out, (FestivalTables.FestivalTableDay) value);
            case 59 -> festivalTablesFestivalTableEntry(out, (FestivalTables.FestivalTableEntry) value);
            case 60 -> festivalTablesFestivalTableEntryRaw(out, (FestivalTables.FestivalTableEntryRaw) value);
            case 61 -> festivalTablesFestivalTableMeta(out, (FestivalTables.FestivalTableMeta) value);
            case 62 -> festivalTablesFestivalsFile(out, (FestivalTables.FestivalsFile) value);
            case 63 -> festivalTablesFestivalsFileV1(out, (FestivalTables.FestivalsFileV1) value);
            case 64 -> festivalTablesPackedFestivalTableDay(out, (FestivalTables.PackedFestivalTableDay) value);
            case 65 -> festivalTablesRawFestivalTableDay(out, (FestivalTables.RawFestivalTableDay) value);
            case 66 -> geoLocation(out, (GeoLocation) value);
            case 67 -> jyotishAntarDasha(out, (Jyotish.AntarDasha) value);
            case 68 -> jyotishArgalaOptions(out, (Jyotish.ArgalaOptions) value);
            case 69 -> jyotishArgalaPerBhava(out, (Jyotish.ArgalaPerBhava) value);
            case 70 -> jyotishArgalaTrikona(out, (Jyotish.ArgalaTrikona) value);
            case 71 -> jyotishArudha(out, (Jyotish.Arudha) value);
            case 72 -> jyotishAshtakavargaOptions(out, (Jyotish.AshtakavargaOptions) value);
            case 73 -> jyotishAshtakavargaReduced(out, (Jyotish.AshtakavargaReduced) value);
            case 74 -> jyotishAshtakavargaResult(out, (Jyotish.AshtakavargaResult) value);
            case 75 -> jyotishAshtakootOptions(out, (Jyotish.AshtakootOptions) value);
            case 76 -> jyotishAshtakootResult(out, (Jyotish.AshtakootResult) value);
            case 77 -> jyotishAspectsOptions(out, (Jyotish.AspectsOptions) value);
            case 78 -> jyotishBhavaBalaPerHouse(out, (Jyotish.BhavaBalaPerHouse) value);
            case 79 -> jyotishBhavaBalaResult(out, (Jyotish.BhavaBalaResult) value);
            case 80 -> jyotishBhavaChart(out, (Jyotish.BhavaChart) value);
            case 81 -> jyotishBirthChart(out, (Jyotish.BirthChart) value);
            case 82 -> jyotishChandraBalamInfo(out, (Jyotish.ChandraBalamInfo) value);
            case 83 -> jyotishCharaDashaResult(out, (Jyotish.CharaDashaResult) value);
            case 84 -> jyotishCharaMahaDasha(out, (Jyotish.CharaMahaDasha) value);
            case 85 -> jyotishComputeYogasOptions(out, (Jyotish.ComputeYogasOptions) value);
            case 86 -> jyotishDivisionalChart(out, (Jyotish.DivisionalChart) value);
            case 87 -> jyotishGrahaPosition(out, (Jyotish.GrahaPosition) value);
            case 88 -> jyotishHouseInfo(out, (Jyotish.HouseInfo) value);
            case 89 -> jyotishKaalSarpDoshaInfo(out, (Jyotish.KaalSarpDoshaInfo) value);
            case 90 -> jyotishKootScore(out, (Jyotish.KootScore) value);
            case 91 -> jyotishKpCuspalSubLords(out, (Jyotish.KpCuspalSubLords) value);
            case 92 -> jyotishKpSignificators(out, (Jyotish.KpSignificators) value);
            case 93 -> jyotishKpSubLordInfo(out, (Jyotish.KpSubLordInfo) value);
            case 94 -> jyotishLagnaInfo(out, (Jyotish.LagnaInfo) value);
            case 95 -> jyotishMahaDasha(out, (Jyotish.MahaDasha) value);
            case 96 -> jyotishMangalCompatibility(out, (Jyotish.MangalCompatibility) value);
            case 97 -> jyotishMangalDoshaInfo(out, (Jyotish.MangalDoshaInfo) value);
            case 98 -> jyotishMangalReference(out, (Jyotish.MangalReference) value);
            case 99 -> jyotishMunthaInfo(out, (Jyotish.MunthaInfo) value);
            case 100 -> jyotishNarayanDashaResult(out, (Jyotish.NarayanDashaResult) value);
            case 101 -> jyotishNarayanMahaDasha(out, (Jyotish.NarayanMahaDasha) value);
            case 102 -> jyotishNatalMoon(out, (Jyotish.NatalMoon) value);
            case 103 -> jyotishPathuPoruthamResult(out, (Jyotish.PathuPoruthamResult) value);
            case 104 -> jyotishPitruDoshaInfo(out, (Jyotish.PitruDoshaInfo) value);
            case 105 -> jyotishPlanetPlacement(out, (Jyotish.PlanetPlacement) value);
            case 106 -> jyotishPlanetShadbala(out, (Jyotish.PlanetShadbala) value);
            case 107 -> jyotishPlanetaryPositions(out, (Jyotish.PlanetaryPositions) value);
            case 108 -> jyotishPoruthamScore(out, (Jyotish.PoruthamScore) value);
            case 109 -> jyotishPratyantarDasha(out, (Jyotish.PratyantarDasha) value);
            case 110 -> jyotishSadeSatiInfo(out, (Jyotish.SadeSatiInfo) value);
            case 111 -> jyotishSahamPosition(out, (Jyotish.SahamPosition) value);
            case 112 -> jyotishSripatiLagnaInfo(out, (Jyotish.SripatiLagnaInfo) value);
            case 113 -> jyotishTarabalaInfo(out, (Jyotish.TarabalaInfo) value);
            case 114 -> jyotishTithiPraveshaChart(out, (Jyotish.TithiPraveshaChart) value);
            case 115 -> jyotishUpagrahaPosition(out, (Jyotish.UpagrahaPosition) value);
            case 116 -> jyotishUpagrahas(out, (Jyotish.Upagrahas) value);
            case 117 -> jyotishVarshaphalaChart(out, (Jyotish.VarshaphalaChart) value);
            case 118 -> jyotishVimshottariDashaResult(out, (Jyotish.VimshottariDashaResult) value);
            case 119 -> jyotishYoga(out, (Jyotish.Yoga) value);
            case 120 -> jyotishYogaBhanga(out, (Jyotish.YogaBhanga) value);
            case 121 -> jyotishYoginiAntarDasha(out, (Jyotish.YoginiAntarDasha) value);
            case 122 -> jyotishYoginiDashaResult(out, (Jyotish.YoginiDashaResult) value);
            case 123 -> jyotishYoginiMahaDasha(out, (Jyotish.YoginiMahaDasha) value);
            case 124 -> moonPhaseTablesMoonPhaseDictEntry(out, (MoonPhaseTables.MoonPhaseDictEntry) value);
            case 125 -> moonPhaseTablesMoonPhaseTableDay(out, (MoonPhaseTables.MoonPhaseTableDay) value);
            case 126 -> moonPhaseTablesMoonPhaseTableEntry(out, (MoonPhaseTables.MoonPhaseTableEntry) value);
            case 127 -> moonPhaseTablesMoonPhaseTableEntryRaw(out, (MoonPhaseTables.MoonPhaseTableEntryRaw) value);
            case 128 -> moonPhaseTablesMoonPhaseTableMeta(out, (MoonPhaseTables.MoonPhaseTableMeta) value);
            case 129 -> moonPhaseTablesMoonPhasesFile(out, (MoonPhaseTables.MoonPhasesFile) value);
            case 130 -> moonPhaseTablesMoonPhasesFileV1(out, (MoonPhaseTables.MoonPhasesFileV1) value);
            case 131 -> moonPhaseTablesPackedMoonPhaseEvent(out, (MoonPhaseTables.PackedMoonPhaseEvent) value);
            case 132 -> moonPhaseTablesPackedMoonPhaseTableDay(out, (MoonPhaseTables.PackedMoonPhaseTableDay) value);
            case 133 -> moonPhaseTablesRawMoonPhaseTableDay(out, (MoonPhaseTables.RawMoonPhaseTableDay) value);
            case 134 -> muhurtaBuildMuhurtaTableOptions(out, (Muhurta.BuildMuhurtaTableOptions) value);
            case 135 -> muhurtaMuhurtaDay(out, (Muhurta.MuhurtaDay) value);
            case 136 -> muhurtaMuhurtaRule(out, (Muhurta.MuhurtaRule) value);
            case 137 -> muhurtaMuhurtaScore(out, (Muhurta.MuhurtaScore) value);
            case 138 -> muhurtaMuhurtaScoreOptions(out, (Muhurta.MuhurtaScoreOptions) value);
            case 139 -> muhurtaMuhurtaWindowRule(out, (Muhurta.MuhurtaWindowRule) value);
            case 140 -> muhurtaVaraTithiYoga(out, (Muhurta.VaraTithiYoga) value);
            case 141 -> muhurtaTablesMuhurtaFactor(out, (MuhurtaTables.MuhurtaFactor) value);
            case 142 -> muhurtaTablesMuhurtaFile(out, (MuhurtaTables.MuhurtaFile) value);
            case 143 -> muhurtaTablesMuhurtaTableDay(out, (MuhurtaTables.MuhurtaTableDay) value);
            case 144 -> muhurtaTablesMuhurtaTableMeta(out, (MuhurtaTables.MuhurtaTableMeta) value);
            case 145 -> muhurtaTablesPackedMuhurtaTableDay(out, (MuhurtaTables.PackedMuhurtaTableDay) value);
            case 146 -> optionsBirthChartOptions(out, (Options.BirthChartOptions) value);
            case 147 -> optionsInstantPanchangOptions(out, (Options.InstantPanchangOptions) value);
            case 148 -> optionsPanchangOptions(out, (Options.PanchangOptions) value);
            case 149 -> referencesResolvedLocation(out, (References.ResolvedLocation) value);
            case 150 -> resultsCalendarLabels(out, (Results.CalendarLabels) value);
            case 151 -> resultsDailyAngas(out, (Results.DailyAngas) value);
            case 152 -> resultsDailyCalendarLabels(out, (Results.DailyCalendarLabels) value);
            case 153 -> resultsDailyMoon(out, (Results.DailyMoon) value);
            case 154 -> resultsDailyPanchangResult(out, (Results.DailyPanchangResult) value);
            case 155 -> resultsDailySun(out, (Results.DailySun) value);
            case 156 -> resultsDayPeriods(out, (Results.DayPeriods) value);
            case 157 -> resultsInauspiciousWindows(out, (Results.InauspiciousWindows) value);
            case 158 -> resultsInstantAngas(out, (Results.InstantAngas) value);
            case 159 -> resultsInstantInauspicious(out, (Results.InstantInauspicious) value);
            case 160 -> resultsInstantPanchangResult(out, (Results.InstantPanchangResult) value);
            case 161 -> resultsMasaInfo(out, (Results.MasaInfo) value);
            case 162 -> resultsMoonPosition(out, (Results.MoonPosition) value);
            case 163 -> resultsMuhurtaWindows(out, (Results.MuhurtaWindows) value);
            case 164 -> resultsResolvedTimezone(out, (Results.ResolvedTimezone) value);
            case 165 -> resultsSunPosition(out, (Results.SunPosition) value);
            case 166 -> timezoneName(out, (Timezone.Name) value);
            case 167 -> timezoneOffset(out, (Timezone.Offset) value);
            case 168 -> unlocalizedUnlocalizedBhadraInfo(out, (Unlocalized.UnlocalizedBhadraInfo) value);
            case 169 -> unlocalizedUnlocalizedBhadraVasaSegment(out, (Unlocalized.UnlocalizedBhadraVasaSegment) value);
            case 170 -> unlocalizedUnlocalizedChoghadiyaSlot(out, (Unlocalized.UnlocalizedChoghadiyaSlot) value);
            case 171 -> unlocalizedUnlocalizedDurMuhurtaPeriod(out, (Unlocalized.UnlocalizedDurMuhurtaPeriod) value);
            case 172 -> unlocalizedUnlocalizedHoraSlot(out, (Unlocalized.UnlocalizedHoraSlot) value);
            default -> throw new IllegalStateException("no writer for " + value.getClass());
        }
        return true;
    }

    private static void calendarBuildEclipsesTableOptions(JsonWriter out, Calendar.BuildEclipsesTableOptions value) {
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("languages");
        JsonValues.write(out, value.languages());
        out.key("visibleOnly");
        out.bool(value.visibleOnly());
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
    }

    private static void calendarBuildFestivalsTableOptions(JsonWriter out, Calendar.BuildFestivalsTableOptions value) {
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("languages");
        JsonValues.write(out, value.languages());
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("region");
        JsonValues.write(out, value.region());
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
    }

    private static void calendarBuildMoonPhasesTableOptions(
        JsonWriter out, Calendar.BuildMoonPhasesTableOptions value) {
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("languages");
        JsonValues.write(out, value.languages());
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
    }

    private static void calendarConvertOptions(JsonWriter out, Calendar.ConvertOptions value) {
        out.key("timezone");
        JsonValues.write(out, value.timezone());
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("language");
        JsonValues.write(out, value.language());
    }

    private static void calendarFestivalDay(JsonWriter out, Calendar.FestivalDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("festival");
        JsonValues.write(out, value.festival());
    }

    private static void calendarHinduCalendarCoords(JsonWriter out, Calendar.HinduCalendarCoords value) {
        out.key("tithiName");
        JsonValues.write(out, value.tithiName());
        out.key("tithi");
        out.number(value.tithi());
        out.key("pakshaTithi");
        out.number(value.pakshaTithi());
        out.key("paksha");
        JsonValues.write(out, value.paksha());
        out.key("masaName");
        JsonValues.write(out, value.masaName());
        out.key("masaIndex");
        out.number(value.masaIndex());
        out.key("isAdhika");
        out.bool(value.isAdhika());
        out.key("vikramSamvat");
        out.number(value.vikramSamvat());
        out.key("shakaSamvat");
        out.number(value.shakaSamvat());
        out.key("varaName");
        JsonValues.write(out, value.varaName());
        out.key("varaIndex");
        out.number(value.varaIndex());
    }

    private static void calendarHinduDateCoords(JsonWriter out, Calendar.HinduDateCoords value) {
        out.key("vikramSamvat");
        out.number(value.vikramSamvat());
        out.key("masaIndex");
        out.number(value.masaIndex());
        out.key("paksha");
        JsonValues.write(out, value.paksha());
        out.key("pakshaTithi");
        out.number(value.pakshaTithi());
        out.key("adhikaOnly");
        out.bool(value.adhikaOnly());
    }

    private static void calendarSankrantiEvent(JsonWriter out, Calendar.SankrantiEvent value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("moment");
        JsonValues.write(out, value.moment());
        out.key("rashi");
        out.number(value.rashi());
        out.key("rashiName");
        JsonValues.write(out, value.rashiName());
    }

    private static void calendarTableYearRange(JsonWriter out, Calendar.TableYearRange value) {
        out.key("start");
        out.number(value.start());
        out.key("end");
        out.number(value.end());
    }

    private static void calendarYearlyListingOptions(JsonWriter out, Calendar.YearlyListingOptions value) {
        out.key("timezone");
        JsonValues.write(out, value.timezone());
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("language");
        JsonValues.write(out, value.language());
        out.key("region");
        JsonValues.write(out, value.region());
    }

    private static void eclipseTablesEclipseSutak(JsonWriter out, EclipseTables.EclipseSutak value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
    }

    private static void eclipseTablesEclipseTableDay(JsonWriter out, EclipseTables.EclipseTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("eclipses");
        JsonValues.write(out, value.eclipses());
    }

    private static void eclipseTablesEclipseTableEntry(JsonWriter out, EclipseTables.EclipseTableEntry value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("kind");
        JsonValues.write(out, value.kind());
        out.key("subtype");
        JsonValues.write(out, value.subtype());
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("peak");
        JsonValues.write(out, value.peak());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("obscuration");
        out.number(value.obscuration());
        out.key("magnitude");
        out.number(value.magnitude());
        out.key("visibleFromLocation");
        out.bool(value.visibleFromLocation());
        out.key("visibleAtPeak");
        out.bool(value.visibleAtPeak());
        if (value.sutak() != null) {
            out.key("sutak");
            JsonValues.write(out, value.sutak());
        }
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void eclipseTablesEclipseTableEntryRaw(JsonWriter out, EclipseTables.EclipseTableEntryRaw value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("kind");
        JsonValues.write(out, value.kind());
        out.key("subtype");
        JsonValues.write(out, value.subtype());
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("peak");
        JsonValues.write(out, value.peak());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("obscuration");
        out.number(value.obscuration());
        out.key("magnitude");
        out.number(value.magnitude());
        out.key("visibleFromLocation");
        out.bool(value.visibleFromLocation());
        out.key("visibleAtPeak");
        out.bool(value.visibleAtPeak());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
        if (value.sutak() != null) {
            out.key("sutak");
            JsonValues.write(out, value.sutak());
        }
    }

    private static void eclipseTablesEclipseTableMeta(JsonWriter out, EclipseTables.EclipseTableMeta value) {
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("latitude");
        out.number(value.latitude());
        out.key("longitude");
        out.number(value.longitude());
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("visibleOnly");
        out.bool(value.visibleOnly());
        out.key("languages");
        JsonValues.write(out, value.languages());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
    }

    private static void eclipseTablesEclipsesFile(JsonWriter out, EclipseTables.EclipsesFile value) {
        out.key("_meta");
        JsonValues.write(out, value.meta());
        out.key("years");
        JsonValues.write(out, value.years());
    }

    private static void eclipseTablesRawEclipseTableDay(JsonWriter out, EclipseTables.RawEclipseTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("eclipses");
        JsonValues.write(out, value.eclipses());
    }

    private static void elementsAnandadiYogaInfo(JsonWriter out, Elements.AnandadiYogaInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
    }

    private static void elementsBhadraInfo(JsonWriter out, Elements.BhadraInfo value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("locationName");
        JsonValues.write(out, value.locationName());
        out.key("vasa");
        JsonValues.write(out, value.vasa());
        out.key("isActive");
        out.bool(value.isActive());
    }

    private static void elementsBhadraVasaSegment(JsonWriter out, Elements.BhadraVasaSegment value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("locationName");
        JsonValues.write(out, value.locationName());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
    }

    private static void elementsChandraMasaInfo(JsonWriter out, Elements.ChandraMasaInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("isAdhika");
        out.bool(value.isAdhika());
        out.key("system");
        JsonValues.write(out, value.system());
        out.key("amantaIndex");
        out.number(value.amantaIndex());
        out.key("amantaName");
        JsonValues.write(out, value.amantaName());
        out.key("purnimantaIndex");
        out.number(value.purnimantaIndex());
        out.key("purnimantaName");
        JsonValues.write(out, value.purnimantaName());
    }

    private static void elementsChoghadiyaInfo(JsonWriter out, Elements.ChoghadiyaInfo value) {
        out.key("day");
        JsonValues.write(out, value.day());
        out.key("night");
        JsonValues.write(out, value.night());
    }

    private static void elementsChoghadiyaSlot(JsonWriter out, Elements.ChoghadiyaSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
        out.key("qualityName");
        JsonValues.write(out, value.qualityName());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
    }

    private static void elementsDailyEclipseInfo(JsonWriter out, Elements.DailyEclipseInfo value) {
        out.key("kind");
        JsonValues.write(out, value.kind());
        out.key("subtype");
        JsonValues.write(out, value.subtype());
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("peak");
        JsonValues.write(out, value.peak());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("peakLocal");
        JsonValues.write(out, value.peakLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
        out.key("visibleFromLocation");
        out.bool(value.visibleFromLocation());
        out.key("obscuration");
        out.number(value.obscuration());
        out.key("magnitude");
        out.number(value.magnitude());
        out.key("sutakStart");
        JsonValues.write(out, value.sutakStart());
        out.key("sutakEnd");
        JsonValues.write(out, value.sutakEnd());
        out.key("sutakStartLocal");
        JsonValues.write(out, value.sutakStartLocal());
        out.key("sutakEndLocal");
        JsonValues.write(out, value.sutakEndLocal());
        out.key("description");
        JsonValues.write(out, value.description());
    }

    private static void elementsDailyKaranaInfo(JsonWriter out, Elements.DailyKaranaInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("type");
        JsonValues.write(out, value.type());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
        out.key("startTime");
        JsonValues.write(out, value.startTime());
        out.key("isActiveAtSunrise");
        out.bool(value.isActiveAtSunrise());
        out.key("startTimeLocal");
        JsonValues.write(out, value.startTimeLocal());
        out.key("endTimeLocal");
        JsonValues.write(out, value.endTimeLocal());
    }

    private static void elementsDailyNakshatraInfo(JsonWriter out, Elements.DailyNakshatraInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("pada");
        out.number(value.pada());
        out.key("degreesInNakshatra");
        out.number(value.degreesInNakshatra());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
        out.key("startTime");
        JsonValues.write(out, value.startTime());
        out.key("isActiveAtSunrise");
        out.bool(value.isActiveAtSunrise());
        out.key("startTimeLocal");
        JsonValues.write(out, value.startTimeLocal());
        out.key("endTimeLocal");
        JsonValues.write(out, value.endTimeLocal());
    }

    private static void elementsDailyTithiInfo(JsonWriter out, Elements.DailyTithiInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("paksha");
        JsonValues.write(out, value.paksha());
        out.key("number");
        out.number(value.number());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
        out.key("startTime");
        JsonValues.write(out, value.startTime());
        out.key("isActiveAtSunrise");
        out.bool(value.isActiveAtSunrise());
        out.key("startTimeLocal");
        JsonValues.write(out, value.startTimeLocal());
        out.key("endTimeLocal");
        JsonValues.write(out, value.endTimeLocal());
    }

    private static void elementsDailyYogaInfo(JsonWriter out, Elements.DailyYogaInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
        out.key("startTime");
        JsonValues.write(out, value.startTime());
        out.key("isActiveAtSunrise");
        out.bool(value.isActiveAtSunrise());
        out.key("startTimeLocal");
        JsonValues.write(out, value.startTimeLocal());
        out.key("endTimeLocal");
        JsonValues.write(out, value.endTimeLocal());
    }

    private static void elementsDoGhatiInfo(JsonWriter out, Elements.DoGhatiInfo value) {
        out.key("day");
        JsonValues.write(out, value.day());
        out.key("night");
        JsonValues.write(out, value.night());
    }

    private static void elementsDoGhatiSlot(JsonWriter out, Elements.DoGhatiSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
        out.key("qualityName");
        JsonValues.write(out, value.qualityName());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
    }

    private static void elementsDurMuhurtaPeriod(JsonWriter out, Elements.DurMuhurtaPeriod value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
        out.key("segment");
        JsonValues.write(out, value.segment());
    }

    private static void elementsEclipseInfo(JsonWriter out, Elements.EclipseInfo value) {
        out.key("kind");
        JsonValues.write(out, value.kind());
        out.key("subtype");
        JsonValues.write(out, value.subtype());
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("peak");
        JsonValues.write(out, value.peak());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("visibleFromLocation");
        out.bool(value.visibleFromLocation());
        out.key("obscuration");
        out.number(value.obscuration());
        out.key("magnitude");
        out.number(value.magnitude());
        out.key("sutakStart");
        JsonValues.write(out, value.sutakStart());
        out.key("sutakEnd");
        JsonValues.write(out, value.sutakEnd());
        out.key("description");
        JsonValues.write(out, value.description());
    }

    private static void elementsFestivalInfo(JsonWriter out, Elements.FestivalInfo value) {
        out.key("key");
        JsonValues.write(out, value.key());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("type");
        JsonValues.write(out, value.type());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void elementsGandaMulaInfoActive(JsonWriter out, Elements.GandaMulaInfo.Active value) {
        out.key("nakshatraName");
        JsonValues.write(out, value.nakshatraName());
        out.key("severity");
        JsonValues.write(out, value.severity());
    }

    private static void elementsGandaMulaInfoInactive(JsonWriter out, Elements.GandaMulaInfo.Inactive value) {
    }

    private static void elementsGowriInfo(JsonWriter out, Elements.GowriInfo value) {
        out.key("day");
        JsonValues.write(out, value.day());
        out.key("night");
        JsonValues.write(out, value.night());
    }

    private static void elementsGowriSlot(JsonWriter out, Elements.GowriSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
        out.key("qualityName");
        JsonValues.write(out, value.qualityName());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
    }

    private static void elementsHoraInfo(JsonWriter out, Elements.HoraInfo value) {
        out.key("day");
        JsonValues.write(out, value.day());
        out.key("night");
        JsonValues.write(out, value.night());
    }

    private static void elementsHoraSlot(JsonWriter out, Elements.HoraSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("planetIndex");
        out.number(value.planetIndex());
        out.key("planet");
        JsonValues.write(out, value.planet());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
    }

    private static void elementsKaranaInfo(JsonWriter out, Elements.KaranaInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("type");
        JsonValues.write(out, value.type());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
    }

    private static void elementsMoonPhaseEvent(JsonWriter out, Elements.MoonPhaseEvent value) {
        out.key("phase");
        JsonValues.write(out, value.phase());
        out.key("time");
        JsonValues.write(out, value.time());
    }

    private static void elementsNakshatraIndexInfo(JsonWriter out, Elements.NakshatraIndexInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
    }

    private static void elementsNakshatraInfo(JsonWriter out, Elements.NakshatraInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("pada");
        out.number(value.pada());
        out.key("degreesInNakshatra");
        out.number(value.degreesInNakshatra());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
    }

    private static void elementsPanchakaInfoActive(JsonWriter out, Elements.PanchakaInfo.Active value) {
        out.key("type");
        JsonValues.write(out, value.type());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("isDosha");
        out.bool(value.isDosha());
        out.key("onsetVara");
        out.number(value.onsetVara());
    }

    private static void elementsPanchakaInfoInactive(JsonWriter out, Elements.PanchakaInfo.Inactive value) {
    }

    private static void elementsRashiInfo(JsonWriter out, Elements.RashiInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
    }

    private static void elementsSamvatInfo(JsonWriter out, Elements.SamvatInfo value) {
        out.key("vikramSamvat");
        out.number(value.vikramSamvat());
        out.key("shakaSamvat");
        out.number(value.shakaSamvat());
        out.key("vikramSamvatsara");
        JsonValues.write(out, value.vikramSamvatsara());
        out.key("shakaSamvatsara");
        JsonValues.write(out, value.shakaSamvatsara());
    }

    private static void elementsSpecialYogaInfo(JsonWriter out, Elements.SpecialYogaInfo value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("type");
        JsonValues.write(out, value.type());
    }

    private static void elementsSyzygyLongitudes(JsonWriter out, Elements.SyzygyLongitudes value) {
        out.key("tropicalMoon");
        JsonValues.write(out, value.tropicalMoon());
        out.key("tropicalSun");
        JsonValues.write(out, value.tropicalSun());
    }

    private static void elementsTimePeriod(JsonWriter out, Elements.TimePeriod value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("startLocal");
        JsonValues.write(out, value.startLocal());
        out.key("endLocal");
        JsonValues.write(out, value.endLocal());
    }

    private static void elementsTithiInfo(JsonWriter out, Elements.TithiInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("paksha");
        JsonValues.write(out, value.paksha());
        out.key("number");
        out.number(value.number());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
    }

    private static void elementsUnlocalizedDoGhatiSlot(JsonWriter out, Elements.UnlocalizedDoGhatiSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
        out.key("qualityName");
        JsonValues.write(out, value.qualityName());
    }

    private static void elementsUnlocalizedGowriSlot(JsonWriter out, Elements.UnlocalizedGowriSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
        out.key("qualityName");
        JsonValues.write(out, value.qualityName());
    }

    private static void elementsUnlocalizedInfo(JsonWriter out, Elements.UnlocalizedInfo<?> value) {
        out.key("day");
        JsonValues.write(out, value.day());
        out.key("night");
        JsonValues.write(out, value.night());
    }

    private static void elementsUtcWindow(JsonWriter out, Elements.UtcWindow value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
    }

    private static void elementsVaraInfo(JsonWriter out, Elements.VaraInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("shortName");
        JsonValues.write(out, value.shortName());
        out.key("englishName");
        JsonValues.write(out, value.englishName());
    }

    private static void elementsYogaInfo(JsonWriter out, Elements.YogaInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("completionPercentage");
        out.number(value.completionPercentage());
        out.key("endTime");
        JsonValues.write(out, value.endTime());
    }

    private static void festivalTablesFestivalDictEntry(JsonWriter out, FestivalTables.FestivalDictEntry value) {
        out.key("key");
        JsonValues.write(out, value.key());
        out.key("type");
        JsonValues.write(out, value.type());
        out.key("name");
        JsonValues.write(out, value.name());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void festivalTablesFestivalTableDay(JsonWriter out, FestivalTables.FestivalTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("festivals");
        JsonValues.write(out, value.festivals());
    }

    private static void festivalTablesFestivalTableEntry(JsonWriter out, FestivalTables.FestivalTableEntry value) {
        out.key("key");
        JsonValues.write(out, value.key());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("type");
        JsonValues.write(out, value.type());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void festivalTablesFestivalTableEntryRaw(
        JsonWriter out, FestivalTables.FestivalTableEntryRaw value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("type");
        JsonValues.write(out, value.type());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void festivalTablesFestivalTableMeta(JsonWriter out, FestivalTables.FestivalTableMeta value) {
        if (value.format() != null) {
            out.key("format");
            JsonValues.write(out, value.format());
        }
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("latitude");
        out.number(value.latitude());
        out.key("longitude");
        out.number(value.longitude());
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("region");
        JsonValues.write(out, value.region());
        out.key("languages");
        JsonValues.write(out, value.languages());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
    }

    private static void festivalTablesFestivalsFile(JsonWriter out, FestivalTables.FestivalsFile value) {
        out.key("_meta");
        JsonValues.write(out, value.meta());
        out.key("_dict");
        JsonValues.write(out, value.dict());
        out.key("years");
        JsonValues.write(out, value.years());
    }

    private static void festivalTablesFestivalsFileV1(JsonWriter out, FestivalTables.FestivalsFileV1 value) {
        out.key("_meta");
        JsonValues.write(out, value.meta());
        out.key("years");
        JsonValues.write(out, value.years());
    }

    private static void festivalTablesPackedFestivalTableDay(
        JsonWriter out, FestivalTables.PackedFestivalTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("festivals");
        JsonValues.write(out, value.festivals());
    }

    private static void festivalTablesRawFestivalTableDay(JsonWriter out, FestivalTables.RawFestivalTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("festivals");
        JsonValues.write(out, value.festivals());
    }

    private static void geoLocation(JsonWriter out, GeoLocation value) {
        out.key("latitude");
        out.number(value.latitude());
        out.key("longitude");
        out.number(value.longitude());
        if (value.elevation() != null) {
            out.key("elevation");
            JsonValues.write(out, value.elevation());
        }
    }

    private static void jyotishAntarDasha(JsonWriter out, Jyotish.AntarDasha value) {
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("startDate");
        JsonValues.write(out, value.startDate());
        out.key("endDate");
        JsonValues.write(out, value.endDate());
    }

    private static void jyotishArgalaOptions(JsonWriter out, Jyotish.ArgalaOptions value) {
        out.key("includeTrikonargala");
        out.bool(value.includeTrikonargala());
    }

    private static void jyotishArgalaPerBhava(JsonWriter out, Jyotish.ArgalaPerBhava value) {
        out.key("bhava");
        out.number(value.bhava());
        out.key("argala");
        JsonValues.write(out, value.argala());
        out.key("virodhargala");
        JsonValues.write(out, value.virodhargala());
        if (value.trikona() != null) {
            out.key("trikona");
            JsonValues.write(out, value.trikona());
        }
    }

    private static void jyotishArgalaTrikona(JsonWriter out, Jyotish.ArgalaTrikona value) {
        out.key("sources");
        JsonValues.write(out, value.sources());
        out.key("virodhakas");
        JsonValues.write(out, value.virodhakas());
    }

    private static void jyotishArudha(JsonWriter out, Jyotish.Arudha value) {
        out.key("bhava");
        out.number(value.bhava());
        out.key("arudhaRashi");
        out.number(value.arudhaRashi());
        out.key("arudhaRashiName");
        JsonValues.write(out, value.arudhaRashiName());
        out.key("arudhaLord");
        JsonValues.write(out, value.arudhaLord());
    }

    private static void jyotishAshtakavargaOptions(JsonWriter out, Jyotish.AshtakavargaOptions value) {
        out.key("reductions");
        out.bool(value.reductions());
    }

    private static void jyotishAshtakavargaReduced(JsonWriter out, Jyotish.AshtakavargaReduced value) {
        out.key("sarvashtaka");
        JsonValues.write(out, value.sarvashtaka());
        out.key("bhinnashtaka");
        JsonValues.write(out, value.bhinnashtaka());
    }

    private static void jyotishAshtakavargaResult(JsonWriter out, Jyotish.AshtakavargaResult value) {
        out.key("sarvashtaka");
        JsonValues.write(out, value.sarvashtaka());
        out.key("bhinnashtaka");
        JsonValues.write(out, value.bhinnashtaka());
        if (value.reduced() != null) {
            out.key("reduced");
            JsonValues.write(out, value.reduced());
        }
    }

    private static void jyotishAshtakootOptions(JsonWriter out, Jyotish.AshtakootOptions value) {
        out.key("ganaCancellation");
        out.bool(value.ganaCancellation());
    }

    private static void jyotishAshtakootResult(JsonWriter out, Jyotish.AshtakootResult value) {
        out.key("totalScore");
        out.number(value.totalScore());
        out.key("koots");
        JsonValues.write(out, value.koots());
        out.key("cancellations");
        JsonValues.write(out, value.cancellations());
    }

    private static void jyotishAspectsOptions(JsonWriter out, Jyotish.AspectsOptions value) {
        out.key("nodeAspects");
        JsonValues.write(out, value.nodeAspects());
    }

    private static void jyotishBhavaBalaPerHouse(JsonWriter out, Jyotish.BhavaBalaPerHouse value) {
        out.key("bhavadhipati");
        out.number(value.bhavadhipati());
        out.key("dik");
        out.number(value.dik());
        out.key("drik");
        out.number(value.drik());
        out.key("sthana");
        out.number(value.sthana());
        out.key("total");
        out.number(value.total());
    }

    private static void jyotishBhavaBalaResult(JsonWriter out, Jyotish.BhavaBalaResult value) {
        out.key("houses");
        JsonValues.write(out, value.houses());
    }

    private static void jyotishBhavaChart(JsonWriter out, Jyotish.BhavaChart value) {
        out.key("system");
        JsonValues.write(out, value.system());
        out.key("houses");
        JsonValues.write(out, value.houses());
        out.key("ascendantLongitude");
        out.number(value.ascendantLongitude());
        out.key("mcLongitude");
        out.number(value.mcLongitude());
    }

    private static void jyotishBirthChart(JsonWriter out, Jyotish.BirthChart value) {
        out.key("divisional");
        JsonValues.write(out, value.divisional());
        out.key("lagna");
        JsonValues.write(out, value.lagna());
        out.key("bhava");
        JsonValues.write(out, value.bhava());
        out.key("planets");
        JsonValues.write(out, value.planets());
        out.key("byPlanet");
        JsonValues.write(out, value.byPlanet());
    }

    private static void jyotishChandraBalamInfo(JsonWriter out, Jyotish.ChandraBalamInfo value) {
        out.key("house");
        out.number(value.house());
        out.key("quality");
        JsonValues.write(out, value.quality());
        out.key("englishName");
        JsonValues.write(out, value.englishName());
        out.key("name");
        JsonValues.write(out, value.name());
    }

    private static void jyotishCharaDashaResult(JsonWriter out, Jyotish.CharaDashaResult value) {
        out.key("currentIndex");
        out.number(value.currentIndex());
        out.key("currentRashi");
        out.number(value.currentRashi());
        out.key("mahaDashas");
        JsonValues.write(out, value.mahaDashas());
    }

    private static void jyotishCharaMahaDasha(JsonWriter out, Jyotish.CharaMahaDasha value) {
        out.key("rashi");
        out.number(value.rashi());
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("startDate");
        JsonValues.write(out, value.startDate());
        out.key("endDate");
        JsonValues.write(out, value.endDate());
        out.key("years");
        out.number(value.years());
    }

    private static void jyotishComputeYogasOptions(JsonWriter out, Jyotish.ComputeYogasOptions value) {
        out.key("types");
        JsonValues.write(out, value.types());
        out.key("navamsa");
        JsonValues.write(out, value.navamsa());
        out.key("nodeAspects");
        JsonValues.write(out, value.nodeAspects());
    }

    private static void jyotishDivisionalChart(JsonWriter out, Jyotish.DivisionalChart value) {
        out.key("divisional");
        JsonValues.write(out, value.divisional());
        out.key("lagnaRashi");
        JsonValues.write(out, value.lagnaRashi());
        out.key("planets");
        JsonValues.write(out, value.planets());
    }

    private static void jyotishGrahaPosition(JsonWriter out, Jyotish.GrahaPosition value) {
        out.key("planet");
        JsonValues.write(out, value.planet());
        out.key("siderealLongitude");
        out.number(value.siderealLongitude());
        out.key("rashi");
        JsonValues.write(out, value.rashi());
        out.key("degreeInRashi");
        out.number(value.degreeInRashi());
        out.key("nakshatra");
        JsonValues.write(out, value.nakshatra());
        out.key("isRetrograde");
        out.bool(value.isRetrograde());
    }

    private static void jyotishHouseInfo(JsonWriter out, Jyotish.HouseInfo value) {
        out.key("house");
        out.number(value.house());
        out.key("cuspLongitude");
        out.number(value.cuspLongitude());
        out.key("rashi");
        JsonValues.write(out, value.rashi());
        out.key("degreeInRashi");
        out.number(value.degreeInRashi());
    }

    private static void jyotishKaalSarpDoshaInfo(JsonWriter out, Jyotish.KaalSarpDoshaInfo value) {
        out.key("afflicted");
        out.bool(value.afflicted());
        out.key("subtype");
        JsonValues.write(out, value.subtype());
        out.key("partial");
        out.bool(value.partial());
        out.key("rahuHouse");
        out.number(value.rahuHouse());
        out.key("ketuHouse");
        out.number(value.ketuHouse());
    }

    private static void jyotishKootScore(JsonWriter out, Jyotish.KootScore value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("score");
        out.number(value.score());
        out.key("maxScore");
        out.number(value.maxScore());
        out.key("description");
        JsonValues.write(out, value.description());
    }

    private static void jyotishKpCuspalSubLords(JsonWriter out, Jyotish.KpCuspalSubLords value) {
        out.key("cusps");
        JsonValues.write(out, value.cusps());
    }

    private static void jyotishKpSignificators(JsonWriter out, Jyotish.KpSignificators value) {
        out.key("byPlanet");
        JsonValues.write(out, value.byPlanet());
        out.key("byHouse");
        JsonValues.write(out, value.byHouse());
    }

    private static void jyotishKpSubLordInfo(JsonWriter out, Jyotish.KpSubLordInfo value) {
        out.key("longitude");
        out.number(value.longitude());
        out.key("rashi");
        out.number(value.rashi());
        out.key("nakshatra");
        out.number(value.nakshatra());
        out.key("signLord");
        JsonValues.write(out, value.signLord());
        out.key("starLord");
        JsonValues.write(out, value.starLord());
        out.key("subLord");
        JsonValues.write(out, value.subLord());
    }

    private static void jyotishLagnaInfo(JsonWriter out, Jyotish.LagnaInfo value) {
        out.key("siderealLongitude");
        out.number(value.siderealLongitude());
        out.key("rashi");
        JsonValues.write(out, value.rashi());
        out.key("degreeInRashi");
        out.number(value.degreeInRashi());
        out.key("nakshatra");
        JsonValues.write(out, value.nakshatra());
        out.key("pada");
        out.number(value.pada());
    }

    private static void jyotishMahaDasha(JsonWriter out, Jyotish.MahaDasha value) {
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("startDate");
        JsonValues.write(out, value.startDate());
        out.key("endDate");
        JsonValues.write(out, value.endDate());
        out.key("years");
        out.number(value.years());
        out.key("antarDashas");
        JsonValues.write(out, value.antarDashas());
    }

    private static void jyotishMangalCompatibility(JsonWriter out, Jyotish.MangalCompatibility value) {
        out.key("boy");
        JsonValues.write(out, value.boy());
        out.key("girl");
        JsonValues.write(out, value.girl());
        out.key("afflicted");
        out.bool(value.afflicted());
        out.key("cancellations");
        JsonValues.write(out, value.cancellations());
        out.key("description");
        JsonValues.write(out, value.description());
    }

    private static void jyotishMangalDoshaInfo(JsonWriter out, Jyotish.MangalDoshaInfo value) {
        out.key("afflicted");
        out.bool(value.afflicted());
        out.key("severity");
        JsonValues.write(out, value.severity());
        out.key("fromLagna");
        JsonValues.write(out, value.fromLagna());
        out.key("fromMoon");
        JsonValues.write(out, value.fromMoon());
        out.key("fromVenus");
        JsonValues.write(out, value.fromVenus());
        out.key("cancellations");
        JsonValues.write(out, value.cancellations());
    }

    private static void jyotishMangalReference(JsonWriter out, Jyotish.MangalReference value) {
        out.key("afflicted");
        out.bool(value.afflicted());
        out.key("house");
        out.number(value.house());
    }

    private static void jyotishMunthaInfo(JsonWriter out, Jyotish.MunthaInfo value) {
        out.key("rashi");
        out.number(value.rashi());
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("house");
        out.number(value.house());
    }

    private static void jyotishNarayanDashaResult(JsonWriter out, Jyotish.NarayanDashaResult value) {
        out.key("direction");
        JsonValues.write(out, value.direction());
        out.key("startingRashi");
        out.number(value.startingRashi());
        out.key("currentIndex");
        out.number(value.currentIndex());
        out.key("currentRashi");
        out.number(value.currentRashi());
        out.key("mahaDashas");
        JsonValues.write(out, value.mahaDashas());
    }

    private static void jyotishNarayanMahaDasha(JsonWriter out, Jyotish.NarayanMahaDasha value) {
        out.key("rashi");
        out.number(value.rashi());
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("startDate");
        JsonValues.write(out, value.startDate());
        out.key("endDate");
        JsonValues.write(out, value.endDate());
        out.key("years");
        out.number(value.years());
    }

    private static void jyotishNatalMoon(JsonWriter out, Jyotish.NatalMoon value) {
        out.key("rashi");
        out.number(value.rashi());
        out.key("nakshatra");
        out.number(value.nakshatra());
        out.key("lagnaRashi");
        JsonValues.write(out, value.lagnaRashi());
        out.key("navamsaRashi");
        JsonValues.write(out, value.navamsaRashi());
        out.key("nakshatraPada");
        JsonValues.write(out, value.nakshatraPada());
    }

    private static void jyotishPathuPoruthamResult(JsonWriter out, Jyotish.PathuPoruthamResult value) {
        out.key("totalPasses");
        out.number(value.totalPasses());
        out.key("recommended");
        out.bool(value.recommended());
        out.key("poruthams");
        JsonValues.write(out, value.poruthams());
    }

    private static void jyotishPitruDoshaInfo(JsonWriter out, Jyotish.PitruDoshaInfo value) {
        out.key("afflicted");
        out.bool(value.afflicted());
        out.key("reasons");
        JsonValues.write(out, value.reasons());
    }

    private static void jyotishPlanetPlacement(JsonWriter out, Jyotish.PlanetPlacement value) {
        out.key("planet");
        JsonValues.write(out, value.planet());
        out.key("longitude");
        out.number(value.longitude());
        out.key("rashi");
        JsonValues.write(out, value.rashi());
        out.key("degreeInRashi");
        out.number(value.degreeInRashi());
        out.key("house");
        out.number(value.house());
        out.key("isRetrograde");
        out.bool(value.isRetrograde());
    }

    private static void jyotishPlanetShadbala(JsonWriter out, Jyotish.PlanetShadbala value) {
        out.key("sthana");
        out.number(value.sthana());
        out.key("dig");
        out.number(value.dig());
        out.key("kala");
        out.number(value.kala());
        out.key("chesta");
        out.number(value.chesta());
        out.key("naisargika");
        out.number(value.naisargika());
        out.key("drik");
        out.number(value.drik());
        out.key("total");
        out.number(value.total());
    }

    private static void jyotishPlanetaryPositions(JsonWriter out, Jyotish.PlanetaryPositions value) {
        out.key("sun");
        JsonValues.write(out, value.sun());
        out.key("moon");
        JsonValues.write(out, value.moon());
        out.key("mars");
        JsonValues.write(out, value.mars());
        out.key("mercury");
        JsonValues.write(out, value.mercury());
        out.key("jupiter");
        JsonValues.write(out, value.jupiter());
        out.key("venus");
        JsonValues.write(out, value.venus());
        out.key("saturn");
        JsonValues.write(out, value.saturn());
        out.key("rahu");
        JsonValues.write(out, value.rahu());
        out.key("ketu");
        JsonValues.write(out, value.ketu());
    }

    private static void jyotishPoruthamScore(JsonWriter out, Jyotish.PoruthamScore value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("passes");
        out.bool(value.passes());
        out.key("description");
        JsonValues.write(out, value.description());
        if (value.veto() != null) {
            out.key("veto");
            JsonValues.write(out, value.veto());
        }
    }

    private static void jyotishPratyantarDasha(JsonWriter out, Jyotish.PratyantarDasha value) {
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("startDate");
        JsonValues.write(out, value.startDate());
        out.key("endDate");
        JsonValues.write(out, value.endDate());
    }

    private static void jyotishSadeSatiInfo(JsonWriter out, Jyotish.SadeSatiInfo value) {
        out.key("active");
        out.bool(value.active());
        out.key("phase");
        JsonValues.write(out, value.phase());
        out.key("currentArcStart");
        JsonValues.write(out, value.currentArcStart());
        out.key("currentArcEnd");
        JsonValues.write(out, value.currentArcEnd());
        out.key("nextArcStart");
        JsonValues.write(out, value.nextArcStart());
    }

    private static void jyotishSahamPosition(JsonWriter out, Jyotish.SahamPosition value) {
        out.key("longitude");
        out.number(value.longitude());
        out.key("rashi");
        out.number(value.rashi());
        out.key("rashiName");
        JsonValues.write(out, value.rashiName());
        out.key("house");
        out.number(value.house());
    }

    private static void jyotishSripatiLagnaInfo(JsonWriter out, Jyotish.SripatiLagnaInfo value) {
        out.key("siderealLongitude");
        out.number(value.siderealLongitude());
        out.key("rashi");
        JsonValues.write(out, value.rashi());
        out.key("degreeInRashi");
        out.number(value.degreeInRashi());
        out.key("nakshatra");
        JsonValues.write(out, value.nakshatra());
        out.key("pada");
        out.number(value.pada());
        out.key("cusps");
        JsonValues.write(out, value.cusps());
    }

    private static void jyotishTarabalaInfo(JsonWriter out, Jyotish.TarabalaInfo value) {
        out.key("taraIndex");
        out.number(value.taraIndex());
        out.key("englishName");
        JsonValues.write(out, value.englishName());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
    }

    private static void jyotishTithiPraveshaChart(JsonWriter out, Jyotish.TithiPraveshaChart value) {
        out.key("praveshInstant");
        JsonValues.write(out, value.praveshInstant());
        out.key("natalTithi");
        out.number(value.natalTithi());
        out.key("praveshTithi");
        out.number(value.praveshTithi());
        out.key("varshaLagna");
        JsonValues.write(out, value.varshaLagna());
        out.key("planets");
        JsonValues.write(out, value.planets());
        out.key("bhava");
        JsonValues.write(out, value.bhava());
    }

    private static void jyotishUpagrahaPosition(JsonWriter out, Jyotish.UpagrahaPosition value) {
        out.key("longitude");
        out.number(value.longitude());
        out.key("rashi");
        out.number(value.rashi());
        out.key("rashiName");
        JsonValues.write(out, value.rashiName());
        out.key("house");
        out.number(value.house());
    }

    private static void jyotishUpagrahas(JsonWriter out, Jyotish.Upagrahas value) {
        out.key("gulika");
        JsonValues.write(out, value.gulika());
        out.key("mandi");
        JsonValues.write(out, value.mandi());
        out.key("dhuma");
        JsonValues.write(out, value.dhuma());
        out.key("vyatipata");
        JsonValues.write(out, value.vyatipata());
        out.key("parivesha");
        JsonValues.write(out, value.parivesha());
        out.key("indrachapa");
        JsonValues.write(out, value.indrachapa());
        out.key("upaketu");
        JsonValues.write(out, value.upaketu());
    }

    private static void jyotishVarshaphalaChart(JsonWriter out, Jyotish.VarshaphalaChart value) {
        out.key("solarReturnInstant");
        JsonValues.write(out, value.solarReturnInstant());
        out.key("varshaLagna");
        JsonValues.write(out, value.varshaLagna());
        out.key("muntha");
        JsonValues.write(out, value.muntha());
        out.key("yearLord");
        JsonValues.write(out, value.yearLord());
        out.key("sahams");
        JsonValues.write(out, value.sahams());
        out.key("isDayBirth");
        out.bool(value.isDayBirth());
        out.key("planets");
        JsonValues.write(out, value.planets());
        out.key("bhava");
        JsonValues.write(out, value.bhava());
    }

    private static void jyotishVimshottariDashaResult(JsonWriter out, Jyotish.VimshottariDashaResult value) {
        out.key("currentMahaDashaLord");
        JsonValues.write(out, value.currentMahaDashaLord());
        out.key("currentIndex");
        out.number(value.currentIndex());
        out.key("mahaDashas");
        JsonValues.write(out, value.mahaDashas());
    }

    private static void jyotishYoga(JsonWriter out, Jyotish.Yoga value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("type");
        JsonValues.write(out, value.type());
        out.key("reasons");
        JsonValues.write(out, value.reasons());
        if (value.bhanga() != null) {
            out.key("bhanga");
            JsonValues.write(out, value.bhanga());
        }
    }

    private static void jyotishYogaBhanga(JsonWriter out, Jyotish.YogaBhanga value) {
        out.key("applies");
        out.bool(value.applies());
        out.key("reasons");
        JsonValues.write(out, value.reasons());
    }

    private static void jyotishYoginiAntarDasha(JsonWriter out, Jyotish.YoginiAntarDasha value) {
        out.key("yogini");
        JsonValues.write(out, value.yogini());
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("startDate");
        JsonValues.write(out, value.startDate());
        out.key("endDate");
        JsonValues.write(out, value.endDate());
    }

    private static void jyotishYoginiDashaResult(JsonWriter out, Jyotish.YoginiDashaResult value) {
        out.key("currentYogini");
        JsonValues.write(out, value.currentYogini());
        out.key("currentIndex");
        out.number(value.currentIndex());
        out.key("mahaDashas");
        JsonValues.write(out, value.mahaDashas());
    }

    private static void jyotishYoginiMahaDasha(JsonWriter out, Jyotish.YoginiMahaDasha value) {
        out.key("yogini");
        JsonValues.write(out, value.yogini());
        out.key("lord");
        JsonValues.write(out, value.lord());
        out.key("startDate");
        JsonValues.write(out, value.startDate());
        out.key("endDate");
        JsonValues.write(out, value.endDate());
        out.key("years");
        out.number(value.years());
        out.key("antarDashas");
        JsonValues.write(out, value.antarDashas());
    }

    private static void moonPhaseTablesMoonPhaseDictEntry(JsonWriter out, MoonPhaseTables.MoonPhaseDictEntry value) {
        out.key("phase");
        JsonValues.write(out, value.phase());
        out.key("name");
        JsonValues.write(out, value.name());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void moonPhaseTablesMoonPhaseTableDay(JsonWriter out, MoonPhaseTables.MoonPhaseTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("phases");
        JsonValues.write(out, value.phases());
    }

    private static void moonPhaseTablesMoonPhaseTableEntry(JsonWriter out, MoonPhaseTables.MoonPhaseTableEntry value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("phase");
        JsonValues.write(out, value.phase());
        out.key("time");
        JsonValues.write(out, value.time());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void moonPhaseTablesMoonPhaseTableEntryRaw(
        JsonWriter out, MoonPhaseTables.MoonPhaseTableEntryRaw value) {
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("phase");
        JsonValues.write(out, value.phase());
        out.key("time");
        JsonValues.write(out, value.time());
        if (value.description() != null) {
            out.key("description");
            JsonValues.write(out, value.description());
        }
    }

    private static void moonPhaseTablesMoonPhaseTableMeta(JsonWriter out, MoonPhaseTables.MoonPhaseTableMeta value) {
        if (value.format() != null) {
            out.key("format");
            JsonValues.write(out, value.format());
        }
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("languages");
        JsonValues.write(out, value.languages());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
    }

    private static void moonPhaseTablesMoonPhasesFile(JsonWriter out, MoonPhaseTables.MoonPhasesFile value) {
        out.key("_meta");
        JsonValues.write(out, value.meta());
        out.key("_dict");
        JsonValues.write(out, value.dict());
        out.key("years");
        JsonValues.write(out, value.years());
    }

    private static void moonPhaseTablesMoonPhasesFileV1(JsonWriter out, MoonPhaseTables.MoonPhasesFileV1 value) {
        out.key("_meta");
        JsonValues.write(out, value.meta());
        out.key("years");
        JsonValues.write(out, value.years());
    }

    private static void moonPhaseTablesPackedMoonPhaseEvent(
        JsonWriter out, MoonPhaseTables.PackedMoonPhaseEvent value) {
        out.key("i");
        out.number(value.i());
        out.key("t");
        out.number(value.t());
    }

    private static void moonPhaseTablesPackedMoonPhaseTableDay(
        JsonWriter out, MoonPhaseTables.PackedMoonPhaseTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("phases");
        JsonValues.write(out, value.phases());
    }

    private static void moonPhaseTablesRawMoonPhaseTableDay(
        JsonWriter out, MoonPhaseTables.RawMoonPhaseTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("phases");
        JsonValues.write(out, value.phases());
    }

    private static void muhurtaBuildMuhurtaTableOptions(JsonWriter out, Muhurta.BuildMuhurtaTableOptions value) {
        out.key("rule");
        JsonValues.write(out, value.rule());
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("includeFailures");
        out.bool(value.includeFailures());
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("language");
        JsonValues.write(out, value.language());
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
    }

    private static void muhurtaMuhurtaDay(JsonWriter out, Muhurta.MuhurtaDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("score");
        out.number(value.score());
        out.key("passes");
        out.bool(value.passes());
        out.key("reasons");
        JsonValues.write(out, value.reasons());
        out.key("factors");
        JsonValues.write(out, value.factors());
        if (value.windows() != null) {
            out.key("windows");
            JsonValues.write(out, value.windows());
        }
        out.key("panchang");
        JsonValues.write(out, value.panchang());
    }

    private static void muhurtaMuhurtaRule(JsonWriter out, Muhurta.MuhurtaRule value) {
        out.key("occasion");
        JsonValues.write(out, value.occasion());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("auspiciousTithis");
        JsonValues.write(out, value.auspiciousTithis());
        out.key("inauspiciousTithis");
        JsonValues.write(out, value.inauspiciousTithis());
        out.key("auspiciousNakshatras");
        JsonValues.write(out, value.auspiciousNakshatras());
        out.key("inauspiciousNakshatras");
        JsonValues.write(out, value.inauspiciousNakshatras());
        out.key("auspiciousVaras");
        JsonValues.write(out, value.auspiciousVaras());
        out.key("inauspiciousVaras");
        JsonValues.write(out, value.inauspiciousVaras());
        out.key("auspiciousYogas");
        JsonValues.write(out, value.auspiciousYogas());
        out.key("inauspiciousYogas");
        JsonValues.write(out, value.inauspiciousYogas());
        out.key("bhadra");
        JsonValues.write(out, value.bhadra());
        out.key("excludeBhadra");
        out.bool(value.excludeBhadra());
        out.key("excludeEkadashi");
        out.bool(value.excludeEkadashi());
        out.key("requirePaksha");
        JsonValues.write(out, value.requirePaksha());
        out.key("excludeAdhikaMasa");
        out.bool(value.excludeAdhikaMasa());
        out.key("excludeEclipse");
        out.bool(value.excludeEclipse());
        out.key("excludeGandaMula");
        out.bool(value.excludeGandaMula());
        out.key("excludePanchaka");
        out.bool(value.excludePanchaka());
        out.key("excludeKharmas");
        out.bool(value.excludeKharmas());
        out.key("excludeChaturmas");
        out.bool(value.excludeChaturmas());
        out.key("excludeAmavasya");
        out.bool(value.excludeAmavasya());
        out.key("excludeSolarMonths");
        JsonValues.write(out, value.excludeSolarMonths());
        out.key("excludeLunarMonths");
        JsonValues.write(out, value.excludeLunarMonths());
        out.key("excludePitruPaksha");
        out.bool(value.excludePitruPaksha());
        out.key("excludeCombustion");
        out.bool(value.excludeCombustion());
        if (value.window() != null) {
            out.key("window");
            JsonValues.write(out, value.window());
        }
        out.key("varaTithiYogas");
        out.bool(value.varaTithiYogas());
    }

    private static void muhurtaMuhurtaScore(JsonWriter out, Muhurta.MuhurtaScore value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("score");
        out.number(value.score());
        out.key("passes");
        out.bool(value.passes());
        out.key("reasons");
        JsonValues.write(out, value.reasons());
        out.key("factors");
        JsonValues.write(out, value.factors());
        if (value.windows() != null) {
            out.key("windows");
            JsonValues.write(out, value.windows());
        }
    }

    private static void muhurtaMuhurtaScoreOptions(JsonWriter out, Muhurta.MuhurtaScoreOptions value) {
        out.key("timezone");
        JsonValues.write(out, value.timezone());
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("language");
        JsonValues.write(out, value.language());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("includeFailures");
        out.bool(value.includeFailures());
    }

    private static void muhurtaMuhurtaWindowRule(JsonWriter out, Muhurta.MuhurtaWindowRule value) {
        if (value.nakshatras() != null) {
            out.key("nakshatras");
            JsonValues.write(out, value.nakshatras());
        }
        if (value.tithis() != null) {
            out.key("tithis");
            JsonValues.write(out, value.tithis());
        }
        if (value.varas() != null) {
            out.key("varas");
            JsonValues.write(out, value.varas());
        }
        out.key("excludeYogas");
        JsonValues.write(out, value.excludeYogas());
        out.key("excludeVishti");
        out.bool(value.excludeVishti());
        out.key("excludeFixedKaranas");
        out.bool(value.excludeFixedKaranas());
        out.key("excludeGandanta");
        out.bool(value.excludeGandanta());
        if (value.daylightShare() != null) {
            out.key("daylightShare");
            JsonValues.write(out, value.daylightShare());
        }
        if (value.latestStartHours() != null) {
            out.key("latestStartHours");
            JsonValues.write(out, value.latestStartHours());
        }
    }

    private static void muhurtaVaraTithiYoga(JsonWriter out, Muhurta.VaraTithiYoga value) {
        out.key("type");
        JsonValues.write(out, value.type());
        out.key("polarity");
        JsonValues.write(out, value.polarity());
    }

    private static void muhurtaTablesMuhurtaFactor(JsonWriter out, MuhurtaTables.MuhurtaFactor value) {
        out.key("code");
        JsonValues.write(out, value.code());
        out.key("axis");
        JsonValues.write(out, value.axis());
        if (value.index() != null) {
            out.key("index");
            JsonValues.write(out, value.index());
        }
        out.key("delta");
        out.number(value.delta());
    }

    private static void muhurtaTablesMuhurtaFile(JsonWriter out, MuhurtaTables.MuhurtaFile value) {
        out.key("_meta");
        JsonValues.write(out, value.meta());
        out.key("_dict");
        JsonValues.write(out, value.dict());
        out.key("years");
        JsonValues.write(out, value.years());
    }

    private static void muhurtaTablesMuhurtaTableDay(JsonWriter out, MuhurtaTables.MuhurtaTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("score");
        out.number(value.score());
        out.key("passes");
        out.bool(value.passes());
        out.key("factors");
        JsonValues.write(out, value.factors());
    }

    private static void muhurtaTablesMuhurtaTableMeta(JsonWriter out, MuhurtaTables.MuhurtaTableMeta value) {
        out.key("format");
        out.number(value.format());
        out.key("occasion");
        JsonValues.write(out, value.occasion());
        out.key("referenceLocation");
        JsonValues.write(out, value.referenceLocation());
        out.key("latitude");
        out.number(value.latitude());
        out.key("longitude");
        out.number(value.longitude());
        out.key("timezoneOffsetMinutes");
        out.number(value.timezoneOffsetMinutes());
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("startYear");
        out.number(value.startYear());
        out.key("endYear");
        out.number(value.endYear());
        out.key("includeFailures");
        out.bool(value.includeFailures());
        out.key("generatedAt");
        JsonValues.write(out, value.generatedAt());
        out.key("note");
        JsonValues.write(out, value.note());
        if (value.occasionName() != null) {
            out.key("occasionName");
            JsonValues.write(out, value.occasionName());
        }
    }

    private static void muhurtaTablesPackedMuhurtaTableDay(JsonWriter out, MuhurtaTables.PackedMuhurtaTableDay value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("s");
        out.number(value.s());
        out.key("p");
        out.number(value.p());
        out.key("f");
        JsonValues.write(out, value.f());
    }

    private static void optionsBirthChartOptions(JsonWriter out, Options.BirthChartOptions value) {
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("language");
        JsonValues.write(out, value.language());
        out.key("houseSystem");
        JsonValues.write(out, value.houseSystem());
        out.key("nodeType");
        JsonValues.write(out, value.nodeType());
    }

    private static void optionsInstantPanchangOptions(JsonWriter out, Options.InstantPanchangOptions value) {
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("language");
        JsonValues.write(out, value.language());
        out.key("computeEndTimes");
        out.bool(value.computeEndTimes());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("janmaRashi");
        JsonValues.write(out, value.janmaRashi());
        out.key("janmaNakshatra");
        JsonValues.write(out, value.janmaNakshatra());
        out.key("region");
        JsonValues.write(out, value.region());
    }

    private static void optionsPanchangOptions(JsonWriter out, Options.PanchangOptions value) {
        out.key("ayanamsa");
        JsonValues.write(out, value.ayanamsa());
        out.key("language");
        JsonValues.write(out, value.language());
        out.key("computeEndTimes");
        out.bool(value.computeEndTimes());
        out.key("masaSystem");
        JsonValues.write(out, value.masaSystem());
        out.key("janmaRashi");
        JsonValues.write(out, value.janmaRashi());
        out.key("janmaNakshatra");
        JsonValues.write(out, value.janmaNakshatra());
        out.key("region");
        JsonValues.write(out, value.region());
        out.key("timezone");
        JsonValues.write(out, value.timezone());
        out.key("sections");
        JsonValues.write(out, value.sections());
    }

    private static void referencesResolvedLocation(JsonWriter out, References.ResolvedLocation value) {
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("reference");
        JsonValues.write(out, value.reference());
    }

    private static void resultsCalendarLabels(JsonWriter out, Results.CalendarLabels value) {
        out.key("chandramasa");
        JsonValues.write(out, value.chandramasa());
        out.key("samvat");
        JsonValues.write(out, value.samvat());
    }

    private static void resultsDailyAngas(JsonWriter out, Results.DailyAngas value) {
        out.key("tithis");
        JsonValues.write(out, value.tithis());
        out.key("nakshatras");
        JsonValues.write(out, value.nakshatras());
        out.key("yogas");
        JsonValues.write(out, value.yogas());
        out.key("karanas");
        JsonValues.write(out, value.karanas());
        out.key("vara");
        JsonValues.write(out, value.vara());
    }

    private static void resultsDailyCalendarLabels(JsonWriter out, Results.DailyCalendarLabels value) {
        out.key("masa");
        JsonValues.write(out, value.masa());
        out.key("chandramasa");
        JsonValues.write(out, value.chandramasa());
        out.key("samvat");
        JsonValues.write(out, value.samvat());
    }

    private static void resultsDailyMoon(JsonWriter out, Results.DailyMoon value) {
        out.key("rise");
        JsonValues.write(out, value.rise());
        out.key("set");
        JsonValues.write(out, value.set());
        out.key("riseLocal");
        JsonValues.write(out, value.riseLocal());
        out.key("setLocal");
        JsonValues.write(out, value.setLocal());
        out.key("siderealLongitude");
        out.number(value.siderealLongitude());
        out.key("rashi");
        JsonValues.write(out, value.rashi());
    }

    private static void resultsDailyPanchangResult(JsonWriter out, Results.DailyPanchangResult value) {
        out.key("date");
        JsonValues.write(out, value.date());
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("timezone");
        JsonValues.write(out, value.timezone());
        out.key("ayanamsa");
        out.number(value.ayanamsa());
        out.key("sun");
        JsonValues.write(out, value.sun());
        out.key("moon");
        JsonValues.write(out, value.moon());
        out.key("angas");
        JsonValues.write(out, value.angas());
        out.key("calendar");
        JsonValues.write(out, value.calendar());
        out.key("muhurtas");
        JsonValues.write(out, value.muhurtas());
        out.key("inauspicious");
        JsonValues.write(out, value.inauspicious());
        out.key("periods");
        JsonValues.write(out, value.periods());
        out.key("specialYogas");
        JsonValues.write(out, value.specialYogas());
        out.key("anandadiYoga");
        JsonValues.write(out, value.anandadiYoga());
        out.key("festivals");
        JsonValues.write(out, value.festivals());
        out.key("eclipse");
        JsonValues.write(out, value.eclipse());
        out.key("chandraBalam");
        JsonValues.write(out, value.chandraBalam());
        out.key("tarabala");
        JsonValues.write(out, value.tarabala());
    }

    private static void resultsDailySun(JsonWriter out, Results.DailySun value) {
        out.key("rise");
        JsonValues.write(out, value.rise());
        out.key("set");
        JsonValues.write(out, value.set());
        out.key("nextRise");
        JsonValues.write(out, value.nextRise());
        out.key("riseLocal");
        JsonValues.write(out, value.riseLocal());
        out.key("setLocal");
        JsonValues.write(out, value.setLocal());
        out.key("nextRiseLocal");
        JsonValues.write(out, value.nextRiseLocal());
        out.key("dayDurationMinutes");
        out.number(value.dayDurationMinutes());
        out.key("nightDurationMinutes");
        out.number(value.nightDurationMinutes());
        out.key("dinamanaMinutes");
        out.number(value.dinamanaMinutes());
        out.key("ratrimanaMinutes");
        out.number(value.ratrimanaMinutes());
        out.key("siderealLongitude");
        out.number(value.siderealLongitude());
        out.key("nakshatra");
        JsonValues.write(out, value.nakshatra());
    }

    private static void resultsDayPeriods(JsonWriter out, Results.DayPeriods value) {
        out.key("choghadiya");
        JsonValues.write(out, value.choghadiya());
        out.key("hora");
        JsonValues.write(out, value.hora());
        out.key("gowri");
        JsonValues.write(out, value.gowri());
    }

    private static void resultsInauspiciousWindows(JsonWriter out, Results.InauspiciousWindows value) {
        out.key("rahuKalam");
        JsonValues.write(out, value.rahuKalam());
        out.key("gulikaKalam");
        JsonValues.write(out, value.gulikaKalam());
        out.key("yamaganda");
        JsonValues.write(out, value.yamaganda());
        out.key("durMuhurta");
        JsonValues.write(out, value.durMuhurta());
        out.key("varjyam");
        JsonValues.write(out, value.varjyam());
        out.key("bhadra");
        JsonValues.write(out, value.bhadra());
        out.key("gandaMula");
        JsonValues.write(out, value.gandaMula());
        out.key("panchaka");
        out.bool(value.panchaka());
        out.key("panchakaInfo");
        JsonValues.write(out, value.panchakaInfo());
        out.key("panchakaRahita");
        JsonValues.write(out, value.panchakaRahita());
    }

    private static void resultsInstantAngas(JsonWriter out, Results.InstantAngas value) {
        out.key("tithi");
        JsonValues.write(out, value.tithi());
        out.key("nakshatra");
        JsonValues.write(out, value.nakshatra());
        out.key("yoga");
        JsonValues.write(out, value.yoga());
        out.key("karana");
        JsonValues.write(out, value.karana());
        out.key("vara");
        JsonValues.write(out, value.vara());
    }

    private static void resultsInstantInauspicious(JsonWriter out, Results.InstantInauspicious value) {
        out.key("panchaka");
        out.bool(value.panchaka());
        out.key("panchakaInfo");
        JsonValues.write(out, value.panchakaInfo());
        out.key("gandaMula");
        JsonValues.write(out, value.gandaMula());
    }

    private static void resultsInstantPanchangResult(JsonWriter out, Results.InstantPanchangResult value) {
        out.key("timestamp");
        JsonValues.write(out, value.timestamp());
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("ayanamsa");
        out.number(value.ayanamsa());
        out.key("sun");
        JsonValues.write(out, value.sun());
        out.key("moon");
        JsonValues.write(out, value.moon());
        out.key("angas");
        JsonValues.write(out, value.angas());
        out.key("calendar");
        JsonValues.write(out, value.calendar());
        out.key("inauspicious");
        JsonValues.write(out, value.inauspicious());
        out.key("specialYogas");
        JsonValues.write(out, value.specialYogas());
        out.key("anandadiYoga");
        JsonValues.write(out, value.anandadiYoga());
        out.key("festivals");
        JsonValues.write(out, value.festivals());
        out.key("chandraBalam");
        JsonValues.write(out, value.chandraBalam());
        out.key("tarabala");
        JsonValues.write(out, value.tarabala());
    }

    private static void resultsMasaInfo(JsonWriter out, Results.MasaInfo value) {
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
    }

    private static void resultsMoonPosition(JsonWriter out, Results.MoonPosition value) {
        out.key("siderealLongitude");
        out.number(value.siderealLongitude());
        out.key("rashi");
        JsonValues.write(out, value.rashi());
    }

    private static void resultsMuhurtaWindows(JsonWriter out, Results.MuhurtaWindows value) {
        out.key("abhijit");
        JsonValues.write(out, value.abhijit());
        out.key("brahma");
        JsonValues.write(out, value.brahma());
        out.key("vijaya");
        JsonValues.write(out, value.vijaya());
        out.key("godhuli");
        JsonValues.write(out, value.godhuli());
        out.key("nishita");
        JsonValues.write(out, value.nishita());
        out.key("amritKala");
        JsonValues.write(out, value.amritKala());
        out.key("madhyahna");
        JsonValues.write(out, value.madhyahna());
        out.key("pratahSandhya");
        JsonValues.write(out, value.pratahSandhya());
        out.key("sayahnaSandhya");
        JsonValues.write(out, value.sayahnaSandhya());
        out.key("doGhati");
        JsonValues.write(out, value.doGhati());
    }

    private static void resultsResolvedTimezone(JsonWriter out, Results.ResolvedTimezone value) {
        out.key("offsetMinutes");
        out.number(value.offsetMinutes());
        if (value.zone() != null) {
            out.key("zone");
            JsonValues.write(out, value.zone());
        }
    }

    private static void resultsSunPosition(JsonWriter out, Results.SunPosition value) {
        out.key("siderealLongitude");
        out.number(value.siderealLongitude());
        out.key("nakshatra");
        JsonValues.write(out, value.nakshatra());
    }

    private static void timezoneName(JsonWriter out, Timezone.Name value) {
        out.key("name");
        JsonValues.write(out, value.name());
    }

    private static void timezoneOffset(JsonWriter out, Timezone.Offset value) {
        out.key("minutes");
        out.number(value.minutes());
    }

    private static void unlocalizedUnlocalizedBhadraInfo(JsonWriter out, Unlocalized.UnlocalizedBhadraInfo value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("locationName");
        JsonValues.write(out, value.locationName());
        out.key("vasa");
        JsonValues.write(out, value.vasa());
        out.key("isActive");
        out.bool(value.isActive());
    }

    private static void unlocalizedUnlocalizedBhadraVasaSegment(
        JsonWriter out, Unlocalized.UnlocalizedBhadraVasaSegment value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("location");
        JsonValues.write(out, value.location());
        out.key("locationName");
        JsonValues.write(out, value.locationName());
    }

    private static void unlocalizedUnlocalizedChoghadiyaSlot(
        JsonWriter out, Unlocalized.UnlocalizedChoghadiyaSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("index");
        out.number(value.index());
        out.key("name");
        JsonValues.write(out, value.name());
        out.key("quality");
        JsonValues.write(out, value.quality());
        out.key("qualityName");
        JsonValues.write(out, value.qualityName());
    }

    private static void unlocalizedUnlocalizedDurMuhurtaPeriod(
        JsonWriter out, Unlocalized.UnlocalizedDurMuhurtaPeriod value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("segment");
        JsonValues.write(out, value.segment());
    }

    private static void unlocalizedUnlocalizedHoraSlot(JsonWriter out, Unlocalized.UnlocalizedHoraSlot value) {
        out.key("start");
        JsonValues.write(out, value.start());
        out.key("end");
        JsonValues.write(out, value.end());
        out.key("planetIndex");
        out.number(value.planetIndex());
        out.key("planet");
        JsonValues.write(out, value.planet());
    }
}

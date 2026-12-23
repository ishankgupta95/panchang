package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.FestivalDay;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.Elements.FestivalType;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalDictEntry;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalTableMeta;
import io.github.ishankgupta95.panchang.types.FestivalTables.FestivalsFile;
import io.github.ishankgupta95.panchang.types.FestivalTables.PackedFestivalTableDay;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

public final class BuildFestivalsTable {
    private static final String DEFAULT_NOTE =
        "Pre-computed festival table. Eclipses are excluded because visibility is "
            + "location-dependent; use getUpcomingEclipses for those.";

    private BuildFestivalsTable() {
    }

    /** Dedups on the whole tuple: a description is not a function of the key (Raksha Bandhan's varies). */
    private static final class FestivalDictionary {
        final List<FestivalDictEntry> entries = new ArrayList<>();
        private final Map<FestivalDictEntry, Integer> index = new HashMap<>();

        int intern(FestivalDictEntry entry) {
            Integer seen = index.putIfAbsent(entry, entries.size());
            if (seen != null) {
                return seen;
            }
            entries.add(entry);
            return entries.size() - 1;
        }
    }

    /** Dictionary-encoded festival table for an inclusive year range; eclipses are dropped. */
    public static FestivalsFile buildFestivalsTable(
        Ephemeris ephemeris, Zones zones, BuildFestivalsTableOptions opts, BooleanSupplier shouldStop) {
        TableFile.validateYears(opts.startYear(), opts.endYear());
        TableFile.validateLanguages(opts.languages());

        Map<Integer, List<PackedFestivalTableDay>> years = new TreeMap<>();
        FestivalDictionary dict = new FestivalDictionary();

        for (long year = opts.startYear(); year <= opts.endYear(); year++) {
            years.put((int) year, buildYear(ephemeris, zones, (int) year, opts, dict, shouldStop));
        }

        return new FestivalsFile(
            new FestivalTableMeta(
                2,
                opts.referenceLocation(),
                opts.location().latitude(),
                opts.location().longitude(),
                opts.timezoneOffsetMinutes(),
                opts.ayanamsa().value(),
                opts.masaSystem().value(),
                opts.region().value(),
                opts.languages(),
                opts.startYear(),
                opts.endYear(),
                opts.generatedAt(),
                opts.note() == null ? DEFAULT_NOTE : opts.note()),
            dict.entries,
            years);
    }

    private static List<PackedFestivalTableDay> buildYear(Ephemeris ephemeris, Zones zones, int year,
        BuildFestivalsTableOptions opts, FestivalDictionary dict, BooleanSupplier shouldStop) {
        int offset = opts.timezoneOffsetMinutes();
        long westShift = Math.min(offset, 0) * 60_000L;
        long start = Timezones.utcDateMs(year, 0, 1) - westShift;
        long end = Timezones.utcDateMs(year, 11, 31) - westShift;

        List<Language> languages = opts.languages();
        List<List<FestivalDay>> runs = new ArrayList<>();
        for (Language language : languages) {
            YearlyListingOptions options = new YearlyListingOptions(
                Timezone.offset(offset), opts.ayanamsa(), opts.masaSystem(), language, opts.region());
            runs.add(Yearly.computeFestivalsInRange(
                ephemeris, zones, start, end, opts.location(), options, shouldStop));
        }

        int len = runs.get(0).size();
        for (int l = 1; l < runs.size(); l++) {
            if (runs.get(l).size() != len) {
                throw new PanchangException(
                    "language-run length mismatch for " + year + ": " + languages.get(0).value() + "=" + len + " "
                        + languages.get(l).value() + "=" + runs.get(l).size(),
                    PanchangErrorCode.INVALID_INPUT);
            }
        }

        // The dates sort as text here and in JavaScript alike.
        Map<String, List<Integer>> byDate = new TreeMap<>();
        for (int i = 0; i < len; i++) {
            FestivalDay base = runs.get(0).get(i);
            if (base.festival().type() == FestivalType.ECLIPSE) {
                continue;
            }

            Map<Language, String> name = new LinkedHashMap<>();
            Map<Language, String> description = new LinkedHashMap<>();
            for (int l = 0; l < runs.size(); l++) {
                FestivalInfo f = runs.get(l).get(i).festival();
                name.put(languages.get(l), f.name());
                if (f.description() != null && !f.description().isEmpty()) {
                    description.put(languages.get(l), f.description());
                }
            }

            FestivalDictEntry entry = new FestivalDictEntry(base.festival().key(), base.festival().type(), name,
                description.isEmpty() ? null : description);
            String dateKey = TableFile.toDateKey(base.date().toEpochMilli(), offset);
            byDate.computeIfAbsent(dateKey, key -> new ArrayList<>()).add(dict.intern(entry));
        }

        List<PackedFestivalTableDay> days = new ArrayList<>(byDate.size());
        byDate.forEach((date, festivals) -> days.add(new PackedFestivalTableDay(date, festivals)));
        return days;
    }
}

package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.MoonPhase;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Calendar.BuildMoonPhasesTableOptions;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseEvent;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseName;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseDictEntry;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhaseTableMeta;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.MoonPhasesFile;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.PackedMoonPhaseEvent;
import io.github.ishankgupta95.panchang.types.MoonPhaseTables.PackedMoonPhaseTableDay;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class BuildMoonPhasesTable {
    private static final String DEFAULT_NOTE =
        "Pre-computed Moon-phase table (new / first quarter / full / last quarter). Phases are "
            + "astronomical instants, the same worldwide; the date column is the instant mapped to "
            + "the table timezone. New moon = Amavasya, full moon = Purnima. These are precise "
            + "instants, distinct from the same-named tithis (which are ~24h windows). Times are ISO "
            + "UTC.";

    private BuildMoonPhasesTable() {
    }

    private static String phaseName(Language lang, MoonPhaseName phase) {
        boolean hindi = lang == Language.HI;
        return switch (phase) {
            case NEW -> hindi ? "अमावस्या" : "New Moon";
            case FIRST_QUARTER -> hindi ? "शुक्ल पक्ष अर्धचंद्र" : "First Quarter";
            case FULL -> hindi ? "पूर्णिमा" : "Full Moon";
            case LAST_QUARTER -> hindi ? "कृष्ण पक्ष अर्धचंद्र" : "Last Quarter";
        };
    }

    private static String phaseDesc(Language lang, MoonPhaseName phase) {
        boolean hindi = lang == Language.HI;
        return switch (phase) {
            case NEW -> hindi ? "अमावस्या: नया चंद्रमा।" : "New moon (Amavasya).";
            case FIRST_QUARTER -> hindi ? "शुक्ल पक्ष अर्धचंद्र।" : "First quarter: waxing half moon.";
            case FULL -> hindi ? "पूर्णिमा: पूर्ण चंद्रमा।" : "Full moon (Purnima).";
            case LAST_QUARTER -> hindi ? "कृष्ण पक्ष अर्धचंद्र।" : "Last quarter: waning half moon.";
        };
    }

    private static MoonPhaseDictEntry makeDictEntry(MoonPhaseName phase, List<Language> languages) {
        Map<Language, String> name = new LinkedHashMap<>();
        Map<Language, String> description = new LinkedHashMap<>();
        for (Language lang : languages) {
            name.put(lang, phaseName(lang, phase));
            description.put(lang, phaseDesc(lang, phase));
        }
        return new MoonPhaseDictEntry(phase, name, description);
    }

    /**
     * Moon-phases table for a time zone over an inclusive year range, bucketed by the local date each instant falls on.
     */
    public static MoonPhasesFile buildMoonPhasesTable(
        Ephemeris ephemeris, Zones zones, BuildMoonPhasesTableOptions opts) {
        int startYear = opts.startYear();
        int endYear = opts.endYear();
        TableFile.validateYears(startYear, endYear);
        TableFile.validateLanguages(opts.languages());
        int offset = opts.timezoneOffsetMinutes();
        Timezones.resolveUtcOffset(Timezone.offset(offset), 0, zones);

        Timezones.Window window = Timezones.paddedYearWindow(startYear, endYear);

        List<MoonPhaseEvent> events =
            MoonPhase.computeMoonPhasesInRange(ephemeris, window.startMs(), window.endMs());
        // An index into the dictionary is the phase's place in the enum.
        List<MoonPhaseDictEntry> dict = new ArrayList<>();
        for (MoonPhaseName phase : MoonPhaseName.values()) {
            dict.add(makeDictEntry(phase, opts.languages()));
        }

        Map<Integer, TreeMap<String, List<PackedMoonPhaseEvent>>> byYear = new TreeMap<>();
        for (int year = startYear; year <= endYear; year++) {
            byYear.put(year, new TreeMap<>());
        }

        for (MoonPhaseEvent ev : events) {
            long time = ev.time().toEpochMilli();
            String key = TableFile.toDateKey(time, offset);
            Map<String, List<PackedMoonPhaseEvent>> dateBuckets =
                byYear.get(Integer.parseInt(key.substring(0, 4)));
            if (dateBuckets != null) {
                dateBuckets.computeIfAbsent(key, date -> new ArrayList<>())
                    .add(new PackedMoonPhaseEvent(ev.phase().ordinal(), time));
            }
        }

        return new MoonPhasesFile(
            new MoonPhaseTableMeta(
                2,
                opts.referenceLocation(),
                offset,
                opts.languages(),
                startYear,
                endYear,
                opts.generatedAt(),
                opts.note() == null ? DEFAULT_NOTE : opts.note()),
            dict,
            TableFile.days(byYear, PackedMoonPhaseTableDay::new));
    }
}

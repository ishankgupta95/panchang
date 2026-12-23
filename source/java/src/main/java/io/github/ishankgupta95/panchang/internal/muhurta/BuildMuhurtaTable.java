package io.github.ishankgupta95.panchang.internal.muhurta;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.calendar.TableFile;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Muhurta.BuildMuhurtaTableOptions;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScore;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFactor;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaFile;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.MuhurtaTableMeta;
import io.github.ishankgupta95.panchang.types.MuhurtaTables.PackedMuhurtaTableDay;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

public final class BuildMuhurtaTable {
    private static final String DEFAULT_NOTE =
        "Pre-computed muhurta table for one occasion at one location. Scores are location- and "
            + "rule-dependent, so a table built for one place and rule says nothing about another.";

    private BuildMuhurtaTable() {
    }

    private static final class FactorDictionary {
        final List<MuhurtaFactor> entries = new ArrayList<>();
        private final Map<MuhurtaFactor, Integer> index = new HashMap<>();

        int intern(MuhurtaFactor f) {
            Integer seen = index.putIfAbsent(f, entries.size());
            if (seen != null) {
                return seen;
            }
            entries.add(f);
            return entries.size() - 1;
        }
    }

    /** Muhurta table for one rule, location and year range. */
    public static MuhurtaFile buildMuhurtaTable(
        Ephemeris ephemeris, Zones zones, BuildMuhurtaTableOptions opts, BooleanSupplier shouldStop) {
        MuhurtaRule rule = opts.rule();
        GeoLocation location = opts.location();
        int offset = opts.timezoneOffsetMinutes();

        Validation.validateLocation(location);
        TableFile.validateYears(opts.startYear(), opts.endYear());

        FactorDictionary dict = new FactorDictionary();
        Map<Integer, List<PackedMuhurtaTableDay>> years = new TreeMap<>();

        for (long next = opts.startYear(); next <= opts.endYear(); next++) {
            int year = (int) next;
            long start = Timezones.utcDateMs(year, 0, 1) - offset * 60_000L;
            // The largest int has no next year.
            int after = (int) Math.min(next + 1, Integer.MAX_VALUE);
            long end = Timezones.utcDateMs(after, 0, 1) - 1 - offset * 60_000L;
            Validation.validateLocalYearWindow(year, start, end);

            MuhurtaScoreOptions options = new MuhurtaScoreOptions(
                Timezone.offset(offset), opts.ayanamsa(), opts.language(), opts.masaSystem(), true);
            List<MuhurtaScore> scored =
                Engine.scoreOnlyCivilDays(ephemeris, zones, rule, start, end, location, options, shouldStop);

            // The dictionary is filled from the best day down, before the days are put in order.
            List<PackedMuhurtaTableDay> days = new ArrayList<>();
            for (MuhurtaScore day : scored) {
                if (!opts.includeFailures() && !day.passes()) {
                    continue;
                }
                days.add(new PackedMuhurtaTableDay(
                    TableFile.toDateKey(day.date().toEpochMilli(), offset),
                    day.score(),
                    day.passes() ? 1 : 0,
                    day.factors().stream().map(dict::intern).toList()));
            }
            days.sort(Comparator.comparing(PackedMuhurtaTableDay::date));
            years.put(year, days);
        }

        return new MuhurtaFile(
            new MuhurtaTableMeta(
                2,
                rule.occasion(),
                opts.referenceLocation(),
                location.latitude(),
                location.longitude(),
                offset,
                opts.ayanamsa().value(),
                opts.masaSystem().value(),
                opts.startYear(),
                opts.endYear(),
                opts.includeFailures(),
                opts.generatedAt(),
                opts.note() == null ? DEFAULT_NOTE : opts.note(),
                rule.name()),
            dict.entries,
            years);
    }
}

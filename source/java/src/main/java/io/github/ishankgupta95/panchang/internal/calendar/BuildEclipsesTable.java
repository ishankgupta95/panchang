package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Calendar.BuildEclipsesTableOptions;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseSutak;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseTableEntryRaw;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipseTableMeta;
import io.github.ishankgupta95.panchang.types.EclipseTables.EclipsesFile;
import io.github.ishankgupta95.panchang.types.EclipseTables.RawEclipseTableDay;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.EclipseKind;
import io.github.ishankgupta95.panchang.types.Elements.EclipseSubtype;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

public final class BuildEclipsesTable {
    private static final String DEFAULT_NOTE =
        "Pre-computed eclipse table. Includes every eclipse observable from the reference "
            + "location during any phase (eclipsed body above the horizon between first and last "
            + "contact), so an eclipse already in progress at moon/sunrise or moon/sunset is listed. "
            + "`visibleAtPeak` flags whether the peak itself is observable. Solar eclipses carry the "
            + "subtype seen locally. The sutak window is present only for eclipses that warrant it: "
            + "visible solar (all subtypes) and visible umbral lunar (partial/total). Penumbral "
            + "lunar eclipses carry no sutak and are not religiously observed (reference almanac / "
            + "pandit consensus). Times are ISO UTC.";

    private BuildEclipsesTable() {
    }

    private static String kindNoun(Language lang, EclipseKind kind) {
        boolean hindi = lang == Language.HI;
        return switch (kind) {
            case SOLAR -> hindi ? "सूर्य ग्रहण" : "Solar Eclipse";
            case LUNAR -> hindi ? "चंद्र ग्रहण" : "Lunar Eclipse";
        };
    }

    private static String subtypeAdj(Language lang, EclipseSubtype subtype) {
        boolean hindi = lang == Language.HI;
        return switch (subtype) {
            case TOTAL -> hindi ? "पूर्ण" : "Total";
            case PARTIAL -> hindi ? "आंशिक" : "Partial";
            case ANNULAR -> hindi ? "वलयाकार" : "Annular";
            case PENUMBRAL -> hindi ? "उपच्छाया" : "Penumbral";
        };
    }

    private static String localizedName(EclipseKind kind, EclipseSubtype subtype, Language lang) {
        return subtypeAdj(lang, subtype) + " " + kindNoun(lang, kind);
    }

    private static String localizedDescription(
        EclipseKind kind, EclipseSubtype subtype, double obscuration, Language lang) {
        String name = localizedName(kind, subtype, lang);
        if (subtype == EclipseSubtype.PENUMBRAL) {
            return name + (lang == Language.HI
                ? ": केवल उपच्छाया छाया; सूतक नहीं।"
                : ": penumbral shadow only; no sutak.");
        }
        String pct = JsNum.toText(JsNum.round(obscuration * 100));
        return name + ": " + pct + (lang == Language.HI ? "% ग्रास।" : "% obscuration.");
    }

    private static String iso(Instant instant) {
        return JsNum.isoString(instant.toEpochMilli());
    }

    private static EclipseTableEntryRaw makeEntry(EclipseInfo e, boolean anyPhaseVisible, List<Language> languages) {
        EclipseKind kind = e.kind();
        EclipseSubtype subtype = e.subtype();

        Map<Language, String> name = new LinkedHashMap<>();
        Map<Language, String> description = new LinkedHashMap<>();
        for (Language lang : languages) {
            name.put(lang, localizedName(kind, subtype, lang));
            description.put(lang, localizedDescription(kind, subtype, e.obscuration(), lang));
        }

        boolean sutak = anyPhaseVisible && subtype != EclipseSubtype.PENUMBRAL
            && e.sutakStart() != null && e.sutakEnd() != null;
        return new EclipseTableEntryRaw(
            name,
            kind,
            subtype,
            iso(e.start()),
            iso(e.peak()),
            iso(e.end()),
            e.obscuration(),
            e.magnitude(),
            anyPhaseVisible,
            e.visibleFromLocation(),
            description,
            sutak ? new EclipseSutak(iso(e.sutakStart()), iso(e.sutakEnd())) : null);
    }

    /** Eclipse table for a location over an inclusive year range, bucketed by local peak date. */
    public static EclipsesFile buildEclipsesTable(
        Ephemeris ephemeris, Zones zones, BuildEclipsesTableOptions opts, BooleanSupplier shouldStop) {
        int startYear = opts.startYear();
        int endYear = opts.endYear();
        TableFile.validateYears(startYear, endYear);
        TableFile.validateLanguages(opts.languages());
        int offset = opts.timezoneOffsetMinutes();
        Timezones.resolveUtcOffset(Timezone.offset(offset), 0, zones);

        Timezones.Window window = Timezones.paddedYearWindow(startYear, endYear);

        GeoLocation location = opts.location();
        List<EclipseInfo> eclipses =
            Yearly.computeEclipsesInRange(ephemeris, window.startMs(), window.endMs(), location, shouldStop);

        Map<Integer, TreeMap<String, List<EclipseTableEntryRaw>>> byYear = new TreeMap<>();
        for (int year = startYear; year <= endYear; year++) {
            byYear.put(year, new TreeMap<>());
        }

        for (EclipseInfo e : eclipses) {
            boolean anyPhase = Eclipse.isEclipseVisibleAnyPhase(ephemeris, e, location);
            if (opts.visibleOnly() && !anyPhase) {
                continue;
            }
            String key = TableFile.toDateKey(e.peak().toEpochMilli(), offset);
            Map<String, List<EclipseTableEntryRaw>> dateBuckets =
                byYear.get(Integer.parseInt(key.substring(0, 4)));
            if (dateBuckets != null) {
                dateBuckets.computeIfAbsent(key, date -> new ArrayList<>())
                    .add(makeEntry(e, anyPhase, opts.languages()));
            }
        }

        return new EclipsesFile(
            new EclipseTableMeta(
                opts.referenceLocation(),
                location.latitude(),
                location.longitude(),
                offset,
                opts.visibleOnly(),
                opts.languages(),
                startYear,
                endYear,
                opts.generatedAt(),
                opts.note() == null ? DEFAULT_NOTE : opts.note()),
            TableFile.days(byYear, RawEclipseTableDay::new));
    }
}

package io.github.ishankgupta95.panchang.internal.muhurta;

import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.Moon;
import io.github.ishankgupta95.panchang.internal.core.Bhadra;
import io.github.ishankgupta95.panchang.internal.core.Nakshatra;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.internal.utils.Search;
import io.github.ishankgupta95.panchang.internal.utils.Search.ElementAngle;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.types.Elements.DailyKaranaInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyNakshatraInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyTithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.DailyYogaInfo;
import io.github.ishankgupta95.panchang.types.Elements.EclipseInfo;
import io.github.ishankgupta95.panchang.types.Elements.EclipseKind;
import io.github.ishankgupta95.panchang.types.Elements.EclipseSubtype;
import io.github.ishankgupta95.panchang.types.Elements.TimePeriod;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaWindowRule;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Results.DailyAngas;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.LongToDoubleFunction;
import java.util.function.LongToIntFunction;

public final class Windows {
    private static final long HOUR_MS = 3_600_000;
    private static final double MIN_WINDOW_MS = 5 * 60_000;
    /** The day's tithis and nakshatras are listed as starting this long after the one before ends. */
    private static final double SEAM_MS = 1;
    private static final int MAGHA = 9;
    private static final int MULA = 18;
    private static final int REVATI = 26;
    private static final int PURNIMA = 14;

    private Windows() {
    }

    /** Milliseconds, as doubles: a rule can ask for any share of the day, even one that is not a number. */
    private record Span(double start, double end) {
    }

    private static Span spanOf(Instant start, Instant end) {
        return new Span(start.toEpochMilli(), end.toEpochMilli());
    }

    /** Sorted, disjoint spans in, sorted, disjoint spans out. */
    private static List<Span> overlap(List<Span> a, List<Span> b) {
        List<Span> out = new ArrayList<>();
        for (Span one : a) {
            for (Span other : b) {
                double start = Math.max(one.start, other.start);
                double end = Math.min(one.end, other.end);
                if (end > start) {
                    out.add(new Span(start, end));
                }
            }
        }
        return out;
    }

    private static List<Span> without(List<Span> spans, Span cut) {
        List<Span> out = new ArrayList<>();
        for (Span span : spans) {
            double before = Math.min(span.end, cut.start);
            double after = Math.max(span.start, cut.end);
            if (before > span.start) {
                out.add(new Span(span.start, before));
            }
            if (span.end > after) {
                out.add(new Span(after, span.end));
            }
        }
        return out;
    }

    private static List<Span> joined(List<Span> spans) {
        List<Span> out = new ArrayList<>();
        for (Span span : spans) {
            Span last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && span.start - last.end <= SEAM_MS) {
                out.set(out.size() - 1, new Span(last.start, Math.max(last.end, span.end)));
            } else {
                out.add(span);
            }
        }
        return out;
    }

    /**
     * The first quarter of Magha and Mula and the last of Revati, as quarters of the time the Moon spends in the
     * nakshatra.
     */
    private static List<Span> gandantaSpans(Ephemeris ephemeris, DailyPanchangResult p, AyanamsaType ayanamsa) {
        List<Span> out = new ArrayList<>();
        long dayEnd = p.sun().nextRise().toEpochMilli();
        for (DailyNakshatraInfo nakshatra : p.angas().nakshatras()) {
            int index = nakshatra.index();
            if (index != MAGHA && index != MULA && index != REVATI) {
                continue;
            }
            long start = nakshatra.startTime().toEpochMilli();
            long end = nakshatra.endTime().toEpochMilli();
            if (end >= dayEnd) {
                LongToDoubleFunction getMoon = ms -> Moon.getSiderealMoonLongitude(ephemeris, ms, ayanamsa);
                LongToIntFunction indexAt = ms -> Nakshatra.getNakshatraIndexAtTime(ms, getMoon);
                if (indexAt.applyAsInt(dayEnd) == index) {
                    end = Search.findTransitionTime(dayEnd, dayEnd + 36 * HOUR_MS, index, indexAt,
                        Search.STANDARD_PRECISION, new ElementAngle(getMoon, Constants.NAKSHATRA_SPAN));
                }
            }
            long quarter = Math.floorDiv(end - start, 4L);
            out.add(index == REVATI ? new Span(end - quarter, end) : new Span(start, start + quarter));
        }
        return out;
    }

    /** One tithi, nakshatra, yoga or karana of the day: each has its own type in the result. */
    private record Element(int index, Instant start, Instant end) {
        static Element of(DailyTithiInfo e) {
            return new Element(e.index(), e.startTime(), e.endTime());
        }

        static Element of(DailyNakshatraInfo e) {
            return new Element(e.index(), e.startTime(), e.endTime());
        }

        static Element of(DailyYogaInfo e) {
            return new Element(e.index(), e.startTime(), e.endTime());
        }

        static Element of(DailyKaranaInfo e) {
            return new Element(e.index(), e.startTime(), e.endTime());
        }
    }

    /** The time of the wanted ones within the Hindu day. */
    private static List<Span> spansOf(DailyPanchangResult p, List<Element> elements, IntPredicate wanted) {
        double rise = p.sun().rise().toEpochMilli();
        double dayEnd = p.sun().nextRise().toEpochMilli();
        return elements.stream().filter(e -> wanted.test(e.index)).map(e -> new Span(
            Math.max(rise, e.start.toEpochMilli()), Math.min(dayEnd, e.end.toEpochMilli()))).toList();
    }

    /**
     * The stretches of the Hindu day that {@code window} allows, in time order; needs a day built with its end times.
     */
    public static List<TimePeriod> muhurtaWindows(
        Ephemeris ephemeris, DailyPanchangResult p, MuhurtaWindowRule window, AyanamsaType ayanamsa) {
        double rise = p.sun().rise().toEpochMilli();
        double set = p.sun().set().toEpochMilli();
        double dayEnd = p.sun().nextRise().toEpochMilli();
        DailyAngas angas = p.angas();

        double close = window.daylightShare() == null
            ? dayEnd : Math.min(dayEnd, rise + Math.floor((set - rise) * window.daylightShare()));
        List<Span> spans = List.of(new Span(rise, close));
        if (window.nakshatras() != null) {
            spans = overlap(spans, spansOf(
                p, angas.nakshatras().stream().map(Element::of).toList(), window.nakshatras()::contains));
        }
        if (window.tithis() != null) {
            spans = overlap(spans, spansOf(
                p, angas.tithis().stream().map(Element::of).toList(), window.tithis()::contains));
        }

        List<Element> karanas = angas.karanas().stream().map(Element::of).toList();
        List<Span> cuts = new ArrayList<>(spansOf(
            p, angas.yogas().stream().map(Element::of).toList(), window.excludeYogas()::contains));
        if (window.excludeVishti()) {
            cuts.addAll(spansOf(p, karanas, Bhadra::isVishtiKarana));
        }
        if (window.excludeFixedKaranas()) {
            cuts.addAll(spansOf(p, karanas, i -> i == 0 || i > 56));
        }
        if (window.excludeGandanta()) {
            cuts.addAll(gandantaSpans(ephemeris, p, ayanamsa));
        }
        Span night = new Span(set, dayEnd);
        if (p.eclipse() != null) {
            if (p.eclipse().subtype() != EclipseSubtype.PENUMBRAL) {
                // The Sun is up by day and the full Moon by night: the rest of the eclipse is not seen here.
                Span up = p.eclipse().kind() == EclipseKind.SOLAR ? new Span(rise, set) : night;
                cuts.addAll(overlap(List.of(spanOf(p.eclipse().start(), p.eclipse().end())), List.of(up)));
            }
        } else if (angas.tithis().stream().anyMatch(tithi -> tithi.index() == PURNIMA)) {
            // One that peaks after the Moon has set is the next day's eclipse, though the Moon sets in it.
            long next = p.sun().nextRise().toEpochMilli();
            EclipseInfo lunar =
                Eclipse.getEclipseDuringDay(ephemeris, next, next + 6 * HOUR_MS, p.location(), Language.EN);
            if (lunar != null && lunar.subtype() != EclipseSubtype.PENUMBRAL) {
                cuts.addAll(overlap(List.of(spanOf(lunar.start(), lunar.end())), List.of(night)));
            }
        }
        for (Span cut : cuts) {
            spans = without(spans, cut);
        }

        double latestStart = window.latestStartHours() == null
            ? dayEnd : rise + Math.floor(window.latestStartHours() * HOUR_MS);
        int offsetMinutes = p.timezone().offsetMinutes();
        return joined(spans).stream()
            .filter(span -> span.end - span.start >= MIN_WINDOW_MS && span.start <= latestStart)
            .map(span -> {
                long start = JsNum.timeClip(span.start);
                long end = JsNum.timeClip(span.end);
                return new TimePeriod(Instant.ofEpochMilli(start), Instant.ofEpochMilli(end),
                    Timezones.formatInZone(start, offsetMinutes), Timezones.formatInZone(end, offsetMinutes));
            })
            .toList();
    }
}

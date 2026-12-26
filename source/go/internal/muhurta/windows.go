package muhurta

import (
	"math"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/astronomy"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/core"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/jsnum"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/utils"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

const (
	hourMs      int64 = 3_600_000
	minWindowMs int64 = 5 * 60_000
	// seamMs is how long after the one before ends that the day's tithis and
	// nakshatras are listed as starting.
	seamMs int64 = 1
	magha        = 9
	mula         = 18
	revati       = 26
)

type span struct{ start, end int64 }

// segment is an anga of the day with its own times, not cut to the day.
type segment struct {
	index int
	span
}

func segmentsOf[T any](list []T, of func(*T) (int, *types.JSDate, *types.JSDate)) []segment {
	out := make([]segment, len(list))
	for i := range list {
		index, start, end := of(&list[i])
		out[i] = segment{index, span{start.Ms(), end.Ms()}}
	}
	return out
}

func tithiSegments(p *types.DailyPanchangResult) []segment {
	return segmentsOf(p.Angas.Tithis, func(e *types.DailyTithiInfo) (int, *types.JSDate, *types.JSDate) {
		return e.Index, e.StartTime, e.EndTime
	})
}

func nakshatraSegments(p *types.DailyPanchangResult) []segment {
	return segmentsOf(p.Angas.Nakshatras, func(e *types.DailyNakshatraInfo) (int, *types.JSDate, *types.JSDate) {
		return e.Index, e.StartTime, e.EndTime
	})
}

func yogaSegments(p *types.DailyPanchangResult) []segment {
	return segmentsOf(p.Angas.Yogas, func(e *types.DailyYogaInfo) (int, *types.JSDate, *types.JSDate) {
		return e.Index, e.StartTime, e.EndTime
	})
}

func karanaSegments(p *types.DailyPanchangResult) []segment {
	return segmentsOf(p.Angas.Karanas, func(e *types.DailyKaranaInfo) (int, *types.JSDate, *types.JSDate) {
		return e.Index, e.StartTime, e.EndTime
	})
}

// overlap takes and gives sorted, disjoint spans.
func overlap(a, b []span) []span {
	var out []span
	for _, x := range a {
		for _, y := range b {
			if s := (span{max(x.start, y.start), min(x.end, y.end)}); s.end > s.start {
				out = append(out, s)
			}
		}
	}
	return out
}

func without(spans []span, cut span) []span {
	var out []span
	for _, s := range spans {
		if end := min(s.end, cut.start); end > s.start {
			out = append(out, span{s.start, end})
		}
		if start := max(s.start, cut.end); s.end > start {
			out = append(out, span{start, s.end})
		}
	}
	return out
}

func joined(spans []span) []span {
	var out []span
	for _, s := range spans {
		if n := len(out); n > 0 && s.start-out[n-1].end <= seamMs {
			out[n-1].end = max(out[n-1].end, s.end)
		} else {
			out = append(out, s)
		}
	}
	return out
}

// gandantaSpans are the first quarter of Magha and Mula and the last of Revati,
// as quarters of the time the Moon spends in the nakshatra.
func gandantaSpans(eph *astronomy.EphemerisCtx, p *types.DailyPanchangResult, ayanamsa types.AyanamsaType) ([]span, error) {
	var out []span
	dayEnd := p.Sun.NextRise.Ms()
	for _, n := range nakshatraSegments(p) {
		if n.index != magha && n.index != mula && n.index != revati {
			continue
		}
		end := n.end
		if end >= dayEnd {
			var failed error
			getMoon := func(ms int64) float64 {
				longitude, err := astronomy.GetSiderealMoonLongitude(eph, ms, ayanamsa)
				if err != nil {
					failed = err
				}
				return longitude
			}
			indexAt := func(ms int64) int { return core.GetNakshatraIndexAtTime(ms, getMoon) }
			if indexAt(dayEnd) == n.index {
				var err error
				end, err = utils.FindTransitionTime(dayEnd, dayEnd+36*hourMs, n.index, indexAt,
					utils.StandardPrecision.MaxIterations, utils.StandardPrecision.ToleranceMs,
					&utils.ElementAngle{AngleAt: getMoon, SpanDeg: utils.NakshatraSpan})
				if err != nil {
					return nil, err
				}
			}
			if failed != nil {
				return nil, failed
			}
		}
		quarter := (end - n.start) / 4
		if n.index == revati {
			out = append(out, span{end - quarter, end})
		} else {
			out = append(out, span{n.start, n.start + quarter})
		}
	}
	return out, nil
}

// floorMs stops well past the range of a Date: converting a NaN or a huge float64
// to an int64 gives a different number on each processor.
func floorMs(ms float64) int64 {
	const most = 1e17
	if math.IsNaN(ms) {
		return -most
	}
	return int64(math.Floor(math.Max(-most, math.Min(most, ms))))
}

// muhurtaWindows are the stretches of the Hindu day that window allows, in time
// order and never nil; it needs a day built with its end times.
func muhurtaWindows(eph *astronomy.EphemerisCtx, p *types.DailyPanchangResult, window *MuhurtaWindowRule,
	ayanamsa types.AyanamsaType,
) ([]types.TimePeriod, error) {
	rise, set, dayEnd := p.Sun.Rise.Ms(), p.Sun.Set.Ms(), p.Sun.NextRise.Ms()
	spansOf := func(list []segment, wanted func(index int) bool) []span {
		var out []span
		for _, e := range list {
			if wanted(e.index) {
				out = append(out, span{max(rise, e.start), min(dayEnd, e.end)})
			}
		}
		return out
	}
	in := func(list []int) func(int) bool {
		return func(index int) bool { return containsInt(list, index) }
	}

	end := dayEnd
	if window.DaylightShare != nil {
		end = min(dayEnd, rise+floorMs(float64(set-rise)**window.DaylightShare))
	}
	spans := []span{{rise, end}}
	if window.Nakshatras != nil {
		spans = overlap(spans, spansOf(nakshatraSegments(p), in(window.Nakshatras)))
	}
	if window.Tithis != nil {
		spans = overlap(spans, spansOf(tithiSegments(p), in(window.Tithis)))
	}

	var cuts []span
	if len(window.ExcludeYogas) > 0 {
		cuts = append(cuts, spansOf(yogaSegments(p), in(window.ExcludeYogas))...)
	}
	if window.ExcludeVishti {
		cuts = append(cuts, spansOf(karanaSegments(p), core.IsVishtiKarana)...)
	}
	if window.ExcludeFixedKaranas {
		cuts = append(cuts, spansOf(karanaSegments(p), func(i int) bool { return i == 0 || i > 56 })...)
	}
	if window.ExcludeGandanta {
		gandanta, err := gandantaSpans(eph, p, ayanamsa)
		if err != nil {
			return nil, err
		}
		cuts = append(cuts, gandanta...)
	}
	cutEclipse := func(kind types.EclipseKind, subtype types.EclipseSubtype, start, end int64) {
		if subtype == types.EclipsePenumbral {
			return
		}
		// The Sun is up by day and the full Moon by night: the rest of the
		// eclipse is not seen here.
		up := span{set, dayEnd}
		if kind == types.EclipseSolar {
			up = span{rise, set}
		}
		cuts = append(cuts, overlap([]span{{start, end}}, []span{up})...)
	}
	if e := p.Eclipse; e != nil {
		cutEclipse(e.Kind, e.Subtype, e.Start.Ms(), e.End.Ms())
	} else if len(spansOf(tithiSegments(p), func(i int) bool { return i == 14 })) > 0 {
		// One that peaks after the Moon has set is the next day's eclipse,
		// though the Moon sets in it.
		if e, ok := astronomy.GetEclipseDuringDay(eph, dayEnd, dayEnd+6*hourMs, p.Location, types.LanguageEn,
			astronomy.DirectLongitudes(eph)); ok {
			cutEclipse(e.Kind, e.Subtype, e.StartMs.Ms(), e.EndMs.Ms())
		}
	}
	for _, cut := range cuts {
		spans = without(spans, cut)
	}

	latestStart := dayEnd
	if window.LatestStartHours != nil {
		latestStart = rise + floorMs(*window.LatestStartHours*float64(hourMs))
	}
	out := []types.TimePeriod{}
	for _, s := range joined(spans) {
		if s.end-s.start < minWindowMs || s.start > latestStart {
			continue
		}
		if !jsnum.TimeClip(float64(s.end)) {
			return nil, types.Codef(types.ErrInvalidDate, "Invalid Date: Invalid Date")
		}
		out = append(out, types.TimePeriod{
			Start:      types.Date(s.start),
			End:        types.Date(s.end),
			StartLocal: utils.FormatInZone(s.start, p.Timezone.OffsetMinutes),
			EndLocal:   utils.FormatInZone(s.end, p.Timezone.OffsetMinutes),
		})
	}
	return out, nil
}

package calendar

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"math"
	"os"
	"reflect"
	"sort"
	"strconv"
	"strings"
	"testing"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/astronomy"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/core"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/utils"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

var (
	pune         = types.GeoLocation{Latitude: 18.5204, Longitude: 73.8567}
	longyearbyen = types.GeoLocation{Latitude: 78.2232, Longitude: 15.6267}
	istOptions   = YearlyListingOptions{Timezone: types.TimezoneOffset(330)}
)

func TestBisectionMidpointIsFloorDivision(t *testing.T) {
	const seed uint32 = 0x5eed_1912
	state := seed
	next := func() int64 {
		state = state*1664525 + 1013904223
		high := int64(int32(state))
		state = state*1664525 + 1013904223
		return high*1000 + int64((state>>16)%1000)
	}

	shiftVsFloat, divVsFloat := 0, 0
	const n = 200_000
	for i := 0; i < n; i++ {
		lo, hi := next(), next()
		if lo > hi {
			lo, hi = hi, lo
		}
		sum := lo + hi
		want := int64(math.Floor(float64(sum) / 2))
		if got := sum >> 1; got != want {
			shiftVsFloat++
		}
		if got := sum / 2; got != want {
			divVsFloat++
		}
	}
	if shiftVsFloat != 0 {
		t.Errorf("(lo+hi)>>1 disagreed with Math.floor((lo+hi)/2) on %d of %d samples",
			shiftVsFloat, n)
	}
	if divVsFloat == 0 {
		t.Fatalf("(lo+hi)/2 agreed with the floor form on all %d samples: the sweep "+
			"no longer covers negative odd sums, so the shift's correctness is untested", n)
	}
	t.Logf("seed %#x: the truncating spelling (lo+hi)/2 differs from Math.floor on "+
		"%d of %d samples (%.1f%%); the shipped shift differs on 0",
		seed, divVsFloat, n, 100*float64(divVsFloat)/float64(n))
}

func TestPre1970TransitsAreNegativeAndOdd(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	sankrantis, err := ComputeSankrantisForYear(context.Background(), ctx, 1912, pune, istOptions)
	if err != nil {
		t.Fatalf("1912 sankrantis: %v", err)
	}
	negative, odd := 0, 0
	for _, s := range sankrantis {
		if s.Moment.Ms() < 0 {
			negative++
		}
		if s.Moment.Ms()%2 != 0 {
			odd++
		}
	}
	if negative != len(sankrantis) {
		t.Errorf("want all %d 1912 transits negative, got %d", len(sankrantis), negative)
	}
	if odd == 0 {
		t.Error("no 1912 transit landed on an odd millisecond: the bisection's " +
			"rounding direction is not exercised by this year")
	}
	t.Logf("1912: %d transits, %d negative, %d on an odd millisecond",
		len(sankrantis), negative, odd)
}

func TestSankrantisAreTwelvePerYear(t *testing.T) {
	for _, year := range []int{1912, 1999, 2000, 2025, 2026, 2027, 2028, 2029, 2088, 2100} {
		ctx := &astronomy.EphemerisCtx{}
		got, err := ComputeSankrantisForYear(context.Background(), ctx, year, pune, istOptions)
		if err != nil {
			t.Fatalf("%d: %v", year, err)
		}
		if len(got) != 12 {
			t.Errorf("%d: want 12 sankrantis, got %d", year, len(got))
			continue
		}
		seen := map[int]bool{}
		for i, s := range got {
			if s.Rashi < 0 || s.Rashi > 11 {
				t.Errorf("%d sankranti[%d]: rashi %d out of range", year, i, s.Rashi)
			}
			if seen[s.Rashi] {
				t.Errorf("%d: rashi %d transited twice", year, s.Rashi)
			}
			seen[s.Rashi] = true
			if i > 0 && got[i-1].Moment.Ms() >= s.Moment.Ms() {
				t.Errorf("%d: transit %d is not after transit %d", year, i, i-1)
			}
			if s.RashiName == "" {
				t.Errorf("%d sankranti[%d]: empty rashi name", year, i)
			}
		}
	}
}

func TestSankrantiDateIsTheObservanceDayNotTheTransitDay(t *testing.T) {
	same, next, other := 0, 0, 0
	for _, year := range []int{2025, 2026, 2027, 2028, 2029} {
		ctx := &astronomy.EphemerisCtx{}
		got, err := ComputeSankrantisForYear(context.Background(), ctx, year, pune, istOptions)
		if err != nil {
			t.Fatalf("%d: %v", year, err)
		}
		for _, s := range got {
			local := types.Date(s.Moment.Ms() + 330*60_000)
			transitDay := types.DateUTC(local.UTCFullYear(), local.UTCMonth(), local.UTCDate())
			switch s.Date.Ms() - transitDay.Ms() {
			case 0:
				same++
			case dayMs:
				next++
			default:
				other++
				t.Errorf("%s: observance day is %s, %d ms from the transit's own day",
					s.RashiName, s.Date.ISOString()[:10], s.Date.Ms()-transitDay.Ms())
			}
		}
	}
	if other != 0 {
		t.Errorf("%d transits landed neither on their own day nor the next", other)
	}
	if next == 0 {
		t.Error("no transit in 2025-2029 at Pune moved to the next sunrise's day: " +
			"the night-transit arm of the almanac's rule is not exercised, so an " +
			"inversion of it would pass here")
	}
	t.Logf("Pune 2025-2029: %d transits observed on their own civil day, %d moved "+
		"to the next sunrise's day", same, next)
}

func TestIsPolarRiseSetErrorClassifiesOnlyTheTwoSentinels(t *testing.T) {
	for _, code := range types.AllErrorCodes {
		err := types.NewPanchangError("synthetic", code)
		want := code == types.ErrNoSunrise || code == types.ErrNoSunset
		if got := isPolarRiseSetError(err); got != want {
			t.Errorf("isPolarRiseSetError(%s) = %v, want %v", code, got, want)
		}
	}
	if isPolarRiseSetError(errors.New("plain")) {
		t.Error("a plain error must not classify as a polar rise/set error")
	}
	if isPolarRiseSetError(nil) {
		t.Error("nil must not classify as a polar rise/set error")
	}
}

func TestSankrantiAnchorReachesOnlyTheTwoSentinels(t *testing.T) {
	sentinels, others := 0, 0
	for _, year := range []int{2025, 2026} {
		ctx := &astronomy.EphemerisCtx{}
		got, err := ComputeSankrantisForYear(context.Background(), ctx, year, longyearbyen,
			YearlyListingOptions{Timezone: types.TimezoneOffset(60)})
		if err != nil {
			t.Fatalf("%d: %v", year, err)
		}
		for _, s := range got {
			if _, err := sankrantiAnchor(ctx, s.Moment.Ms(), longyearbyen); err != nil {
				if isPolarRiseSetError(err) {
					sentinels++
				} else {
					others++
					t.Errorf("sankrantiAnchor returned a non-sentinel error: %v", err)
				}
			}
		}
	}
	if sentinels == 0 {
		t.Fatal("no sankranti anchor failed at Longyearbyen across 2025-2026: the " +
			"bare-catch arm is not exercised, so its behaviour is untested")
	}
	if others != 0 {
		t.Errorf("%d non-sentinel errors reached the bare catch", others)
	}
	t.Logf("Longyearbyen 2025-2026: %d anchor failures, all of them one of the two "+
		"D7 sentinels; %d were anything else", sentinels, others)
}

func TestMaxStepsIsARealDivision(t *testing.T) {
	shortfalls := 0
	for spanDays := 1; spanDays <= 4000; spanDays++ {
		want := int(math.Ceil(float64(spanDays)/20)) + 50
		if naive := spanDays/20 + 50; naive != want {
			shortfalls++
		}
	}
	if shortfalls == 0 {
		t.Fatal("integer division agreed with the ceiling form on every span: " +
			"the hazard this test guards has stopped being reachable")
	}
	t.Logf("integer division would take maxSteps one step short on %d of 4000 spans",
		shortfalls)

	for _, days := range []int64{1, 19, 20, 21, 365, 366, 3653} {
		startMs := types.DateUTC(2025, 0, 1).Ms()
		endMs := startMs + days*dayMs - 1
		got := int(math.Ceil(float64(endMs-startMs)/float64(24*3600_000))) + 1
		if want := int(days) + 1; got != want {
			t.Errorf("spanDays for a %d-day range: want %d, got %d", days, want, got)
		}
	}
}

func TestLocalYearWindowIsTheLastMillisecondOfTheYear(t *testing.T) {
	for _, year := range []int{1912, 2025, 2088, 2100} {
		startMs, endMs, err := utils.LocalYearWindow(year, types.TimezoneOffset(330))
		if err != nil {
			t.Fatalf("%d: %v", year, err)
		}
		wantStart := types.DateUTC(year, 0, 1).Ms() - 330*60_000
		wantEnd := types.DateUTC(year, 11, 31).Ms() + 86_399_999 - 330*60_000
		if startMs != wantStart {
			t.Errorf("%d start: want %d, got %d", year, wantStart, startMs)
		}
		if endMs != wantEnd {
			t.Errorf("%d end: want %d, got %d", year, wantEnd, endMs)
		}
		local := types.Date(endMs + 330*60_000)
		if local.UTCFullYear() != year || local.UTCMonth() != 11 || local.UTCDate() != 31 ||
			local.UTCHours() != 23 || local.UTCMinutes() != 59 {
			t.Errorf("%d end is %s local, want the last minute of Dec 31",
				year, types.Date(endMs+330*60_000).ISOString())
		}
	}
}

func TestEmptyListingsMarshalAsArrays(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	startMs := types.DateUTC(2025, 5, 10).Ms()

	festivals, err := ComputeFestivalsInRange(context.Background(), ctx, startMs, startMs, pune, istOptions)
	if err != nil {
		t.Fatalf("festivals: %v", err)
	}
	eclipses, err := ComputeEclipsesInRange(context.Background(), ctx, startMs, startMs, pune)
	if err != nil {
		t.Fatalf("eclipses: %v", err)
	}
	if len(eclipses) != 0 {
		t.Fatalf("expected no eclipse on 2025-06-10, got %d", len(eclipses))
	}
	empty, err := ComputeEkadashiDatesForYear(context.Background(), ctx, 2025, pune, istOptions)
	if err != nil {
		t.Fatalf("ekadashi: %v", err)
	}

	for name, v := range map[string]any{
		"eclipses":  eclipses,
		"festivals": festivals,
	} {
		b, err := json.Marshal(v)
		if err != nil {
			t.Fatalf("%s: %v", name, err)
		}
		if string(b) == "null" {
			t.Errorf("%s marshalled as null; JavaScript writes [] (docs/porting.md §1.9)", name)
		}
	}
	if len(empty) == 0 {
		b, _ := json.Marshal(empty)
		if string(b) == "null" {
			t.Error("ekadashi marshalled as null")
		}
	}
}

func TestEclipsesInRangeIsSortedAndStable(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	startMs, endMs, err := utils.LocalYearWindow(2025, types.TimezoneOffset(330))
	if err != nil {
		t.Fatal(err)
	}
	got, err := ComputeEclipsesInRange(context.Background(), ctx, startMs, endMs, pune)
	if err != nil {
		t.Fatalf("eclipses: %v", err)
	}
	for i := 1; i < len(got); i++ {
		if got[i-1].PeakMs.Ms() > got[i].PeakMs.Ms() {
			t.Errorf("eclipse %d peaks before eclipse %d", i, i-1)
		}
	}

	type tagged struct {
		peak int64
		tag  string
	}
	in := []tagged{{10, "s0"}, {10, "s1"}, {5, "s2"}, {10, "l0"}, {5, "l1"}}
	sort.SliceStable(in, func(i, j int) bool { return in[i].peak < in[j].peak })
	want := []string{"s2", "l1", "s0", "s1", "l0"}
	for i, w := range want {
		if in[i].tag != w {
			t.Errorf("stable sort order: want %v, got %v at %d", want, in, i)
			break
		}
	}
}

func TestRashiAtModuloGuardIsUnreachableButFaithful(t *testing.T) {
	for _, lon := range []float64{0, 1e-300, 29.999999, 30, 180, 359.9999999999999, 359.99999999999994} {
		raw := int(math.Floor(lon / 30))
		if got := raw % 12; got != raw {
			t.Errorf("lon %v: the modulo changed %d to %d, so it is not a no-op "+
				"on a normalized longitude", lon, raw, got)
		}
		if raw < 0 || raw > 11 {
			t.Errorf("lon %v: floor(lon/30) = %d, outside 0..11", lon, raw)
		}
	}
	if got := int(math.Floor(360.0/30)) % 12; got != 0 {
		t.Errorf("the guard does not fold an exact 360 to rashi 0: got %d", got)
	}
}

func TestConvertHinduToGregorianRejectsOutOfRangeCoords(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	opts := ConvertOptions{Timezone: types.TimezoneOffset(330)}
	for _, c := range []struct {
		name   string
		coords HinduDateCoords
	}{
		{"masaIndex low", HinduDateCoords{VikramSamvat: 2083, MasaIndex: -1, Paksha: PakshaShukla, PakshaTithi: 1}},
		{"masaIndex high", HinduDateCoords{VikramSamvat: 2083, MasaIndex: 12, Paksha: PakshaShukla, PakshaTithi: 1}},
		{"pakshaTithi low", HinduDateCoords{VikramSamvat: 2083, MasaIndex: 0, Paksha: PakshaShukla, PakshaTithi: 0}},
		{"pakshaTithi high", HinduDateCoords{VikramSamvat: 2083, MasaIndex: 0, Paksha: PakshaShukla, PakshaTithi: 16}},
		{"paksha empty", HinduDateCoords{VikramSamvat: 2083, MasaIndex: 0, Paksha: "", PakshaTithi: 1}},
		{"paksha bogus", HinduDateCoords{VikramSamvat: 2083, MasaIndex: 0, Paksha: "waxing", PakshaTithi: 1}},
	} {
		_, err := ConvertHinduToGregorian(ctx, c.coords, pune, opts)
		var pe *types.PanchangError
		if !errors.As(err, &pe) || pe.Code != types.ErrInvalidInput {
			t.Errorf("%s: want an INVALID_INPUT error, got %v", c.name, err)
		}
	}
}

func TestGetUpcomingEclipsesRejectsNonPositiveCount(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	fromMs := types.DateUTC(2025, 0, 1).Ms()
	for _, count := range []int{0, -1, -100} {
		_, err := GetUpcomingEclipses(ctx, fromMs, pune, count)
		var pe *types.PanchangError
		if !errors.As(err, &pe) || pe.Code != types.ErrInvalidInput {
			t.Errorf("count %d: want an INVALID_INPUT error, got %v", count, err)
		}
	}
	for _, count := range []int{1, 3, 5} {
		got, err := GetUpcomingEclipses(ctx, fromMs, pune, count)
		if err != nil {
			t.Fatalf("count %d: %v", count, err)
		}
		if len(got) > count {
			t.Errorf("count %d: got %d eclipses", count, len(got))
		}
	}
}

func TestRangeEnumeratorsRejectInvertedRanges(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	early := types.DateUTC(2025, 0, 1).Ms()
	late := types.DateUTC(2025, 5, 1).Ms()
	if _, err := ComputeFestivalsInRange(context.Background(), ctx, late, early, pune, istOptions); err == nil {
		t.Error("ComputeFestivalsInRange accepted start > end")
	}
	if _, err := ComputeEclipsesInRange(context.Background(), ctx, late, early, pune); err == nil {
		t.Error("ComputeEclipsesInRange accepted start > end")
	}
	if _, err := ComputeFestivalsInRange(context.Background(), ctx, early, early, pune, istOptions); err != nil {
		t.Errorf("ComputeFestivalsInRange rejected a one-day range: %v", err)
	}
}

func TestConvertGregorianToHinduThrowsOnPolarDays(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	ms := types.DateUTC(2025, 11, 15).Ms()
	_, err := ConvertGregorianToHindu(ctx, ms, longyearbyen,
		ConvertOptions{Timezone: types.TimezoneOffset(60)})
	var pe *types.PanchangError
	if !errors.As(err, &pe) || pe.Code != types.ErrNoSunrise {
		t.Fatalf("want a NO_SUNRISE PanchangError, got %v", err)
	}
	if _, err := ConvertGregorianToHindu(ctx, types.DateUTC(2025, 5, 15).Ms(), pune,
		ConvertOptions{Timezone: types.TimezoneOffset(330)}); err != nil {
		t.Errorf("an ordinary day should convert: %v", err)
	}
}

func TestKaliYugaIncrementsAtChaitraNotAtTheEpochAnniversary(t *testing.T) {
	ctx := &astronomy.EphemerisCtx{}
	for _, c := range []struct {
		day  string
		want int
	}{
		{"2026-01-01", 5126},
		{"2026-03-01", 5126},
		{"2026-03-20", 5127},
		{"2026-08-19", 5127},
	} {
		ms, err := types.ParseISODay(c.day)
		if err != nil {
			t.Fatal(err)
		}
		got, err := GetKaliYugaYear(ctx, ms)
		if err != nil {
			t.Fatalf("%s: %v", c.day, err)
		}
		if got != c.want {
			t.Errorf("%s: want Kali Yuga %d, got %d", c.day, c.want, got)
		}
	}
	for _, day := range []string{"2026-03-01", "2026-03-20", "2026-08-19"} {
		ms, err := types.ParseISODay(day)
		if err != nil {
			t.Fatal(err)
		}
		ky, err := GetKaliYugaYear(ctx, ms)
		if err != nil {
			t.Fatal(err)
		}
		sv, err := ComputeSamvat(ctx, ms)
		if err != nil {
			t.Fatal(err)
		}
		if ky-sv.VikramSamvat != 3044 {
			t.Errorf("%s: Kali %d - Vikram %d = %d, want 3044",
				day, ky, sv.VikramSamvat, ky-sv.VikramSamvat)
		}
	}
}

func TestMeshaDayRuleForCoversEveryRegion(t *testing.T) {
	solar := []types.FestivalRegion{
		types.LegacyRegionTamil, types.RegionTamilNadu, types.RegionKerala,
		types.RegionPunjab, types.LegacyRegionBengal, types.RegionWestBengal,
		types.RegionAssam,
	}
	reached := map[meshaDayRule]int{}
	for _, r := range solar {
		reached[meshaDayRuleFor(r)]++
	}
	for _, rule := range []meshaDayRule{
		meshaSankrantiDay, meshaCivilDay, meshaNextSunrise, meshaCivilDayPlus1,
	} {
		if reached[rule] == 0 {
			t.Errorf("no region maps to the %q rule", rule)
		}
	}
	if got := meshaDayRuleFor(types.RegionAssam); got != meshaSankrantiDay {
		t.Errorf("Assam maps to %q, want %q (the unpinned Tamil Nadu rule)",
			got, meshaSankrantiDay)
	}
	for _, r := range []types.FestivalRegion{types.RegionAll, types.RegionGujarat, ""} {
		if got := meshaDayRuleFor(r); got != meshaSankrantiDay {
			t.Errorf("region %q maps to %q, want the default", r, got)
		}
	}
}

type selectionCase struct {
	Festival string               `json:"festival"`
	Keys     []string             `json:"keys"`
	City     string               `json:"city"`
	Location types.GeoLocation    `json:"location"`
	Timezone int                  `json:"timezone"`
	Date     string               `json:"date"`
	Year     int                  `json:"year"`
	Dates    []string             `json:"dates"`
	Region   types.FestivalRegion `json:"region"`
	Tier     string               `json:"tier"`
	Rule     string               `json:"rule"`
}

func readSelectionFixture(t *testing.T) (dates, lists []selectionCase) {
	t.Helper()
	b, err := repopath.ReadTestData("almanac", "almanac-festival-selection-2026-09.json")
	if err != nil {
		t.Fatal(err)
	}
	var fx struct {
		Dates []selectionCase `json:"dates"`
		Lists []selectionCase `json:"lists"`
	}
	if err := json.Unmarshal(b, &fx); err != nil {
		t.Fatal(err)
	}
	return fx.Dates, fx.Lists
}

func localISODate(ms int64, timezone int) string {
	return types.Date(ms + int64(timezone)*60_000).ISOString()[:10]
}

// TestFestivalSelectionMatchesExternalDates holds the Go engine to the same reference-almanac and
// competitor dates as the TypeScript validation test: each date is the only emission within three
// days, and each year list is exact.
func TestFestivalSelectionMatchesExternalDates(t *testing.T) {
	dates, lists := readSelectionFixture(t)
	eph := &astronomy.EphemerisCtx{}
	const dayMs = 86_400_000
	for _, c := range dates {
		c := c
		t.Run(fmt.Sprintf("%s/%s/%s/%s", c.Rule, c.Festival, c.City, c.Date), func(t *testing.T) {
			parts := strings.Split(c.Date, "-")
			y, _ := strconv.Atoi(parts[0])
			m, _ := strconv.Atoi(parts[1])
			d, _ := strconv.Atoi(parts[2])
			localMidnight := types.DateUTC(y, m-1, d).Ms() - int64(c.Timezone)*60_000
			opts := YearlyListingOptions{Timezone: types.TimezoneOffset(c.Timezone), Region: c.Region}
			got, err := ComputeFestivalsInRange(context.Background(), eph,
				localMidnight-3*dayMs, localMidnight+3*dayMs, c.Location, opts)
			if err != nil {
				t.Fatal(err)
			}
			var emitted []string
			for _, f := range got {
				if f.Festival.Key == c.Festival {
					emitted = append(emitted, localISODate(f.Date.Ms(), c.Timezone))
				}
			}
			if !reflect.DeepEqual(emitted, []string{c.Date}) {
				t.Errorf("%s (%s): emitted on %v, want only %s", c.Festival, c.Tier, emitted, c.Date)
			}
		})
	}
	for _, l := range lists {
		l := l
		t.Run(fmt.Sprintf("%s/%s/%s/%d", l.Rule, strings.Join(l.Keys, "+"), l.City, l.Year), func(t *testing.T) {
			got, err := ComputeFestivalsForYear(context.Background(), eph, l.Year, l.Location,
				YearlyListingOptions{Timezone: types.TimezoneOffset(l.Timezone)})
			if err != nil {
				t.Fatal(err)
			}
			var emitted []string
			for _, f := range got {
				for _, k := range l.Keys {
					if f.Festival.Key == k {
						emitted = append(emitted, localISODate(f.Date.Ms(), l.Timezone))
					}
				}
			}
			if !reflect.DeepEqual(emitted, l.Dates) {
				t.Errorf("%v %d: emitted %v, want %v", l.Keys, l.Year, emitted, l.Dates)
			}
		})
	}
}

// The converters read each day through GetDailyLabels with every section off
// and no end times, where they used to build the full panchang. Day by day,
// what they read, and whether the day exists or errors, must be the same,
// including across polar night and polar day, where days drop out.
func TestConverterDaysReadAsTheFullPanchang(t *testing.T) {
	tromso := types.GeoLocation{Latitude: 69.6496, Longitude: 18.9560}
	cases := []struct {
		loc   types.GeoLocation
		opt   ConvertOptions
		start int64
		days  int
	}{
		{pune, ConvertOptions{Timezone: types.TimezoneOffset(330)}, types.DateUTC(2023, 0, 1).Ms(), 400},
		{pune, ConvertOptions{Timezone: types.TimezoneName("Asia/Kolkata"), MasaSystem: types.Amanta,
			Language: types.LanguageHi, Ayanamsa: types.Raman}, types.DateUTC(2026, 1, 1).Ms(), 120},
		{types.GeoLocation{Latitude: 40.7128, Longitude: -74.006}, ConvertOptions{Timezone: types.TimezoneName("America/New_York")},
			types.DateUTC(2024, 1, 20).Ms(), 60},
		{tromso, ConvertOptions{Timezone: types.TimezoneOffset(60)}, types.DateUTC(2025, 0, 1).Ms(), 365},
		{longyearbyen, ConvertOptions{Timezone: types.TimezoneOffset(60), MasaSystem: types.Amanta}, types.DateUTC(2024, 0, 1).Ms(), 366},
	}
	compared, missing := 0, 0
	for _, c := range cases {
		full := convertPanchangOptions(c.opt)
		narrow := convertLabelOptions(c.opt)
		for d := 0; d < c.days; d++ {
			ms := c.start + int64(d)*dayMs
			p, pOK, pErr := core.GetDailyPanchang(astronomy.NewEphemerisCtx(), ms, c.loc, full, core.NatalResolvers{})
			l, lOK, lErr := core.GetDailyLabels(astronomy.NewEphemerisCtx(), ms, c.loc, narrow)
			if pOK != lOK || (pErr == nil) != (lErr == nil) || (pErr != nil && pErr.Error() != lErr.Error()) {
				t.Fatalf("%s at %+v: labels (%v, %v), full (%v, %v)", types.Date(ms).ISOString(), c.loc, lOK, lErr, pOK, pErr)
			}
			if !pOK {
				missing++
				continue
			}
			first := p.Angas.Tithis[0]
			want, _ := json.Marshal([]any{p.Date, first.Index, first.Name, first.Number,
				p.Calendar.Chandramasa, p.Calendar.Samvat, p.Angas.Vara})
			got, _ := json.Marshal([]any{l.Date, l.Tithi.Index, l.Tithi.Name, l.Tithi.Number,
				l.Chandramasa, l.Samvat, l.Vara})
			if string(got) != string(want) {
				t.Fatalf("%s at %+v:\n full   %s\n labels %s", types.Date(ms).ISOString(), c.loc, want, got)
			}
			compared++
		}
	}
	if missing == 0 || compared < 900 {
		t.Fatalf("compared %d days, %d without a Hindu day: the sweep misses a case", compared, missing)
	}
	t.Logf("%d days read identically, %d days without a Hindu day on both sides", compared, missing)
}

// TestFestivalsOfTheMonthLostIn1983: Jan 15 to Feb 12 1983 was Pausha kshaya and Magha was lost; a lost
// month's festival keeps its tithi in the kshaya month (Kanchi Kamakoti Peetham, "Hindu Calendars",
// whose example is Maha Shivaratri 1983).
func TestFestivalsOfTheMonthLostIn1983(t *testing.T) {
	eph := &astronomy.EphemerisCtx{}
	for _, c := range []struct {
		city     string
		location types.GeoLocation
		timezone int
	}{
		{"Delhi", types.GeoLocation{Latitude: 28.6139, Longitude: 77.209}, 330},
		{"Chennai", types.GeoLocation{Latitude: 13.0827, Longitude: 80.2707}, 330},
		{"Kochi", types.GeoLocation{Latitude: 9.9312, Longitude: 76.2673}, 330},
		{"Singapore", types.GeoLocation{Latitude: 1.3521, Longitude: 103.8198}, 480},
		{"New York", types.GeoLocation{Latitude: 40.7128, Longitude: -74.006}, -300},
		{"London", types.GeoLocation{Latitude: 51.5074, Longitude: -0.1278}, 0},
	} {
		got, err := ComputeFestivalsForYear(context.Background(), eph, 1983, c.location,
			YearlyListingOptions{Timezone: types.TimezoneOffset(c.timezone)})
		if err != nil {
			t.Fatal(err)
		}
		days := map[string][]string{}
		for _, f := range got {
			days[f.Festival.Key] = append(days[f.Festival.Key], localISODate(f.Date.Ms(), c.timezone))
		}
		for _, key := range []string{"vasant_panchami", "maha_shivaratri"} {
			if d := days[key]; len(d) != 1 || d[0] < "1983-01-15" || d[0] > "1983-02-12" {
				t.Errorf("%s: %s on %v, want one day in 1983-01-15 to 1983-02-12", c.city, key, d)
			}
		}
		for _, d := range days["masik_shivaratri"] {
			if len(days["maha_shivaratri"]) == 1 && d == days["maha_shivaratri"][0] {
				t.Errorf("%s: masik_shivaratri also on %s", c.city, d)
			}
		}
	}
}

// TestOnceAYearFestivalsFallOnce: every festival that is not a recurring observance falls exactly once
// in a civil year. The default years are the TypeScript test's; FESTIVALS_FULL=1 walks 1900 to 2100.
func TestOnceAYearFestivalsFallOnce(t *testing.T) {
	recurring := map[string]bool{}
	for _, k := range strings.Fields(`shravan_somvar mangala_gauri kartik_somvar magha_shanivar bonalu
		smarta_ekadashi vaishnava_ekadashi ekadashi sankashti_chaturthi vinayaka_chaturthi
		masik_shivaratri masik_karthigai pradosha ravi_pushya guru_pushya
		sankranti surya_grahan chandra_grahan`) {
		recurring[k] = true
	}
	// Known gap: a sunrise-Purnima rule that skips or doubles some years, with no Himachal source yet.
	knownExceptions := map[string]bool{"phagli": true}
	years := []int{1963, 1983, 2002, 2088}
	for y := 2024; y < 2034; y++ {
		years = append(years, y)
	}
	if os.Getenv("FESTIVALS_FULL") == "1" {
		years = nil
		for y := 1900; y <= 2100; y++ {
			years = append(years, y)
		}
	}
	for _, c := range []struct {
		city     string
		location types.GeoLocation
		timezone types.Timezone
	}{
		{"Delhi", types.GeoLocation{Latitude: 28.6139, Longitude: 77.209}, types.TimezoneOffset(330)},
		{"Mumbai", types.GeoLocation{Latitude: 19.076, Longitude: 72.8777}, types.TimezoneOffset(330)},
		{"Kolkata", types.GeoLocation{Latitude: 22.5726, Longitude: 88.3639}, types.TimezoneOffset(330)},
		{"Guwahati", types.GeoLocation{Latitude: 26.1445, Longitude: 91.7362}, types.TimezoneOffset(330)},
		{"New York", types.GeoLocation{Latitude: 40.7128, Longitude: -74.006}, types.TimezoneName("America/New_York")},
		{"Singapore", types.GeoLocation{Latitude: 1.3521, Longitude: 103.8198}, types.TimezoneOffset(480)},
	} {
		c := c
		t.Run(c.city, func(t *testing.T) {
			t.Parallel()
			eph := &astronomy.EphemerisCtx{}
			keys := map[string]bool{}
			counts := map[int]map[string]int{}
			for _, y := range years {
				got, err := ComputeFestivalsForYear(context.Background(), eph, y, c.location,
					YearlyListingOptions{Timezone: c.timezone})
				if err != nil {
					t.Fatal(err)
				}
				counts[y] = map[string]int{}
				for _, f := range got {
					if !recurring[f.Festival.Key] {
						keys[f.Festival.Key] = true
						counts[y][f.Festival.Key]++
					}
				}
			}
			if len(keys) != 69 {
				t.Errorf("%d once-a-year festivals, want 69", len(keys))
			}
			for _, y := range years {
				for k := range keys {
					if n := counts[y][k]; n != 1 && !knownExceptions[k] {
						t.Errorf("%s falls %d times in %d", k, n, y)
					}
				}
			}
		})
	}
}

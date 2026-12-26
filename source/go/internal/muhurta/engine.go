package muhurta

import (
	"context"
	"fmt"
	"math"
	"sort"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/astronomy"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/core"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/utils"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

const dayMs int64 = 24 * 3600_000

var AllBhadraModes = []BhadraMode{BhadraIgnore, BhadraPenalize, BhadraExclude}

func ScoreMuhurta(
	eph *astronomy.EphemerisCtx,
	dateMs int64,
	location types.GeoLocation,
	rule MuhurtaRule,
	options MuhurtaScoreOptions,
) (MuhurtaScore, error) {
	if err := utils.ValidateDate(dateMs); err != nil {
		return MuhurtaScore{}, err
	}
	if err := utils.ValidateLocation(location); err != nil {
		return MuhurtaScore{}, err
	}
	opts := scoreOptionsPanchangOptions(options)
	opts.Sections = scorerSections()
	opts.SectionsGiven = true

	p, ok, err := core.GetDailyPanchang(eph, dateMs, location, opts, core.NatalResolvers{})
	if err != nil {
		return MuhurtaScore{}, err
	}
	if !ok {
		return excluded(types.Date(dateMs), "polar location with no sunrise, Hindu day undefined", "no_sunrise", rule), nil
	}
	return scoreFromPanchang(eph, p, rule, options.Ayanamsa)
}

func ComputeAuspiciousDatesInRange(ctx context.Context,
	eph *astronomy.EphemerisCtx,
	rule MuhurtaRule,
	startMs, endMs int64,
	location types.GeoLocation,
	options MuhurtaScoreOptions,
) ([]MuhurtaDay, error) {
	if err := ctx.Err(); err != nil {
		return nil, err
	}
	if err := utils.ValidateDate(startMs); err != nil {
		return nil, err
	}
	if err := utils.ValidateDate(endMs); err != nil {
		return nil, err
	}
	if err := utils.ValidateLocation(location); err != nil {
		return nil, err
	}
	if startMs > endMs {
		return nil, types.Codef(types.ErrInvalidInput,
			"start (%s) must be ≤ end (%s)",
			types.Date(startMs).ISOString(), types.Date(endMs).ISOString())
	}
	return ScoreCivilDays(ctx, eph, rule, startMs, endMs, location, options)
}

// scorerSections are the optional sections scoreFromPanchang reads: the
// eclipse, and the lunar windows that carry Bhadra. The angas at sunrise, the
// vara, the lunar month, Ganda Mula, Panchaka and the special yogas it also
// reads are computed whatever the sections.
func scorerSections() core.SectionSet {
	return core.Sections(core.SectionEclipse, core.SectionLunarWindows)
}

// ScoreCivilDays scores one day per civil date of options.Timezone from
// startMs to endMs, each at startMs's local time of day, best score first.
func ScoreCivilDays(ctx context.Context,
	eph *astronomy.EphemerisCtx,
	rule MuhurtaRule,
	startMs, endMs int64,
	location types.GeoLocation,
	options MuhurtaScoreOptions,
) ([]MuhurtaDay, error) {
	return scoreCivilDays(ctx, eph, rule, startMs, endMs, location, options,
		scoreOptionsPanchangOptions(options), true)
}

// scoreOnlyCivilDays is ScoreCivilDays for a caller that keeps only the
// scores, as BuildMuhurtaTable does: each day is built with the scorer's
// sections, and with anga end times only for a rule with a Window (the special
// yogas are found from the tithi and nakshatra spans either way), which scores
// it exactly as the full day does, and no MuhurtaDay keeps its Panchang.
func scoreOnlyCivilDays(ctx context.Context,
	eph *astronomy.EphemerisCtx,
	rule MuhurtaRule,
	startMs, endMs int64,
	location types.GeoLocation,
	options MuhurtaScoreOptions,
) ([]MuhurtaDay, error) {
	opts := scoreOptionsPanchangOptions(options)
	opts.Sections = scorerSections()
	opts.SectionsGiven = true
	computeEndTimes := rule.Window != nil
	opts.ComputeEndTimes = &computeEndTimes
	return scoreCivilDays(ctx, eph, rule, startMs, endMs, location, options, opts, false)
}

func scoreCivilDays(ctx context.Context,
	eph *astronomy.EphemerisCtx,
	rule MuhurtaRule,
	startMs, endMs int64,
	location types.GeoLocation,
	options MuhurtaScoreOptions,
	opts types.PanchangOptions,
	keepPanchang bool,
) ([]MuhurtaDay, error) {
	out := []MuhurtaDay{}
	next, err := utils.CivilDayStepper(startMs, options.Timezone)
	if err != nil {
		return nil, err
	}
	for {
		if err := ctx.Err(); err != nil {
			return nil, err
		}
		t, err := next()
		if err != nil {
			return nil, err
		}
		if t > endMs {
			break
		}
		p, ok, err := core.GetDailyPanchang(eph, utils.ClampToSupported(t), location, opts, core.NatalResolvers{})
		if err != nil {
			return nil, err
		}
		if !ok {
			continue
		}
		result, err := scoreFromPanchang(eph, p, rule, options.Ayanamsa)
		if err != nil {
			return nil, err
		}
		if result.Passes || options.IncludeFailures {
			day := MuhurtaDay{MuhurtaScore: result}
			if keepPanchang {
				day.Panchang = p
			}
			out = append(out, day)
		}
	}

	sort.SliceStable(out, func(i, j int) bool { return out[i].Score > out[j].Score })
	return out, nil
}

func isChaturmas(amantaMasa int, isAdhika bool, tithi int) bool {
	const ashadha, kartika = 3, 7
	switch amantaMasa {
	case ashadha:
		return !isAdhika && tithi >= 10
	case kartika:
		return isAdhika || tithi < 10
	}
	return amantaMasa > ashadha && amantaMasa < kartika
}

// solarMonthsOf are the Sun's signs at sunrise and at the next one: two on the
// Hindu day of a Sankranti.
func solarMonthsOf(eph *astronomy.EphemerisCtx, p *types.DailyPanchangResult, ayanamsa types.AyanamsaType) ([]int, error) {
	sun, err := astronomy.GetSiderealSunLongitude(eph, p.Sun.NextRise.Ms(), ayanamsa)
	if err != nil {
		return nil, err
	}
	return []int{p.Calendar.Masa.Index, int(math.Floor(sun/30)) % 12}, nil
}

// insideMs is further into a window than the search for the end of a tithi can
// be out, and well inside the shortest one.
const insideMs int64 = 60_000

// runningAt is the index of the last segment to have begun by ms.
func runningAt(list []segment, ms int64) int {
	found := list[0].index
	for _, s := range list {
		if s.start <= ms {
			found = s.index
		}
	}
	return found
}

func longest(windows []types.TimePeriod) types.TimePeriod {
	best := windows[0]
	for _, w := range windows {
		if w.End-w.Start > best.End-best.Start {
			best = w
		}
	}
	return best
}

func scoreFromPanchang(eph *astronomy.EphemerisCtx, p types.DailyPanchangResult, rule MuhurtaRule,
	ayanamsa types.AyanamsaType,
) (MuhurtaScore, error) {
	if ayanamsa == "" {
		ayanamsa = types.Lahiri
	}
	zero := func(date types.JSDate, reason, code string) MuhurtaScore {
		return excluded(date, reason, code, rule)
	}
	reasons := []string{}
	factors := []MuhurtaFactor{}
	score := 50

	if len(p.Angas.Tithis) == 0 || len(p.Angas.Nakshatras) == 0 || len(p.Angas.Yogas) == 0 {
		return MuhurtaScore{}, fmt.Errorf(
			"muhurta: panchang for %s has an empty anga list (tithis=%d nakshatras=%d yogas=%d)",
			p.Date.ISOString(), len(p.Angas.Tithis), len(p.Angas.Nakshatras), len(p.Angas.Yogas))
	}
	tithiAtSunrise := p.Angas.Tithis[0].Index
	nakAtSunrise := p.Angas.Nakshatras[0].Index
	yogaAtSunrise := p.Angas.Yogas[0].Index
	varaIdx := p.Angas.Vara.Index

	bhadraMode := ruleResolvedBhadra(rule)

	if bhadraMode == BhadraExclude && p.Inauspicious.Bhadra != nil {
		return zero(p.Date, "Bhadra Kala active on this day", "bhadra"), nil
	}
	if rule.ExcludeEkadashi {
		if tithiAtSunrise == 10 || tithiAtSunrise == 25 {
			return zero(p.Date, "Ekadashi tithi at sunrise", "ekadashi"), nil
		}
	}
	if rule.ExcludeEclipse && p.Eclipse != nil {
		return zero(p.Date,
			fmt.Sprintf("Eclipse overlap (%s)", p.Eclipse.Subtype), "eclipse"), nil
	}
	if rule.ExcludeAdhikaMasa && p.Calendar.Chandramasa.IsAdhika {
		return zero(p.Date, "Adhika (intercalary) lunar month", "adhika_masa"), nil
	}
	if rule.ExcludeGandaMula && p.Inauspicious.GandaMula.Active {
		return zero(p.Date,
			fmt.Sprintf("Ganda Mula nakshatra (%s)", p.Inauspicious.GandaMula.Severity),
			"ganda_mula"), nil
	}
	pk := p.Inauspicious.PanchakaInfo
	if rule.ExcludePanchaka && pk.Active && pk.IsDosha {
		return zero(p.Date, fmt.Sprintf("Panchaka active (%s)", pk.Type), "panchaka"), nil
	}
	if rule.RequirePaksha != "" {
		paksha := PakshaKrishna
		if tithiAtSunrise < 15 {
			paksha = PakshaShukla
		}
		if paksha != rule.RequirePaksha {
			return zero(p.Date,
				fmt.Sprintf("paksha is %s, rule requires %s", paksha, rule.RequirePaksha),
				"paksha"), nil
		}
	}

	const bhadrapada, dhanu, meena = 5, 8, 11
	chandramasa := p.Calendar.Chandramasa
	var solarMonths []int
	if rule.ExcludeKharmas || len(rule.ExcludeSolarMonths) > 0 {
		var err error
		if solarMonths, err = solarMonthsOf(eph, &p, ayanamsa); err != nil {
			return MuhurtaScore{}, err
		}
	}
	for _, m := range solarMonths {
		if rule.ExcludeKharmas && (m == dhanu || m == meena) {
			sign := "Meena"
			if m == dhanu {
				sign = "Dhanu"
			}
			return zero(p.Date, fmt.Sprintf("Kharmas (Sun in %s)", sign), "kharmas"), nil
		}
	}
	if rule.ExcludeChaturmas && isChaturmas(chandramasa.AmantaIndex, chandramasa.IsAdhika, tithiAtSunrise) {
		return zero(p.Date, "Chaturmas", "chaturmas"), nil
	}
	for _, m := range solarMonths {
		if containsInt(rule.ExcludeSolarMonths, m) {
			return zero(p.Date, fmt.Sprintf("excluded solar month (%d)", m), "solar_month"), nil
		}
	}
	if containsInt(rule.ExcludeLunarMonths, chandramasa.AmantaIndex) {
		return zero(p.Date, fmt.Sprintf("excluded lunar month (%d)", chandramasa.AmantaIndex), "lunar_month"), nil
	}
	if rule.ExcludeAmavasya && tithiAtSunrise == 29 {
		return zero(p.Date, "Amavasya tithi at sunrise", "amavasya"), nil
	}
	if rule.ExcludePitruPaksha && chandramasa.AmantaIndex == bhadrapada && !chandramasa.IsAdhika && tithiAtSunrise >= 15 {
		return zero(p.Date, "Pitru Paksha", "pitru_paksha"), nil
	}

	if rule.ExcludeCombustion {
		if astronomy.IsAstaDay(eph, astronomy.PlanetVenus, p.Sun.Set.Ms(), p.Sun.NextRise.Ms(), p.Location) {
			return zero(p.Date, "Venus is combust, or was or will be within three days", "venus_combust"), nil
		}
		if astronomy.IsAstaDay(eph, astronomy.PlanetJupiter, p.Sun.Set.Ms(), p.Sun.NextRise.Ms(), p.Location) {
			return zero(p.Date, "Jupiter is combust, or was or will be within three days", "jupiter_combust"), nil
		}
	}

	var windows *[]types.TimePeriod
	lowest := 0
	tithi, nakshatra, yoga := tithiAtSunrise, nakAtSunrise, yogaAtSunrise
	if rule.Window != nil {
		if rule.Window.Varas != nil && !containsInt(rule.Window.Varas, varaIdx) {
			return zero(p.Date, fmt.Sprintf("weekday not allowed (%d)", varaIdx), "weekday"), nil
		}
		found, err := muhurtaWindows(eph, &p, rule.Window, ayanamsa)
		if err != nil {
			return MuhurtaScore{}, err
		}
		if len(found) == 0 {
			return zero(p.Date, "no time of the day suits", "no_window"), nil
		}
		windows, lowest = &found, 50
		inside := longest(found).Start.Ms() + insideMs
		tithi = runningAt(tithiSegments(&p), inside)
		nakshatra = runningAt(nakshatraSegments(&p), inside)
		yoga = runningAt(yogaSegments(&p), inside)
	}

	type axis struct {
		auspicious, inauspicious []int
		index                    int
		name                     string
		factorAxis               MuhurtaFactorAxis
	}
	for _, a := range []axis{
		{rule.AuspiciousTithis, rule.InauspiciousTithis, tithi, "tithi", AxisTithi},
		{rule.AuspiciousNakshatras, rule.InauspiciousNakshatras, nakshatra, "nakshatra", AxisNakshatra},
		{rule.AuspiciousVaras, rule.InauspiciousVaras, varaIdx, "vara", AxisVara},
		{rule.AuspiciousYogas, rule.InauspiciousYogas, yoga, "yoga", AxisYoga},
	} {
		switch {
		case containsInt(a.auspicious, a.index):
			score += 10
			reasons = append(reasons, fmt.Sprintf("auspicious %s (%d)", a.name, a.index))
			factors = append(factors, MuhurtaFactor{
				Code: "auspicious_" + a.name, Axis: a.factorAxis,
				Index: factorIndex(a.index), Delta: 10,
			})
		case containsInt(a.inauspicious, a.index):
			score -= 15
			reasons = append(reasons, fmt.Sprintf("inauspicious %s (%d)", a.name, a.index))
			factors = append(factors, MuhurtaFactor{
				Code: "inauspicious_" + a.name, Axis: a.factorAxis,
				Index: factorIndex(a.index), Delta: -15,
			})
		}
	}

	if ruleScoresVaraTithiYogas(rule) {
		yogas, err := ComputeVaraTithiYogas(varaIdx, tithi)
		if err != nil {
			return MuhurtaScore{}, err
		}
		for _, vty := range yogas {
			delta := -15
			if vty.Polarity == PolarityAuspicious {
				delta = 10
			}
			score += delta
			reasons = append(reasons,
				fmt.Sprintf("%s yoga (vara x tithi, %s)", vty.Type, vty.Polarity))
			factors = append(factors, MuhurtaFactor{
				Code: "vara_tithi_" + string(vty.Type), Axis: AxisVaraTithiYoga, Delta: delta,
			})
		}
	}

	if bhadraMode == BhadraPenalize && p.Inauspicious.Bhadra != nil && (rule.Window == nil || !rule.Window.ExcludeVishti) {
		score -= 15
		reasons = append(reasons, "Bhadra Kala active during part of the day")
		factors = append(factors, MuhurtaFactor{Code: "bhadra", Axis: AxisKarana, Delta: -15})
	}

	for _, sy := range p.SpecialYogas {
		if sy.Type == types.YogaAmritSiddhi || sy.Type == types.YogaSarvarthaSiddhi ||
			sy.Type == types.YogaRaviPushya || sy.Type == types.YogaGuruPushya {
			score += 5
			reasons = append(reasons, string(sy.Type)+" bonus")
			factors = append(factors, MuhurtaFactor{
				Code: string(sy.Type), Axis: AxisSpecialYoga, Delta: 5,
			})
		}
		if sy.Type == types.YogaJwalamukhi {
			score -= 10
			reasons = append(reasons, "Jwalamukhi yoga penalty")
			factors = append(factors, MuhurtaFactor{
				Code: "jwalamukhi", Axis: AxisSpecialYoga, Delta: -10,
			})
		}
	}

	score = max(lowest, min(100, score))

	return MuhurtaScore{
		Date:    p.Date,
		Score:   score,
		Passes:  score >= 50,
		Reasons: reasons,
		Factors: factors,
		Windows: windows,
	}, nil
}

// excluded is the score of a day the rule leaves out: no windows, where it asks
// for them.
func excluded(date types.JSDate, reason, code string, rule MuhurtaRule) MuhurtaScore {
	score := MuhurtaScore{
		Date:    date,
		Score:   0,
		Passes:  false,
		Reasons: []string{reason},
		Factors: []MuhurtaFactor{{Code: code, Axis: AxisExclusion, Delta: 0}},
	}
	if rule.Window != nil {
		score.Windows = &[]types.TimePeriod{}
	}
	return score
}

func ComputeAuspiciousDatesForYear(ctx context.Context,
	eph *astronomy.EphemerisCtx,
	year int,
	rule MuhurtaRule,
	location types.GeoLocation,
	options MuhurtaScoreOptions,
) ([]MuhurtaDay, error) {
	if err := ctx.Err(); err != nil {
		return nil, err
	}
	startMs, endMs, err := utils.LocalYearWindow(year, options.Timezone)
	if err != nil {
		return nil, err
	}
	if err := utils.ValidateLocalYearWindow(year, startMs, endMs); err != nil {
		return nil, err
	}
	if err := utils.ValidateLocation(location); err != nil {
		return nil, err
	}
	return ScoreCivilDays(ctx, eph, rule, startMs, endMs, location, options)
}

func FindAuspiciousDates(
	ctx context.Context,
	eph *astronomy.EphemerisCtx,
	rule MuhurtaRule,
	startMs, endMs int64,
	location types.GeoLocation,
	options MuhurtaScoreOptions,
) ([]MuhurtaDay, error) {
	return ComputeAuspiciousDatesInRange(ctx, eph, rule, startMs, endMs, location, options)
}

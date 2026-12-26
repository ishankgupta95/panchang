// Package apireplay runs the calls of testdata/goldens/api/api-golden.json through
// the public panchang package, so that a public function that swaps two arguments or
// drops an option fails a test. It imports only what a user of the module can. The
// argument forms are described in parity/api.src.ts.
package apireplay

import (
	"bytes"
	"encoding/json"
	"fmt"
	"strconv"
	"time"

	"github.com/ishankgupta95/panchang/source/go/v5/panchang"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

// Call is one entry of the golden: a function with its arguments, or a constant.
type Call struct {
	ID     string            `json:"id"`
	Fn     string            `json:"fn"`
	Value  string            `json:"value"`
	Args   []json.RawMessage `json:"args"`
	Result json.RawMessage   `json:"result"`
}

// Parse reads the calls out of the golden file.
func Parse(golden []byte) ([]Call, error) {
	var file struct {
		Calls []Call `json:"calls"`
	}
	err := json.Unmarshal(golden, &file)
	return file.Calls, err
}

// Replayer runs calls in order, keeping each result for the calls that name it.
type Replayer struct {
	s       *panchang.Session
	results map[string]any
}

// New returns a Replayer that calls the session's methods on s.
func New(s *panchang.Session) *Replayer {
	return &Replayer{s: s, results: map[string]any{}}
}

// Run makes the call and returns its result as JSON. The error is a fault of the
// golden or of this package: an error the public function returns is a result.
func (r *Replayer) Run(c Call) (result []byte, err error) {
	defer func() {
		if p := recover(); p != nil {
			result, err = nil, fmt.Errorf("%s: %v", c.ID, p)
		}
	}()
	table, name := functions, c.Fn
	if c.Value != "" {
		table, name = values, c.Value
	}
	fn, ok := table[name]
	if !ok {
		return nil, fmt.Errorf("%s: apireplay does not know %q", c.ID, name)
	}
	v, callErr := fn(&args{r: r, raw: c.Args})
	if callErr != nil {
		for _, code := range panchang.AllErrorCodes() {
			if panchang.IsCode(callErr, code) {
				return encode(map[string]types.ErrorCode{"_error": code})
			}
		}
		return nil, fmt.Errorf("%s: an error without a code: %w", c.ID, callErr)
	}
	r.results[c.ID] = v
	return encode(v)
}

func encode(v any) ([]byte, error) {
	var b bytes.Buffer
	e := json.NewEncoder(&b)
	e.SetEscapeHTML(false)
	if err := e.Encode(v); err != nil {
		return nil, err
	}
	return bytes.TrimRight(b.Bytes(), "\n"), nil
}

// args reads the arguments of one call by position. A malformed one panics, and Run
// turns that into an error that names the call.
type args struct {
	r   *Replayer
	raw []json.RawMessage
}

func must[T any](v T, err error) T {
	if err != nil {
		panic(err)
	}
	return v
}

func (a *args) has(i int) bool { return i < len(a.raw) && string(a.raw[i]) != "null" }

// marker returns the value under key when raw is an object like {"$date": ...}.
func marker(raw json.RawMessage, key string) (json.RawMessage, bool) {
	var o map[string]json.RawMessage
	if json.Unmarshal(raw, &o) != nil {
		return nil, false
	}
	v, ok := o[key]
	return v, ok
}

// plain replaces every marker inside raw by the JSON of the value it stands for.
func (a *args) plain(raw json.RawMessage) json.RawMessage {
	if iso, ok := marker(raw, "$date"); ok {
		return iso
	}
	if occasion, ok := marker(raw, "$stockRule"); ok {
		rule, found := panchang.MuhurtaRuleFor(decode[string](occasion))
		if !found {
			panic("no stock rule " + string(occasion))
		}
		return must(encode(ruleJSON(rule)))
	}
	if id, ok := marker(raw, "$result"); ok {
		at := json.RawMessage(must(encode(a.r.result(decode[string](id)))))
		if path, ok := marker(raw, "path"); ok {
			for _, step := range decode[[]any](path) {
				if index, ok := step.(float64); ok {
					at = decode[[]json.RawMessage](at)[int(index)]
				} else {
					at = decode[map[string]json.RawMessage](at)[step.(string)]
				}
			}
		}
		return at
	}
	var object map[string]json.RawMessage
	if raw[0] != '{' || json.Unmarshal(raw, &object) != nil {
		return raw
	}
	for k, v := range object {
		object[k] = a.plain(v)
	}
	return must(json.Marshal(object))
}

func (r *Replayer) result(id string) any {
	v, ok := r.results[id]
	if !ok {
		panic("no earlier call " + id)
	}
	return v
}

// decode is strict: an option the Go struct does not have is an error, not a silent drop.
func decode[T any](raw json.RawMessage) T {
	var v T
	d := json.NewDecoder(bytes.NewReader(raw))
	d.DisallowUnknownFields()
	if err := d.Decode(&v); err != nil {
		panic(fmt.Errorf("%T from %.80s: %w", v, raw, err))
	}
	return v
}

// get returns argument i as a T, or T's zero value when it was left out.
func get[T any](a *args, i int) T {
	var zero T
	if !a.has(i) {
		return zero
	}
	if id, ok := marker(a.raw[i], "$result"); ok {
		if v, ok := a.r.result(decode[string](id)).(T); ok {
			return v
		}
	}
	return decode[T](a.plain(a.raw[i]))
}

func (a *args) int(i int) int                     { return get[int](a, i) }
func (a *args) float(i int) float64               { return get[float64](a, i) }
func (a *args) time(i int) time.Time              { return get[types.JSDate](a, i).Time() }
func (a *args) loc(i int) types.GeoLocation       { return get[types.GeoLocation](a, i) }
func (a *args) ayanamsa(i int) types.AyanamsaType { return get[types.AyanamsaType](a, i) }
func (a *args) lang(i int) types.Language         { return get[types.Language](a, i) }
func (a *args) chart(i int) *types.BirthChart {
	c := get[types.BirthChart](a, i)
	return &c
}

// longitude builds the function of an instant that argument i, or raw, describes.
func (a *args) longitude(raw json.RawMessage) func(ms int64) float64 {
	at := func(ms int64) time.Time { return time.UnixMilli(ms) }
	if kind, ok := marker(raw, "$siderealMoon"); ok {
		ayanamsa := decode[types.AyanamsaType](kind)
		return func(ms int64) float64 { return must(a.r.s.GetSiderealMoonLongitude(at(ms), ayanamsa)) }
	}
	sidereal, shift := a.r.s.GetSiderealMoonLongitude, raw
	if d, ok := marker(raw, "$tropicalMoon"); ok {
		shift = d
	} else if d, ok := marker(raw, "$tropicalSun"); ok {
		sidereal, shift = a.r.s.GetSiderealSunLongitude, d
	}
	d := decode[float64](shift)
	return func(ms int64) float64 {
		return must(sidereal(at(ms), types.Lahiri)) + must(panchang.ComputeAyanamsa(at(ms), types.Lahiri)) + d
	}
}

func (a *args) moon(i int) types.LongitudeAt { return a.longitude(a.raw[i]) }

func (a *args) prefix(i int) (string, bool) {
	if !a.has(i) {
		return "", false
	}
	p, ok := marker(a.raw[i], "$name")
	if !ok {
		panic(fmt.Sprintf("argument %d is not a $name", i))
	}
	return decode[string](p), true
}

func (a *args) indexName(i int) func(int) string {
	p, ok := a.prefix(i)
	if !ok {
		return nil
	}
	return func(n int) string { return p + strconv.Itoa(n) }
}

func (a *args) qualityName(i int) func(types.ChoghadiyaQuality) string {
	p, ok := a.prefix(i)
	if !ok {
		return nil
	}
	return func(q types.ChoghadiyaQuality) string { return p + string(q) }
}

// ── Results that Go returns in another form ────────────────────────────────

func orNull[T any](v T, ok bool) any {
	if !ok {
		return nil
	}
	return v
}

type window struct {
	Start types.JSDate `json:"start"`
	End   types.JSDate `json:"end"`
}

func asWindow(w types.UtcWindow) window {
	return window{types.JSDate(w.StartMs), types.JSDate(w.EndMs)}
}

func asWindows(ws []types.UtcWindow) []window {
	out := make([]window, len(ws))
	for i, w := range ws {
		out[i] = asWindow(w)
	}
	return out
}

// place always writes the elevation, which TypeScript does for its two reference points
// and types.GeoLocation leaves out when it is 0.
type place struct {
	Latitude  float64 `json:"latitude"`
	Longitude float64 `json:"longitude"`
	Elevation float64 `json:"elevation"`
}

// slot is an unlocalized slot with its bounds as instants.
type slot struct {
	window
	Index       int                     `json:"index"`
	Name        string                  `json:"name"`
	Quality     types.ChoghadiyaQuality `json:"quality"`
	QualityName string                  `json:"qualityName"`
}

type halves struct {
	Day   []slot `json:"day"`
	Night []slot `json:"night"`
}

func asSlots[S any](from []S, one func(S) slot) []slot {
	out := make([]slot, len(from))
	for i, s := range from {
		out[i] = one(s)
	}
	return out
}

func gowriSlot(s types.UnlocalizedGowriSlot) slot {
	return slot{asWindow(types.UtcWindow{StartMs: s.StartMs, EndMs: s.EndMs}), s.Index, s.Name, s.Quality, s.QualityName}
}

func doGhatiSlot(s types.UnlocalizedDoGhatiSlot) slot {
	return slot{asWindow(types.UtcWindow{StartMs: s.StartMs, EndMs: s.EndMs}), s.Index, s.Name, s.Quality, s.QualityName}
}

// object keeps its keys in the order they were added, as a JavaScript object does.
type object struct {
	keys   []string
	values []any
}

func (o *object) add(key string, v any) { o.keys, o.values = append(o.keys, key), append(o.values, v) }

func (o object) MarshalJSON() ([]byte, error) {
	b := []byte{'{'}
	for i, k := range o.keys {
		v, err := encode(o.values[i])
		if err != nil {
			return nil, err
		}
		if i > 0 {
			b = append(b, ',')
		}
		b = append(append(strconv.AppendQuote(b, k), ':'), v...)
	}
	return append(b, '}'), nil
}

// ruleJSON writes a rule as TypeScript does: an option that is off is left out.
func ruleJSON(r types.MuhurtaRule) object {
	var o object
	add := func(key string, v any, set bool) {
		if set {
			o.add(key, v)
		}
	}
	add("occasion", r.Occasion, true)
	add("name", r.Name, r.Name != "")
	add("auspiciousTithis", r.AuspiciousTithis, r.AuspiciousTithis != nil)
	add("inauspiciousTithis", r.InauspiciousTithis, r.InauspiciousTithis != nil)
	add("auspiciousNakshatras", r.AuspiciousNakshatras, r.AuspiciousNakshatras != nil)
	add("inauspiciousNakshatras", r.InauspiciousNakshatras, r.InauspiciousNakshatras != nil)
	add("auspiciousVaras", r.AuspiciousVaras, r.AuspiciousVaras != nil)
	add("inauspiciousVaras", r.InauspiciousVaras, r.InauspiciousVaras != nil)
	add("auspiciousYogas", r.AuspiciousYogas, r.AuspiciousYogas != nil)
	add("inauspiciousYogas", r.InauspiciousYogas, r.InauspiciousYogas != nil)
	add("bhadra", r.Bhadra, r.Bhadra != nil)
	add("excludeBhadra", true, r.ExcludeBhadra)
	add("excludeEkadashi", true, r.ExcludeEkadashi)
	add("requirePaksha", r.RequirePaksha, r.RequirePaksha != "")
	add("excludeAdhikaMasa", true, r.ExcludeAdhikaMasa)
	add("excludeEclipse", true, r.ExcludeEclipse)
	add("excludeGandaMula", true, r.ExcludeGandaMula)
	add("excludePanchaka", true, r.ExcludePanchaka)
	add("excludeKharmas", true, r.ExcludeKharmas)
	add("excludeChaturmas", true, r.ExcludeChaturmas)
	add("excludeAmavasya", true, r.ExcludeAmavasya)
	add("excludeSolarMonths", r.ExcludeSolarMonths, r.ExcludeSolarMonths != nil)
	add("excludeLunarMonths", r.ExcludeLunarMonths, r.ExcludeLunarMonths != nil)
	add("excludePitruPaksha", true, r.ExcludePitruPaksha)
	add("excludeCombustion", true, r.ExcludeCombustion)
	if r.Window != nil {
		o.add("window", windowJSON(*r.Window))
	}
	add("varaTithiYogas", r.VaraTithiYogas, r.VaraTithiYogas != nil)
	return o
}

func windowJSON(w types.MuhurtaWindowRule) object {
	var o object
	add := func(key string, v any, set bool) {
		if set {
			o.add(key, v)
		}
	}
	add("nakshatras", w.Nakshatras, w.Nakshatras != nil)
	add("tithis", w.Tithis, w.Tithis != nil)
	add("varas", w.Varas, w.Varas != nil)
	add("excludeYogas", w.ExcludeYogas, w.ExcludeYogas != nil)
	add("excludeVishti", true, w.ExcludeVishti)
	add("excludeFixedKaranas", true, w.ExcludeFixedKaranas)
	add("excludeGandanta", true, w.ExcludeGandanta)
	add("daylightShare", w.DaylightShare, w.DaylightShare != nil)
	add("latestStartHours", w.LatestStartHours, w.LatestStartHours != nil)
	return o
}

func members(set [12]bool) []int {
	var out []int
	for i, in := range set {
		if in {
			out = append(out, i)
		}
	}
	return out
}

// ── The public API ─────────────────────────────────────────────────────────

type handler = func(a *args) (any, error)

func constant(v any) handler { return func(*args) (any, error) { return v, nil } }

func rule(f func() types.MuhurtaRule) handler {
	return func(*args) (any, error) { return ruleJSON(f()), nil }
}

// keyed pairs each key with the value at the same index, or at the key's own index.
func keyed[K fmt.Stringer, V any](keys []K, at func(i int, k K) V) handler {
	var o object
	for i, k := range keys {
		o.add(k.String(), at(i, k))
	}
	return constant(o)
}

type yogini types.YoginiName

func (y yogini) String() string { return string(y) }

func yoginis() []yogini {
	var out []yogini
	for _, y := range panchang.YoginiOrder() {
		out = append(out, yogini(y))
	}
	return out
}

func ashtottariLords() []types.DashaLord {
	order := panchang.AshtottariOrder()
	return order[:]
}

func stockRules() object {
	var o object
	for _, r := range panchang.StockMuhurtaRules() {
		o.add(r.Occasion, ruleJSON(r))
	}
	return o
}

var values = map[string]handler{
	"ALL_SAHAM_NAMES":       constant(panchang.AllSahamNames()),
	"ASHTOTTARI_ORDER":      constant(panchang.AshtottariOrder()),
	"ASHTOTTARI_YEARS":      keyed(ashtottariLords(), func(_ int, l types.DashaLord) float64 { return panchang.AshtottariYears()[l] }),
	"CHARA_RASHI_YEARS":     constant(panchang.CharaRashiYears()),
	"GRAHA_ABBR":            keyed(panchang.AllGrahas(), func(_ int, g types.Graha) string { return panchang.GrahaAbbr()[g] }),
	"IST_OFFSET_MINUTES":    constant(panchang.ISTOffsetMinutes),
	"IST_TIMEZONE":          constant(panchang.ISTTimezone),
	"MODERN_REFERENCE":      constant(place(panchang.ModernReference())),
	"SAMA_PADA_RASHIS":      constant(members(panchang.SamaPadaRashis())),
	"STOCK_MUHURTA_RULES":   constant(stockRules()),
	"TRADITIONAL_REFERENCE": constant(place(panchang.TraditionalReference())),
	"VISHAMA_PADA_RASHIS":   constant(members(panchang.VishamaPadaRashis())),
	"YOGINI_ORDER":          constant(panchang.YoginiOrder()),
	"YOGINI_PLANET":         keyed(yoginis(), func(i int, _ yogini) types.DashaLord { return panchang.YoginiPlanet()[i] }),
	"YOGINI_YEARS":          keyed(yoginis(), func(i int, _ yogini) float64 { return panchang.YoginiYears()[i] }),

	"aksharabhyasamRule": rule(panchang.AksharabhyasamRule),
	"annaprashanRule":    rule(panchang.AnnaprashanRule),
	"grihaPraveshRule":   rule(panchang.GrihaPraveshRule),
	"karnavedhaRule":     rule(panchang.KarnavedhaRule),
	"mundanRule":         rule(panchang.MundanRule),
	"namakaranaRule":     rule(panchang.NamakaranaRule),
	"seemanthamRule":     rule(panchang.SeemanthamRule),
	"shopOpeningRule":    rule(panchang.ShopOpeningRule),
	"travelStartRule":    rule(panchang.TravelStartRule),
	"upanayanamRule":     rule(panchang.UpanayanamRule),
	"vahanKharidiRule":   rule(panchang.VahanKharidiRule),
	"vidyarambhRule":     rule(panchang.VidyarambhRule),
	"vivahRule":          rule(panchang.VivahRule),
}

func birth[T any](f func(*panchang.Session, time.Time, types.GeoLocation, types.BirthChartOptions) (T, error)) handler {
	return func(a *args) (any, error) {
		return f(a.r.s, a.time(0), a.loc(1), get[types.BirthChartOptions](a, 2))
	}
}

func lagna(f func(*panchang.Session, time.Time, types.GeoLocation, types.AyanamsaType, types.Language) (types.LagnaInfo, error)) handler {
	return func(a *args) (any, error) { return f(a.r.s, a.time(0), a.loc(1), a.ayanamsa(2), a.lang(3)) }
}

func atAge[T any](f func(*panchang.Session, time.Time, int, types.GeoLocation, types.BirthChartOptions) (T, error)) handler {
	return func(a *args) (any, error) {
		return f(a.r.s, a.time(0), a.int(1), a.loc(2), get[types.BirthChartOptions](a, 3))
	}
}

func rise(f func(*panchang.Session, time.Time, types.GeoLocation, int) (types.JSDate, error)) handler {
	return func(a *args) (any, error) { return f(a.r.s, a.time(0), a.loc(1), a.int(2)) }
}

func moonRise(f func(*panchang.Session, time.Time, types.GeoLocation, int) (types.JSDate, bool, error)) handler {
	return func(a *args) (any, error) {
		at, ok, err := f(a.r.s, a.time(0), a.loc(1), a.int(2))
		return orNull(at, ok), err
	}
}

func longitude(f func(*panchang.Session, time.Time, types.AyanamsaType) (float64, error)) handler {
	return func(a *args) (any, error) { return f(a.r.s, a.time(0), a.ayanamsa(1)) }
}

func dasha[T any](f func(time.Time, float64, time.Time) (T, error)) handler {
	return func(a *args) (any, error) { return f(a.time(0), a.float(1), a.time(2)) }
}

func yearly[T any](f func(*panchang.Session, int, types.GeoLocation, types.YearlyListingOptions) (T, error)) handler {
	return func(a *args) (any, error) {
		return f(a.r.s, a.int(0), a.loc(1), get[types.YearlyListingOptions](a, 2))
	}
}

func upcoming(f func(*panchang.Session, time.Time, types.GeoLocation, int, types.Language) (types.EclipseInfo, bool)) handler {
	return func(a *args) (any, error) {
		e, ok := f(a.r.s, a.time(0), a.loc(1), a.int(2), a.lang(3))
		return orNull(e, ok), nil
	}
}

func balam[T any](f func(int, int, types.Language) (T, error)) handler {
	return func(a *args) (any, error) { return f(a.int(0), a.int(1), a.lang(2)) }
}

func reading[T any](f func(*types.BirthChart) T) handler {
	return func(a *args) (any, error) { return f(a.chart(0)), nil }
}

func ofWeekday(f func(sunrise, sunset time.Time, vara int) types.UtcWindow) handler {
	return func(a *args) (any, error) { return asWindow(f(a.time(0), a.time(1), a.int(2))), nil }
}

func ofTwo(f func(from, to time.Time) types.UtcWindow) handler {
	return func(a *args) (any, error) { return asWindow(f(a.time(0), a.time(1))), nil }
}

func moonWindows(f func(sunrise, nextSunrise time.Time, moon types.LongitudeAt) []types.UtcWindow) handler {
	return func(a *args) (any, error) { return asWindows(f(a.time(0), a.time(1), a.moon(2))), nil }
}

func table[O, T any](f func(*panchang.Session, O) (T, error)) handler {
	return func(a *args) (any, error) { return f(a.r.s, get[O](a, 0)) }
}

func festivalsFile(a *args) types.AnyFestivalsFile {
	if _, ok := marker(a.raw[0], "$result"); ok {
		return get[types.FestivalsFile](a, 0).AsAny()
	}
	return get[types.AnyFestivalsFile](a, 0)
}

func phasesFile(a *args) types.AnyMoonPhasesFile {
	if _, ok := marker(a.raw[0], "$result"); ok {
		return get[types.MoonPhasesFile](a, 0).AsAny()
	}
	return get[types.AnyMoonPhasesFile](a, 0)
}

func eclipsesFile(a *args) types.EclipsesFile { return get[types.EclipsesFile](a, 0) }
func muhurtaFile(a *args) types.MuhurtaFile   { return get[types.MuhurtaFile](a, 0) }

func yearRange[F any](file func(*args) F, f func(F) types.TableYearRange) handler {
	return func(a *args) (any, error) { return f(file(a)), nil }
}

func ofYear[F, D any](file func(*args) F, f func(F, int, types.FestivalsTableLanguage) ([]D, bool)) handler {
	return func(a *args) (any, error) {
		days, ok := f(file(a), a.int(1), get[types.FestivalsTableLanguage](a, 2))
		return orNull(days, ok), nil
	}
}

// ofDate calls the reader that takes an instant for a $date and the one that takes a key for a string.
func ofDate[F, E any](
	file func(*args) F,
	byDate func(F, time.Time, types.FestivalsTableLanguage) []E,
	byKey func(F, string, types.FestivalsTableLanguage) []E,
) handler {
	return func(a *args) (any, error) {
		lang := get[types.FestivalsTableLanguage](a, 2)
		if _, ok := marker(a.raw[1], "$date"); ok {
			return byDate(file(a), a.time(1), lang), nil
		}
		return byKey(file(a), get[string](a, 1), lang), nil
	}
}

type narayanOptions struct {
	Duration string
	AsOfDate types.JSDate
}

// zone is a timezone built with the public constructors.
type zone struct{ types.Timezone }

func (z *zone) UnmarshalJSON(b []byte) error {
	if b[0] == '"' {
		var name string
		err := json.Unmarshal(b, &name)
		z.Timezone = panchang.Zone(name)
		return err
	}
	var minutes int
	err := json.Unmarshal(b, &minutes)
	z.Timezone = panchang.OffsetMinutes(minutes)
	return err
}

type zoneOptions struct{ Timezone zone }

type longitudes struct{ TropicalMoon, TropicalSun json.RawMessage }

// dailyOptions is PanchangOptions with the TypeScript form of sections, an array.
type dailyOptions struct {
	types.InstantPanchangOptions
	Timezone zone
	Sections *[]types.PanchangSection
}

func (o dailyOptions) public() types.PanchangOptions {
	options := types.PanchangOptions{InstantPanchangOptions: o.InstantPanchangOptions, Timezone: o.Timezone.Timezone}
	if o.Sections == nil {
		return options
	}
	options.SectionsGiven = true
	switch len(*o.Sections) {
	case 0:
		options.Sections = panchang.NoSections()
	case len(panchang.AllPanchangSections()):
		options.Sections = panchang.AllSections()
	default:
		options.Sections = panchang.Sections(*o.Sections...)
	}
	return options
}

func inRange(f func(*panchang.Session, types.MuhurtaRule, time.Time, time.Time, types.GeoLocation, types.MuhurtaScoreOptions) ([]types.MuhurtaDay, error)) handler {
	return func(a *args) (any, error) {
		return f(a.r.s, get[types.MuhurtaRule](a, 0), a.time(1), a.time(2), a.loc(3), get[types.MuhurtaScoreOptions](a, 4))
	}
}

func phasesInRange(f func(*panchang.Session, time.Time, time.Time) ([]types.MoonPhaseEvent, error)) handler {
	return func(a *args) (any, error) { return f(a.r.s, a.time(0), a.time(1)) }
}

var functions = map[string]handler{
	"referenceLocation": func(a *args) (any, error) {
		at, err := panchang.ReferenceLocation(get[types.Reference](a, 0))
		return place(at), err
	},
	"resolveLocation": func(a *args) (any, error) {
		at, mode, err := panchang.ResolveLocation(get[*types.GeoLocation](a, 0), get[types.Reference](a, 1))
		var o object
		if mode == types.ReferencePractical {
			o.add("location", at)
		} else {
			o.add("location", place(at))
		}
		o.add("reference", mode)
		return o, err
	},
	"formatInZone": func(a *args) (any, error) { return panchang.FormatInZone(a.time(0), a.int(1)), nil },

	"getDailyPanchang": func(a *args) (any, error) {
		day, ok, err := a.r.s.GetDailyPanchang(a.time(0), a.loc(1), get[dailyOptions](a, 2).public())
		return orNull(day, ok), err
	},
	"getInstantPanchang": func(a *args) (any, error) {
		at, ok, err := a.r.s.GetInstantPanchang(a.time(0), a.loc(1), get[types.InstantPanchangOptions](a, 2))
		return orNull(at, ok), err
	},
	"getSunrise":               rise((*panchang.Session).ComputeSunrise),
	"getSunset":                rise((*panchang.Session).ComputeSunset),
	"getMoonrise":              moonRise((*panchang.Session).GetMoonrise),
	"getMoonset":               moonRise((*panchang.Session).GetMoonset),
	"getAyanamsa":              func(a *args) (any, error) { return panchang.ComputeAyanamsa(a.time(0), a.ayanamsa(1)) },
	"getSiderealSunLongitude":  longitude((*panchang.Session).GetSiderealSunLongitude),
	"getSiderealMoonLongitude": longitude((*panchang.Session).GetSiderealMoonLongitude),

	"computeRashiChart":       birth((*panchang.Session).ComputeRashiChart),
	"computeNavamsa":          birth((*panchang.Session).ComputeNavamsa),
	"computeBhava":            birth((*panchang.Session).ComputeBhava),
	"computeShadbala":         birth((*panchang.Session).ComputeShadbala),
	"computeBhavaBala":        birth((*panchang.Session).ComputeBhavaBala),
	"computeUpagrahas":        birth((*panchang.Session).ComputeUpagrahas),
	"computeKpCuspalSubLords": birth((*panchang.Session).ComputeKpCuspalSubLords),
	"computePrashnaChart":     birth((*panchang.Session).ComputePrashnaChart),
	"computeDivisionalChart": func(a *args) (any, error) {
		return a.r.s.ComputeDivisionalChart(a.time(0), a.loc(1), get[types.Divisional](a, 2), get[types.BirthChartOptions](a, 3))
	},
	"computeLagna":      lagna((*panchang.Session).ComputeLagna),
	"computeHoraLagna":  lagna((*panchang.Session).ComputeHoraLagna),
	"computeGhatiLagna": lagna((*panchang.Session).ComputeGhatiLagna),
	"computeBhavaLagna": lagna((*panchang.Session).ComputeBhavaLagna),
	"computeSripatiLagna": func(a *args) (any, error) {
		if get[struct{ IncludeCusps bool }](a, 4).IncludeCusps {
			return a.r.s.ComputeSripatiLagnaWithCusps(a.time(0), a.loc(1), a.ayanamsa(2), a.lang(3))
		}
		return a.r.s.ComputeSripatiLagna(a.time(0), a.loc(1), a.ayanamsa(2), a.lang(3))
	},
	"computePlanetaryPositions": func(a *args) (any, error) {
		return a.r.s.ComputePlanetaryPositions(a.time(0), a.ayanamsa(1), a.indexName(2), a.indexName(3), get[types.NodeType](a, 4))
	},
	"computeVarshaphala":   atAge((*panchang.Session).ComputeVarshaphala),
	"computeTithiPravesha": atAge((*panchang.Session).ComputeTithiPravesha),

	"computeArgala": func(a *args) (any, error) {
		if get[struct{ IncludeTrikonargala bool }](a, 1).IncludeTrikonargala {
			return panchang.ComputeArgalaWithTrikonargala(a.chart(0)), nil
		}
		return panchang.ComputeArgala(a.chart(0)), nil
	},
	"computeArudhas": func(a *args) (any, error) { return panchang.ComputeArudhas(a.chart(0), a.lang(1)) },
	"computeAshtakavarga": func(a *args) (any, error) {
		return panchang.ComputeAshtakavarga(a.chart(0), get[types.AshtakavargaOptions](a, 1)), nil
	},
	"computeAspects": func(a *args) (any, error) {
		return panchang.ComputeAspects(a.chart(0), get[types.AspectsOptions](a, 1))
	},
	"computeJaiminiKarakas": func(a *args) (any, error) {
		if get[struct{ Variant string }](a, 1).Variant == "8-jaimini" {
			return panchang.ComputeJaimini8Karakas(a.chart(0))
		}
		return panchang.ComputeJaiminiKarakas(a.chart(0))
	},
	"computeKaalSarp":        reading(panchang.ComputeKaalSarp),
	"computeMangalDosha":     reading(panchang.ComputeMangalDosha),
	"computePitruDosha":      reading(panchang.ComputePitruDosha),
	"computeKpSignificators": reading(panchang.ComputeKpSignificators),
	"computeYogas": func(a *args) (any, error) {
		return panchang.ComputeYogas(a.chart(0), get[types.ComputeYogasOptions](a, 1))
	},
	"computeMangalCompatibility": func(a *args) (any, error) {
		return panchang.ComputeMangalCompatibility(a.chart(0), a.chart(1)), nil
	},

	"computeVimshottariDasha": dasha(panchang.ComputeVimshottariDasha),
	"computeAshtottariDasha":  dasha(panchang.ComputeAshtottariDasha),
	"computeYoginiDasha":      dasha(panchang.ComputeYoginiDasha),
	"computeVimshottariDashaFromBirth": func(a *args) (any, error) {
		return a.r.s.ComputeVimshottariDashaFromBirth(a.time(0), a.ayanamsa(1), a.time(2))
	},
	"computeVimshottariPratyantar": func(a *args) (any, error) {
		return panchang.ComputeVimshottariPratyantar(get[types.AntarDasha](a, 0))
	},
	"computeVimshottariPratyantarIn": func(a *args) (any, error) {
		return panchang.ComputeVimshottariPratyantarIn(get[types.MahaDasha](a, 0), get[types.AntarDasha](a, 1))
	},
	"computeCharaDasha": func(a *args) (any, error) {
		return a.r.s.ComputeCharaDasha(a.time(0), a.loc(1), a.ayanamsa(2), a.time(3))
	},
	"computeNarayanDasha": func(a *args) (any, error) {
		o := get[narayanOptions](a, 3)
		if o.Duration == "variable" {
			return a.r.s.ComputeNarayanDashaVariable(a.time(0), a.loc(1), a.ayanamsa(2), o.AsOfDate.Time())
		}
		return a.r.s.ComputeNarayanDasha(a.time(0), a.loc(1), a.ayanamsa(2), o.AsOfDate.Time())
	},
	"computeSadeSati": func(a *args) (any, error) { return a.r.s.ComputeSadeSati(a.int(0), a.time(1), a.ayanamsa(2)) },

	"computeAshtakoot": func(a *args) (any, error) {
		return panchang.ComputeAshtakoot(get[types.NatalMoon](a, 0), get[types.NatalMoon](a, 1), get[types.AshtakootOptions](a, 2))
	},
	"computePathuPorutham": func(a *args) (any, error) {
		return panchang.ComputePathuPorutham(get[types.NatalMoon](a, 0), get[types.NatalMoon](a, 1))
	},
	"computeKpSubLord":      func(a *args) (any, error) { return panchang.ComputeKpSubLord(a.float(0)), nil },
	"computeDignity":        func(a *args) (any, error) { return panchang.ComputeDignity(get[types.Graha](a, 0), a.int(1)) },
	"computeChandraBalam":   balam(panchang.ComputeChandraBalam),
	"computeTarabala":       balam(panchang.ComputeTarabala),
	"computeAnandadiYoga":   balam(panchang.ComputeAnandadiYoga),
	"computeGandaMula":      func(a *args) (any, error) { return panchang.ComputeGandaMula(a.int(0), a.lang(1)) },
	"computePanchaka":       func(a *args) (any, error) { return panchang.ComputePanchaka(a.float(0)), nil },
	"classifyPanchaka":      func(a *args) (any, error) { return panchang.ClassifyPanchaka(a.int(0)) },
	"isPanchakaDosha":       func(a *args) (any, error) { return panchang.IsPanchakaDosha(get[types.PanchakaType](a, 0)), nil },
	"computeVaraTithiYogas": func(a *args) (any, error) { return panchang.ComputeVaraTithiYogas(a.int(0), a.int(1)) },

	"computeRahuKalam":   ofWeekday(panchang.ComputeRahuKalam),
	"computeGulikaKalam": ofWeekday(panchang.ComputeGulikaKalam),
	"computeYamaganda":   ofWeekday(panchang.ComputeYamaganda),
	"computeAbhijitMuhurta": func(a *args) (any, error) {
		w, ok := panchang.ComputeAbhijitMuhurta(a.time(0), a.time(1), get[*int](a, 2))
		return orNull(asWindow(w), ok), nil
	},
	"computeBrahmaMuhurta":  ofTwo(panchang.ComputeBrahmaMuhurta),
	"computeVijayaMuhurta":  ofTwo(panchang.ComputeVijayaMuhurta),
	"computeMadhyahna":      ofTwo(panchang.ComputeMadhyahna),
	"computeNishitaMuhurta": ofTwo(panchang.ComputeNishitaMuhurta),
	"computeSayahnaSandhya": ofTwo(panchang.ComputeSayahnaSandhya),
	"computeGodhuliMuhurta": func(a *args) (any, error) { return asWindow(panchang.ComputeGodhuliMuhurta(a.time(0))), nil },
	"computePratahSandhya": func(a *args) (any, error) {
		return asWindow(panchang.ComputePratahSandhya(a.time(0), a.time(1), a.time(2))), nil
	},
	"computeDoGhati": func(a *args) (any, error) {
		d := panchang.ComputeDoGhati(a.time(0), a.time(1), a.time(2), a.indexName(3), a.qualityName(4))
		return halves{asSlots(d.Day, doGhatiSlot), asSlots(d.Night, doGhatiSlot)}, nil
	},
	"computeGowriPanchangam": func(a *args) (any, error) {
		g := panchang.ComputeGowriPanchangam(a.time(0), a.time(1), a.time(2), a.int(3), a.indexName(4), a.qualityName(5))
		return halves{asSlots(g.Day, gowriSlot), asSlots(g.Night, gowriSlot)}, nil
	},
	"computeAmritKalaWindows": moonWindows(panchang.ComputeAmritKalaWindows),
	"computeVarjyamWindows":   moonWindows(panchang.ComputeVarjyamWindows),
	"computePanchakaRahita":   moonWindows(panchang.ComputePanchakaRahita),
	"computeVarjyam": func(a *args) (any, error) {
		w, ok, err := panchang.ComputeVarjyam(a.int(0), a.time(1), a.time(2), a.moon(3))
		return orNull(asWindow(w), ok), err
	},
	"findPanchakaOnset": func(a *args) (any, error) {
		at, ok := panchang.FindPanchakaOnset(a.time(0), a.moon(1))
		return orNull(at, ok), nil
	},

	"getUpcomingSolarEclipse": upcoming((*panchang.Session).GetUpcomingSolarEclipse),
	"getUpcomingLunarEclipse": upcoming((*panchang.Session).GetUpcomingLunarEclipse),
	"isEclipseVisibleAnyPhase": func(a *args) (any, error) {
		return a.r.s.IsEclipseVisibleAnyPhase(get[types.EclipseInfo](a, 0), a.loc(1)), nil
	},
	"getEclipseDuringDay": func(a *args) (any, error) {
		var own types.SyzygyLongitudes
		if a.has(4) {
			given := decode[longitudes](a.raw[4])
			own = types.SyzygyLongitudes{TropicalMoon: a.longitude(given.TropicalMoon), TropicalSun: a.longitude(given.TropicalSun)}
		}
		e, ok := a.r.s.GetEclipseDuringDay(a.time(0), a.time(1), a.loc(2), a.lang(3), own)
		return orNull(e, ok), nil
	},
	"computeEclipsesInRange": func(a *args) (any, error) { return a.r.s.ComputeEclipsesInRange(a.time(0), a.time(1), a.loc(2)) },
	"computeEclipsesForYear": func(a *args) (any, error) {
		return a.r.s.ComputeEclipsesForYear(a.int(0), a.loc(1), get[zoneOptions](a, 2).Timezone.Timezone)
	},
	"getUpcomingEclipses":      func(a *args) (any, error) { return a.r.s.GetUpcomingEclipses(a.time(0), a.loc(1), a.int(2)) },
	"computeMoonPhasesInRange": phasesInRange((*panchang.Session).ComputeMoonPhasesInRange),
	"getMoonPhasesInRange":     phasesInRange((*panchang.Session).GetMoonPhasesInRange),
	"computeMoonPhasesForYear": func(a *args) (any, error) {
		return a.r.s.ComputeMoonPhasesForYear(a.int(0), get[types.MoonPhasesForYearOptions](a, 1))
	},

	"computeEkadashiDatesForYear": yearly((*panchang.Session).ComputeEkadashiDatesForYear),
	"computeSankrantisForYear":    yearly((*panchang.Session).ComputeSankrantisForYear),
	"computeFestivalsForYear":     yearly((*panchang.Session).ComputeFestivalsForYear),
	"computeFestivalsInRange": func(a *args) (any, error) {
		return a.r.s.ComputeFestivalsInRange(a.time(0), a.time(1), a.loc(2), get[types.YearlyListingOptions](a, 3))
	},
	"getHinduNewYear": func(a *args) (any, error) {
		at, ok, err := a.r.s.GetHinduNewYear(a.int(0), get[types.FestivalRegion](a, 1), a.loc(2), get[types.ConvertOptions](a, 3))
		return orNull(at, ok), err
	},
	"convertGregorianToHindu": func(a *args) (any, error) {
		return a.r.s.ConvertGregorianToHindu(a.time(0), a.loc(1), get[types.ConvertOptions](a, 2))
	},
	"convertHinduToGregorian": func(a *args) (any, error) {
		return a.r.s.ConvertHinduToGregorian(get[types.HinduDateCoords](a, 0), a.loc(1), get[types.ConvertOptions](a, 2))
	},
	"getKaliYugaYear": func(a *args) (any, error) { return a.r.s.GetKaliYugaYear(a.time(0)) },
	"computeSamvat":   func(a *args) (any, error) { return a.r.s.ComputeSamvat(a.time(0)) },

	"scoreMuhurta": func(a *args) (any, error) {
		return a.r.s.ScoreMuhurta(a.time(0), a.loc(1), get[types.MuhurtaRule](a, 2), get[types.MuhurtaScoreOptions](a, 3))
	},
	"computeAuspiciousDatesInRange": inRange((*panchang.Session).ComputeAuspiciousDatesInRange),
	"findAuspiciousDates":           inRange((*panchang.Session).FindAuspiciousDates),
	"computeAuspiciousDatesForYear": func(a *args) (any, error) {
		return a.r.s.ComputeAuspiciousDatesForYear(a.int(0), get[types.MuhurtaRule](a, 1), a.loc(2), get[types.MuhurtaScoreOptions](a, 3))
	},

	"buildFestivalsTable":  table((*panchang.Session).BuildFestivalsTable),
	"buildEclipsesTable":   table((*panchang.Session).BuildEclipsesTable),
	"buildMoonPhasesTable": table((*panchang.Session).BuildMoonPhasesTable),
	"buildMuhurtaTable":    table((*panchang.Session).BuildMuhurtaTable),

	"readFestivalsYearRange":  yearRange(festivalsFile, panchang.ReadFestivalsYearRange),
	"readFestivalsForYear":    ofYear(festivalsFile, panchang.ReadFestivalsForYear),
	"readFestivalsForDate":    ofDate(festivalsFile, panchang.ReadFestivalsForDate, panchang.ReadFestivalsForDateKey),
	"readEclipsesYearRange":   yearRange(eclipsesFile, panchang.ReadEclipsesYearRange),
	"readEclipsesForYear":     ofYear(eclipsesFile, panchang.ReadEclipsesForYear),
	"readEclipsesForDate":     ofDate(eclipsesFile, panchang.ReadEclipsesForDate, panchang.ReadEclipsesForDateKey),
	"readMoonPhasesYearRange": yearRange(phasesFile, panchang.ReadMoonPhasesYearRange),
	"readMoonPhasesForYear":   ofYear(phasesFile, panchang.ReadMoonPhasesForYear),
	"readMoonPhasesForDate":   ofDate(phasesFile, panchang.ReadMoonPhasesForDate, panchang.ReadMoonPhasesForDateKey),
	"readMuhurtaYearRange":    yearRange(muhurtaFile, panchang.ReadMuhurtaYearRange),
	"readMuhurtaOccasion":     func(a *args) (any, error) { return panchang.ReadMuhurtaOccasion(muhurtaFile(a)), nil },
	"readMuhurtaForYear": func(a *args) (any, error) {
		days, ok := panchang.ReadMuhurtaForYear(muhurtaFile(a), a.int(1))
		return orNull(days, ok), nil
	},
	"readMuhurtaForDate": func(a *args) (any, error) {
		if _, ok := marker(a.raw[1], "$date"); ok {
			day, ok := panchang.ReadMuhurtaForDate(muhurtaFile(a), a.time(1))
			return orNull(day, ok), nil
		}
		day, ok := panchang.ReadMuhurtaForDateKey(muhurtaFile(a), get[string](a, 1))
		return orNull(day, ok), nil
	},
	"readBestMuhurtaDays": func(a *args) (any, error) { return panchang.ReadBestMuhurtaDays(muhurtaFile(a), a.int(1)), nil },
}

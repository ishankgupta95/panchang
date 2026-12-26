// Package rules holds the stock muhurta rule for each occasion the library ships,
// keyed by occasion name.
package rules

import "github.com/ishankgupta95/panchang/source/go/v5/internal/muhurta"

func bothPakshas(numbers ...int) []int {
	out := make([]int, 0, len(numbers)*2)
	for _, n := range numbers {
		out = append(out, n-1, n+14)
	}
	for i := 1; i < len(out); i++ {
		v := out[i]
		j := i - 1
		for j >= 0 && out[j] > v {
			out[j+1] = out[j]
			j--
		}
		out[j+1] = v
	}
	return out
}

func concat(lists ...[]int) []int {
	n := 0
	for _, l := range lists {
		n += len(l)
	}
	out := make([]int, 0, n)
	for _, l := range lists {
		out = append(out, l...)
	}
	return out
}

const Purnima = 14

const Amavasya = 29

var rikta = bothPakshas(4, 9, 14)

var ashtami = bothPakshas(8)

const (
	nAshwini          = 0
	nBharani          = 1
	nKrittika         = 2
	nRohini           = 3
	nMrigashira       = 4
	nArdra            = 5
	nPunarvasu        = 6
	nPushya           = 7
	nAshlesha         = 8
	nMagha            = 9
	nPurvaPhalguni    = 10
	nUttaraPhalguni   = 11
	nHasta            = 12
	nChitra           = 13
	nSwati            = 14
	nVishakha         = 15
	nAnuradha         = 16
	nJyeshtha         = 17
	nMula             = 18
	nPurvaAshadha     = 19
	nUttaraAshadha    = 20
	nShravana         = 21
	nDhanishtha       = 22
	nShatabhisha      = 23
	nPurvaBhadrapada  = 24
	nUttaraBhadrapada = 25
	nRevati           = 26
)

var dakshinayana = []int{3, 4, 5, 6, 7, 8}

const meena = 11

const (
	vyatipata = 16
	vaidhriti = 26
)

// Vishkambha, Atiganda, Shula, Ganda, Vyaghata, Vajra, Vyatipata, Parigha, Vaidhriti.
var nineBadYogas = []int{0, 5, 8, 9, 12, 14, vyatipata, 18, vaidhriti}

func ptr(v float64) *float64 { return &v }

// samskaraWindow has what every samskara avoids whatever its own lists say:
// Bhadra, Vyatipata and Vaidhriti.
func samskaraWindow(nakshatras, tithis, varas []int, daylightShare *float64) *muhurta.MuhurtaWindowRule {
	return &muhurta.MuhurtaWindowRule{
		Nakshatras:    nakshatras,
		Tithis:        tithis,
		Varas:         varas,
		ExcludeYogas:  []int{vyatipata, vaidhriti},
		ExcludeVishti: true,
		DaylightShare: daylightShare,
	}
}

// samskaraNakshatras are the nakshatras most child samskaras share.
var samskaraNakshatras = []int{
	nAshwini, nRohini, nMrigashira, nPunarvasu, nPushya, nUttaraPhalguni, nHasta, nChitra,
	nSwati, nAnuradha, nUttaraAshadha, nShravana, nDhanishtha, nShatabhisha, nUttaraBhadrapada, nRevati,
}

var vivahNakshatras = []int{
	nRohini, nMrigashira, nMagha, nUttaraPhalguni, nHasta, nSwati,
	nAnuradha, nMula, nUttaraAshadha, nUttaraBhadrapada, nRevati,
}

// VivahRule's windows are those the reference almanac prints: any weekday and
// any tithi, while one of the eleven nakshatras runs, outside the nine bad yogas,
// Bhadra, the fixed karanas and gandanta. The tithi and weekday lists, which it
// gives as advice, only rank the days.
//
// The months are the North Indian custom: no wedding in Kharmas, in Chaturmas, or
// with the Sun in Karka even before Chaturmas opens. Tamil custom allows Panguni
// (Meena) and Aavani (Simha), and avoids Aadi, Purattasi and Margazhi: copy the
// rule with both flags off and ExcludeSolarMonths 3, 5 and 8.
var VivahRule = muhurta.MuhurtaRule{
	Occasion:             "vivah",
	Name:                 "Vivah (wedding)",
	AuspiciousTithis:     bothPakshas(2, 3, 5, 7, 11, 13),
	InauspiciousTithis:   concat(rikta, ashtami, []int{Purnima, Amavasya}),
	AuspiciousNakshatras: vivahNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5},
	InauspiciousVaras:    []int{0, 2, 6},
	ExcludeAdhikaMasa:    true,
	ExcludeKharmas:       true,
	ExcludeChaturmas:     true,
	ExcludeSolarMonths:   []int{3},
	ExcludeCombustion:    true,
	Window: &muhurta.MuhurtaWindowRule{
		Nakshatras:          vivahNakshatras,
		ExcludeYogas:        nineBadYogas,
		ExcludeVishti:       true,
		ExcludeFixedKaranas: true,
		ExcludeGandanta:     true,
	},
}

var grihaPraveshNakshatras = []int{
	nRohini, nMrigashira, nUttaraPhalguni, nChitra, nAnuradha,
	nUttaraAshadha, nUttaraBhadrapada, nRevati,
}

var grihaPraveshTithis = []int{1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25}

// GrihaPraveshRule's windows are those the reference almanac prints, which do not
// avoid Bhadra. It chooses housewarming days by the lunar month, not by Kharmas
// or Chaturmas: only Vaishakha, Jyeshtha, Kartika, Margashirsha, Magha and
// Phalguna (amanta). Set ExcludeKharmas and ExcludeChaturmas too for the stricter
// custom.
var GrihaPraveshRule = muhurta.MuhurtaRule{
	Occasion:             "grihaPravesh",
	Name:                 "Griha Pravesh (housewarming)",
	AuspiciousTithis:     grihaPraveshTithis,
	AuspiciousNakshatras: grihaPraveshNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5, 6},
	InauspiciousVaras:    []int{0, 2},
	ExcludeAdhikaMasa:    true,
	ExcludeAmavasya:      true,
	ExcludeLunarMonths:   []int{0, 3, 4, 5, 6, 9},
	ExcludeCombustion:    true,
	Window: &muhurta.MuhurtaWindowRule{
		Nakshatras: grihaPraveshNakshatras,
		Tithis:     grihaPraveshTithis,
		Varas:      []int{1, 3, 4, 5, 6},
	},
}

// NamakaranaRule has no season, nor does combustion bar it. On the eleventh or
// twelfth day after the birth no muhurta is needed.
var NamakaranaRule = muhurta.MuhurtaRule{
	Occasion:             "namakarana",
	Name:                 "Namakarana (naming ceremony)",
	AuspiciousTithis:     bothPakshas(1, 2, 3, 5, 7, 10, 11, 12, 13),
	AuspiciousNakshatras: samskaraNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5},
	ExcludeEclipse:       true,
	Window: samskaraWindow(samskaraNakshatras, bothPakshas(1, 2, 3, 5, 7, 10, 11, 12, 13),
		[]int{1, 3, 4, 5}, ptr(1)),
}

// VidyarambhRule bars no month: Vijayadashami, inside Chaturmas, is the
// best-known day for it.
var VidyarambhRule = muhurta.MuhurtaRule{
	Occasion:             "vidyarambh",
	Name:                 "Vidyarambh (commencement of education)",
	AuspiciousTithis:     bothPakshas(2, 3, 5, 6, 10, 11, 12),
	AuspiciousNakshatras: samskaraNakshatras,
	AuspiciousVaras:      []int{0, 3, 4, 5},
	InauspiciousVaras:    []int{1, 2, 6},
	ExcludeAdhikaMasa:    true,
	Window: samskaraWindow(samskaraNakshatras, bothPakshas(2, 3, 5, 6, 10, 11, 12),
		[]int{0, 3, 4, 5}, ptr(1)),
}

var vahanNakshatras = []int{
	nRohini, nMrigashira, nPunarvasu, nPushya, nAnuradha, nHasta,
	nChitra, nSwati, nShravana, nDhanishtha, nShatabhisha, nRevati,
}

var vahanTithis = []int{2, 4, 5, 7, 9, 10, 12, Purnima, 15, 17, 19, 20, 22, 24, 25, 27}

// VahanKharidiRule is the classical "shopping" muhurta, also used for gold and
// property. The windows are those the reference almanac prints: Kharmas,
// Chaturmas, Bhadra and combustion do not bar them, and none may open later than
// 15 hours after sunrise.
var VahanKharidiRule = muhurta.MuhurtaRule{
	Occasion:             "vahanKharidi",
	Name:                 "Vahan Kharidi (vehicle purchase)",
	AuspiciousTithis:     vahanTithis,
	AuspiciousNakshatras: vahanNakshatras,
	AuspiciousVaras:      []int{0, 1, 3, 4, 5},
	InauspiciousVaras:    []int{2, 6},
	ExcludeAdhikaMasa:    true,
	ExcludePitruPaksha:   true,
	Window: &muhurta.MuhurtaWindowRule{
		Nakshatras:       vahanNakshatras,
		Tithis:           vahanTithis,
		Varas:            []int{0, 1, 3, 4, 5},
		LatestStartHours: ptr(15),
	},
}

var annaprashanTithis = []int{1, 2, 4, 6, 9, 12, Purnima, 16, 17, 19, 21}

// AnnaprashanRule is tied to the child's age, so no month bars it, nor does
// combustion.
var AnnaprashanRule = muhurta.MuhurtaRule{
	Occasion:             "annaprashan",
	Name:                 "Annaprashan (first solid food)",
	AuspiciousTithis:     annaprashanTithis,
	AuspiciousNakshatras: samskaraNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5},
	Window:               samskaraWindow(samskaraNakshatras, annaprashanTithis, []int{1, 3, 4, 5}, ptr(1)),
}

var mundanNakshatras = []int{
	nAshwini, nMrigashira, nPunarvasu, nPushya, nHasta, nChitra,
	nSwati, nJyeshtha, nShravana, nDhanishtha, nShatabhisha, nRevati,
}

// MundanRule keeps to Uttarayana without Meena, and to the day. Some almanacs do
// print days in Meena: ExcludeSolarMonths 3 to 8.
var MundanRule = muhurta.MuhurtaRule{
	Occasion:             "mundan",
	Name:                 "Mundan (first hair-cutting)",
	AuspiciousTithis:     bothPakshas(2, 3, 5, 7, 10, 11, 13),
	AuspiciousNakshatras: mundanNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5},
	InauspiciousVaras:    []int{2, 6},
	ExcludeAdhikaMasa:    true,
	ExcludeEclipse:       true,
	ExcludeChaturmas:     true,
	ExcludeSolarMonths:   concat(dakshinayana, []int{meena}),
	ExcludeCombustion:    true,
	Window: samskaraWindow(mundanNakshatras, bothPakshas(2, 3, 5, 7, 10, 11, 13),
		[]int{1, 3, 4, 5}, ptr(1)),
}

var upanayanamTithis = []int{1, 2, 4, 9, 10, 11, 16, 17, 19}

// UpanayanamRule keeps to Uttarayana, in the first two thirds of the day. The
// texts count Meena among its best months; for the custom that leaves it out as
// Kharmas, set ExcludeKharmas on a copy.
var UpanayanamRule = muhurta.MuhurtaRule{
	Occasion:             "upanayanam",
	Name:                 "Upanayanam (sacred thread ceremony)",
	AuspiciousTithis:     upanayanamTithis,
	AuspiciousNakshatras: samskaraNakshatras,
	AuspiciousVaras:      []int{3, 4, 5},
	InauspiciousVaras:    []int{2, 6},
	ExcludeAdhikaMasa:    true,
	ExcludeEclipse:       true,
	ExcludeChaturmas:     true,
	ExcludeSolarMonths:   dakshinayana,
	ExcludeCombustion:    true,
	Window:               samskaraWindow(samskaraNakshatras, upanayanamTithis, []int{0, 1, 3, 4, 5}, ptr(2.0/3)),
}

var karnavedhaNakshatras = []int{
	nAshwini, nMrigashira, nPunarvasu, nPushya, nHasta, nChitra,
	nAnuradha, nShravana, nDhanishtha, nRevati,
}

var KarnavedhaRule = muhurta.MuhurtaRule{
	Occasion:             "karnavedha",
	Name:                 "Karnavedha (ear piercing)",
	AuspiciousTithis:     concat(bothPakshas(1, 2, 3, 5, 6, 7, 8, 10, 11, 12, 13), []int{Purnima}),
	AuspiciousNakshatras: karnavedhaNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5},
	ExcludeAdhikaMasa:    true,
	ExcludeKharmas:       true,
	ExcludeChaturmas:     true,
	Window: samskaraWindow(karnavedhaNakshatras,
		concat(bothPakshas(1, 2, 3, 5, 6, 7, 8, 10, 11, 12, 13), []int{Purnima}),
		[]int{1, 3, 4, 5}, ptr(1)),
}

// AksharabhyasamRule is for the Uttarayana of the fifth year. Vijayadashami,
// which many families use, is outside it: VidyarambhRule keeps it.
var AksharabhyasamRule = muhurta.MuhurtaRule{
	Occasion:             "aksharabhyasam",
	Name:                 "Aksharabhyasam (introduction to letters)",
	AuspiciousTithis:     bothPakshas(2, 3, 5, 6, 10, 11, 12),
	AuspiciousNakshatras: samskaraNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5},
	ExcludeAdhikaMasa:    true,
	ExcludeSolarMonths:   dakshinayana,
	Window: samskaraWindow(samskaraNakshatras, bothPakshas(2, 3, 5, 6, 10, 11, 12),
		[]int{1, 3, 4, 5}, ptr(1)),
}

var seemanthamNakshatras = []int{
	nRohini, nMrigashira, nPunarvasu, nPushya, nUttaraPhalguni, nHasta, nSwati,
	nAnuradha, nMula, nUttaraAshadha, nShravana, nUttaraBhadrapada,
}

// SeemanthamRule is tied to the month of pregnancy, so no month bars it, nor does
// combustion.
var SeemanthamRule = muhurta.MuhurtaRule{
	Occasion:             "seemantham",
	Name:                 "Seemantham (Vedic baby shower)",
	AuspiciousTithis:     bothPakshas(1, 2, 3, 5, 7, 10, 11, 13),
	AuspiciousNakshatras: seemanthamNakshatras,
	AuspiciousVaras:      []int{0, 2, 4},
	Window: samskaraWindow(seemanthamNakshatras, bothPakshas(1, 2, 3, 5, 7, 10, 11, 13),
		[]int{0, 2, 4}, ptr(1)),
}

var shopNakshatras = []int{
	nRohini, nPunarvasu, nPushya, nUttaraPhalguni, nHasta, nChitra, nAnuradha,
	nUttaraAshadha, nShravana, nUttaraBhadrapada, nRevati,
}

// ShopOpeningRule: almanacs agree on leaving out the Rikta tithis, Amavasya,
// Tuesday and Adhika months, and not on the rest.
var ShopOpeningRule = muhurta.MuhurtaRule{
	Occasion:             "shopOpening",
	Name:                 "Shop / business opening",
	AuspiciousTithis:     bothPakshas(1, 2, 5, 6, 10, 11, 13),
	AuspiciousNakshatras: shopNakshatras,
	AuspiciousVaras:      []int{1, 3, 4, 5},
	InauspiciousVaras:    []int{0, 2, 6},
	ExcludeAdhikaMasa:    true,
	Window: samskaraWindow(shopNakshatras,
		concat(bothPakshas(1, 2, 3, 5, 6, 7, 8, 10, 11, 12, 13), []int{Purnima}),
		[]int{0, 1, 3, 4, 5, 6}, ptr(1)),
}

var travelNakshatras = []int{
	nAshwini, nRohini, nMrigashira, nPunarvasu, nPushya, nUttaraPhalguni, nHasta, nAnuradha,
	nUttaraAshadha, nShravana, nDhanishtha, nUttaraBhadrapada, nRevati,
}

// TravelStartRule is for ordinary travel, at any hour: no month bars it.
var TravelStartRule = muhurta.MuhurtaRule{
	Occasion:             "travelStart",
	Name:                 "Travel start (Yatra)",
	AuspiciousTithis:     bothPakshas(2, 3, 5, 6, 7, 10, 11, 12, 13),
	AuspiciousNakshatras: travelNakshatras,
	InauspiciousVaras:    []int{2, 6},
	Window: samskaraWindow(travelNakshatras, bothPakshas(2, 3, 5, 6, 7, 10, 11, 12, 13),
		[]int{0, 1, 3, 4, 5}, nil),
}

var order = []string{
	"vivah", "grihaPravesh", "namakarana", "vidyarambh", "vahanKharidi",
	"annaprashan", "mundan", "upanayanam", "karnavedha", "aksharabhyasam",
	"seemantham", "shopOpening", "travelStart",
}

var stock = map[string]muhurta.MuhurtaRule{
	"vivah":          VivahRule,
	"grihaPravesh":   GrihaPraveshRule,
	"namakarana":     NamakaranaRule,
	"vidyarambh":     VidyarambhRule,
	"vahanKharidi":   VahanKharidiRule,
	"annaprashan":    AnnaprashanRule,
	"mundan":         MundanRule,
	"upanayanam":     UpanayanamRule,
	"karnavedha":     KarnavedhaRule,
	"aksharabhyasam": AksharabhyasamRule,
	"seemantham":     SeemanthamRule,
	"shopOpening":    ShopOpeningRule,
	"travelStart":    TravelStartRule,
}

func Order() []string {
	out := make([]string, len(order))
	copy(out, order)
	return out
}

func Get(occasion string) (muhurta.MuhurtaRule, bool) {
	r, ok := stock[occasion]
	return r, ok
}

func All() []muhurta.MuhurtaRule {
	out := make([]muhurta.MuhurtaRule, 0, len(order))
	for _, id := range order {
		out = append(out, stock[id])
	}
	return out
}

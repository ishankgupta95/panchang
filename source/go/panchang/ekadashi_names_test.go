package panchang

import (
	"encoding/json"
	"strings"
	"testing"
	"time"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

type ekadashiNamesFixture struct {
	Spellings map[types.Language]map[string]string `json:"spellings"`
	Years     []struct {
		Year     int               `json:"year"`
		Location types.GeoLocation `json:"location"`
		Timezone int               `json:"timezone"`
		Fasts    []struct {
			Date  string `json:"date"`
			Name  string `json:"name"`
			Hindi string `json:"hindi"`
		} `json:"fasts"`
		Gauna []struct {
			Date string `json:"date"`
			Name string `json:"name"`
		} `json:"gauna"`
	} `json:"years"`
}

// TestEkadashiNamesMatchTheAlmanac holds the name of every Ekadashi of 2026 and
// 2027 to a published list. The goldens cannot: they are the TypeScript's own.
func TestEkadashiNamesMatchTheAlmanac(t *testing.T) {
	raw, err := repopath.ReadTestData("almanac", "almanac-ekadashi-names-2026-2027.json")
	if err != nil {
		t.Fatal(err)
	}
	var fx ekadashiNamesFixture
	if err := json.Unmarshal(raw, &fx); err != nil {
		t.Fatal(err)
	}
	s := New()
	check := func(loc types.GeoLocation, offset int, date, festival, published string, lang types.Language, masa types.MasaSystem) {
		t.Helper()
		noon, err := time.Parse(time.RFC3339, date+"T12:00:00Z")
		if err != nil {
			t.Fatal(err)
		}
		day, ok, err := s.GetDailyPanchang(noon, loc, types.PanchangOptions{
			InstantPanchangOptions: types.InstantPanchangOptions{Language: lang, MasaSystem: masa},
			Timezone:               OffsetMinutes(offset),
			Sections:               Sections(types.SectionFestivals),
			SectionsGiven:          true,
		})
		if err != nil || !ok {
			t.Fatalf("%s: ok %v, err %v", date, ok, err)
		}
		want, respelled := fx.Spellings[lang][published]
		if !respelled {
			want = published
		}
		got := []string{}
		for _, f := range day.Festivals {
			if f.Key == festival {
				got = append(got, f.Description)
			}
		}
		if strings.Join(got, ", ") != want {
			t.Errorf("%s %s %s %s: got %q, want %q", date, festival, lang, masa, got, want)
		}
	}
	names := 0
	for _, y := range fx.Years {
		for _, f := range y.Fasts {
			for _, masa := range types.AllMasaSystems {
				check(y.Location, y.Timezone, f.Date, "smarta_ekadashi", f.Name, types.LanguageEn, masa)
				names++
			}
			if f.Hindi != "" {
				check(y.Location, y.Timezone, f.Date, "smarta_ekadashi", f.Hindi, types.LanguageHi, types.Purnimanta)
				names++
			}
		}
		for _, g := range y.Gauna {
			check(y.Location, y.Timezone, g.Date, "vaishnava_ekadashi", g.Name, types.LanguageEn, types.Purnimanta)
			names++
		}
	}
	if names != 126 {
		t.Errorf("checked %d names, want 126: 24 and 25 fasts in two month systems, 24 in Hindi, 4 Gauna", names)
	}
}

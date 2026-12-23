// Command benchapi times the public API: the cases of parity/bench-api.src.ts. Run it through
// parity/bench-api.sh.
package main

import (
	"fmt"
	"sort"
	"time"

	"github.com/ishankgupta95/panchang/source/go/v5/panchang"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

const day = 24 * time.Hour

func run(name string, times int, each float64, body func(i int) error) {
	took := make([]float64, times)
	for i := range took {
		start := time.Now()
		if err := body(i); err != nil {
			panic(err)
		}
		took[i] = float64(time.Since(start).Nanoseconds()) / 1e3 / each
	}
	sort.Float64s(took)
	fmt.Printf("%s %.1f\n", name, took[times/2])
}

func date(year int) time.Time { return time.Date(year, 1, 1, 0, 0, 0, 0, time.UTC) }

func main() {
	s := panchang.New()
	place := types.GeoLocation{Latitude: 18.5204, Longitude: 73.8567}
	zone := panchang.OffsetMinutes(330)
	listing := types.YearlyListingOptions{Timezone: zone}

	run("festivals_year", 30, 1, func(i int) error {
		_, err := s.ComputeFestivalsForYear(1950+i, place, listing)
		return err
	})
	run("eclipses_year", 30, 1, func(i int) error {
		_, err := s.ComputeEclipsesForYear(1900+i, place, zone)
		return err
	})
	run("phases_year", 20, 1, func(i int) error {
		_, err := s.ComputeMoonPhasesForYear(1930+i, types.MoonPhasesForYearOptions{Timezone: zone})
		return err
	})
	vivah := panchang.StockMuhurtaRules()[0]
	run("muhurta_60", 20, 1, func(i int) error {
		start := date(1980 + i)
		_, err := s.ComputeAuspiciousDatesInRange(
			vivah, start, start.Add(59*day), place, types.MuhurtaScoreOptions{Timezone: zone})
		return err
	})
	// Another session: the years that the first one keeps would slow down the lookups.
	s = panchang.New()
	month := func(i int) error {
		for k := 0; k < 30; k++ {
			at := date(2010).Add(time.Duration(i*30+k) * day)
			if _, _, err := s.GetDailyPanchang(at, place, types.PanchangOptions{Timezone: zone}); err != nil {
				return err
			}
		}
		return nil
	}
	run("new_day", 40, 30, month)
	run("known_day", 40, 30, func(i int) error { return month(39 - i) })
	birth := func(i int) time.Time {
		return time.UnixMilli(date(2021).UnixMilli() + int64(float64(i)*1.37*86_400_000)).UTC()
	}
	run("rashi", 400, 1, func(i int) error {
		_, err := s.ComputeRashiChart(birth(i), place, types.BirthChartOptions{})
		return err
	})
	run("shadbala", 400, 1, func(i int) error {
		_, err := s.ComputeShadbala(birth(400+i), place, types.BirthChartOptions{})
		return err
	})
}

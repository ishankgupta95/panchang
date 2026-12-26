package core

import (
	"math"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/astronomy"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/jsnum"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

type BoundsAt func(refMs int64) (astronomy.NewMoonBounds, error)

func ComputeChandraMasa(
	siderealSun, siderealMoon float64,
	nameFn func(index int, isAdhika bool) string,
	system types.MasaSystem,
	refDateMs int64,
	getSiderealSun LongitudeAt,
	getBounds BoundsAt,
) (types.ChandraMasaInfo, error) {
	elongation := jsnum.Mod((siderealMoon-siderealSun)+360, 360)

	bounds, err := getBounds(refDateMs)
	if err != nil {
		return types.ChandraMasaInfo{}, err
	}
	sunAtPrevNewMoon := jsnum.Mod(jsnum.Mod(getSiderealSun(bounds.PrevMs), 360)+360, 360)
	sunAtNextNewMoon := jsnum.Mod(jsnum.Mod(getSiderealSun(bounds.NextMs), 360)+360, 360)
	solarMonthAtPrev := int(math.Floor(sunAtPrevNewMoon / 30))
	solarMonthAtNext := int(math.Floor(sunAtNextNewMoon / 30))

	isAdhika := solarMonthAtPrev == solarMonthAtNext

	amantaIndex := (solarMonthAtPrev + 1) % 12
	amantaName := nameFn(amantaIndex, isAdhika)

	isKrishnaPaksha := elongation >= 180
	purnimantaIndex := amantaIndex
	if isKrishnaPaksha && !isAdhika {
		purnimantaIndex = (amantaIndex + 1) % 12
	}
	purnimantaName := nameFn(purnimantaIndex, isAdhika)

	index, name := purnimantaIndex, purnimantaName
	if system == types.Amanta {
		index, name = amantaIndex, amantaName
	}

	return types.ChandraMasaInfo{
		Index:           index,
		Name:            name,
		IsAdhika:        isAdhika,
		System:          system,
		AmantaIndex:     amantaIndex,
		AmantaName:      amantaName,
		PurnimantaIndex: purnimantaIndex,
		PurnimantaName:  purnimantaName,
	}, nil
}

// IsNextMasaAdhika is whether the lunation after today's is adhika. Bathukamma opens on the last
// Amavasya before Navaratri, so an Adhika Ashwin (2020) moves it on a month.
func IsNextMasaAdhika(refDateMs int64, getSiderealSun LongitudeAt, getBounds BoundsAt) (bool, error) {
	today, err := getBounds(refDateMs)
	if err != nil {
		return false, err
	}
	following, err := getBounds(today.NextMs + 15*86_400_000)
	if err != nil {
		return false, err
	}
	rashiAt := func(ms int64) int {
		return int(math.Floor(jsnum.Mod(jsnum.Mod(getSiderealSun(ms), 360)+360, 360) / 30))
	}
	return rashiAt(today.NextMs) == rashiAt(following.NextMs), nil
}

// LostMasaIndex is the amanta month a kshaya lunation swallows (its two Sankrantis name two months,
// and it keeps the first); ok is false for any other month. 1983: Pausha held Magha too, and Adhika
// Phalguna followed.
func LostMasaIndex(refDateMs int64, getSiderealSun LongitudeAt, getBounds BoundsAt) (index int, ok bool, err error) {
	bounds, err := getBounds(refDateMs)
	if err != nil {
		return 0, false, err
	}
	rashiAt := func(ms int64) int {
		return int(math.Floor(jsnum.Mod(jsnum.Mod(getSiderealSun(ms), 360)+360, 360) / 30))
	}
	atPrev := rashiAt(bounds.PrevMs)
	if (rashiAt(bounds.NextMs)-atPrev+12)%12 != 2 {
		return 0, false, nil
	}
	return (atPrev + 2) % 12, true, nil
}

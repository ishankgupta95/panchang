// Package astronomy is the built-in ephemeris: Sun and Moon positions from frozen
// VSOP87D, ELP2000-82B and IAU2000 nutation series, sidereal time, rise and set
// searches, eclipses and lunar phases. EphemerisCtx carries the per-request memo.
package astronomy

import (
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

func ComputeAyanamsa(ms int64, typ types.AyanamsaType) (float64, error) {
	t := julianCenturiesFromJ2000(ms)

	switch typ {
	case types.Lahiri:
		return lahiriAyanamsa(t), nil
	case types.Raman:
		return ramanAyanamsa(t), nil
	case types.Krishnamurti:
		return kpAyanamsa(t), nil
	case types.TrueChitra:
		return trueChitraAyanamsa(t), nil
	case types.Thirukanitham:
		return thirukanithamAyanamsa(t), nil
	default:
		return 0, types.Codef(types.ErrInvalidAyanamsa, "Unknown ayanamsa type: %s", typ)
	}
}

const lahiriJ2000Deg float64 = 23.863801

func precessionArcsec(t float64) float64 {
	return float64(5029.0966*t) + float64(1.112*t*t) - float64(0.000006*t*t*t)
}

const (
	offsetKP            float64 = -0.103561
	offsetThirukanitham float64 = +0.018456
	offsetRaman         float64 = -1.453010
)

// trueChitraAyanamsa is the mean longitude of date of Spica (Chitra) minus 180,
// fitted to its Hipparcos place and proper motion within 0.002 arcseconds from
// 1900 to 2100.
func trueChitraAyanamsa(t float64) float64 {
	return 23.841357 + (float64(5024.5239*t)+float64(1.107*t*t))/3600
}

func thirukanithamAyanamsa(t float64) float64 {
	return lahiriJ2000Deg + offsetThirukanitham + precessionArcsec(t)/3600
}

func lahiriAyanamsa(t float64) float64 {
	return lahiriJ2000Deg + precessionArcsec(t)/3600
}

func ramanAyanamsa(t float64) float64 {
	return lahiriJ2000Deg + offsetRaman + precessionArcsec(t)/3600
}

func kpAyanamsa(t float64) float64 {
	return lahiriJ2000Deg + offsetKP + precessionArcsec(t)/3600
}

func julianCenturiesFromJ2000(ms int64) float64 {
	jd := DateToJulianDay(ms)
	return (jd - 2451545.0) / 36525.0
}

func DateToJulianDay(ms int64) float64 {
	return float64(ms)/86_400_000 + 2440587.5
}

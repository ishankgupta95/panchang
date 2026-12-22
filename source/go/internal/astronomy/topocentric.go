package astronomy

import (
	"math"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/jsnum"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/utils"
)

const EarthEquatorialRadiusKm = 6378.1366

const earthFlattening float64 = 0.996647180302104

const EarthFlatteningSquared = earthFlattening * earthFlattening

const SunRadiusAU = 695700.0 / AuKm

const MoonRadiusKm = 1738.1

const RefractionNearHorizonDeg = 34.0 / 60

func GastDegrees(ctx *EphemerisCtx, ttDays, utDays float64) float64 {
	theta := float64(360 * jsnum.Mod(jsnum.Mod(0.7790572732640+float64(0.00273781191135448*utDays), 1)+jsnum.Mod(utDays, 1), 1))

	t := ttDays / 36525
	dpsi, deps := Nutation(ctx, t)
	trueObliquity := (MeanObliquityArcsec(t) + deps) * ArcsecToRad
	eqeq := float64(dpsi * utils.Cos(trueObliquity))
	precession := 0.014506 +
		float64((4612.156534+float64((1.3915817+float64((-0.00000044+float64((-0.000029956+float64(-0.0000000368*t))*t))*t))*t))*t)

	gast := jsnum.Mod(theta+(eqeq+precession)/3600, 360)
	if gast < 0 {
		return gast + 360
	}
	return gast
}

func ObserverVector(latitudeDeg, longitudeDeg, elevationM, gastDeg float64) [3]float64 {
	phi := latitudeDeg * degToRad
	sinPhi := utils.Sin(phi)
	cosPhi := utils.Cos(phi)
	c := 1 / utils.Hypot(cosPhi, earthFlattening*sinPhi, 0)
	s := EarthFlatteningSquared * c
	heightKm := elevationM / 1000
	ach := float64(EarthEquatorialRadiusKm*c) + heightKm
	ash := float64(EarthEquatorialRadiusKm*s) + heightKm
	local := (gastDeg + longitudeDeg) * degToRad
	return [3]float64{
		(ach * cosPhi * utils.Cos(local)) / AuKm,
		(ach * cosPhi * utils.Sin(local)) / AuKm,
		(ash * sinPhi) / AuKm,
	}
}

func EclipticToEquatorial(ctx *EphemerisCtx, lonDeg, latDeg, distance, t float64) [3]float64 {
	_, deps := Nutation(ctx, t)
	eps := (MeanObliquityArcsec(t) + deps) * ArcsecToRad
	lon := lonDeg * degToRad
	lat := latDeg * degToRad
	cosLat := utils.Cos(lat)
	x := distance * cosLat * utils.Cos(lon)
	y := distance * cosLat * utils.Sin(lon)
	z := distance * utils.Sin(lat)
	cosEps := utils.Cos(eps)
	sinEps := utils.Sin(eps)
	return [3]float64{
		x,
		float64(cosEps*y) - float64(sinEps*z),
		float64(sinEps*y) + float64(cosEps*z),
	}
}

func AltitudeDegrees(vec [3]float64, latitudeDeg, longitudeDeg, gastDeg float64) float64 {
	phi := latitudeDeg * degToRad
	local := (gastDeg + longitudeDeg) * degToRad
	cosPhi := utils.Cos(phi)
	zx := cosPhi * utils.Cos(local)
	zy := cosPhi * utils.Sin(local)
	zz := utils.Sin(phi)
	length := utils.Hypot(vec[0], vec[1], vec[2])
	if length == 0 {
		return 0
	}
	dot := (float64(vec[0]*zx) + float64(vec[1]*zy) + float64(vec[2]*zz)) / length
	return utils.Asin(math.Max(-1, math.Min(1, dot))) * radToDeg
}

func GreenwichApparentSiderealDegrees(ctx *EphemerisCtx, ms int64) float64 {
	return GastDegrees(ctx, TTDaysSinceJ2000(ms), float64(ms-j2000NoonMS)/86_400_000)
}

// TrueObliquityRadians is mean obliquity plus nutation: the ecliptic's tilt to the equator that
// GreenwichApparentSiderealDegrees refers to.
func TrueObliquityRadians(ctx *EphemerisCtx, ms int64) float64 {
	t := TTDaysSinceJ2000(ms) / 36525
	_, deps := Nutation(ctx, t)
	return (MeanObliquityArcsec(t) + deps) * ArcsecToRad
}

func RefractionDegrees(geometricAltitudeDeg float64) float64 {
	if geometricAltitudeDeg < -90 || geometricAltitudeDeg > 90 {
		return 0
	}
	clamped := math.Max(geometricAltitudeDeg, -1)
	refraction := 1.02 / utils.Tan((clamped+10.3/(clamped+5.11))*degToRad) / 60
	if geometricAltitudeDeg < -1 {
		refraction *= (geometricAltitudeDeg + 90) / 89
	}
	return refraction
}

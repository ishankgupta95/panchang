package astronomy

import (
	"math"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/jsnum"
	"github.com/ishankgupta95/panchang/source/go/v5/types"
)

const (
	// sunRadiusDeg is the Sun's apparent radius at one astronomical unit.
	sunRadiusDeg float64 = 0.26656
	// astaDaysEachSide are the days the almanacs add: Vriddhatva (old age) before
	// the asta, Shishutva (childhood) after it.
	astaDaysEachSide int64 = 3
)

// trueAltitude has no refraction. parallax is for the planet; the arcs below
// take the Sun's centre as seen from the Earth's.
func trueAltitude(ctx *EphemerisCtx, longitude, latitude, distance float64, ms int64,
	location types.GeoLocation, parallax bool,
) float64 {
	ttDays := TTDaysSinceJ2000(ms)
	gast := GastDegrees(ctx, ttDays, float64(ms-j2000NoonMS)/dayMS)
	body := EclipticToEquatorial(ctx, longitude, latitude, distance, ttDays/36525)
	if parallax {
		observer := ObserverVector(location.Latitude, location.Longitude, 0, gast)
		for i := range body {
			body[i] -= observer[i]
		}
	}
	return AltitudeDegrees(body, location.Latitude, location.Longitude, gast)
}

// arcOfVision is how far the Sun's lower edge must be below the horizon for the
// planet to be seen on it, degrees: Schoch's arcus visionis. Venus needs less in
// the evening before its inferior conjunction, when it is near and bright.
func arcOfVision(body PlanetBody, evening bool, distanceAu float64) float64 {
	switch {
	case body == PlanetJupiter && evening:
		return 7.4
	case body == PlanetJupiter:
		return 9.3
	case evening && distanceAu < 1:
		return 5.2
	}
	return 6
}

// altitudeInTwilight is the planet's true altitude when the Sun reaches its arc
// of vision. Where the Sun never gets so low, its lowest point within the search
// is used.
func altitudeInTwilight(ctx *EphemerisCtx, body PlanetBody, evening bool, distanceAu float64,
	riseOrSetMs int64, location types.GeoLocation,
) float64 {
	sunAltitude := sunRadiusDeg/GetSunPosition(ctx, riseOrSetMs).Distance - arcOfVision(body, evening, distanceAu)
	light, dark := riseOrSetMs+3_600_000, riseOrSetMs-9_000_000
	if evening {
		light, dark = riseOrSetMs-3_600_000, riseOrSetMs+9_000_000
	}
	for i := 0; i < 16; i++ {
		mid := floorDivInt(light+dark, 2)
		sun := GetSunPosition(ctx, mid)
		if trueAltitude(ctx, sun.Longitude, sun.Latitude, sun.Distance, mid, location, false) > sunAltitude {
			light = mid
		} else {
			dark = mid
		}
	}
	planet := GetPlanetPosition(ctx, body, dark)
	return trueAltitude(ctx, planet.Longitude, planet.Latitude, planet.Distance, dark, location, true)
}

// bestAltitude is the best the Hindu day gives: at dusk when the planet is east
// of the Sun, else at the dawn that ends the day. Seen when not negative; 90 when
// it is too far from the Sun to ask. Near its inferior conjunction Venus can
// stand far enough north of the Sun to be seen on the other side, so both are
// asked.
func bestAltitude(ctx *EphemerisCtx, body PlanetBody, sunsetMs, sunriseMs int64, location types.GeoLocation) float64 {
	planet := GetPlanetPosition(ctx, body, sunsetMs)
	elongation := jsnum.Mod(planet.Longitude-GetSunPosition(ctx, sunsetMs).Longitude+540, 360) - 180
	if math.Abs(elongation) > 40 {
		return 90
	}

	at, other := sunriseMs, sunsetMs
	evening := elongation > 0
	if evening {
		at, other = sunsetMs, sunriseMs
	}
	altitude := altitudeInTwilight(ctx, body, evening, planet.Distance, at, location)
	if altitude >= 0 || body != PlanetVenus || planet.Distance > 1 {
		return altitude
	}
	return math.Max(altitude, altitudeInTwilight(ctx, body, !evening, planet.Distance, other, location))
}

// IsAstaDay says whether the asta (combustion) of Venus or Jupiter, or the three
// days on either side of it, touches the Hindu day from this sunset's sunrise to
// the next one. The asta runs from the planet's last sight before conjunction to
// its first after, so it touches the day when the planet is unseen on it or on a
// neighbour; hence a reach of one day more.
func IsAstaDay(ctx *EphemerisCtx, body PlanetBody, sunsetMs, nextSunriseMs int64, location types.GeoLocation) bool {
	altitude := func(day int64) float64 {
		return bestAltitude(ctx, body, sunsetMs+day*dayMS, nextSunriseMs+day*dayMS, location)
	}
	today := altitude(0)
	if today < 0 {
		return true
	}
	// No planet comes this much closer to the horizon in the days that count.
	if today > 15 {
		return false
	}
	for day := int64(1); day <= astaDaysEachSide+1; day++ {
		if altitude(-day) < 0 || altitude(day) < 0 {
			return true
		}
	}
	return false
}

/*
 * Sin, Cos, Tan, Asin, Acos, atanPos and Atan2 are ported from fdlibm (FreeBSD's revision):
 *
 * ====================================================
 * Copyright (C) 1993 by Sun Microsystems, Inc. All rights reserved.
 *
 * Developed at SunSoft, a Sun Microsystems, Inc. business.
 * Permission to use, copy, modify, and distribute this
 * software is freely granted, provided that this notice
 * is preserved.
 * ====================================================
 */

package utils

import "math"

// The library's own transcendental functions, bit-identical to source/ts/src/utils/math.ts. Every
// product that feeds an addition carries a float64 barrier (docs/porting.md section 1.1), exact
// ones included.
const (
	invPio2 float64 = 6.36619772367581382433e-1
	pio2A   float64 = 1.57079632673412561417
	pio2AT  float64 = 6.07710050650619224932e-11
	pio2B   float64 = 6.07710050630396597660e-11
	pio2BT  float64 = 2.02226624879595063154e-21
	pio2C   float64 = 2.02226624871116645580e-21
	pio2CT  float64 = 8.47842766036889956997e-32
	pio4    float64 = 7.85398163397448278999e-1
	pio4Lo  float64 = 3.06161699786838301793e-17
	pio2Hi  float64 = 1.57079632679489655800
	pio2Lo  float64 = 6.12323399573676603587e-17
	piHi    float64 = 3.14159265358979311600
	piLo    float64 = 1.2246467991473531772e-16
)

// head is the leading 26 bits, so that the square of the result is exact.
func head(x float64) float64 {
	c := float64(x * 134217729)
	return c - (c - x)
}

func kSin(x, y float64) float64 {
	z := float64(x * x)
	w := float64(z * z)
	r := 8.33333333332248946124e-3 + float64(z*(-1.98412698298579493134e-4+float64(z*2.75573137070700676789e-6))) +
		float64(z*w*(-2.50507602534068634195e-8+float64(z*1.58969099521155010221e-10)))
	v := float64(z * x)
	return x - ((float64(z*(float64(0.5*y)-float64(v*r))) - y) - float64(v*-1.66666666666666324348e-1))
}

func kCos(x, y float64) float64 {
	z := float64(x * x)
	w := float64(z * z)
	r := float64(z*(4.16666666666666019037e-2+float64(z*(-1.38888888888741095749e-3+float64(z*2.48015872894767294178e-5))))) +
		float64(w*w*(-2.75573143513906633035e-7+float64(z*(2.08757232129817482790e-9+float64(z*-1.13596475577881948265e-11)))))
	hz := float64(0.5 * z)
	u := 1 - hz
	return u + (((1 - u) - hz) + (float64(z*r) - float64(x*y)))
}

func kTan(x, y float64, odd bool) float64 {
	big := x >= 0.67434 || x <= -0.67434
	neg := x < 0
	if big {
		if neg {
			x, y = -x, -y
		}
		x = (pio4 - x) + (pio4Lo - y)
		y = 0
	}
	z := float64(x * x)
	w := float64(z * z)
	r0 := 1.33333333333201242699e-1 + float64(w*(2.18694882948595424599e-2+float64(w*(3.59207910759131235356e-3+
		float64(w*(5.88041240820264096874e-4+float64(w*(7.81794442939557092300e-5+float64(w*-1.85586374855275456654e-5)))))))))
	v0 := float64(z * (5.39682539762260521377e-2 + float64(w*(8.86323982359930005737e-3+float64(w*(1.45620945432529025516e-3+
		float64(w*(2.46463134818469906812e-4+float64(w*(7.14072491382608190305e-5+float64(w*2.59073051863633712884e-5)))))))))))
	s := float64(z * x)
	r := y + float64(z*(float64(s*(r0+v0))+y)) + float64(3.33333333333334091986e-1*s)
	u := x + r
	if big {
		v := 1.0
		if odd {
			v = -1
		}
		t := v - float64(2*(x-(float64(u*u)/(u+v)-r)))
		if neg {
			return -t
		}
		return t
	}
	if !odd {
		return u
	}
	h := head(u)
	v := r - (h - x)
	a := -1 / u
	t := head(a)
	return t + float64(a*((1+float64(t*h))+float64(t*v)))
}

// reduceAngle returns x = n*pi/2 + y0 + y1 with n modulo 4, for |x| below 2^20 * pi/2.
func reduceAngle(x float64) (y0, y1 float64, quadrant int64) {
	n := math.Floor(float64(x*invPio2) + 0.5)
	ax := math.Abs(x)
	r := x - float64(n*pio2A)
	w := float64(n * pio2AT)
	y0 = r - w
	if math.Abs(y0)*65536 < ax {
		t := r
		w = float64(n * pio2B)
		r = t - w
		w = float64(n*pio2BT) - ((t - r) - w)
		y0 = r - w
		if math.Abs(y0)*562949953421312 < ax {
			t = r
			w = float64(n * pio2C)
			r = t - w
			w = float64(n*pio2CT) - ((t - r) - w)
			y0 = r - w
		}
	}
	return y0, (r - y0) - w, int64(n) & 3
}

func Sin(x float64) float64 {
	if x < pio4 && x > -pio4 {
		if x < 1e-8 && x > -1e-8 {
			return x
		}
		return kSin(x, 0)
	}
	y0, y1, q := reduceAngle(x)
	v := 0.0
	if q&1 == 0 {
		v = kSin(y0, y1)
	} else {
		v = kCos(y0, y1)
	}
	if q&2 == 0 {
		return v
	}
	return -v
}

func Cos(x float64) float64 {
	if x < pio4 && x > -pio4 {
		return kCos(x, 0)
	}
	y0, y1, q := reduceAngle(x)
	v := 0.0
	if q&1 == 0 {
		v = kCos(y0, y1)
	} else {
		v = kSin(y0, y1)
	}
	if q == 1 || q == 2 {
		return -v
	}
	return v
}

func Tan(x float64) float64 {
	if x < pio4 && x > -pio4 {
		if x < 1e-8 && x > -1e-8 {
			return x
		}
		return kTan(x, 0, false)
	}
	y0, y1, q := reduceAngle(x)
	return kTan(y0, y1, q&1 == 1)
}

func asinRatio(z float64) float64 {
	p := float64(z * (1.66666666666666657415e-1 + float64(z*(-3.25565818622400915405e-1+float64(z*(2.01212532134862925881e-1+
		float64(z*(-4.00555345006794114027e-2+float64(z*(7.91534994289814532176e-4+float64(z*3.47933107596021167570e-5)))))))))))
	q := 1 + float64(z*(-2.40339491173441421878+float64(z*(2.02094576023350569471+
		float64(z*(-6.88283971605453293030e-1+float64(z*7.70381505559019352791e-2)))))))
	return p / q
}

func Asin(x float64) float64 {
	ax := math.Abs(x)
	if ax < 0.5 {
		if ax < 1e-8 {
			return x
		}
		return x + float64(x*asinRatio(x*x))
	}
	if ax >= 1 {
		if ax == 1 {
			return x * pio2Hi
		}
		return math.NaN()
	}
	t := float64((1 - ax) * 0.5)
	r := asinRatio(t)
	s := math.Sqrt(t)
	v := 0.0
	if ax >= 0.975 {
		v = pio2Hi - (float64(2*(s+float64(s*r))) - pio2Lo)
	} else {
		w := head(s)
		c := (t - float64(w*w)) / (s + w)
		v = pio4 - ((float64(2*s*r) - (pio2Lo - float64(2*c))) - (pio4 - float64(2*w)))
	}
	if x > 0 {
		return v
	}
	return -v
}

func Acos(x float64) float64 {
	if x < 0.5 && x > -0.5 {
		return pio2Hi - (x - (pio2Lo - float64(x*asinRatio(x*x))))
	}
	if x <= -0.5 {
		if x <= -1 {
			if x == -1 {
				return piHi
			}
			return math.NaN()
		}
		z := float64((1 + x) * 0.5)
		s := math.Sqrt(z)
		return piHi - float64(2*(s+(float64(asinRatio(z)*s)-pio2Lo)))
	}
	if x >= 1 {
		if x == 1 {
			return 0
		}
		return math.NaN()
	}
	z := float64((1 - x) * 0.5)
	s := math.Sqrt(z)
	d := head(s)
	c := (z - float64(d*d)) / (s + d)
	return 2 * (d + (float64(asinRatio(z)*s) + c))
}

// atanPos is the arctangent for x >= 0.
func atanPos(x float64) float64 {
	hi, lo, direct := 0.0, 0.0, false
	switch {
	case x < 0.4375:
		if x < 1e-8 {
			return x
		}
		direct = true
	case x < 0.6875:
		hi, lo = 4.63647609000806093515e-1, 2.26987774529616870924e-17
		x = (float64(2*x) - 1) / (2 + x)
	case x < 1.1875:
		hi, lo = pio4, pio4Lo
		x = (x - 1) / (x + 1)
	case x < 2.4375:
		hi, lo = 9.82793723247329054082e-1, 1.39033110312309984516e-17
		x = (x - 1.5) / (1 + float64(1.5*x))
	case x < 73786976294838206464:
		hi, lo = pio2Hi, pio2Lo
		x = -1 / x
	default:
		return pio2Hi
	}
	z := float64(x * x)
	w := float64(z * z)
	s1 := float64(z * (3.33333333333329318027e-1 + float64(w*(1.42857142725034663711e-1+float64(w*(9.09088713343650656196e-2+
		float64(w*(6.66107313738753120669e-2+float64(w*(4.97687799461593236017e-2+float64(w*1.62858201153657823623e-2)))))))))))
	s2 := float64(w * (-1.99999999998764832476e-1 + float64(w*(-1.11111104054623557880e-1+float64(w*(-7.69187620504482999495e-2+
		float64(w*(-5.83357013379057348645e-2+float64(w*-3.65315727442169155270e-2)))))))))
	if direct {
		return x - float64(x*(s1+s2))
	}
	return hi - ((float64(x*(s1+s2)) - lo) - x)
}

func Atan2(y, x float64) float64 {
	if x != x || y != y {
		return math.NaN()
	}
	left := math.Signbit(x)
	if y == 0 {
		switch {
		case !left:
			return y
		case math.Signbit(y):
			return -piHi
		}
		return piHi
	}
	ax := math.Abs(x)
	v := pio2Hi
	if ax != 0 {
		v = atanPos(math.Abs(y) / ax)
		if left {
			v = piHi - (v - piLo)
		}
	}
	if y < 0 {
		return -v
	}
	return v
}

// Hypot has no overflow guard: lengths here are astronomical units or kilometres. Pass z = 0 for two sides.
func Hypot(x, y, z float64) float64 {
	return math.Sqrt(float64(x*x) + float64(y*y) + float64(z*z))
}

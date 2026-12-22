package utils

import (
	"crypto/sha256"
	"encoding/binary"
	"encoding/hex"
	"math"
	"testing"
)

// TestMathIsBitIdenticalToTypeScript hashes every function's results over the sweeps the TypeScript
// side hashed. Accuracy is that side's to prove (tests/unit/math.test.ts): equal bits, equal accuracy.
func TestMathIsBitIdenticalToTypeScript(t *testing.T) {
	g := loadUtilsGolden(t)
	functions := map[string]func(a, b float64) float64{
		"sin:7":     func(a, _ float64) float64 { return Sin(a) },
		"sin:1e6":   func(a, _ float64) float64 { return Sin(a) },
		"cos:7":     func(a, _ float64) float64 { return Cos(a) },
		"cos:1e6":   func(a, _ float64) float64 { return Cos(a) },
		"tan:7":     func(a, _ float64) float64 { return Tan(a) },
		"tan:1e6":   func(a, _ float64) float64 { return Tan(a) },
		"asin:1":    func(a, _ float64) float64 { return Asin(a) },
		"acos:1":    func(a, _ float64) float64 { return Acos(a) },
		"atan2:1":   Atan2,
		"atan2:4e5": Atan2,
		"hypot:4e5": func(a, b float64) float64 { return Hypot(a, b, a-b) },
	}
	if len(g.Math) != len(functions) {
		t.Fatalf("golden has %d sweeps, this test knows %d", len(g.Math), len(functions))
	}
	for name, sweep := range g.Math {
		f, ok := functions[name]
		if !ok {
			t.Errorf("no Go function for sweep %q", name)
			continue
		}
		h := sha256.New()
		var b [8]byte
		s, previous := sweep.Seed, 0.5
		for i := 0; i < g.MathSamples; i++ {
			s = s*1664525 + 1013904223
			x := (float64(s)/4294967296*2 - 1) * sweep.Range
			binary.LittleEndian.PutUint64(b[:], math.Float64bits(f(x, previous)))
			h.Write(b[:])
			previous = x
		}
		if got := hex.EncodeToString(h.Sum(nil)); got != sweep.SHA256 {
			t.Errorf("%s: %d results hash to %s, TypeScript %s", name, g.MathSamples, got, sweep.SHA256)
		}
	}
}

func TestMathEdgeCasesFollowECMAScript(t *testing.T) {
	negZero := math.Copysign(0, -1)
	for _, c := range []struct {
		name      string
		got, want float64
	}{
		{"sin(-0)", Sin(negZero), negZero},
		{"tan(-0)", Tan(negZero), negZero},
		{"asin(-0)", Asin(negZero), negZero},
		{"cos(0)", Cos(0), 1},
		{"asin(1)", Asin(1), math.Pi / 2},
		{"asin(-1)", Asin(-1), -math.Pi / 2},
		{"acos(1)", Acos(1), 0},
		{"acos(-1)", Acos(-1), math.Pi},
		{"atan2(0, 1)", Atan2(0, 1), 0},
		{"atan2(-0, 1)", Atan2(negZero, 1), negZero},
		{"atan2(0, -1)", Atan2(0, -1), math.Pi},
		{"atan2(-0, -1)", Atan2(negZero, -1), -math.Pi},
		{"atan2(0, -0)", Atan2(0, negZero), math.Pi},
		{"atan2(1, 0)", Atan2(1, 0), math.Pi / 2},
		{"atan2(-1, -0)", Atan2(-1, negZero), -math.Pi / 2},
	} {
		if math.Float64bits(c.got) != math.Float64bits(c.want) {
			t.Errorf("%s = %v, want %v", c.name, c.got, c.want)
		}
	}
	nan := math.NaN()
	for name, v := range map[string]float64{
		"sin(NaN)": Sin(nan), "cos(NaN)": Cos(nan), "tan(NaN)": Tan(nan), "asin(NaN)": Asin(nan),
		"acos(NaN)": Acos(nan), "atan2(NaN, 1)": Atan2(nan, 1), "asin(1.0000001)": Asin(1.0000001),
		"acos(-2)": Acos(-2), "sin(Inf)": Sin(math.Inf(1)),
	} {
		if !math.IsNaN(v) {
			t.Errorf("%s = %v, want NaN", name, v)
		}
	}
}

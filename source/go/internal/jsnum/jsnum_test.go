package jsnum

import (
	"math"
	"math/big"
	"strconv"
	"testing"
)

func TestRoundMatchesECMA262(t *testing.T) {
	cases := []struct {
		in, want float64
	}{
		{0.5, 1}, {1.5, 2}, {2.5, 3}, {-0.5, 0}, {-1.5, -1}, {-2.5, -2},
		{0.4, 0}, {0.6, 1}, {-0.4, 0}, {-0.6, -1},
		{3, 3}, {-3, -3},
		{0.49999999999999994, 0},
		{-0.49999999999999994, 0},
		{4503599627370497, 4503599627370497},
		{-4503599627370497, -4503599627370497},
		{math.MaxFloat64, math.MaxFloat64},
	}
	for _, c := range cases {
		if got := Round(c.in); got != c.want {
			t.Errorf("Round(%v) = %v, want %v", c.in, got, c.want)
		}
	}
}

func TestRoundDivergesFromMathRound(t *testing.T) {
	diverged := 0
	for _, x := range []float64{-0.5, -1.5, -2.5, -3.5, -100.5} {
		if Round(x) != math.Round(x) {
			diverged++
		}
	}
	if diverged != 5 {
		t.Fatalf("Round agreed with math.Round on %d/5 negative ties; the tie rule is wrong", 5-diverged)
	}
}

func TestRoundSpecials(t *testing.T) {
	if !math.IsNaN(Round(math.NaN())) {
		t.Error("Round(NaN) must be NaN")
	}
	if !math.IsInf(Round(math.Inf(1)), 1) || !math.IsInf(Round(math.Inf(-1)), -1) {
		t.Error("Round(±Inf) must be ±Inf")
	}
	if got := Round(0); got != 0 || math.Signbit(got) {
		t.Error("Round(+0) must be +0")
	}
	if got := Round(math.Copysign(0, -1)); got != 0 || !math.Signbit(got) {
		t.Error("Round(-0) must be -0")
	}
}

func TestRoundSignedZeroDeviation(t *testing.T) {
	got := Round(-0.2)
	if got != 0 {
		t.Fatalf("Round(-0.2) = %v, want 0", got)
	}
	if math.Signbit(got) {
		t.Fatal("Round(-0.2) returned -0; the deviation this test pins has been fixed, so update the docblock")
	}
}

func TestFormatFloatMatchesJS(t *testing.T) {
	cases := []struct {
		in   float64
		want string
	}{
		{0, "0"}, {math.Copysign(0, -1), "0"}, {1, "1"}, {-1, "-1"}, {0.5, "0.5"},
		{100, "100"}, {1000, "1000"}, {1e6, "1000000"},
		{1e20, "100000000000000000000"}, {1e21, "1e+21"}, {1e22, "1e+22"}, {1.5e21, "1.5e+21"},
		{123456789012345678901, "123456789012345680000"},
		{1e-6, "0.000001"}, {1e-7, "1e-7"}, {5e-7, "5e-7"},
		{0.000028547284, "0.000028547284"}, {-0.000028547284, "-0.000028547284"},
		{3.20170955e-8, "3.20170955e-8"}, {-1.53637456e-10, "-1.53637456e-10"},
		{22639.58578, "22639.58578"}, {8328.6914269556, "8328.6914269556"},
		{0.0001570278, "0.0001570278"}, {2.504e-7, "2.504e-7"}, {-1.2e-9, "-1.2e-9"},
		{5e-324, "5e-324"}, {1.7976931348623157e308, "1.7976931348623157e+308"},
		{0.1, "0.1"}, {0.2, "0.2"}, {0.3, "0.3"},
		{1.0 / 3.0, "0.3333333333333333"}, {2.0 / 3.0, "0.6666666666666666"},
		{1e-323, "1e-323"},
		{1234567890123456789012345, "1.2345678901234568e+24"},
		{-0.00000140, "-0.0000014"}, {7.18e-7, "7.18e-7"}, {3.7e-7, "3.7e-7"},
		{5.3e-7, "5.3e-7"}, {0.00000537, "0.00000537"}, {0.0000112, "0.0000112"},
		{1.4e-6, "0.0000014"},
	}
	for _, c := range cases {
		if got := FormatFloat(c.in); got != c.want {
			t.Errorf("FormatFloat(%v) = %q, JS gives %q", c.in, got, c.want)
		}
	}
	for _, v := range []float64{math.NaN(), math.Inf(1), math.Inf(-1)} {
		got := FormatFloat(v)
		want := map[bool]string{true: "NaN"}[math.IsNaN(v)]
		if want == "" {
			want = "Infinity"
			if math.Signbit(v) {
				want = "-Infinity"
			}
		}
		if got != want {
			t.Errorf("FormatFloat(%v) = %q, JS gives %q", v, got, want)
		}
	}
}

func TestFormatFloatRoundTrips(t *testing.T) {
	s := uint32(0xC0FFEE)
	for i := 0; i < 200_000; i++ {
		s = s*1664525 + 1013904223
		mant := float64(s)/4294967296*2 - 1
		exp := float64(int(s)%600 - 300)
		v := float64(mant * math.Pow(10, exp)) // rounding barrier
		if math.IsInf(v, 0) || v == 0 {
			continue
		}
		got, err := strconv.ParseFloat(FormatFloat(v), 64)
		if err != nil {
			t.Fatalf("FormatFloat(%v) = %q does not parse: %v", v, FormatFloat(v), err)
		}
		if math.Float64bits(got) != math.Float64bits(v) {
			t.Fatalf("FormatFloat(%v) = %q parses back as %v", v, FormatFloat(v), got)
		}
	}
}

func TestTimeClipIsTheJavaScriptDateRange(t *testing.T) {
	for _, v := range []float64{0, -1, 8.64e15, -8.64e15, 1.5} {
		if !TimeClip(v) {
			t.Errorf("TimeClip(%v) = false, want true", v)
		}
	}
	for _, v := range []float64{math.NaN(), math.Inf(1), math.Inf(-1), 8.64e15 + 1, -8.64e15 - 1} {
		if TimeClip(v) {
			t.Errorf("TimeClip(%v) = true, want false", v)
		}
	}
}

func TestToFixedMatchesJavaScript(t *testing.T) {
	cases := []struct {
		x      float64
		digits int
		want   string
	}{
		{66.625, 2, "66.63"}, {-67.125, 2, "-67.13"}, {70.125, 2, "70.13"}, {75.5, 2, "75.50"},
		{0.375, 2, "0.38"}, {2.5, 0, "3"}, {-2.5, 0, "-3"}, {0.145, 2, "0.14"}, {1.005, 2, "1.00"},
		{-0.001, 2, "-0.00"}, {math.Copysign(0, -1), 2, "0.00"}, {0.0005, 3, "0.001"}, {999.995, 2, "1000.00"},
		{1e21, 2, "1e+21"}, {math.NaN(), 2, "NaN"},
	}
	for _, c := range cases {
		if got := ToFixed(c.x, c.digits); got != c.want {
			t.Errorf("ToFixed(%v, %d) = %q, JS gives %q", c.x, c.digits, got, c.want)
		}
	}
}

// Round is inlined, so its argument must be rounded before the subtraction inside it: at a product
// that rounds up to a tie, a fused subtraction sees the unrounded product and rounds the other way.
func TestRoundRoundsItsArgumentFirst(t *testing.T) {
	ties := 0
	for k := 0; k < 10_000; k++ {
		x := (float64(k) + 0.5) / 100
		if float64(x*100) != float64(k)+0.5 {
			continue
		}
		exact := new(big.Float).SetPrec(200).Mul(big.NewFloat(x), big.NewFloat(100))
		if exact.Cmp(big.NewFloat(float64(k)+0.5)) < 0 {
			ties++
		}
		if got := Round(x * 100); got != float64(k)+1 {
			t.Fatalf("Round(%v * 100) = %v, JavaScript gives %d", x, got, k+1)
		}
	}
	if ties == 0 {
		t.Error("no product rounded up to a tie, so this test proves nothing")
	}
}

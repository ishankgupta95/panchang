package jsnum

import (
	"io/fs"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
	"testing"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
)

// exactFusedSites are the only places gc may fuse a multiply into an add: each product is exact, so
// rounding it first, as JavaScript does, changes nothing. Keyed by file and source line, so the list
// survives edits elsewhere. A new inexact site needs a float64(...) barrier, not a row here
// (docs/porting.md section 1.1).
var exactFusedSites = map[string]map[string]string{
	"internal/core/dayfestivals.go": {
		"Madhyahna: int64(float64(sunriseMs) + float64(dayLengthMs)/2),":      "half a whole number",
		"MadhyahnaStart: int64(float64(sunriseMs) + float64(dayLengthMs)/4),": "a quarter of a whole number",
		"return [2]int64{int64(centerMs - halfMs), int64(centerMs + halfMs)}": "centerMs is half a whole number",
	},
	"internal/core/festivals.go": {
		"midnight := int64(float64(d.Sunset) + float64(d.NextSunrise-d.Sunset)/2)": "half a whole number",
	},
	"internal/core/inauspicious.go": {
		"end := float64(startMs) + slotDurationMs": "slotDurationMs is an eighth of a whole number",
	},
	"internal/core/muhurta.go": {
		"StartMs: int64(noonMs - halfMs),": "noonMs is half a whole number",
		"EndMs:   int64(noonMs + halfMs),": "noonMs is half a whole number",
	},
	"internal/gen/numeric.go": {
		"out[i] = float64(s)/4294967296*2*tMax - tMax": "a 32-bit integer times 1.5 and a power of two",
	},
	"internal/jyotish/bhava.go": {
		"out = append(out, utils.Normalize360(ascRashiStart+float64(float64(i)*30)))": "ascRashiStart is a small integer times 30",
	},
	"internal/jyotish/sadesati.go": {
		"mid := lo + (hi-lo)/2": "half of a double",
	},
	"internal/jyotish/shadbala.go": {
		"arc := math.Abs(jsnum.Mod(planetLon-dirCuspLon+540, 360) - 180)":                  "dirCuspLon is a small integer times 30",
		"divabala = 60 - float64(math.Abs(t-noon)/nathonathaHourMs*5) // anti-FMA barrier": "noon is half a whole number",
		"divabala = math.Abs(t-(noon+12*nathonathaHourMs)) / nathonathaHourMs * 5":         "noon is half a whole number",
	},
	"internal/jyotish/upagrahas.go": {
		"segEnd = int64(float64(segStart) + segLen)": "segLen is an eighth of a whole number",
	},
	"internal/utils/search.go": {
		"mid := lo + (hi-lo)/2": "half of a double",
	},
}

// TestNoNewFusedMultiplyAdd reads the compiler's own listing for the two kinds of target gc fuses on
// and fails on any fused instruction outside exactFusedSites.
func TestNoNewFusedMultiplyAdd(t *testing.T) {
	module := repopath.Go()
	source := map[string][]string{}
	// Reading every source file also makes it an input of this test, so `go test` never serves a stale pass.
	err := filepath.WalkDir(module, func(path string, d fs.DirEntry, err error) error {
		if err != nil || d.IsDir() || !strings.HasSuffix(path, ".go") {
			return err
		}
		b, err := os.ReadFile(path)
		if err != nil {
			return err
		}
		rel, err := filepath.Rel(module, path)
		source[filepath.ToSlash(rel)] = strings.Split(string(b), "\n")
		return err
	})
	if err != nil {
		t.Fatal(err)
	}
	for file, lines := range exactFusedSites {
		have := map[string]bool{}
		for _, l := range source[file] {
			have[strings.TrimSpace(l)] = true
		}
		for line := range lines {
			if !have[line] {
				t.Errorf("exactFusedSites lists a line %s no longer has: %s", file, line)
			}
		}
	}

	site := regexp.MustCompile(`\(([^()]+\.go):(\d+)\)\s+V?FN?M(?:ADD|SUB)(?:\d+S)?[DS]\b`)
	for _, target := range []struct{ name, goarch, goamd64 string }{
		{"arm64", "arm64", "v1"},
		{"amd64 v3", "amd64", "v3"},
	} {
		target := target
		t.Run(target.name, func(t *testing.T) {
			t.Parallel()
			cmd := exec.Command("go", "build", "-gcflags=-S", "-o", os.DevNull, "./...")
			cmd.Dir = module
			cmd.Env = append(os.Environ(), "GOOS=linux", "CGO_ENABLED=0", "GOFLAGS=",
				"GOARCH="+target.goarch, "GOAMD64="+target.goamd64)
			listing, err := cmd.CombinedOutput()
			if err != nil {
				tail := string(listing)
				if len(tail) > 2000 {
					tail = tail[len(tail)-2000:]
				}
				t.Fatalf("go build: %v\n%s", err, tail)
			}
			allowed, reported := 0, map[string]bool{}
			for _, m := range site.FindAllStringSubmatch(string(listing), -1) {
				rel, err := filepath.Rel(module, m[1])
				if err != nil {
					t.Fatal(err)
				}
				file := filepath.ToSlash(rel)
				n, _ := strconv.Atoi(m[2])
				if n < 1 || n > len(source[file]) {
					t.Fatalf("the listing names %s:%d, which is not a line of this module", m[1], n)
				}
				line := strings.TrimSpace(source[file][n-1])
				if _, ok := exactFusedSites[file][line]; ok {
					allowed++
				} else if at := file + ":" + m[2]; !reported[at] {
					reported[at] = true
					t.Errorf("%s fuses a multiply into an add: %s", at, line)
				}
			}
			if allowed == 0 {
				t.Error("no fused instruction found at all: the listing format changed, so this check sees nothing")
			}
		})
	}
}

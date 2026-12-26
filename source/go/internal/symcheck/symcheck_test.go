package symcheck

import (
	"os"
	"path/filepath"
	"strings"
	"testing"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/treecheck"
)

func TestSymbolCorrespondence(t *testing.T) {
	files, err := treecheck.MappingFiles(repopath.Root())
	if err != nil {
		t.Fatal(err)
	}
	for _, file := range files {
		r, err := CheckRepo(repopath.Root(), file)
		if err != nil {
			t.Fatal(err)
		}
		for _, p := range r.Problems() {
			t.Error(p)
		}
		t.Logf("%s: checked %d symbols: %d matched, %d allowlisted",
			r.Mapping.Language, r.Checked, r.Matched, len(r.Allowed))
		if r.Checked < 100 {
			t.Errorf("%s: only %d symbols were checked", file, r.Checked)
		}
	}
}

func TestSymbolCensusIsPinned(t *testing.T) {
	r, err := CheckRepo(repopath.Root(), treecheck.MappingFile)
	if err != nil {
		t.Fatal(err)
	}
	const (
		wantChecked = 471
		wantMatched = 443
		wantAllowed = 28
	)
	if r.Checked != wantChecked {
		t.Errorf("checked = %d, want %d", r.Checked, wantChecked)
	}
	if r.Matched != wantMatched {
		t.Errorf("matched = %d, want %d", r.Matched, wantMatched)
	}
	if len(r.Allowed) != wantAllowed {
		t.Errorf("allowed = %d, want %d", len(r.Allowed), wantAllowed)
	}
	if r.Checked != r.Matched+len(r.Allowed)+len(r.Missing) {
		t.Errorf("census identity broken: %d != %d+%d+%d",
			r.Checked, r.Matched, len(r.Allowed), len(r.Missing))
	}
}

func TestExtractTSFile(t *testing.T) {
	src := `
export function computeFoo(a: number): number { return a }
export function computeFoo(a: string): string  // overload collapses
export async function fetchBar(): Promise<void> {}
export const TABLE_A = [1, 2]
export let mutable = 3
export class Widget {}
export enum Color { Red }
export interface Skipped {}
export type AlsoSkipped = string
export type { TypeOnly } from './x'
export { localA, localB as renamedB }
export { reExported } from './other'
function notExported() {}
`
	syms := ExtractTSFile("source/ts/src/core/foo.ts", []byte(src))
	got := map[string]string{}
	for _, s := range syms {
		got[s.Name] = s.Kind
	}
	want := map[string]string{
		"computeFoo": "function", "fetchBar": "function",
		"TABLE_A": "const", "mutable": "const",
		"Widget": "class", "Color": "enum",
		"localA": "export-list", "renamedB": "export-list",
	}
	for n, k := range want {
		if got[n] != k {
			t.Errorf("%s: got kind %q, want %q", n, got[n], k)
		}
	}
	for n := range got {
		if _, ok := want[n]; !ok {
			t.Errorf("extracted %s, which should have been skipped", n)
		}
	}
}

func TestPortDeclNames(t *testing.T) {
	for _, c := range []struct {
		file, src string
		want      []string
	}{
		{"a.rs", `
/// fn inAComment() {}
pub static TABLE_A: [f64; 2] = [
    1.0, 2.0,
];
pub const fn to_28(n: i32) -> i32 {
    const INSIDE: i32 = 1;
    n
}
fn private_one() {}
pub(crate) struct Widget {
    field: i32,
}

#[cfg(test)]
mod tests {
}
fn in_the_tests() {}
`, []string{"tablea", "to28", "privateone", "widget"}},
		{"B.java", `
/**
 * int inAComment = 1;
 */
public final class Rules {
    public static final double[] EAR_L = EarL.VALUES;
    private static final Map<Integer, List<Integer>> TABLE = table();
    int plain;

    private Rules() {
    }

    public static double sinPi(double x) {
        double inside = x;
        return call(inside);
    }

    private record Range(int from) {
    }
}
`, []string{"rules", "earl", "table", "plain", "sinpi", "range"}},
	} {
		file := filepath.Join(t.TempDir(), c.file)
		if err := os.WriteFile(file, []byte(c.src), 0o644); err != nil {
			t.Fatal(err)
		}
		got, err := PortDeclNames(file)
		if err != nil {
			t.Fatal(err)
		}
		for _, n := range c.want {
			if !got[n] {
				t.Errorf("%s: %s was not found in %v", c.file, n, got)
			}
		}
		if len(got) != len(c.want) {
			t.Errorf("%s: %v, want only %v", c.file, got, c.want)
		}
	}
	if _, err := PortDeclNames("a.py"); err == nil {
		t.Error("a language without patterns must be an error")
	}
}

func TestNormalize(t *testing.T) {
	for _, c := range [][2]string{
		{"AMRIT_SIDDHI_TABLE", "amritsiddhitable"},
		{"amritSiddhiTable", "amritsiddhitable"},
		{"ttDaysSinceJ2000", "ttdayssincej2000"},
		{"TTDaysSinceJ2000", "ttdayssincej2000"},
		{"__resetRegionAliasWarnings", "resetregionaliaswarnings"},
	} {
		if got := Normalize(c[0]); got != c[1] {
			t.Errorf("Normalize(%q) = %q, want %q", c[0], got, c[1])
		}
	}
}

var goMapping = treecheck.Mapping{
	File: treecheck.MappingFile, Language: "Go", Basename: "lowercase",
	Root: "source/go/", Extension: ".go", TestSuffix: "_test.go",
	Directories: []treecheck.Directory{{TS: "types/", To: "types/"}, {TS: "", To: "internal/"}},
}

func synAllow() []Entry {
	return []Entry{{FilePattern: "core/allowed.ts", NamePattern: "legacyAlias", Reason: "r"}}
}

func TestScanFindsAMissingSymbol(t *testing.T) {
	syms := []TSSymbol{
		{File: "source/ts/src/core/varjyam.ts", Name: "computeVarjyamWindows", Kind: "function"},
		{File: "source/ts/src/core/varjyam.ts", Name: "computeVarjyam", Kind: "function"},
	}
	decls := map[string]map[string]bool{
		"source/go/internal/core": {"computevarjyamwindows": true},
	}
	r, err := Scan(syms, decls, goMapping, synAllow())
	if err != nil {
		t.Fatal(err)
	}
	if len(r.Missing) != 1 || r.Missing[0].Name != "computeVarjyam" {
		t.Fatalf("Missing = %+v, want exactly computeVarjyam", r.Missing)
	}
	if got := len(r.Problems()); got != 2 {
		t.Errorf("Problems() = %d lines, want 2 (missing + unused row):\n%s",
			got, strings.Join(r.Problems(), "\n"))
	}
}

func TestScanAcceptsUnexportedAndRenamedDecls(t *testing.T) {
	syms := []TSSymbol{
		{File: "source/ts/src/core/t.ts", Name: "AMRIT_SIDDHI_TABLE", Kind: "const"},
		{File: "source/ts/src/core/t.ts", Name: "computeThing", Kind: "function"},
	}
	decls := map[string]map[string]bool{
		"source/go/internal/core": {"amritsiddhitable": true, "computething": true},
	}
	r, err := Scan(syms, decls, goMapping, synAllow())
	if err != nil {
		t.Fatal(err)
	}
	if len(r.Missing) != 0 || r.Matched != 2 {
		t.Errorf("Matched=%d Missing=%v", r.Matched, r.Missing)
	}
}

func TestScanReportsUnusedAndShadowedRows(t *testing.T) {
	syms := []TSSymbol{
		{File: "source/ts/src/core/allowed.ts", Name: "legacyAlias", Kind: "const"},
	}
	decls := map[string]map[string]bool{
		"source/go/internal/core": {"legacyalias": true},
	}
	r, err := Scan(syms, decls, goMapping, synAllow())
	if err != nil {
		t.Fatal(err)
	}
	if len(r.Shadowed) != 1 {
		t.Errorf("Shadowed = %+v, want 1", r.Shadowed)
	}
	if len(r.Unused) != 0 {
		t.Errorf("a shadowed row is used, not unused: %+v", r.Unused)
	}
}

func TestScanRefusesAnEmptyCensus(t *testing.T) {
	if _, err := Scan(nil, nil, goMapping, synAllow()); err == nil {
		t.Error("an empty symbol census must be an error, not a pass")
	}
	if _, err := Scan([]TSSymbol{{File: "source/ts/src/a.ts", Name: "x"}}, nil, goMapping, nil); err == nil {
		t.Error("an empty allowlist must be an error, not a pass")
	}
}

func TestEntries(t *testing.T) {
	got, err := Entries([]treecheck.Entry{
		{Pattern: "**:_*ForTest", Reason: "test idiom"},
		{Pattern: "calendar/yearly.ts:getFestivalsInRange", Reason: "deprecated alias"},
	})
	if err != nil {
		t.Fatal(err)
	}
	want := []Entry{
		{FilePattern: "**", NamePattern: "_*ForTest", Reason: "test idiom"},
		{FilePattern: "calendar/yearly.ts", NamePattern: "getFestivalsInRange", Reason: "deprecated alias"},
	}
	if len(got) != 2 || got[0] != want[0] || got[1] != want[1] {
		t.Errorf("Entries = %+v, want %+v", got, want)
	}
	for _, bad := range []string{"aWholeName", ":name", "a.ts:"} {
		if _, err := Entries([]treecheck.Entry{{Pattern: bad, Reason: "r"}}); err == nil {
			t.Errorf("%q: no error", bad)
		}
	}
}

func TestEntryMatching(t *testing.T) {
	forTest := Entry{FilePattern: "**", NamePattern: "_*ForTest"}
	if !forTest.matches(TSSymbol{File: "source/ts/src/jyotish/charts.ts", Name: "_navamsaLongitudeForTest"}) {
		t.Error("** glob should match any mirrored file")
	}
	if forTest.matches(TSSymbol{File: "source/ts/src/jyotish/charts.ts", Name: "computeNavamsa"}) {
		t.Error("name glob must still gate")
	}
	lit := Entry{FilePattern: "calendar/yearly.ts", NamePattern: "getFestivalsInRange"}
	if lit.matches(TSSymbol{File: "source/ts/src/calendar/festivalsTable.ts", Name: "getFestivalsInRange"}) {
		t.Error("a literal file pattern must not match a different file")
	}
}

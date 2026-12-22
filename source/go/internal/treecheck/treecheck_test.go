package treecheck

import (
	"os"
	"path/filepath"
	"sort"
	"strings"
	"testing"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
)

func TestTreeCorrespondence(t *testing.T) {
	files, err := MappingFiles(repopath.Root())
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
		t.Logf("%s: %d pairs · %d files exempt · %d TypeScript files exempt · %d to port",
			r.Mapping.Language, len(r.Pairs), len(r.AllowedPort), len(r.AllowedTS), len(r.ToPort))
	}
}

// A port that is under way moves files from the second number to the first.
func TestPortsUnderWayArePinned(t *testing.T) {
	for file, want := range map[string]struct{ pairs, toPort, exempt int }{
		MappingDir + "/java.json": {101, 16, 16},
		MappingDir + "/rust.json": {101, 16, 21},
	} {
		r, err := CheckRepo(repopath.Root(), file)
		if err != nil {
			t.Fatal(err)
		}
		if len(r.Pairs) != want.pairs || len(r.ToPort) != want.toPort || len(r.AllowedPort) != want.exempt {
			t.Errorf("%s: %d pairs, %d to port, %d exempt, want %+v",
				file, len(r.Pairs), len(r.ToPort), len(r.AllowedPort), want)
		}
	}
}

func TestTreeCensusIsPinned(t *testing.T) {
	const (
		wantTS        = 120
		wantDTS       = 1
		wantGo        = 156
		wantGoTests   = 88
		wantPairs     = 118
		wantAllowedTS = 2
		wantAllowedGo = 38
	)

	r, err := CheckRepo(repopath.Root(), MappingFile)
	if err != nil {
		t.Fatal(err)
	}
	for _, c := range []struct {
		name string
		got  int
		want int
	}{
		{"source/ts/src/**/*.ts", len(r.Tree.TS), wantTS},
		{"source/ts/src/**/*.d.ts", len(r.Tree.DTS), wantDTS},
		{"source/go/**/*.go", len(r.Tree.Port), wantGo},
		{"source/go/**/*_test.go", len(r.Tree.PortTests), wantGoTests},
		{"pairs", len(r.Pairs), wantPairs},
		{"TypeScript files exempt", len(r.AllowedTS), wantAllowedTS},
		{"Go files exempt", len(r.AllowedPort), wantAllowedGo},
	} {
		if c.got != c.want {
			t.Errorf("%s: %d, want %d", c.name, c.got, c.want)
		}
	}
	if len(r.Pairs)+len(r.AllowedPort) != len(r.Tree.Port) {
		t.Errorf("%d pairs + %d exempt != %d Go files", len(r.Pairs), len(r.AllowedPort), len(r.Tree.Port))
	}
	if len(r.Pairs)+len(r.AllowedTS) != len(r.Tree.TS) {
		t.Errorf("%d pairs + %d exempt != %d TypeScript files", len(r.Pairs), len(r.AllowedTS), len(r.Tree.TS))
	}
}

func TestGeneratorRidesOneGlobRow(t *testing.T) {
	r, err := CheckRepo(repopath.Root(), MappingFile)
	if err != nil {
		t.Fatal(err)
	}
	var gen []string
	for _, a := range r.AllowedPort {
		if strings.HasPrefix(a.Path, "source/go/internal/gen/") {
			if a.Entry.Pattern != "source/go/internal/gen/*.go" {
				t.Errorf("%s is exempted by %q, want the glob row", a.Path, a.Entry.Pattern)
			}
			gen = append(gen, a.Path)
		}
	}
	if len(gen) < 2 {
		t.Fatalf("the glob row matched %d files (%v); it exists to cover a whole directory", len(gen), gen)
	}
	t.Logf("one row covers %d generator files: %s", len(gen), strings.Join(gen, " "))
}

var goMapping = Mapping{
	File: MappingFile, Language: "Go", Basename: "lowercase",
	Root: "source/go/", Extension: ".go", TestSuffix: "_test.go",
	Directories: []Directory{{TS: "types/", To: "types/"}, {TS: "", To: "internal/"}},
}

func TestPathFor(t *testing.T) {
	for _, c := range []struct{ ts, want string }{
		{"source/ts/src/core/panchang.ts", "source/go/internal/core/panchang.go"},
		{"source/ts/src/jyotish/kpSubLord.ts", "source/go/internal/jyotish/kpsublord.go"},
		{"source/ts/src/astronomy/series/moonSeries.ts", "source/go/internal/astronomy/series/moonseries.go"},
		{"source/ts/src/muhurta/rules/index.ts", "source/go/internal/muhurta/rules/index.go"},
		{"source/ts/src/types/jyotish.ts", "source/go/types/jyotish.go"},
	} {
		got, err := goMapping.PathFor(c.ts)
		if err != nil {
			t.Errorf("%s: %v", c.ts, err)
			continue
		}
		if got != c.want {
			t.Errorf("%s -> %s, want %s", c.ts, got, c.want)
		}
	}
	for _, bad := range []string{"source/ts/tests/unit/foo.ts", "parity/dump.src.ts", "source/ts/src/global.d.ts", "source/ts/src/core/panchang.js"} {
		if _, err := goMapping.PathFor(bad); err == nil {
			t.Errorf("%s: want an error", bad)
		}
	}
}

func TestPathForInTheOtherPorts(t *testing.T) {
	rust := Mapping{
		File: "rust.json", Basename: "snake", Root: "source/rust/src/", Extension: ".rs",
		Directories: []Directory{{TS: "", To: ""}},
		Renamed:     map[string]string{"source/ts/src/muhurta/rules/index.ts": "source/rust/src/muhurta/rules.rs"},
	}
	java := Mapping{
		File: "java.json", Basename: "pascal", Root: "source/java/", Extension: ".java",
		Directories: []Directory{{TS: "", To: "internal/"}},
	}
	for _, c := range []struct {
		m        Mapping
		ts, want string
	}{
		{rust, "source/ts/src/jyotish/kpSubLord.ts", "source/rust/src/jyotish/kp_sub_lord.rs"},
		{rust, "source/ts/src/astronomy/series/elp2000-82b.ts", "source/rust/src/astronomy/series/elp2000_82b.rs"},
		{rust, "source/ts/src/muhurta/rules/index.ts", "source/rust/src/muhurta/rules.rs"},
		{java, "source/ts/src/jyotish/kpSubLord.ts", "source/java/internal/jyotish/KpSubLord.java"},
		{java, "source/ts/src/astronomy/series/nutation-iau2000.ts", "source/java/internal/astronomy/series/NutationIau2000.java"},
	} {
		if got, err := c.m.PathFor(c.ts); err != nil || got != c.want {
			t.Errorf("%s -> %s (%v), want %s", c.ts, got, err, c.want)
		}
	}
}

func TestMatchPattern(t *testing.T) {
	for _, c := range []struct {
		pattern, path string
		want          bool
	}{
		{"source/go/internal/store/store.go", "source/go/internal/store/store.go", true},
		{"source/go/internal/store/store.go", "source/go/internal/store/other.go", false},
		{"source/go/internal/gen/*.go", "source/go/internal/gen/registry.go", true},
		{"source/go/internal/gen/*.go", "source/go/internal/gen/sub/registry.go", false},
		{"source/go/internal/gen/*.go", "source/go/internal/gen/notes.md", false},
		{"parity/**", "parity/x.go", true},
		{"parity/**", "parity/a/b/c.go", true},
		{"parity/**", "parityx/a.go", false},
		{"source/go/**", "source/go/a.go", true},
		{"source/go/**/main.go", "source/go/internal/cmd/dump/main.go", true},
		{"source/go/**/main.go", "source/go/main.go", true},
		{"source/go/**/main.go", "source/go/internal/cmd/dump/other.go", false},
	} {
		if got := MatchPattern(c.pattern, c.path); got != c.want {
			t.Errorf("MatchPattern(%q, %q) = %v, want %v", c.pattern, c.path, got, c.want)
		}
	}
}

func fixture() (Tree, Mapping) {
	m := goMapping
	m.PortOnly = []Entry{{Pattern: "source/go/internal/store/store.go", Reason: "D19 class D"}}
	m.TSOnly = []Entry{{Pattern: "source/ts/src/index.ts", Reason: "barrel"}}
	return Tree{
		TS:   []string{"source/ts/src/core/panchang.ts", "source/ts/src/index.ts", "source/ts/src/jyotish/kpSubLord.ts"},
		Port: []string{"source/go/internal/core/panchang.go", "source/go/internal/jyotish/kpsublord.go", "source/go/internal/store/store.go"},
	}, m
}

func mustScan(t *testing.T, tr Tree, a Mapping) *Report {
	t.Helper()
	r, err := Scan(tr, a)
	if err != nil {
		t.Fatal(err)
	}
	return r
}

func TestFixtureIsClean(t *testing.T) {
	tr, a := fixture()
	r := mustScan(t, tr, a)
	if !r.OK() {
		t.Fatalf("the clean fixture reports problems: %v", r.Problems())
	}
	if len(r.Pairs) != 2 {
		t.Errorf("pairs = %d, want 2", len(r.Pairs))
	}
}

func TestScanReportsAMissingGoCounterpart(t *testing.T) {
	tr, a := fixture()
	tr.TS = append(tr.TS, "source/ts/src/core/newThing.ts")
	sort.Strings(tr.TS)

	r := mustScan(t, tr, a)
	if len(r.MissingPort) != 1 || r.MissingPort[0].Port != "source/go/internal/core/newthing.go" {
		t.Fatalf("MissingPort = %+v, want the one mapped path", r.MissingPort)
	}
	assertProblemMentions(t, r, "source/ts/src/core/newThing.ts", "source/go/internal/core/newthing.go")
}

func TestScanOfAPortUnderWay(t *testing.T) {
	tr, a := fixture()
	tr.TS = append(tr.TS, "source/ts/src/calendar/a.ts", "source/ts/src/calendar/b.ts")
	sort.Strings(tr.TS)
	a.ToPort = []Entry{{Pattern: "source/ts/src/calendar/*.ts", Reason: "not ported yet"}}

	r := mustScan(t, tr, a)
	if !r.OK() || len(r.ToPort) != 2 {
		t.Fatalf("to port = %v, problems = %v, want both files and no problem", r.ToPort, r.Problems())
	}

	// Once one of them is ported the entry is out of date, and says so.
	tr.Port = append(tr.Port, "source/go/internal/calendar/a.go")
	sort.Strings(tr.Port)
	r = mustScan(t, tr, a)
	assertProblemMentions(t, r, "source/ts/src/calendar/a.ts", "does have one")

	tr, a = fixture()
	a.ToPort = []Entry{{Pattern: "source/ts/src/calendar/*.ts", Reason: "not ported yet"}}
	assertProblemMentions(t, mustScan(t, tr, a), "calendar/*.ts", "matches no TypeScript file")

	tr, a = fixture()
	a.Renamed = map[string]string{"source/ts/src/core/gone.ts": "source/go/internal/core/other.go"}
	assertProblemMentions(t, mustScan(t, tr, a), "source/ts/src/core/gone.ts", "not on disk")
}

func TestScanReportsAnUnallowedGoFile(t *testing.T) {
	tr, a := fixture()
	tr.Port = append(tr.Port, "source/go/internal/core/invented.go")
	sort.Strings(tr.Port)

	r := mustScan(t, tr, a)
	if len(r.Unallowed) != 1 || r.Unallowed[0] != "source/go/internal/core/invented.go" {
		t.Fatalf("Unallowed = %v, want the one new file", r.Unallowed)
	}
	assertProblemMentions(t, r, "source/go/internal/core/invented.go", MappingFile)
}

func TestScanReportsAnUnusedGoRow(t *testing.T) {
	tr, a := fixture()
	tr.Port = tr.Port[:2]

	r := mustScan(t, tr, a)
	if len(r.UnusedPort) != 1 || r.UnusedPort[0].Pattern != "source/go/internal/store/store.go" {
		t.Fatalf("UnusedPort = %+v, want the orphaned row", r.UnusedPort)
	}
	assertProblemMentions(t, r, MappingFile, "source/go/internal/store/store.go", "matches no Go file")
}

func TestScanReportsAnUnusedTSRow(t *testing.T) {
	tr, a := fixture()
	a.TSOnly = append(a.TSOnly, Entry{Pattern: "source/ts/src/types/index.ts", Reason: "barrel"})

	r := mustScan(t, tr, a)
	if len(r.UnusedTS) != 1 || r.UnusedTS[0].Pattern != "source/ts/src/types/index.ts" {
		t.Fatalf("UnusedTS = %+v, want the row with no file", r.UnusedTS)
	}
	assertProblemMentions(t, r, MappingFile, "source/ts/src/types/index.ts", "matches no TypeScript file")
}

func TestScanReportsACaseCollision(t *testing.T) {
	tr, a := fixture()
	tr.TS = append(tr.TS, "source/ts/src/jyotish/kpsublord.ts")
	sort.Strings(tr.TS)

	r := mustScan(t, tr, a)
	if len(r.Collisions) != 1 {
		t.Fatalf("Collisions = %+v, want 1", r.Collisions)
	}
	c := r.Collisions[0]
	if c.Port != "source/go/internal/jyotish/kpsublord.go" || len(c.TS) != 2 {
		t.Fatalf("collision = %+v, want both spellings on one Go path", c)
	}
	assertProblemMentions(t, r, "differ only in case")
}

func TestScanReportsAShadowedRow(t *testing.T) {
	tr, a := fixture()
	a.PortOnly = append(a.PortOnly, Entry{Pattern: "source/go/internal/core/panchang.go", Reason: "wrong"})

	r := mustScan(t, tr, a)
	if len(r.Shadowed) != 1 || r.Shadowed[0].Path != "source/go/internal/core/panchang.go" {
		t.Fatalf("Shadowed = %+v, want the untrue row", r.Shadowed)
	}
	assertProblemMentions(t, r, MappingFile, "source/go/internal/core/panchang.go", "does have one")
}

func TestScanReportsAShadowedBarrel(t *testing.T) {
	tr, a := fixture()
	tr.Port = append(tr.Port, "source/go/internal/index.go")
	sort.Strings(tr.Port)
	a.PortOnly = append(a.PortOnly, Entry{Pattern: "source/go/internal/index.go", Reason: "would be wrong too"})

	r := mustScan(t, tr, a)
	if len(r.Shadowed) != 2 {
		t.Fatalf("Shadowed = %+v, want both rows", r.Shadowed)
	}
	if len(r.Pairs) != 3 {
		t.Errorf("pairs = %d, want 3: the ported barrel is a pair", len(r.Pairs))
	}
	if len(r.AllowedTS) != 0 || len(r.UnusedTS) != 0 {
		t.Errorf("allowedTS=%d unusedTS=%d, want 0/0", len(r.AllowedTS), len(r.UnusedTS))
	}
	assertProblemMentions(t, r, "source/ts/src/index.ts", "source/go/internal/index.go", "does have one")
}

func TestScanRefusesAnEmptyCensus(t *testing.T) {
	tr, a := fixture()
	for _, c := range []struct {
		name string
		mut  func(*Tree, *Mapping)
	}{
		{"no TypeScript", func(t *Tree, _ *Mapping) { t.TS = nil }},
		{"no Go", func(t *Tree, _ *Mapping) { t.Port = nil }},
		{"no PortOnly rows", func(_ *Tree, a *Mapping) { a.PortOnly = nil }},
		{"no TSOnly rows", func(_ *Tree, a *Mapping) { a.TSOnly = nil }},
	} {
		tt, aa := tr, a
		c.mut(&tt, &aa)
		if _, err := Scan(tt, aa); err == nil {
			t.Errorf("%s: Scan returned no error", c.name)
		}
	}
}

func assertProblemMentions(t *testing.T, r *Report, subs ...string) {
	t.Helper()
	if r.OK() {
		t.Fatal("Report.OK() is true, want a problem")
	}
	all := strings.Join(r.Problems(), "\n")
	for _, s := range subs {
		if !strings.Contains(all, s) {
			t.Errorf("no problem line mentions %q; got:\n%s", s, all)
		}
	}
}

const syntheticMapping = `{
  "language": "Go",
  "stages": ["meta", "full", "api"],
  "dump": {"dir": "source/go", "run": ["go", "run", "./internal/cmd/dump"]},
  "api": {"dir": "source/go", "run": ["go", "run", "./internal/cmd/apireplay"]},
  "files": {
    "root": "source/go/", "extension": ".go", "testSuffix": "_test.go", "basename": "lowercase",
    "directories": [{"ts": "types/", "to": "types/"}, {"ts": "", "to": "internal/"}],
    "noTypeScript": [{"file": "internal/store/store.go", "why": "D19 class D"}],
    "noCounterpart": [{"file": "index.ts", "why": "a barrel"}]
  },
  "symbols": {"noCounterpart": [{"symbol": "**:_*ForTest", "why": "test idiom"}]}
}`

func TestParseMapping(t *testing.T) {
	m, err := ParseMapping(MappingFile, []byte(syntheticMapping))
	if err != nil {
		t.Fatal(err)
	}
	for _, c := range []struct {
		name string
		got  []Entry
		want Entry
	}{
		{"noTypeScript", m.PortOnly, Entry{"source/go/internal/store/store.go", "D19 class D"}},
		{"noCounterpart", m.TSOnly, Entry{"source/ts/src/index.ts", "a barrel"}},
		{"symbols", m.SymbolsOnlyInTS, Entry{"**:_*ForTest", "test idiom"}},
	} {
		if len(c.got) != 1 || c.got[0] != c.want {
			t.Errorf("%s = %+v, want %+v", c.name, c.got, c.want)
		}
	}
}

func TestParseMappingRejects(t *testing.T) {
	const store = `{"file": "internal/store/store.go", "why": "D19 class D"}`
	for _, c := range []struct{ name, old, new, want string }{
		{"not JSON", syntheticMapping, "no mapping here", "invalid character"},
		{"a misspelt key", `"noTypeScript"`, `"noTypescripts"`, "unknown field"},
		{"no reason", `"why": "D19 class D"`, `"why": " "`, "has no reason"},
		{"no file", `"file": "internal/store/store.go"`, `"file": ""`, "names the wrong thing"},
		{"a symbol in a file list", `"file": "internal/store/store.go"`, `"symbol": "a.ts:b"`, "names the wrong thing"},
		{"a duplicate", store, store + "," + store, "listed twice"},
		{"an empty list", store, "", "files.noTypeScript is empty"},
		{"a repo-relative path", `"index.ts"`, `"source/ts/tests/foo.ts"`, "relative to its root"},
		{"an absolute path", `"index.ts"`, `"/index.ts"`, "relative to its root"},
		{"an unknown basename rule", `"lowercase"`, `"snake_case"`, "it is one of"},
		{"no stages", `["meta", "full", "api"]`, `[]`, "stages is empty"},
		{"an api command and no api stage", `, "api"]`, `]`, "go together"},
		{"files to port at stage full", `"noCounterpart": [{"file"`, `"toPort": ["core/a.ts"], "noCounterpart": [{"file"`, "reached stage full"},
		{"a rename with no reason", `"noCounterpart": [{"file"`, `"renamed": [{"ts": "a.ts", "to": "b.go"}], "noCounterpart": [{"file"`, "files.renamed[0]"},
		{"no symbol list", `"symbols": {"noCounterpart": [{"symbol": "**:_*ForTest", "why": "test idiom"}]}`, `"symbols": {}`, "symbols.noCounterpart is empty"},
		{"no directories", `{"ts": "types/", "to": "types/"}, {"ts": "", "to": "internal/"}`, "", "directories"},
	} {
		if !strings.Contains(syntheticMapping, c.old) {
			t.Fatalf("%s: the synthetic mapping has no %q to replace", c.name, c.old)
		}
		_, err := ParseMapping(MappingFile, []byte(strings.Replace(syntheticMapping, c.old, c.new, 1)))
		if err == nil {
			t.Errorf("%s: no error", c.name)
			continue
		}
		if !strings.Contains(err.Error(), c.want) {
			t.Errorf("%s: error %q does not mention %q", c.name, err, c.want)
		}
	}
}

func TestMappingFileParses(t *testing.T) {
	m, err := LoadMapping(repopath.Root(), MappingFile)
	if err != nil {
		t.Fatal(err)
	}
	if len(m.PortOnly) != 32 {
		t.Errorf("noTypeScript entries = %d, want 32", len(m.PortOnly))
	}
	if len(m.TSOnly) != 2 {
		t.Errorf("noCounterpart entries = %d, want 2", len(m.TSOnly))
	}
	if len(m.SymbolsOnlyInTS) != 17 {
		t.Errorf("symbol entries = %d, want 17", len(m.SymbolsOnlyInTS))
	}
}

func TestCheckRepoOnASyntheticTree(t *testing.T) {
	build := func(t *testing.T, extra map[string]string) string {
		t.Helper()
		root := t.TempDir()
		files := map[string]string{
			"source/ts/src/index.ts":                   "export {};\n",
			"source/ts/src/global.d.ts":                "declare const x: number;\n",
			"source/ts/src/core/panchang.ts":           "export const a = 1;\n",
			"source/ts/src/jyotish/kpSubLord.ts":       "export const b = 2;\n",
			MappingFile:                                syntheticMapping,
			"source/go/internal/core/panchang.go":      "package core\n",
			"source/go/internal/jyotish/kpsublord.go":  "package jyotish\n",
			"source/go/internal/store/store.go":        "package store\n",
			"source/go/internal/core/panchang_test.go": "package core\n",
			"parity/dump.src.ts":                       "export {};\n",
		}
		for p, body := range extra {
			files[p] = body
		}
		for p, body := range files {
			full := filepath.Join(root, filepath.FromSlash(p))
			if err := os.MkdirAll(filepath.Dir(full), 0o755); err != nil {
				t.Fatal(err)
			}
			if err := os.WriteFile(full, []byte(body), 0o644); err != nil {
				t.Fatal(err)
			}
		}
		return root
	}

	t.Run("clean", func(t *testing.T) {
		r, err := CheckRepo(build(t, nil), MappingFile)
		if err != nil {
			t.Fatal(err)
		}
		if !r.OK() {
			t.Fatalf("problems on a correct tree: %v", r.Problems())
		}
		if len(r.Pairs) != 2 || len(r.AllowedPort) != 1 || len(r.AllowedTS) != 1 {
			t.Errorf("pairs=%d allowedPort=%d allowedTS=%d, want 2/1/1", len(r.Pairs), len(r.AllowedPort), len(r.AllowedTS))
		}
		if len(r.Tree.DTS) != 1 || len(r.Tree.PortTests) != 1 {
			t.Errorf("d.ts=%d _test.go=%d, want 1/1", len(r.Tree.DTS), len(r.Tree.PortTests))
		}
		for _, ts := range r.Tree.TS {
			if strings.HasPrefix(ts, goMapping.Root) {
				t.Errorf("%s reached the TypeScript census", ts)
			}
		}
	})

	t.Run("an unported src file", func(t *testing.T) {
		r, err := CheckRepo(build(t, map[string]string{"source/ts/src/core/masaSystem.ts": "export const c = 3;\n"}), MappingFile)
		if err != nil {
			t.Fatal(err)
		}
		assertProblemMentions(t, r, "source/ts/src/core/masaSystem.ts", "source/go/internal/core/masasystem.go")
	})

	t.Run("an unjustified go file", func(t *testing.T) {
		r, err := CheckRepo(build(t, map[string]string{"source/go/internal/core/invented.go": "package core\n"}), MappingFile)
		if err != nil {
			t.Fatal(err)
		}
		assertProblemMentions(t, r, "source/go/internal/core/invented.go", MappingFile)
	})

	t.Run("a malformed mapping file", func(t *testing.T) {
		root := build(t, map[string]string{MappingFile: "no mapping here\n"})
		if _, err := CheckRepo(root, MappingFile); err == nil {
			t.Fatal("no error; a file the parser cannot read must not score as clean")
		}
	})
}

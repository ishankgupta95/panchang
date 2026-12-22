// Package treecheck enforces the file-for-file correspondence between
// source/ts/src and each port. The mapping rule and the exemptions, each with its
// written reason, are data: one file per language in parity/languages.
package treecheck

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"io/fs"
	"os"
	"path"
	"path/filepath"
	"slices"
	"sort"
	"strings"
	"unicode"
)

// MappingDir holds one mapping file per language, relative to the repository root.
const MappingDir = "parity/languages"

// MappingFile is the Go port's.
const MappingFile = MappingDir + "/go.json"

const tsRoot = "source/ts/src/"

// Entry exempts the files its pattern matches. Patterns are repo-relative once parsed.
type Entry struct {
	Pattern string
	Reason  string
}

// Mapping is the rule that takes a TypeScript path to its counterpart, and the exemptions from it.
type Mapping struct {
	// File is the mapping file itself, for the messages.
	File       string
	Language   string
	Root       string
	Extension  string
	TestSuffix string
	// Basename names the rule that takes a TypeScript file name to the port's. See basenames.
	Basename string
	// Directories are tried in order; the first whose TS prefix matches wins.
	Directories []Directory
	// Renamed holds the counterparts the rule does not give, by TypeScript path.
	Renamed  map[string]string
	PortOnly []Entry
	TSOnly   []Entry
	// ToPort holds the files that have no counterpart yet. It is empty once the port is complete.
	ToPort []Entry
	// SymbolsOnlyInTS holds the "file:symbol" exemptions internal/symcheck reads.
	SymbolsOnlyInTS []Entry
}

// Directory maps a directory prefix under the TypeScript root to one under Root.
type Directory struct {
	TS string `json:"ts"`
	To string `json:"to"`
}

type Tree struct {
	TS        []string
	DTS       []string
	Port      []string
	PortTests []string
}

type Pair struct{ TS, Port string }

type Collision struct {
	Port string
	TS   []string
}

type AllowedFile struct {
	Path  string
	Entry Entry
}

type Report struct {
	Mapping Mapping
	Tree    Tree
	Pairs   []Pair

	MissingPort   []Pair
	Unallowed     []string
	UnusedPort    []Entry
	UnusedTS      []Entry
	UnusedRenames []string
	Collisions    []Collision
	Shadowed      []AllowedFile

	AllowedPort []AllowedFile
	AllowedTS   []AllowedFile
	// ToPort holds the TypeScript files that wait for a counterpart.
	ToPort []string
}

func (r *Report) OK() bool { return len(r.Problems()) == 0 }

func (r *Report) Problems() []string {
	var out []string
	file, lang := r.Mapping.File, r.Mapping.Language
	for _, p := range r.MissingPort {
		out = append(out, fmt.Sprintf(
			"%s has no %s counterpart: expected %s (port it, or add `%s` to files.noCounterpart in %s)",
			p.TS, lang, p.Port, strings.TrimPrefix(p.TS, tsRoot), file))
	}
	for _, g := range r.Unallowed {
		out = append(out, fmt.Sprintf(
			"%s mirrors no TypeScript file and is not exempt: add it to files.noTypeScript in %s, with its reason, in this same change",
			g, file))
	}
	for _, e := range r.UnusedPort {
		out = append(out, fmt.Sprintf(
			"%s exempts `%s`, which matches no %s file on disk; delete the entry",
			file, e.Pattern, lang))
	}
	for _, e := range r.UnusedTS {
		out = append(out, fmt.Sprintf(
			"%s exempts `%s`, which matches no TypeScript file on disk; delete the entry",
			file, e.Pattern))
	}
	for _, ts := range r.UnusedRenames {
		out = append(out, fmt.Sprintf("%s renames `%s`, which is not on disk; delete the entry", file, ts))
	}
	for _, c := range r.Collisions {
		out = append(out, fmt.Sprintf(
			"%s is the mapped path of %d TypeScript files that differ only in case: %s",
			c.Port, len(c.TS), strings.Join(c.TS, ", ")))
	}
	for _, s := range r.Shadowed {
		out = append(out, fmt.Sprintf(
			"%s lists `%s` as having no counterpart, but %s does have one; delete the entry",
			file, s.Entry.Pattern, s.Path))
	}
	return out
}

// basenames are the rules a language file can name: what a TypeScript file name becomes in the port.
var basenames = map[string]func(string) string{
	// kpSubLord -> kpsublord
	"lowercase": strings.ToLower,
	// kpSubLord -> kp_sub_lord, elp2000-82b -> elp2000_82b
	"snake": func(s string) string {
		var b strings.Builder
		for _, r := range s {
			switch {
			case r == '-':
				b.WriteByte('_')
			case unicode.IsUpper(r):
				b.WriteByte('_')
				b.WriteRune(unicode.ToLower(r))
			default:
				b.WriteRune(r)
			}
		}
		return b.String()
	},
	// kpSubLord -> KpSubLord, nutation-iau2000 -> NutationIau2000
	"pascal": func(s string) string {
		var b strings.Builder
		for _, part := range strings.Split(s, "-") {
			if part != "" {
				b.WriteString(strings.ToUpper(part[:1]) + part[1:])
			}
		}
		return b.String()
	},
}

// PathFor returns the counterpart of a TypeScript source file.
func (m Mapping) PathFor(ts string) (string, error) {
	if !strings.HasPrefix(ts, tsRoot) {
		return "", fmt.Errorf("treecheck: %q is not under %s", ts, tsRoot)
	}
	if !strings.HasSuffix(ts, ".ts") || strings.HasSuffix(ts, ".d.ts") {
		return "", fmt.Errorf("treecheck: %q is not a portable .ts file", ts)
	}
	if to, ok := m.Renamed[ts]; ok {
		return to, nil
	}
	rename, ok := basenames[m.Basename]
	if !ok {
		return "", fmt.Errorf("treecheck: no basename rule %q", m.Basename)
	}
	dir, base := path.Split(strings.TrimPrefix(ts, tsRoot))
	for _, d := range m.Directories {
		if rest, ok := strings.CutPrefix(dir, d.TS); ok {
			return path.Join(m.Root, d.To, rest, rename(strings.TrimSuffix(base, ".ts"))+m.Extension), nil
		}
	}
	return "", fmt.Errorf("treecheck: no directory rule in %s covers %q", m.File, ts)
}

func Scan(t Tree, a Mapping) (*Report, error) {
	switch {
	case len(t.TS) == 0:
		return nil, errors.New("treecheck: no TypeScript sources in the census: the walk found nothing, so every check below would pass vacuously")
	case len(t.Port) == 0:
		return nil, errors.New("treecheck: no port sources in the census: the walk found nothing, so every check below would pass vacuously")
	case len(a.PortOnly) == 0:
		return nil, errors.New("treecheck: no noTypeScript exemptions: " + a.File + " was not read")
	case len(a.TSOnly) == 0:
		return nil, errors.New("treecheck: no noCounterpart exemptions: " + a.File + " was not read")
	}

	r := &Report{Mapping: a, Tree: t}

	goSet := make(map[string]bool, len(t.Port))
	for _, g := range t.Port {
		goSet[g] = true
	}

	mappedFrom := map[string][]string{}
	usedTS := make([]bool, len(a.TSOnly))
	usedToPort := make([]bool, len(a.ToPort))
	onDisk := map[string]bool{}
	for _, ts := range t.TS {
		onDisk[ts] = true
		g, err := a.PathFor(ts)
		if err != nil {
			return nil, err
		}
		mappedFrom[g] = append(mappedFrom[g], ts)

		i, allowed := matchIndex(a.TSOnly, ts)
		if allowed {
			usedTS[i] = true
		}
		j, waits := matchIndex(a.ToPort, ts)
		if waits {
			usedToPort[j] = true
		}
		if goSet[g] {
			r.Pairs = append(r.Pairs, Pair{TS: ts, Port: g})
			if allowed {
				r.Shadowed = append(r.Shadowed, AllowedFile{Path: ts, Entry: a.TSOnly[i]})
			}
			if waits {
				r.Shadowed = append(r.Shadowed, AllowedFile{Path: ts, Entry: a.ToPort[j]})
			}
			continue
		}
		if allowed {
			r.AllowedTS = append(r.AllowedTS, AllowedFile{Path: ts, Entry: a.TSOnly[i]})
			continue
		}
		if waits {
			r.ToPort = append(r.ToPort, ts)
			continue
		}
		r.MissingPort = append(r.MissingPort, Pair{TS: ts, Port: g})
	}
	for g, srcs := range mappedFrom {
		if len(srcs) > 1 {
			sort.Strings(srcs)
			r.Collisions = append(r.Collisions, Collision{Port: g, TS: srcs})
		}
	}
	sort.Slice(r.Collisions, func(i, j int) bool { return r.Collisions[i].Port < r.Collisions[j].Port })

	usedGo := make([]bool, len(a.PortOnly))
	for _, g := range t.Port {
		i, allowed := matchIndex(a.PortOnly, g)
		if allowed {
			usedGo[i] = true
		}
		if len(mappedFrom[g]) > 0 {
			if allowed {
				r.Shadowed = append(r.Shadowed, AllowedFile{Path: g, Entry: a.PortOnly[i]})
			}
			continue
		}
		if allowed {
			r.AllowedPort = append(r.AllowedPort, AllowedFile{Path: g, Entry: a.PortOnly[i]})
			continue
		}
		r.Unallowed = append(r.Unallowed, g)
	}

	for i, used := range usedGo {
		if !used {
			r.UnusedPort = append(r.UnusedPort, a.PortOnly[i])
		}
	}
	for i, used := range usedTS {
		if !used {
			r.UnusedTS = append(r.UnusedTS, a.TSOnly[i])
		}
	}
	for i, used := range usedToPort {
		if !used {
			r.UnusedTS = append(r.UnusedTS, a.ToPort[i])
		}
	}
	for ts := range a.Renamed {
		if !onDisk[ts] {
			r.UnusedRenames = append(r.UnusedRenames, ts)
		}
	}
	sort.Strings(r.UnusedRenames)
	return r, nil
}

func matchIndex(entries []Entry, p string) (int, bool) {
	for i, e := range entries {
		if MatchPattern(e.Pattern, p) {
			return i, true
		}
	}
	return 0, false
}

func MatchPattern(pattern, p string) bool {
	return matchSegments(strings.Split(pattern, "/"), strings.Split(p, "/"))
}

func matchSegments(pat, seg []string) bool {
	for len(pat) > 0 {
		if pat[0] == "**" {
			for i := 0; i <= len(seg); i++ {
				if matchSegments(pat[1:], seg[i:]) {
					return true
				}
			}
			return false
		}
		if len(seg) == 0 {
			return false
		}
		ok, err := path.Match(pat[0], seg[0])
		if err != nil || !ok {
			return false
		}
		pat, seg = pat[1:], seg[1:]
	}
	return len(seg) == 0
}

// wireFile is parity/languages/<name>.json. Unknown keys are an error, so a misspelt one cannot
// drop an exemption list in silence.
type wireFile struct {
	Language string       `json:"language"`
	Stages   []string     `json:"stages"`
	Build    *wireCommand `json:"build"`
	Dump     *wireCommand `json:"dump"`
	API      *wireCommand `json:"api"`
	Files    struct {
		Root          string       `json:"root"`
		Extension     string       `json:"extension"`
		TestSuffix    string       `json:"testSuffix"`
		Basename      string       `json:"basename"`
		Directories   []Directory  `json:"directories"`
		Renamed       []wireRename `json:"renamed"`
		ToPort        []string     `json:"toPort"`
		NoTypeScript  []wireEntry  `json:"noTypeScript"`
		NoCounterpart []wireEntry  `json:"noCounterpart"`
	} `json:"files"`
	Symbols struct {
		NoCounterpart []wireEntry `json:"noCounterpart"`
	} `json:"symbols"`
}

type wireCommand struct {
	Dir string   `json:"dir"`
	Run []string `json:"run"`
}

type wireRename struct {
	TS  string `json:"ts"`
	To  string `json:"to"`
	Why string `json:"why"`
}

type wireEntry struct {
	File   string `json:"file"`
	Symbol string `json:"symbol"`
	Why    string `json:"why"`
}

// ParseMapping reads a language file and checks that every rule and exemption in it is usable.
// file is its name in the messages.
func ParseMapping(file string, b []byte) (Mapping, error) {
	var w wireFile
	dec := json.NewDecoder(bytes.NewReader(b))
	dec.DisallowUnknownFields()
	if err := dec.Decode(&w); err != nil {
		return Mapping{}, err
	}
	f := w.Files
	if !strings.HasSuffix(f.Root, "/") || !strings.HasPrefix(f.Extension, ".") || f.TestSuffix == "" || len(f.Directories) == 0 {
		return Mapping{}, errors.New("files needs a root ending in /, an extension, a testSuffix and directories")
	}
	if basenames[f.Basename] == nil {
		return Mapping{}, fmt.Errorf("files.basename is %q; it is one of \"lowercase\", \"snake\" and \"pascal\"", f.Basename)
	}
	if w.Language == "" || w.Dump == nil {
		return Mapping{}, errors.New("a language needs a name and a dump command")
	}
	if len(w.Stages) == 0 {
		return Mapping{}, errors.New("stages is empty; it lists the parity stages the port has reached")
	}
	// Otherwise a stage could be dropped from the list and nobody would hear of it.
	if slices.Contains(w.Stages, "api") != (w.API != nil) {
		return Mapping{}, errors.New("an api command and the stage \"api\" go together")
	}
	if slices.Contains(w.Stages, "full") && len(f.ToPort) > 0 {
		return Mapping{}, fmt.Errorf("the port has reached stage full, but files.toPort lists %d entries", len(f.ToPort))
	}
	m := Mapping{
		File: file, Language: w.Language, Basename: f.Basename, Renamed: map[string]string{},
		Root: f.Root, Extension: f.Extension, TestSuffix: f.TestSuffix, Directories: f.Directories,
	}
	for i, r := range f.Renamed {
		switch {
		case r.TS == "" || r.To == "" || strings.TrimSpace(r.Why) == "":
			return Mapping{}, fmt.Errorf("files.renamed[%d] needs ts, to and why: %+v", i, r)
		case m.Renamed[tsRoot+r.TS] != "":
			return Mapping{}, fmt.Errorf("files.renamed[%d]: %q is listed twice", i, r.TS)
		}
		m.Renamed[tsRoot+r.TS] = f.Root + r.To
	}
	for i, pattern := range f.ToPort {
		if pattern == "" || strings.HasPrefix(pattern, "/") || strings.HasPrefix(pattern, "source/") {
			return Mapping{}, fmt.Errorf("files.toPort[%d]: %q must be relative to %s", i, pattern, tsRoot)
		}
		m.ToPort = append(m.ToPort, Entry{Pattern: tsRoot + pattern, Reason: "not ported yet"})
	}
	var err error
	if m.PortOnly, err = entries("files.noTypeScript", f.NoTypeScript, f.Root, false); err != nil {
		return Mapping{}, err
	}
	if m.TSOnly, err = entries("files.noCounterpart", f.NoCounterpart, tsRoot, false); err != nil {
		return Mapping{}, err
	}
	if m.SymbolsOnlyInTS, err = entries("symbols.noCounterpart", w.Symbols.NoCounterpart, "", true); err != nil {
		return Mapping{}, err
	}
	return m, nil
}

func entries(list string, in []wireEntry, root string, symbols bool) ([]Entry, error) {
	// A port with no symbol to exempt yet writes an empty list; a missing one is a mistake.
	if len(in) == 0 && (in == nil || !symbols) {
		return nil, fmt.Errorf("%s is empty", list)
	}
	seen := map[string]bool{}
	out := []Entry{}
	for i, e := range in {
		pattern, other := e.File, e.Symbol
		if symbols {
			pattern, other = other, pattern
		}
		switch {
		case pattern == "" || other != "":
			return nil, fmt.Errorf("%s[%d] names the wrong thing: %+v", list, i, e)
		case strings.HasPrefix(pattern, "/") || strings.Contains(pattern, "//") || strings.HasPrefix(pattern, "source/"):
			return nil, fmt.Errorf("%s[%d]: %q must be relative to its root", list, i, pattern)
		case strings.TrimSpace(e.Why) == "":
			return nil, fmt.Errorf("%s[%d]: %q has no reason", list, i, pattern)
		case seen[pattern]:
			return nil, fmt.Errorf("%s[%d]: %q is listed twice", list, i, pattern)
		}
		seen[pattern] = true
		out = append(out, Entry{Pattern: root + pattern, Reason: e.Why})
	}
	return out, nil
}

// LoadMapping reads one language's mapping file from a repository.
func LoadMapping(root, file string) (Mapping, error) {
	b, err := os.ReadFile(filepath.Join(root, filepath.FromSlash(file)))
	if err != nil {
		return Mapping{}, err
	}
	m, err := ParseMapping(file, b)
	if err != nil {
		return Mapping{}, fmt.Errorf("%s: %w", file, err)
	}
	return m, nil
}

// MappingFiles lists the mapping file of every port, sorted.
func MappingFiles(root string) ([]string, error) {
	found, err := filepath.Glob(filepath.Join(root, filepath.FromSlash(MappingDir), "*.json"))
	if err != nil {
		return nil, err
	}
	if len(found) == 0 {
		return nil, fmt.Errorf("treecheck: no language file in %s", MappingDir)
	}
	for i, f := range found {
		found[i] = MappingDir + "/" + filepath.Base(f)
	}
	return found, nil
}

// WalkRepo lists the source files of both trees.
func WalkRepo(root string, m Mapping) (Tree, error) {
	var t Tree
	collect := func(sub string, fn func(rel string)) error {
		return filepath.WalkDir(filepath.Join(root, sub), func(p string, d fs.DirEntry, err error) error {
			if err != nil {
				return err
			}
			rel, rerr := filepath.Rel(root, p)
			if rerr != nil {
				return rerr
			}
			rel = filepath.ToSlash(rel)
			if d.IsDir() {
				if d.Name() == "node_modules" {
					return fs.SkipDir
				}
				return nil
			}
			fn(rel)
			return nil
		})
	}
	if err := collect(strings.TrimSuffix(tsRoot, "/"), func(rel string) {
		switch lower := strings.ToLower(rel); {
		case strings.HasSuffix(lower, ".d.ts"):
			t.DTS = append(t.DTS, rel)
		case strings.HasSuffix(lower, ".ts"):
			t.TS = append(t.TS, rel)
		}
	}); err != nil {
		return Tree{}, err
	}
	if err := collect(strings.TrimSuffix(m.Root, "/"), func(rel string) {
		switch lower := strings.ToLower(rel); {
		case strings.HasSuffix(lower, m.TestSuffix):
			t.PortTests = append(t.PortTests, rel)
		case strings.HasSuffix(lower, m.Extension):
			t.Port = append(t.Port, rel)
		}
	}); err != nil {
		return Tree{}, err
	}
	sort.Strings(t.TS)
	sort.Strings(t.DTS)
	sort.Strings(t.Port)
	sort.Strings(t.PortTests)
	return t, nil
}

// CheckRepo compares the TypeScript tree of a repository with the port a mapping file describes.
func CheckRepo(root, file string) (*Report, error) {
	m, err := LoadMapping(root, file)
	if err != nil {
		return nil, err
	}
	t, err := WalkRepo(root, m)
	if err != nil {
		return nil, err
	}
	return Scan(t, m)
}

// Package treecheck enforces the file-for-file correspondence between
// source/ts/src and source/go. The mapping rule and the exemptions, each with its
// written reason, are data: parity/languages/go.json, one such file per language.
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
	"sort"
	"strings"
)

// MappingFile is where the Go mapping lives, relative to the repository root.
const MappingFile = "parity/languages/go.json"

const tsRoot = "source/ts/src/"

// Entry exempts the files its pattern matches. Patterns are repo-relative once parsed.
type Entry struct {
	Pattern string
	Reason  string
}

// Mapping is the rule that takes a TypeScript path to its counterpart, and the exemptions from it.
type Mapping struct {
	Root       string
	Extension  string
	TestSuffix string
	// Directories are tried in order; the first whose TS prefix matches wins.
	Directories []Directory
	GoOnly      []Entry
	TSOnly      []Entry
	// SymbolsOnlyInTS holds the "file:symbol" exemptions internal/symcheck reads.
	SymbolsOnlyInTS []Entry
}

// Directory maps a directory prefix under the TypeScript root to one under Root.
type Directory struct {
	TS string `json:"ts"`
	To string `json:"to"`
}

type Tree struct {
	TS      []string
	DTS     []string
	Go      []string
	GoTests []string
}

type Pair struct{ TS, Go string }

type Collision struct {
	Go string
	TS []string
}

type AllowedFile struct {
	Path  string
	Entry Entry
}

type Report struct {
	Tree  Tree
	Pairs []Pair

	MissingGo  []Pair
	Unallowed  []string
	UnusedGo   []Entry
	UnusedTS   []Entry
	Collisions []Collision
	Shadowed   []AllowedFile

	AllowedGo []AllowedFile
	AllowedTS []AllowedFile
}

func (r *Report) OK() bool { return len(r.Problems()) == 0 }

func (r *Report) Problems() []string {
	var out []string
	for _, p := range r.MissingGo {
		out = append(out, fmt.Sprintf(
			"%s has no Go counterpart: expected %s (port it, or add `%s` to files.noCounterpart in "+MappingFile+")",
			p.TS, p.Go, strings.TrimPrefix(p.TS, tsRoot)))
	}
	for _, g := range r.Unallowed {
		out = append(out, fmt.Sprintf(
			"%s mirrors no TypeScript file and is not exempt: add it to files.noTypeScript in "+MappingFile+", with its reason, in this same change",
			g))
	}
	for _, e := range r.UnusedGo {
		out = append(out, fmt.Sprintf(
			MappingFile+" exempts `%s`, which matches no Go file on disk; delete the entry",
			e.Pattern))
	}
	for _, e := range r.UnusedTS {
		out = append(out, fmt.Sprintf(
			MappingFile+" exempts `%s`, which matches no TypeScript file on disk; delete the entry",
			e.Pattern))
	}
	for _, c := range r.Collisions {
		out = append(out, fmt.Sprintf(
			"%s is the mapped path of %d TypeScript files that differ only in case: %s",
			c.Go, len(c.TS), strings.Join(c.TS, ", ")))
	}
	for _, s := range r.Shadowed {
		out = append(out, fmt.Sprintf(
			MappingFile+" exempts `%s` as having no counterpart, but %s does have one; delete the entry",
			s.Entry.Pattern, s.Path))
	}
	return out
}

// PathFor returns the counterpart of a TypeScript source file.
func (m Mapping) PathFor(ts string) (string, error) {
	if !strings.HasPrefix(ts, tsRoot) {
		return "", fmt.Errorf("treecheck: %q is not under %s", ts, tsRoot)
	}
	if !strings.HasSuffix(ts, ".ts") || strings.HasSuffix(ts, ".d.ts") {
		return "", fmt.Errorf("treecheck: %q is not a portable .ts file", ts)
	}
	dir, base := path.Split(strings.TrimPrefix(ts, tsRoot))
	for _, d := range m.Directories {
		if rest, ok := strings.CutPrefix(dir, d.TS); ok {
			return path.Join(m.Root, d.To, rest, strings.ToLower(strings.TrimSuffix(base, ".ts"))+m.Extension), nil
		}
	}
	return "", fmt.Errorf("treecheck: no directory rule in %s covers %q", MappingFile, ts)
}

func Scan(t Tree, a Mapping) (*Report, error) {
	switch {
	case len(t.TS) == 0:
		return nil, errors.New("treecheck: no TypeScript sources in the census: the walk found nothing, so every check below would pass vacuously")
	case len(t.Go) == 0:
		return nil, errors.New("treecheck: no Go sources in the census: the walk found nothing, so every check below would pass vacuously")
	case len(a.GoOnly) == 0:
		return nil, errors.New("treecheck: no noTypeScript exemptions: " + MappingFile + " was not read")
	case len(a.TSOnly) == 0:
		return nil, errors.New("treecheck: no noCounterpart exemptions: " + MappingFile + " was not read")
	}

	r := &Report{Tree: t}

	goSet := make(map[string]bool, len(t.Go))
	for _, g := range t.Go {
		goSet[g] = true
	}

	mappedFrom := map[string][]string{}
	usedTS := make([]bool, len(a.TSOnly))
	for _, ts := range t.TS {
		g, err := a.PathFor(ts)
		if err != nil {
			return nil, err
		}
		mappedFrom[g] = append(mappedFrom[g], ts)

		i, allowed := matchIndex(a.TSOnly, ts)
		if allowed {
			usedTS[i] = true
		}
		if goSet[g] {
			r.Pairs = append(r.Pairs, Pair{TS: ts, Go: g})
			if allowed {
				r.Shadowed = append(r.Shadowed, AllowedFile{Path: ts, Entry: a.TSOnly[i]})
			}
			continue
		}
		if allowed {
			r.AllowedTS = append(r.AllowedTS, AllowedFile{Path: ts, Entry: a.TSOnly[i]})
			continue
		}
		r.MissingGo = append(r.MissingGo, Pair{TS: ts, Go: g})
	}
	for g, srcs := range mappedFrom {
		if len(srcs) > 1 {
			sort.Strings(srcs)
			r.Collisions = append(r.Collisions, Collision{Go: g, TS: srcs})
		}
	}
	sort.Slice(r.Collisions, func(i, j int) bool { return r.Collisions[i].Go < r.Collisions[j].Go })

	usedGo := make([]bool, len(a.GoOnly))
	for _, g := range t.Go {
		i, allowed := matchIndex(a.GoOnly, g)
		if allowed {
			usedGo[i] = true
		}
		if len(mappedFrom[g]) > 0 {
			if allowed {
				r.Shadowed = append(r.Shadowed, AllowedFile{Path: g, Entry: a.GoOnly[i]})
			}
			continue
		}
		if allowed {
			r.AllowedGo = append(r.AllowedGo, AllowedFile{Path: g, Entry: a.GoOnly[i]})
			continue
		}
		r.Unallowed = append(r.Unallowed, g)
	}

	for i, used := range usedGo {
		if !used {
			r.UnusedGo = append(r.UnusedGo, a.GoOnly[i])
		}
	}
	for i, used := range usedTS {
		if !used {
			r.UnusedTS = append(r.UnusedTS, a.TSOnly[i])
		}
	}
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
	Language string      `json:"language"`
	Dump     wireCommand `json:"dump"`
	API      wireCommand `json:"api"`
	Files    struct {
		Root          string      `json:"root"`
		Extension     string      `json:"extension"`
		TestSuffix    string      `json:"testSuffix"`
		Basename      string      `json:"basename"`
		Directories   []Directory `json:"directories"`
		NoTypeScript  []wireEntry `json:"noTypeScript"`
		NoCounterpart []wireEntry `json:"noCounterpart"`
	} `json:"files"`
	Symbols struct {
		NoCounterpart []wireEntry `json:"noCounterpart"`
	} `json:"symbols"`
}

type wireCommand struct {
	Dir string   `json:"dir"`
	Run []string `json:"run"`
}

type wireEntry struct {
	File   string `json:"file"`
	Symbol string `json:"symbol"`
	Why    string `json:"why"`
}

// ParseMapping reads a language file and checks that every rule and exemption in it is usable.
func ParseMapping(b []byte) (Mapping, error) {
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
	if f.Basename != "lowercase" {
		return Mapping{}, fmt.Errorf("files.basename is %q; only \"lowercase\" is implemented", f.Basename)
	}
	m := Mapping{Root: f.Root, Extension: f.Extension, TestSuffix: f.TestSuffix, Directories: f.Directories}
	var err error
	if m.GoOnly, err = entries("files.noTypeScript", f.NoTypeScript, f.Root, false); err != nil {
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
	if len(in) == 0 {
		return nil, fmt.Errorf("%s is empty", list)
	}
	seen := map[string]bool{}
	var out []Entry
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

// LoadMapping reads MappingFile from a repository.
func LoadMapping(root string) (Mapping, error) {
	b, err := os.ReadFile(filepath.Join(root, filepath.FromSlash(MappingFile)))
	if err != nil {
		return Mapping{}, err
	}
	m, err := ParseMapping(b)
	if err != nil {
		return Mapping{}, fmt.Errorf("%s: %w", MappingFile, err)
	}
	return m, nil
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
			t.GoTests = append(t.GoTests, rel)
		case strings.HasSuffix(lower, m.Extension):
			t.Go = append(t.Go, rel)
		}
	}); err != nil {
		return Tree{}, err
	}
	sort.Strings(t.TS)
	sort.Strings(t.DTS)
	sort.Strings(t.Go)
	sort.Strings(t.GoTests)
	return t, nil
}

// CheckRepo compares the two trees of a repository.
func CheckRepo(root string) (*Report, error) {
	m, err := LoadMapping(root)
	if err != nil {
		return nil, err
	}
	t, err := WalkRepo(root, m)
	if err != nil {
		return nil, err
	}
	return Scan(t, m)
}

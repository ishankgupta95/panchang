// Package symcheck is the symbol-level correspondence gate. The file-level check
// in treecheck cannot see a missing function inside a file that is present, which
// is how one function survived four porting stages unnoticed.
package symcheck

import (
	"errors"
	"fmt"
	"go/ast"
	"go/parser"
	"go/token"
	"os"
	"path"
	"path/filepath"
	"regexp"
	"sort"
	"strings"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/treecheck"
)

const tsRoot = "source/ts/src/"

type TSSymbol struct {
	File string
	Name string
	Kind string
	Line int
}

type Entry struct {
	FilePattern string
	NamePattern string
	Reason      string
}

type Report struct {
	Checked int
	Matched int

	Missing  []TSSymbol
	Unused   []Entry
	Shadowed []struct {
		Sym   TSSymbol
		Entry Entry
	}

	Allowed []struct {
		Sym   TSSymbol
		Entry Entry
	}
}

func (r *Report) OK() bool { return len(r.Problems()) == 0 }

func (r *Report) Problems() []string {
	var out []string
	for _, s := range r.Missing {
		out = append(out, fmt.Sprintf(
			"%s:%d exports %s and the mirrored Go package declares nothing matching it. Port it, or add `%s:%s` to symbols.noCounterpart in "+treecheck.MappingFile+" with its reason",
			s.File, s.Line, s.Name, strings.TrimPrefix(s.File, tsRoot), s.Name))
	}
	for _, e := range r.Unused {
		out = append(out, fmt.Sprintf(
			treecheck.MappingFile+" exempts `%s:%s`, which matches no exported TypeScript value symbol. Delete the entry",
			e.FilePattern, e.NamePattern))
	}
	for _, s := range r.Shadowed {
		out = append(out, fmt.Sprintf(
			treecheck.MappingFile+" exempts `%s:%s` as having no counterpart, but %s from %s has one. Delete the entry",
			s.Entry.FilePattern, s.Entry.NamePattern, s.Sym.Name, s.Sym.File))
	}
	return out
}

func Normalize(name string) string {
	return strings.ToLower(strings.ReplaceAll(name, "_", ""))
}

var (
	reBlockComment = regexp.MustCompile(`(?s)/\*.*?\*/`)
	reLineComment  = regexp.MustCompile(`(?m)^\s*//.*$`)
	reFunc         = regexp.MustCompile(`^export\s+(?:async\s+)?function\s+([A-Za-z0-9_$]+)`)
	reConst        = regexp.MustCompile(`^export\s+(?:const|let|var)\s+([A-Za-z0-9_$]+)`)
	reClass        = regexp.MustCompile(`^export\s+(?:abstract\s+)?class\s+([A-Za-z0-9_$]+)`)
	reEnum         = regexp.MustCompile(`^export\s+(?:const\s+)?enum\s+([A-Za-z0-9_$]+)`)
	reListOpen     = regexp.MustCompile(`^export\s*\{`)
)

func ExtractTSFile(repoRel string, src []byte) []TSSymbol {
	blank := func(m string) string {
		return strings.Map(func(r rune) rune {
			if r == '\n' {
				return '\n'
			}
			return ' '
		}, m)
	}
	text := reBlockComment.ReplaceAllStringFunc(string(src), blank)
	text = reLineComment.ReplaceAllStringFunc(text, blank)

	var out []TSSymbol
	seen := map[string]bool{}
	add := func(name, kind string, line int) {
		if name == "" || seen[name] {
			return
		}
		seen[name] = true
		out = append(out, TSSymbol{File: repoRel, Name: name, Kind: kind, Line: line})
	}

	lines := strings.Split(text, "\n")
	for i := 0; i < len(lines); i++ {
		ln := lines[i]
		if m := reFunc.FindStringSubmatch(ln); m != nil {
			add(m[1], "function", i+1)
			continue
		}
		if m := reEnum.FindStringSubmatch(ln); m != nil {
			add(m[1], "enum", i+1)
			continue
		}
		if m := reConst.FindStringSubmatch(ln); m != nil {
			add(m[1], "const", i+1)
			continue
		}
		if m := reClass.FindStringSubmatch(ln); m != nil {
			add(m[1], "class", i+1)
			continue
		}
		if reListOpen.MatchString(ln) && !strings.Contains(ln, "export type") {
			j := i
			var buf strings.Builder
			for ; j < len(lines); j++ {
				buf.WriteString(lines[j])
				buf.WriteString("\n")
				if strings.Contains(lines[j], "}") {
					break
				}
			}
			stmt := buf.String()
			open := strings.Index(stmt, "{")
			close := strings.Index(stmt, "}")
			if open < 0 || close < open {
				continue
			}
			if strings.Contains(stmt[close:], "from") {
				i = j
				continue
			}
			for _, n := range strings.Split(stmt[open+1:close], ",") {
				n = strings.TrimSpace(n)
				if n == "" || strings.HasPrefix(n, "type ") {
					continue
				}
				if k := strings.Index(n, " as "); k >= 0 {
					n = strings.TrimSpace(n[k+4:])
				}
				add(n, "export-list", i+1)
			}
			i = j
		}
	}
	return out
}

func GoDeclNames(dir string) (map[string]bool, error) {
	entries, err := os.ReadDir(dir)
	if err != nil {
		return nil, err
	}
	names := map[string]bool{}
	fset := token.NewFileSet()
	for _, e := range entries {
		n := e.Name()
		if e.IsDir() || !strings.HasSuffix(n, ".go") || strings.HasSuffix(n, "_test.go") {
			continue
		}
		f, perr := parser.ParseFile(fset, filepath.Join(dir, n), nil, 0)
		if perr != nil {
			return nil, perr
		}
		for _, decl := range f.Decls {
			switch d := decl.(type) {
			case *ast.FuncDecl:
				names[Normalize(d.Name.Name)] = true
			case *ast.GenDecl:
				for _, spec := range d.Specs {
					switch sp := spec.(type) {
					case *ast.TypeSpec:
						names[Normalize(sp.Name.Name)] = true
					case *ast.ValueSpec:
						for _, id := range sp.Names {
							names[Normalize(id.Name)] = true
						}
					}
				}
			}
		}
	}
	return names, nil
}

// Entries splits each "file:symbol" exemption at its last colon.
func Entries(in []treecheck.Entry) ([]Entry, error) {
	var out []Entry
	for _, e := range in {
		colon := strings.LastIndex(e.Pattern, ":")
		if colon <= 0 || colon == len(e.Pattern)-1 {
			return nil, fmt.Errorf("symcheck: %s: %q is not `file:symbol`", treecheck.MappingFile, e.Pattern)
		}
		out = append(out, Entry{FilePattern: e.Pattern[:colon], NamePattern: e.Pattern[colon+1:], Reason: e.Reason})
	}
	return out, nil
}

func (e Entry) matches(s TSSymbol) bool {
	rel := strings.TrimPrefix(s.File, tsRoot)
	if !treecheck.MatchPattern(e.FilePattern, rel) {
		return false
	}
	ok, err := path.Match(e.NamePattern, s.Name)
	return err == nil && ok
}

func (e Entry) literal() bool {
	return !strings.ContainsAny(e.FilePattern+e.NamePattern, "*?[")
}

func Scan(syms []TSSymbol, declsFor map[string]map[string]bool, m treecheck.Mapping, allow []Entry) (*Report, error) {
	if len(syms) == 0 {
		return nil, errors.New("symcheck: no TypeScript value symbols in the census (extraction found nothing, so every check below would pass vacuously)")
	}
	if len(allow) == 0 {
		return nil, errors.New("symcheck: no exemptions (" + treecheck.MappingFile + " was not read)")
	}
	r := &Report{}
	used := make([]bool, len(allow))
	for _, s := range syms {
		goFile, err := m.PathFor(s.File)
		if err != nil {
			continue
		}
		pkgDir := path.Dir(goFile)
		decls := declsFor[pkgDir]
		if decls == nil {
			continue
		}
		r.Checked++
		ai := -1
		for i, e := range allow {
			if e.matches(s) {
				ai = i
				break
			}
		}
		if decls[Normalize(s.Name)] {
			r.Matched++
			if ai >= 0 {
				used[ai] = true
				if allow[ai].literal() {
					r.Shadowed = append(r.Shadowed, struct {
						Sym   TSSymbol
						Entry Entry
					}{s, allow[ai]})
				}
			}
			continue
		}
		if ai >= 0 {
			used[ai] = true
			r.Allowed = append(r.Allowed, struct {
				Sym   TSSymbol
				Entry Entry
			}{s, allow[ai]})
			continue
		}
		r.Missing = append(r.Missing, s)
	}
	for i, u := range used {
		if !u {
			r.Unused = append(r.Unused, allow[i])
		}
	}
	sort.Slice(r.Missing, func(i, j int) bool {
		if r.Missing[i].File != r.Missing[j].File {
			return r.Missing[i].File < r.Missing[j].File
		}
		return r.Missing[i].Name < r.Missing[j].Name
	})
	return r, nil
}

func CheckRepo(root string) (*Report, error) {
	m, err := treecheck.LoadMapping(root)
	if err != nil {
		return nil, err
	}
	var syms []TSSymbol
	pkgDirs := map[string]bool{}
	err = filepath.WalkDir(filepath.Join(root, "source", "ts", "src"), func(p string, d os.DirEntry, err error) error {
		if err != nil || d.IsDir() {
			return err
		}
		if !strings.HasSuffix(p, ".ts") || strings.HasSuffix(p, ".d.ts") {
			return nil
		}
		rel, rerr := filepath.Rel(root, p)
		if rerr != nil {
			return rerr
		}
		rel = filepath.ToSlash(rel)
		goFile, perr := m.PathFor(rel)
		if perr != nil {
			return nil
		}
		if _, serr := os.Stat(filepath.Join(root, filepath.FromSlash(goFile))); serr != nil {
			return nil
		}
		src, rerr2 := os.ReadFile(p)
		if rerr2 != nil {
			return rerr2
		}
		syms = append(syms, ExtractTSFile(rel, src)...)
		pkgDirs[path.Dir(goFile)] = true
		return nil
	})
	if err != nil {
		return nil, err
	}
	declsFor := map[string]map[string]bool{}
	for dir := range pkgDirs {
		names, derr := GoDeclNames(filepath.Join(root, filepath.FromSlash(dir)))
		if derr != nil {
			return nil, derr
		}
		declsFor[dir] = names
	}
	allow, err := Entries(m.SymbolsOnlyInTS)
	if err != nil {
		return nil, err
	}
	return Scan(syms, declsFor, m, allow)
}

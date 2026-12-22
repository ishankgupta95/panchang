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
	Mapping treecheck.Mapping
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
	file, lang := r.Mapping.File, r.Mapping.Language
	for _, s := range r.Missing {
		out = append(out, fmt.Sprintf(
			"%s:%d exports %s and the mirrored %s declares nothing matching it. Port it, or add `%s:%s` to symbols.noCounterpart in %s with its reason",
			s.File, s.Line, s.Name, lang, strings.TrimPrefix(s.File, tsRoot), s.Name, file))
	}
	for _, e := range r.Unused {
		out = append(out, fmt.Sprintf(
			"%s exempts `%s:%s`, which matches no exported TypeScript value symbol. Delete the entry",
			file, e.FilePattern, e.NamePattern))
	}
	for _, s := range r.Shadowed {
		out = append(out, fmt.Sprintf(
			"%s exempts `%s:%s` as having no counterpart, but %s from %s has one. Delete the entry",
			file, s.Entry.FilePattern, s.Entry.NamePattern, s.Sym.Name, s.Sym.File))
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

// declPatterns find what a file outside Go declares. A regular expression is enough, because the
// formatter or the format test of each port fixes where a declaration starts.
var declPatterns = map[string][]*regexp.Regexp{
	".rs": {regexp.MustCompile(`(?m)^(?:pub(?:\([a-z]+\))? )?(?:const |unsafe |extern )*(?:fn|const|static|struct|enum|trait|type) ([A-Za-z0-9_]+)`)},
	".java": {
		regexp.MustCompile(`(?m)^(?:    )?(?:[a-z]+ )*(?:class|interface|enum|record) ([A-Za-z0-9_]+)`),
		// A method or a field: modifiers, a type, a name.
		regexp.MustCompile(`(?m)^    (?:(?:public|protected|private|static|final|abstract|synchronized) )*[A-Za-z][A-Za-z0-9_.<>\[\], ]* ([A-Za-z0-9_]+)(?:\(| =|;)`),
	},
}

// PortDeclNames returns the names one Rust or Java file declares at its top level, tests left out.
func PortDeclNames(file string) (map[string]bool, error) {
	patterns := declPatterns[path.Ext(file)]
	if patterns == nil {
		return nil, fmt.Errorf("symcheck: no declaration patterns for %s", file)
	}
	src, err := os.ReadFile(file)
	if err != nil {
		return nil, err
	}
	text := reBlockComment.ReplaceAllString(string(src), "")
	text, _, _ = strings.Cut(text, "\n#[cfg(test)]\nmod tests")
	names := map[string]bool{}
	for _, re := range patterns {
		for _, m := range re.FindAllStringSubmatch(text, -1) {
			names[Normalize(m[1])] = true
		}
	}
	return names, nil
}

// scopeOf is where a file's symbols may be declared: anywhere in its package in Go, and in the
// file itself in the other ports.
func scopeOf(m treecheck.Mapping, portFile string) string {
	if m.Extension == ".go" {
		return path.Dir(portFile)
	}
	return portFile
}

// Entries splits each "file:symbol" exemption at its last colon.
func Entries(in []treecheck.Entry) ([]Entry, error) {
	out := []Entry{}
	for _, e := range in {
		colon := strings.LastIndex(e.Pattern, ":")
		if colon <= 0 || colon == len(e.Pattern)-1 {
			return nil, fmt.Errorf("symcheck: %q is not `file:symbol`", e.Pattern)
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
	// A port may have none yet, and then the list is there and empty.
	if allow == nil {
		return nil, errors.New("symcheck: no exemptions (" + m.File + " was not read)")
	}
	r := &Report{Mapping: m}
	used := make([]bool, len(allow))
	for _, s := range syms {
		portFile, err := m.PathFor(s.File)
		if err != nil {
			continue
		}
		decls := declsFor[scopeOf(m, portFile)]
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

// CheckRepo compares the symbols of every TypeScript file that has a counterpart in the port a
// mapping file describes.
func CheckRepo(root, file string) (*Report, error) {
	m, err := treecheck.LoadMapping(root, file)
	if err != nil {
		return nil, err
	}
	var syms []TSSymbol
	scopes := map[string]bool{}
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
		portFile, perr := m.PathFor(rel)
		if perr != nil {
			return nil
		}
		if _, serr := os.Stat(filepath.Join(root, filepath.FromSlash(portFile))); serr != nil {
			return nil
		}
		src, rerr2 := os.ReadFile(p)
		if rerr2 != nil {
			return rerr2
		}
		syms = append(syms, ExtractTSFile(rel, src)...)
		scopes[scopeOf(m, portFile)] = true
		return nil
	})
	if err != nil {
		return nil, err
	}
	declsFor := map[string]map[string]bool{}
	declNames := PortDeclNames
	if m.Extension == ".go" {
		declNames = GoDeclNames
	}
	for scope := range scopes {
		names, derr := declNames(filepath.Join(root, filepath.FromSlash(scope)))
		if derr != nil {
			return nil, derr
		}
		declsFor[scope] = names
	}
	allow, err := Entries(m.SymbolsOnlyInTS)
	if err != nil {
		return nil, err
	}
	return Scan(syms, declsFor, m, allow)
}

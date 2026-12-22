package apireplay

import (
	"bytes"
	"go/ast"
	"go/parser"
	"go/token"
	"regexp"
	"testing"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
	"github.com/ishankgupta95/panchang/source/go/v5/panchang"
)

func golden(t *testing.T) []Call {
	t.Helper()
	b, err := repopath.ReadTestData("goldens", "api", "api-golden.json")
	if err != nil {
		t.Fatal(err)
	}
	calls, err := Parse(b)
	if err != nil {
		t.Fatal(err)
	}
	if len(calls) < 400 {
		t.Fatalf("the golden holds %d calls", len(calls))
	}
	return calls
}

func replay(t *testing.T, calls []Call, r *Replayer) {
	t.Helper()
	for _, c := range calls {
		got, err := r.Run(c)
		if err != nil {
			t.Error(err)
		} else if !bytes.Equal(got, c.Result) {
			t.Errorf("%s: got %.200s, want %.200s", c.ID, got, c.Result)
		}
	}
}

func TestPublicAPIGolden(t *testing.T) {
	replay(t, golden(t), New(panchang.New()))
}

// TestZeroSessionSetsItselfUp makes each call that needs no earlier result the first one on a
// zero Session, which is documented as ready to use.
func TestZeroSessionSetsItselfUp(t *testing.T) {
	for _, c := range golden(t) {
		needsEarlier := false
		for _, a := range c.Args {
			needsEarlier = needsEarlier || bytes.Contains(a, []byte(`"$result"`))
		}
		if !needsEarlier {
			replay(t, []Call{c}, New(&panchang.Session{}))
		}
	}
}

// goOnly matches the exports TypeScript has no function for: the lists of an enumeration's values,
// the Context twin that each plain method calls, and what sets up a Session.
var goOnly = regexp.MustCompile(`^(All[A-Z]\w*|\w+Context|New|Reset)$`)

// TestReplayUsesEveryExport fails when a function or method is added to the public package and
// no call reaches it.
func TestReplayUsesEveryExport(t *testing.T) {
	files := token.NewFileSet()
	parse := func(parts ...string) *ast.File {
		f, err := parser.ParseFile(files, repopath.Go(parts...), nil, 0)
		if err != nil {
			t.Fatal(err)
		}
		return f
	}
	used := map[string]bool{}
	ast.Inspect(parse("internal", "apireplay", "apireplay.go"), func(n ast.Node) bool {
		if sel, ok := n.(*ast.SelectorExpr); ok {
			used[sel.Sel.Name] = true
		}
		return true
	})
	for _, d := range parse("panchang", "panchang.go").Decls {
		if f, ok := d.(*ast.FuncDecl); ok && f.Name.IsExported() && !used[f.Name.Name] && !goOnly.MatchString(f.Name.Name) {
			t.Errorf("no replayed call reaches panchang.%s", f.Name.Name)
		}
	}
}

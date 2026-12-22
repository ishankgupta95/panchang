// Command treecheck reports how the tree of each port corresponds to the TypeScript, file by file
// and symbol by symbol, so CI and a
// human get the same output without running the test suite.
package main

import (
	"flag"
	"fmt"
	"os"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/symcheck"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/treecheck"
)

func main() {
	root := flag.String("repo", repopath.Root(), "repository root")
	verbose := flag.Bool("v", false, "list every pair and every allowlisted file")
	flag.Parse()

	files, err := treecheck.MappingFiles(*root)
	if err != nil {
		fmt.Fprintln(os.Stderr, "treecheck: cannot run:", err)
		os.Exit(2)
	}
	var problems []string
	for _, file := range files {
		r, err := treecheck.CheckRepo(*root, file)
		if err != nil {
			fmt.Fprintln(os.Stderr, "treecheck: cannot run:", err)
			os.Exit(2)
		}
		s, err := symcheck.CheckRepo(*root, file)
		if err != nil {
			fmt.Fprintln(os.Stderr, "treecheck: cannot run:", err)
			os.Exit(2)
		}
		report(r, s, *verbose)
		problems = append(problems, r.Problems()...)
		problems = append(problems, s.Problems()...)
	}

	if len(problems) == 0 {
		fmt.Println("tree correspondence: OK")
		return
	}
	fmt.Fprintf(os.Stderr, "\ntree correspondence: %d problem(s)\n", len(problems))
	for _, p := range problems {
		fmt.Fprintln(os.Stderr, "  -", p)
	}
	os.Exit(1)
}

func report(r *treecheck.Report, s *symcheck.Report, verbose bool) {
	if verbose {
		for _, p := range r.Pairs {
			fmt.Printf("  pair      %-44s  %s\n", p.TS, p.Port)
		}
		for _, a := range r.AllowedTS {
			fmt.Printf("  exempt    %-44s  %s\n", a.Path, a.Entry.Reason)
		}
		for _, a := range r.AllowedPort {
			fmt.Printf("  exempt    %-44s  %s\n", a.Path, a.Entry.Reason)
		}
		for _, ts := range r.ToPort {
			fmt.Printf("  to port   %s\n", ts)
		}
		fmt.Println()
	}

	fmt.Printf("%-5s %d pairs of %d TypeScript files, %d to port, %d exempt · %d %s files exempt · "+
		"%d symbols matched, %d exempt\n",
		r.Mapping.Language+":", len(r.Pairs), len(r.Tree.TS), len(r.ToPort), len(r.AllowedTS),
		len(r.AllowedPort), r.Mapping.Language, s.Matched, len(s.Allowed))
}

// Command apireplay writes the Go results of the public API stage, one JSON line
// per call in testdata/goldens/api/api-golden.json, for parity/api-gate.mjs.
package main

import (
	"bufio"
	"fmt"
	"os"

	"github.com/ishankgupta95/panchang/source/go/v5/internal/apireplay"
	"github.com/ishankgupta95/panchang/source/go/v5/internal/repopath"
	"github.com/ishankgupta95/panchang/source/go/v5/panchang"
)

func run() error {
	golden, err := repopath.ReadTestData("goldens", "api", "api-golden.json")
	if err != nil {
		return err
	}
	calls, err := apireplay.Parse(golden)
	if err != nil {
		return err
	}
	out := bufio.NewWriter(os.Stdout)
	replayer := apireplay.New(panchang.New())
	for _, c := range calls {
		result, err := replayer.Run(c)
		if err != nil {
			return err
		}
		fmt.Fprintf(out, "{\"id\":%q,\"result\":%s}\n", c.ID, result)
	}
	return out.Flush()
}

func main() {
	if err := run(); err != nil {
		fmt.Fprintln(os.Stderr, "apireplay:", err)
		os.Exit(2)
	}
}

//! Writes one line for each call of `testdata/goldens/api/api-golden.json`: `{"id", "result"}`.

use std::io::Write;

use panchang::Session;
use panchang_replay::{read_calls, Replayer};

fn main() -> std::io::Result<()> {
    let calls = read_calls();
    let session = Session::new();
    let replayer = Replayer::new(&session, &calls);
    let mut out = std::io::BufWriter::new(std::io::stdout().lock());
    for call in &calls {
        let id = panchang::to_json(call.id());
        writeln!(out, r#"{{"id":{id},"result":{}}}"#, replayer.run(call))?;
    }
    out.flush()
}

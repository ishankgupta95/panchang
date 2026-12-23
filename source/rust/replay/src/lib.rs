//! Runs the calls of `testdata/goldens/api/api-golden.json` through the public API, so that a public
//! function that swaps two arguments or drops an option fails a check.

mod args;
mod calls;
#[path = "../../src/json.rs"]
mod json;

use std::cell::RefCell;
use std::collections::HashMap;
use std::rc::Rc;

use panchang::types::*;
use panchang::Session;

use args::Args;
use json::Json;

/// One entry of the golden: a function with its arguments, or a constant.
pub struct Call {
    id: String,
    /// The TypeScript name.
    name: String,
    args: Vec<Json>,
}

impl Call {
    pub fn id(&self) -> &str {
        &self.id
    }
}

/// The calls in the order of the golden.
pub fn read_calls() -> Vec<Call> {
    let path = concat!(
        env!("CARGO_MANIFEST_DIR"),
        "/../../../testdata/goldens/api/api-golden.json"
    );
    parse_calls(&std::fs::read_to_string(path).expect("the golden can be read"))
}

/// [`read_calls`] where there are no files, such as in WebAssembly.
pub fn parse_calls(golden: &str) -> Vec<Call> {
    let golden = Json::parse(golden).expect("the golden is JSON");
    let Some(Json::Array(calls)) = golden.field("calls") else {
        panic!("the golden has no calls")
    };
    let text = |call: &Json, key| call.field(key).map(|v| args::text(v).to_string());
    let one = |call: &Json| Call {
        id: text(call, "id").unwrap(),
        name: { text(call, "fn").or(text(call, "value")) }.unwrap(),
        args: match call.field("args") {
            Some(Json::Array(args)) => args.clone(),
            _ => Vec::new(),
        },
    };
    calls.iter().map(one).collect()
}

/// A result that later calls take as an argument.
pub(crate) enum Kept {
    Chart(BirthChart),
    Varga(DivisionalChart),
    Dasha(VimshottariDashaResult),
    Eclipse(EclipseInfo),
    Festivals(AnyFestivalsFile),
    Eclipses(EclipsesFile),
    Phases(AnyMoonPhasesFile),
    Muhurta(MuhurtaFile),
}

/// Runs calls on one session, in any order.
pub struct Replayer<'a> {
    session: &'a Session,
    calls: HashMap<&'a str, &'a Call>,
    kept: RefCell<HashMap<&'a str, Rc<Kept>>>,
}

impl<'a> Replayer<'a> {
    pub fn new(session: &'a Session, calls: &'a [Call]) -> Replayer<'a> {
        Replayer {
            session,
            calls: calls.iter().map(|call| (call.id(), call)).collect(),
            kept: RefCell::default(),
        }
    }

    /// The result as JSON, an error being `{"_error": code}`. A fault of the golden or of this crate is a panic.
    pub fn run(&self, call: &'a Call) -> String {
        let args = Args::new(self, &call.args);
        let result = calls::run(&call.name, &args);
        args.finish();
        match result {
            Ok(result) => {
                if let Some(kept) = result.kept {
                    self.kept.borrow_mut().insert(call.id(), Rc::new(kept));
                }
                result.json
            }
            Err(error) => format!(r#"{{"_error":"{}"}}"#, error.code()),
        }
    }

    /// The result of the call of this name, which is made first if it has not been.
    fn kept(&self, id: &str) -> Rc<Kept> {
        let (&id, &call) = self.calls.get_key_value(id).expect("no such call");
        let found = self.kept.borrow().get(id).cloned();
        found.unwrap_or_else(|| {
            self.run(call);
            let kept = self.kept.borrow().get(id).cloned();
            kept.expect("a result that is not kept")
        })
    }
}

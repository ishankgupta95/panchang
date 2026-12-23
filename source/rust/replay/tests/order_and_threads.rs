//! The caches of a session must never show in a result: the same calls in any order, and from threads that
//! share one session, give the same answers.

use panchang::Session;
use panchang_replay::{read_calls, Call, Replayer};

/// The results in the order of the golden, made in the order of `order`.
fn run(session: &Session, calls: &[Call], order: &[usize]) -> Vec<String> {
    let replayer = Replayer::new(session, calls);
    let mut out = vec![String::new(); calls.len()];
    for &i in order {
        out[i] = replayer.run(&calls[i]);
    }
    out
}

/// A shuffle that is the same on every run.
fn shuffled(len: usize, seed: u64) -> Vec<usize> {
    let mut state = seed;
    let mut out: Vec<usize> = (0..len).collect();
    for i in (1..len).rev() {
        state = state
            .wrapping_mul(6364136223846793005)
            .wrapping_add(1442695040888963407);
        out.swap(i, (state >> 33) as usize % (i + 1));
    }
    out
}

fn check(calls: &[Call], what: &str, want: &[String], got: &[String]) {
    for ((call, want), got) in calls.iter().zip(want).zip(got) {
        assert!(
            want == got,
            "{what}: {} gives\n{got}\nand not\n{want}",
            call.id()
        );
    }
}

fn in_the_order_of_the_golden(calls: &[Call]) -> Vec<String> {
    let order: Vec<usize> = (0..calls.len()).collect();
    run(&Session::new(), calls, &order)
}

#[test]
fn any_order_gives_the_same_results() {
    let calls = read_calls();
    let want = in_the_order_of_the_golden(&calls);
    let backwards: Vec<usize> = (0..calls.len()).rev().collect();
    let session = Session::new();
    check(
        &calls,
        "backwards",
        &want,
        &run(&session, &calls, &backwards),
    );
    let again = run(&session, &calls, &shuffled(calls.len(), 1));
    check(&calls, "again, on a used session", &want, &again);
    let fresh = run(&Session::new(), &calls, &shuffled(calls.len(), 2));
    check(&calls, "shuffled", &want, &fresh);
}

#[test]
fn threads_give_the_same_results() {
    let calls = read_calls();
    let want = in_the_order_of_the_golden(&calls);
    let (shared, own) = (Session::new(), Session::new());
    let sessions = [&shared, &shared, &shared, &own];
    let start = std::sync::Barrier::new(sessions.len());
    std::thread::scope(|scope| {
        for (i, session) in sessions.into_iter().enumerate() {
            let (calls, want, start) = (&calls, &want, &start);
            scope.spawn(move || {
                // Two of them go the same way, so that they ask for the same thing at the same time.
                let order = shuffled(calls.len(), i as u64 / 2 + 3);
                start.wait();
                check(
                    calls,
                    &format!("thread {i}"),
                    want,
                    &run(session, calls, &order),
                );
            });
        }
    });
}

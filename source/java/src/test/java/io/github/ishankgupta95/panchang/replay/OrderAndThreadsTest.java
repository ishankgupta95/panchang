package io.github.ishankgupta95.panchang.replay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.replay.ApiReplay.Call;
import io.github.ishankgupta95.panchang.testing.TestData;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * The caches of a session must never show in a result: the same calls in any order, and from threads that share one
 * session, give the same answers.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OrderAndThreadsTest {
    private final List<Call> calls;
    private final List<String> want;

    OrderAndThreadsTest() throws IOException {
        calls = ApiReplay.read(TestData.repoRoot().resolve("testdata/goldens/api/api-golden.json"));
        want = run(new Session(), IntStream.range(0, calls.size()).boxed().toList());
    }

    /** The results in the order of the golden, made in the order of {@code order}. */
    private List<String> run(Session session, List<Integer> order) {
        ApiReplay replay = new ApiReplay(session, calls);
        String[] out = new String[calls.size()];
        order.forEach(i -> out[i] = replay.run(calls.get(i)));
        return List.of(out);
    }

    /** A shuffle that is the same on every run. */
    private List<Integer> shuffled(long seed) {
        List<Integer> out = new ArrayList<>(IntStream.range(0, calls.size()).boxed().toList());
        Collections.shuffle(out, new Random(seed));
        return out;
    }

    private void check(String what, List<String> got) {
        for (int i = 0; i < calls.size(); i++) {
            assertEquals(want.get(i), got.get(i), what + ": " + calls.get(i).id());
        }
    }

    @Test
    void anyOrderGivesTheSameResults() {
        List<Integer> backwards = new ArrayList<>(IntStream.range(0, calls.size()).boxed().toList());
        Collections.reverse(backwards);
        Session session = new Session();
        check("backwards", run(session, backwards));
        check("again, on a used session", run(session, shuffled(1)));
        check("shuffled", run(new Session(), shuffled(2)));
    }

    @Test
    void threadsGiveTheSameResults() throws Exception {
        Session shared = new Session();
        List<Session> sessions = List.of(shared, shared, shared, new Session());
        CyclicBarrier start = new CyclicBarrier(sessions.size());
        ExecutorService threads = Executors.newFixedThreadPool(sessions.size());
        try {
            List<Future<List<String>>> results = new ArrayList<>();
            for (int i = 0; i < sessions.size(); i++) {
                Session session = sessions.get(i);
                // Two of them go the same way, so that they ask for the same thing at the same time.
                List<Integer> order = shuffled(i / 2 + 3);
                results.add(threads.submit(() -> {
                    start.await();
                    return run(session, order);
                }));
            }
            for (int i = 0; i < results.size(); i++) {
                check("thread " + i, results.get(i).get());
            }
        } finally {
            threads.shutdown();
        }
    }
}

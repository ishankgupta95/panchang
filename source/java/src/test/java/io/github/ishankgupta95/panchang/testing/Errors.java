package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.DoubleStream;

/** How far results are from a published source, by what is compared. Rows can add to it in parallel. */
public final class Errors {
    private final Map<String, Queue<Double>> values = new ConcurrentHashMap<>();

    public void add(String name, double error) {
        values.computeIfAbsent(name, key -> new ConcurrentLinkedQueue<>()).add(error);
    }

    private DoubleStream of(String name) {
        Collection<Double> all = values.getOrDefault(name, new ConcurrentLinkedQueue<>());
        return List.copyOf(all).stream().mapToDouble(x -> x);
    }

    public int count(String name) {
        return (int) of(name).count();
    }

    public double mean(String name) {
        return of(name).sum() / count(name);
    }

    /** Fails on an error of {@code bound} or more, on NaN, and when there is nothing to compare. */
    public void check(String name, double bound) {
        assertTrue(count(name) > 0, name + ": no values");
        double worst = of(name).map(Math::abs).reduce(0, Math::max);
        assertTrue(worst < bound, name + ": " + worst + ", the bound is " + bound);
    }
}

package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Functions by the names a golden has for them. One that gives a vector stands for a name for each part. */
public final class Accessors {
    /** One function of a golden. */
    @FunctionalInterface
    public interface Function {
        double at(Ephemeris ephemeris, double x);
    }

    /** One that gives several values. */
    @FunctionalInterface
    public interface VectorFunction {
        double[] at(Ephemeris ephemeris, double x);
    }

    private record Accessor(List<String> names, VectorFunction f) {
    }

    private final List<Accessor> accessors = new ArrayList<>();

    public void add(String name, Function f) {
        accessors.add(new Accessor(List.of(name), (ephemeris, x) -> new double[] {f.at(ephemeris, x)}));
    }

    public void addVector(String name, List<String> parts, VectorFunction f) {
        accessors.add(new Accessor(parts.stream().map(part -> name + ":" + part).toList(), f));
    }

    /**
     * Every digest of the golden over {@code inputs} and every value of {@code cases} over {@code caseInputs}, to the
     * bit, and no name on one side only.
     */
    public void check(Golden golden, double[] inputs, Golden cases, double[] caseInputs) {
        assertEquals(golden.get("samples").num(), inputs.length);
        Golden digests = golden.get("digests");
        assertEquals(new TreeSet<>(digests.keys()),
            new TreeSet<>(accessors.stream().flatMap(a -> a.names.stream()).toList()));
        accessors.parallelStream().forEach(accessor -> {
            Ephemeris ephemeris = new Ephemeris();
            List<String> names = accessor.names;
            List<Digest> sums = Stream.generate(Digest::new).limit(names.size()).toList();
            for (double x : inputs) {
                double[] values = accessor.f.at(ephemeris, x);
                for (int i = 0; i < values.length; i++) {
                    sums.get(i).push(values[i]);
                }
            }
            for (int i = 0; i < names.size(); i++) {
                String name = names.get(i);
                double[] values = cases.get(name).nums();
                assertEquals(caseInputs.length, values.length);
                for (int k = 0; k < values.length; k++) {
                    assertEquals(values[k], accessor.f.at(ephemeris, caseInputs[k])[i], name + " case " + k);
                }
                assertEquals(digests.get(name).str(), sums.get(i).hex(), name);
            }
        });
    }

    /** {@code unit01} of {@code parity/goldens.src.ts}, scaled to whole milliseconds. */
    public static double[] instants(double seed, int samples, double low, double high) {
        Uniform draws = new Uniform(seed, 1);
        return IntStream.range(0, samples)
            .mapToDouble(i -> Math.floor(low + draws.draw() / 4294967296.0 * (high - low)))
            .toArray();
    }
}

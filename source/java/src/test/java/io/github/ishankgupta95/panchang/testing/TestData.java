package io.github.ishankgupta95.panchang.testing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Where the tests and the parity programs find the repository's files. */
public final class TestData {
    private TestData() {
    }

    /** The repository root: the tests read {@code testdata/}, so they need a checkout. */
    public static Path repoRoot() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.isDirectory(dir.resolve("testdata/goldens"))) {
            dir = dir.getParent();
        }
        if (dir == null) {
            throw new IllegalStateException("no testdata/goldens above the working directory");
        }
        return dir;
    }

    /** A file under {@code testdata/}, as text. */
    public static String read(String path) {
        try {
            return Files.readString(repoRoot().resolve("testdata").resolve(path));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

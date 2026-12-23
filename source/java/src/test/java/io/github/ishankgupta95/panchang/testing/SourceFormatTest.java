package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The formatting rules, in place of a formatter: one would tie the build to a range of JDKs. */
class SourceFormatTest {
    private static final int WIDTH = 120;

    static List<String> problems(String name, String text) {
        List<String> out = new ArrayList<>();
        if (!text.endsWith("\n") || text.endsWith("\n\n")) {
            out.add(name + ": must end in one line feed");
        }
        if (text.contains("\r")) {
            out.add(name + ": has a carriage return");
        }
        // The generator lays out its own files.
        boolean generated = text.contains("GENERATED FILE: do not edit.");
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String at = name + ":" + (i + 1) + ": ";
            if (line.contains("\t")) {
                out.add(at + "has a tab");
            }
            if (line.endsWith(" ")) {
                out.add(at + "ends in a space");
            }
            if (!generated && line.length() > WIDTH) {
                out.add(at + "is longer than " + WIDTH);
            }
            int indent = line.length() - line.stripLeading().length();
            if (indent % 4 != 0 && !line.stripLeading().startsWith("*")) {
                out.add(at + "is not indented by a multiple of 4");
            }
        }
        return out;
    }

    @Test
    void everySourceFileKeepsToThem() throws IOException {
        Path root = TestData.repoRoot().resolve("source/java");
        List<Path> files = new ArrayList<>();
        for (String folder : List.of("src", "examples")) {
            try (Stream<Path> walk = Files.walk(root.resolve(folder))) {
                files.addAll(walk.filter(p -> p.toString().endsWith(".java")).sorted().toList());
            }
        }
        assertTrue(files.size() > 7, "the walk found nothing");
        List<String> problems = new ArrayList<>();
        for (Path file : files) {
            problems.addAll(problems(root.relativize(file).toString(), Files.readString(file)));
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void eachRuleCanFail() {
        assertEquals(List.of(), problems("a", "x\n    y\n"));
        assertEquals(1, problems("a", "x").size());
        assertEquals(1, problems("a", "x\n\n").size());
        assertEquals(1, problems("a", "x\ty\n").size());
        assertEquals(1, problems("a", "x \n").size());
        assertEquals(1, problems("a", "  x\n").size());
        assertEquals(1, problems("a", "x".repeat(WIDTH + 1) + "\n").size());
        assertEquals(1, problems("a", "x\r\n").size());
    }
}

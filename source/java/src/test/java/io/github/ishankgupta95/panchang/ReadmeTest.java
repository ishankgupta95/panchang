package io.github.ishankgupta95.panchang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.testing.TestData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The program in the README is one of those {@code ci/java.sh} runs, and it prints what the README says. */
class ReadmeTest {
    private static List<String> blocks(String readme, String language) {
        return Pattern.compile("```" + language + "\\n(.*?)```", Pattern.DOTALL).matcher(readme).results()
            .map(block -> block.group(1)).toList();
    }

    @Test
    void theProgramIsAnExample() throws IOException {
        Path root = TestData.repoRoot();
        String readme = Files.readString(root.resolve("source/java/README.md"));
        assertEquals(List.of(Files.readString(root.resolve("source/java/examples/Day.java"))), blocks(readme, "java"));
        assertEquals(List.of(TestData.read("examples/day.txt")), blocks(readme, "text"));
    }

    @Test
    void theVersionIsThePoms() throws IOException {
        Path java = TestData.repoRoot().resolve("source/java");
        String version = Files.readString(java.resolve("pom.xml"))
            .replaceFirst("(?s).*?<version>(.*?)</version>.*", "$1");
        assertTrue(Files.readString(java.resolve("README.md")).contains("<version>" + version + "</version>"));
    }
}

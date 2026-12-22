package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TestDataTest {
    @Test
    void testDataIsFound() {
        assertTrue(TestData.read("goldens/astronomy/trig-golden.json").startsWith("{\n"));
    }
}

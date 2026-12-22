package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ZonesTest {
    @Test
    void aZoneIsLoadedOnceAndAFailureIsNotKept() {
        AtomicInteger loads = new AtomicInteger();
        Zones zones = new Zones(name -> {
            loads.incrementAndGet();
            return name.equals("none") ? null : ms -> 60;
        });
        for (String name : List.of("a", "a", "none", "none")) {
            assertEquals(name.equals("a"), zones.get(name) != null);
        }
        assertEquals(3, loads.get());
        for (int i = 0; i < 200; i++) {
            assertEquals(60, zones.get(Integer.toString(i)).applyAsInt(0));
        }
        assertEquals(64, zones.keptCount());
    }

    /** The JDK leaves these out. Before 1945 the first three are not a fixed offset. */
    @Test
    void linksTheJdkLeavesOutAreThere() {
        Zones zones = Zones.system();
        Map.of("EST", "America/Panama", "mst", "America/Phoenix", "HST", "Pacific/Honolulu", "ROC", "Asia/Taipei",
            "GMT+0", "UTC", "gmt-0", "UTC").forEach((link, target) -> {
                for (long ms : new long[] {-2_000_000_000_000L, -1_620_000_000_000L, -1_156_000_000_000L, 0}) {
                    assertEquals(zones.get(target).applyAsInt(ms), zones.get(link).applyAsInt(ms), link + " " + ms);
                }
            });
    }
}

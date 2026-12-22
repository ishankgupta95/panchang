package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.utils.Timezones.InstantAndOffset;
import io.github.ishankgupta95.panchang.internal.utils.Timezones.Window;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.LongSupplier;
import java.util.function.LongToIntFunction;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class TimezonesTest {
    private static final Golden GOLDEN = Golden.read("utils/timezone-golden.json");
    private static final long MINUTE = 60_000L;
    private static final long DAY = 86_400_000L;

    /** {@code AROUND} of {@code parity/timezones.src.ts}. */
    private static final long[] AROUND = {-90, -60, -30, -1, 0, 1, 29, 30, 31, 59, 60, 61, 90, 119, 120, 1440};

    /** {@code [first, [ms, offset], ...]} in minutes, by when each begins. */
    private static TreeMap<Long, Integer> offsets(Golden rule) {
        TreeMap<Long, Integer> out = new TreeMap<>();
        List<Golden> items = rule.items();
        out.put(Long.MIN_VALUE, (int) items.get(0).whole());
        for (Golden change : items.subList(1, items.size())) {
            out.put(change.items().get(0).whole(), (int) change.items().get(1).whole());
        }
        return out;
    }

    /** {@code lines} of {@code parity/timezones.src.ts}: every function in one zone and year. */
    private static Map<String, List<String>> lines(TreeMap<Long, Integer> offsets, int year) {
        Zones zones = new Zones(name -> ms -> offsets.floorEntry(ms).getValue());
        Timezone zone = Timezone.name("zone");
        List<String> edges = new ArrayList<>();
        List<String> wall = new ArrayList<>();
        int before = offsets.firstEntry().getValue();
        for (var change : offsets.tailMap(Long.MIN_VALUE, false).entrySet()) {
            long at = change.getKey();
            int after = change.getValue();
            edges.add(at + " " + Timezones.formatInZone(at - 1, before) + " " + Timezones.formatInZone(at, after));
            for (long minutes : AROUND) {
                long wallMs = at + (before + minutes) * MINUTE;
                for (Integer hint : Arrays.asList(null, before, after, 0)) {
                    InstantAndOffset got = Timezones.wallClockToUtc(wallMs, zone, hint, zones);
                    wall.add(wallMs + " " + (hint == null ? "none" : hint) + " " + got.ms() + " " + got.offset());
                }
            }
            before = after;
        }
        List<String> days = new ArrayList<>();
        for (long day = Timezones.utcDateMs(year, 0, 1); day < Timezones.utcDateMs(year + 1, 0, 1); day += DAY) {
            days.add(day + " " + Timezones.instantInCivilDay(day, zone, zones) + " "
                + Timezones.civilDayValue(day, zone, zones) + " "
                + Timezones.getLocalMidnightUtc(day, Timezones.resolveUtcOffset(zone, day, zones)));
        }
        Window window = Timezones.localYearWindow(year, zone, zones);
        List<String> steps = new ArrayList<>();
        for (int minutes : new int[] {0, 30, 150, 720, 1439}) {
            LongSupplier next = Timezones.civilDayStepper(window.startMs() + minutes * MINUTE, zone, zones);
            for (int i = 0; i < 366; i++) {
                steps.add(Long.toString(next.getAsLong()));
            }
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        out.put("edges", edges);
        out.put("wall", wall);
        out.put("days", days);
        out.put("steps", steps);
        out.put("window", List.of(window.startMs() + " " + window.endMs()));
        return out;
    }

    /** A group is in the golden line by line or as one digest. */
    private static void check(Golden c, int year, String what) {
        lines(offsets(c.get("rule")), year).forEach((group, got) -> {
            Golden want = c.get(group);
            if (want.value() instanceof List) {
                assertEquals(want.items().stream().map(Golden::str).toList(), got, what + ": " + group);
            } else {
                Digest digest = new Digest();
                got.forEach(digest::push);
                assertEquals(want.str(), digest.hex(), what + ": " + group);
            }
        });
    }

    @Test
    void everyZoneOf2025IsAsInTheTypeScript() {
        int zones = 0;
        for (Golden c : GOLDEN.get("rules").items()) {
            zones += c.get("zones").items().size();
            check(c, 2025, c.get("zones").items().get(0).str());
        }
        assertEquals(GOLDEN.get("zones").whole(), zones);
        List<Golden> unusual = GOLDEN.get("unusual").items();
        assertEquals(9, unusual.size());
        for (Golden c : unusual) {
            check(c, (int) c.get("year").whole(), c.get("zone").str());
        }
    }

    private static Object codeOf(Supplier<Integer> offset) {
        try {
            return (double) offset.get();
        } catch (PanchangException e) {
            return e.code().value();
        }
    }

    @Test
    void aFixedOffsetIsAsInTheTypeScript() {
        Zones zones = new Zones(name -> null);
        for (Golden c : GOLDEN.get("offsets").items()) {
            Timezone zone = Timezone.offset((int) c.items().get(0).whole());
            assertEquals(c.items().get(1).value(), codeOf(() -> Timezones.resolveUtcOffset(zone, 0, zones)));
        }
        for (Golden c : GOLDEN.get("fixed").items()) {
            int offset = (int) c.get("offset").whole();
            Timezone zone = Timezone.offset(offset);
            long at = 1_000_000_000_000L;
            InstantAndOffset wall = Timezones.wallClockToUtc(at, zone, null, zones);
            assertEquals(wholes(c.get("wall")), List.of(wall.ms(), (long) wall.offset()));
            Window year = Timezones.localYearWindow(2025, zone, zones);
            assertEquals(wholes(c.get("year")), List.of(year.startMs(), year.endMs()));
            LongSupplier next = Timezones.civilDayStepper(at, zone, zones);
            assertEquals(wholes(c.get("steps")), List.of(next.getAsLong(), next.getAsLong(), next.getAsLong()));
            List<Long> midnights = new ArrayList<>();
            for (long ms : new long[] {at, -1, Timezones.utcDateMs(50, 5, 1)}) {
                midnights.add(Timezones.getLocalMidnightUtc(ms, offset));
            }
            assertEquals(wholes(c.get("midnight")), midnights);
            assertEquals(c.get("display").whole(), Timezones.utcToLocalDisplay(at, offset));
            assertEquals(c.get("inDay").whole(), Timezones.instantInCivilDay(19 * DAY, zone, zones));
            assertEquals(c.get("value").whole(), Timezones.civilDayValue(19 * DAY, zone, zones));
        }
    }

    private static List<Long> wholes(Golden list) {
        return list.items().stream().map(Golden::whole).toList();
    }

    @Test
    void datesAndTextsAreAsInTheTypeScript() {
        for (Golden c : GOLDEN.get("formats").items()) {
            List<Golden> f = c.items();
            assertEquals(f.get(2).str(), Timezones.formatInZone(f.get(0).whole(), (int) f.get(1).whole()));
        }
        for (Golden c : GOLDEN.get("utcDates").items()) {
            List<Long> d = wholes(c);
            assertEquals(d.get(3), Timezones.utcDateMs(d.get(0).intValue(), d.get(1).intValue(), d.get(2).intValue()));
        }
        for (Golden c : GOLDEN.get("paddedYears").items()) {
            List<Long> y = wholes(c);
            assertEquals(new Window(y.get(2), y.get(3)),
                Timezones.paddedYearWindow(y.get(0).intValue(), y.get(1).intValue()));
        }
        for (Golden c : GOLDEN.get("clamped").items()) {
            assertEquals(wholes(c).get(1), Timezones.clampToSupported(wholes(c).get(0)));
        }
        PanchangException invalid =
            assertThrows(PanchangException.class, () -> Timezones.formatInZone(8_640_000_000_000_001L, 0));
        assertEquals(PanchangErrorCode.INVALID_DATE, invalid.code());
    }

    /** No year overflows, and one past what a {@code Date} holds is refused by {@code validateDate}. */
    @Test
    void aYearOutOfReachGivesAnInvalidDate() {
        for (int year : new int[] {Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            Window window = Timezones.paddedYearWindow(year, year);
            for (long ms : new long[] {window.startMs(), window.endMs()}) {
                PanchangException refused =
                    assertThrows(PanchangException.class, () -> Validation.validateDate(ms, Validation.Years.ANY));
                assertEquals(PanchangErrorCode.INVALID_DATE, refused.code());
            }
        }
    }

    /** On the JDK's own data. {@code ci/timezones.sh} does this for every zone; here it is what is settled. */
    @Test
    void namesAndSettledHistoryAreAsInTheTypeScript() {
        Zones zones = Zones.system();
        long at = Timezones.utcDateMs(2025, 6, 15);
        for (Golden c : GOLDEN.get("names").items()) {
            Timezone zone = Timezone.name(c.items().get(0).str());
            assertEquals(c.items().get(1).value(), codeOf(() -> Timezones.resolveUtcOffset(zone, at, zones)),
                zone.toString());
        }
        for (Golden c : GOLDEN.get("unusual").items()) {
            String name = c.get("zone").str();
            TreeMap<Long, Integer> given = offsets(c.get("rule"));
            LongToIntFunction system = zones.get(name);
            assertNotNull(system, name);
            for (long change : given.tailMap(Long.MIN_VALUE, false).keySet()) {
                for (long ms : new long[] {change - 1, change}) {
                    assertEquals(given.floorEntry(ms).getValue(), system.applyAsInt(ms), name + " at " + ms);
                }
            }
        }
    }
}

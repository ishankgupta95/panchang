package io.github.ishankgupta95.panchang.internal.utils;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.zone.ZoneRules;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What {@code Intl.DateTimeFormat} is to the TypeScript: the UTC offset of a named time zone, as a function from an
 * instant in milliseconds to minutes east of UTC. A session keeps the zones it has looked up: up to 64, and only what
 * was found.
 */
public final class Zones {
    private static final int MAX_KEPT = 64;

    /**
     * What ECMA-402 allows as an offset for a name, {@code +05}, {@code +0530} or {@code +05:30}, and with the minus
     * sign of typography too, as V8 does. A {@code ZoneId} would take more, and nothing past 18 hours.
     */
    private static final Pattern OFFSET = Pattern.compile("([+\\-\u2212])([01][0-9]|2[0-3])(?::?([0-5][0-9]))?");

    /** Links of the IANA data that a {@code ZoneId} does not have, or has only from some version on. */
    private static final Map<String, String> MISSING = Map.of(
        "EST", "America/Panama", "MST", "America/Phoenix", "HST", "Pacific/Honolulu", "ROC", "Asia/Taipei",
        "GMT+0", "Etc/GMT", "GMT-0", "Etc/GMT");

    private final Function<String, LongToIntFunction> load;
    private final Map<String, LongToIntFunction> kept = new ConcurrentHashMap<>();

    /** Zones from somewhere else. {@code load} gives null for a name that is no zone. */
    public Zones(Function<String, LongToIntFunction> load) {
        this.load = load;
    }

    /** Zones from the JDK's data. */
    public static Zones system() {
        Map<String, String> ids = new HashMap<>();
        MISSING.forEach((name, id) -> ids.put(name.toLowerCase(Locale.ROOT), id));
        for (String id : ZoneId.getAvailableZoneIds()) {
            // Java's own names, which are not in the IANA data.
            if (!id.startsWith("SystemV/")) {
                ids.put(id.toLowerCase(Locale.ROOT), id);
            }
        }
        return new Zones(name -> {
            // Lower case turns some letters outside ASCII into plain ones, such as the Kelvin sign.
            String id = name.chars().allMatch(c -> c < 128) ? ids.get(name.toLowerCase(Locale.ROOT)) : null;
            return id == null ? null : offsetsOf(id);
        });
    }

    /** The seconds some offsets had long ago are cut off, as {@code Intl}'s text is read. */
    private static LongToIntFunction offsetsOf(String id) {
        try {
            ZoneRules rules = ZoneId.of(id).getRules();
            return ms -> rules.getOffset(Instant.ofEpochMilli(ms)).getTotalSeconds() / 60;
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static LongToIntFunction offsetName(String name) {
        Matcher m = OFFSET.matcher(name);
        if (!m.matches()) {
            return null;
        }
        int minutes = Integer.parseInt(m.group(2)) * 60 + (m.group(3) == null ? 0 : Integer.parseInt(m.group(3)));
        int offset = m.group(1).equals("+") ? minutes : -minutes;
        return ms -> offset;
    }

    /** Null for a name that is no zone. */
    public LongToIntFunction get(String name) {
        LongToIntFunction zone = kept.get(name);
        if (zone == null) {
            zone = offsetName(name);
            if (zone == null) {
                zone = load.apply(name);
            }
            // Two threads can pass 64 by a few: it is a bound on memory, not a count.
            if (zone != null && kept.size() < MAX_KEPT) {
                kept.put(name, zone);
            }
        }
        return zone;
    }

    int keptCount() {
        return kept.size();
    }
}

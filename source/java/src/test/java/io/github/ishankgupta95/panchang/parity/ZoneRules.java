package io.github.ishankgupta95.panchang.parity;

import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.zone.ZoneRulesProvider;
import java.util.StringJoiner;

/**
 * What this JDK's zone data says, for {@code parity/timezones-gate.src.ts}: writes the version of the data, then reads
 * names from stdin and for each writes its rule between two instants, as {@code ruleOf} of
 * {@code parity/timezones.src.ts} finds it.
 */
public final class ZoneRules {
    private static final long DAY = 86_400_000L;

    private ZoneRules() {
    }

    private static String ruleOf(String name, long fromMs, long toMs, Zones zones) {
        Timezone zone = Timezone.name(name);
        StringJoiner out = new StringJoiner(",", "[", "]");
        int current;
        try {
            current = Timezones.resolveUtcOffset(zone, fromMs, zones);
        } catch (PanchangException e) {
            return "null";
        }
        out.add(Integer.toString(current));
        for (long day = fromMs + DAY; day <= toMs; day += DAY) {
            int next = Timezones.resolveUtcOffset(zone, day, zones);
            if (next == current) {
                continue;
            }
            long lo = day - DAY;
            long hi = day;
            while (hi - lo > 1) {
                long mid = Math.floorDiv(lo + hi, 2L);
                if (Timezones.resolveUtcOffset(zone, mid, zones) == current) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            out.add("[" + hi + "," + next + "]");
            current = next;
        }
        return out.toString();
    }

    public static void main(String[] args) throws IOException {
        System.out.println(ZoneRulesProvider.getVersions("UTC").lastKey());
        Zones zones = Zones.system();
        BufferedReader names = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String name = names.readLine(); name != null; name = names.readLine()) {
            StringJoiner rules = new StringJoiner(",", "[", "]");
            for (int i = 0; i < args.length; i += 2) {
                rules.add(ruleOf(name, Long.parseLong(args[i]), Long.parseLong(args[i + 1]), zones));
            }
            System.out.println(rules);
        }
    }
}

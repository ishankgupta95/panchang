package io.github.ishankgupta95.panchang.replay;

import io.github.ishankgupta95.panchang.Panchang;
import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntFunction;

/** Times the public API: the cases of {@code parity/bench-api.src.ts}. Run it through {@code parity/bench-api.sh}. */
public final class ApiBench {
    private static final int WARM_UPS = 5;
    private static final GeoLocation PLACE = new GeoLocation(18.5204, 73.8567);
    private static final Timezone ZONE = Timezone.offset(330);

    /** The compiler could drop a result that nobody looks at. */
    private static Object sink;

    private ApiBench() {
    }

    public static void main(String[] args) {
        // Each with a session of its own, so that the last one finds nothing kept.
        for (int i = 0; i < WARM_UPS; i++) {
            all(false);
        }
        all(true);
    }

    private static void run(String name, int times, double each, boolean print, IntFunction<Object> body) {
        double[] took = new double[times];
        for (int i = 0; i < times; i++) {
            long start = System.nanoTime();
            sink = body.apply(i);
            took[i] = (System.nanoTime() - start) / 1e3 / each;
        }
        Arrays.sort(took);
        if (print) {
            System.out.printf(Locale.ROOT, "%s %.1f%n", name, took[times / 2]);
        }
    }

    private static Instant date(int year) {
        return Instant.parse(year + "-01-01T00:00:00Z");
    }

    private static void all(boolean print) {
        Session session = new Session();
        YearlyListingOptions listing = YearlyListingOptions.of(ZONE);
        run("festivals_year", 30, 1, print, i -> session.festivalsForYear(1950 + i, PLACE, listing));
        run("eclipses_year", 30, 1, print, i -> session.eclipsesForYear(1900 + i, PLACE, ZONE));
        run("phases_year", 20, 1, print, i -> session.moonPhasesForYear(1930 + i, ZONE));

        MuhurtaRule vivah = Panchang.stockMuhurtaRule("vivah");
        MuhurtaScoreOptions scoring = MuhurtaScoreOptions.of(ZONE);
        run("muhurta_60", 20, 1, print, i -> {
            Instant start = date(1980 + i);
            return session.auspiciousDatesInRange(vivah, start, start.plus(Duration.ofDays(59)), PLACE, scoring);
        });

        // Another session: the years that the first one keeps would slow down the lookups.
        Session days = new Session();
        PanchangOptions options = PanchangOptions.of(ZONE);
        IntFunction<Object> month = i -> {
            for (int k = 0; k < 30; k++) {
                sink = days.dailyPanchang(date(2010).plus(Duration.ofDays(i * 30L + k)), PLACE, options);
            }
            return sink;
        };
        run("new_day", 40, 30, print, month);
        run("known_day", 40, 30, print, i -> month.apply(39 - i));

        IntFunction<Instant> birth = i -> date(2021).plusMillis((long) (i * 1.37 * 86_400_000));
        BirthChartOptions chart = BirthChartOptions.defaults();
        run("rashi", 400, 1, print, i -> days.rashiChart(birth.apply(i), PLACE, chart));
        run("shadbala", 400, 1, print, i -> days.shadbala(birth.apply(400 + i), PLACE, chart));
    }
}

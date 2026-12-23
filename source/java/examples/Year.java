import io.github.ishankgupta95.panchang.Panchang;
import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.types.Calendar.YearlyListingOptions;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaDay;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaRule;
import io.github.ishankgupta95.panchang.types.Muhurta.MuhurtaScoreOptions;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicBoolean;

/** The festivals, the eclipses and the days for a wedding in one year, and how to stop such a search. */
public class Year {
    public static void main(String[] args) {
        Session session = new Session();
        GeoLocation pune = new GeoLocation(18.52, 73.86);
        Timezone zone = Timezone.name("Asia/Kolkata");

        YearlyListingOptions listing = YearlyListingOptions.of(zone);
        System.out.println(session.festivalsForYear(2026, pune, listing).size() + " days with a festival");

        session.eclipsesForYear(2026, pune, zone).forEach(eclipse -> System.out.println(
            eclipse.peak() + " " + eclipse.subtype().value() + " " + eclipse.kind().value()));

        MuhurtaRule wedding = Panchang.stockMuhurtaRule("vivah");
        Instant from = Instant.parse("2026-02-01T00:00:00Z");
        Instant to = Instant.parse("2026-03-01T00:00:00Z");
        MuhurtaDay best = session
            .auspiciousDatesInRange(wedding, from, to, pune, MuhurtaScoreOptions.of(zone)).stream()
            .max(Comparator.comparingInt(MuhurtaDay::score)).orElseThrow();
        System.out.println(best.date().toString().substring(0, 10) + " scores " + best.score());

        // Another thread, or a timer, sets this.
        AtomicBoolean stop = new AtomicBoolean(true);
        Session stoppable = session.stoppingWhen(stop::get);
        try {
            stoppable.festivalsForYear(2026, pune, listing);
        } catch (PanchangException e) {
            System.out.println(e.code().value());
        }
    }
}

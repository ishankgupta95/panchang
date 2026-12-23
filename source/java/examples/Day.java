import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.types.Elements.DailyTithiInfo;
import io.github.ishankgupta95.panchang.types.Elements.FestivalInfo;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;

/** The panchang of one day. */
public class Day {
    public static void main(String[] args) {
        Session session = new Session();
        GeoLocation pune = new GeoLocation(18.52, 73.86);
        Instant date = Instant.parse("2025-07-04T00:00:00Z");

        PanchangOptions options = PanchangOptions.of(Timezone.name("Asia/Kolkata"));
        DailyPanchangResult day = session.dailyPanchang(date, pune, options);
        if (day == null) {
            System.out.println("no sunrise there on that day");
            return;
        }

        System.out.println("sunrise " + day.sun().riseLocal());
        for (DailyTithiInfo tithi : day.angas().tithis()) {
            System.out.println(tithi.name() + " until " + tithi.endTimeLocal());
        }
        System.out.println(day.calendar().chandramasa().name() + " month");
        for (FestivalInfo festival : day.festivals()) {
            System.out.println(festival.key() + ": " + festival.name());
        }
    }
}

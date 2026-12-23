import io.github.ishankgupta95.panchang.Panchang;
import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.AshtakootResult;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Jyotish.ComputeYogasOptions;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaName;
import io.github.ishankgupta95.panchang.types.Jyotish.NatalMoon;
import io.github.ishankgupta95.panchang.types.Jyotish.VimshottariDashaResult;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import java.time.Instant;
import java.util.Locale;

/** A birth chart, its yogas and its dasha, and a match of two charts. */
public class Chart {
    public static void main(String[] args) {
        Session session = new Session();
        GeoLocation pune = new GeoLocation(18.52, 73.86);
        Instant birth = Instant.parse("1990-05-15T10:00:00+05:30");

        BirthChart chart = session.rashiChart(birth, pune, BirthChartOptions.defaults());
        System.out.printf(
            Locale.ROOT, "lagna %s %.2f%n", chart.lagna().rashi().name(), chart.lagna().degreeInRashi());
        chart.planets().forEach(placed -> System.out.println(
            placed.planet().value() + " in " + placed.rashi().name() + ", house " + placed.house()));
        Panchang.yogas(chart, ComputeYogasOptions.defaults())
            .forEach(yoga -> System.out.println(yoga.name().value()));

        // The library never asks what time it is: Instant.now() would do so here.
        Instant asOf = Instant.parse("2026-01-01T00:00:00Z");
        double moon = chart.byPlanet().get(GrahaName.MOON).longitude();
        VimshottariDashaResult dasha = Panchang.vimshottariDasha(birth, moon, asOf);
        System.out.println(dasha.currentMahaDashaLord().value() + " mahadasha");

        NatalMoon boy = new NatalMoon(0, 1);
        NatalMoon girl = new NatalMoon(4, 10);
        AshtakootResult matched = Panchang.ashtakoot(boy, girl, AshtakootOptions.defaults());
        System.out.println(Panchang.toJson(matched.totalScore()) + " of 36");
    }
}

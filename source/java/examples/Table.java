import io.github.ishankgupta95.panchang.Session;
import io.github.ishankgupta95.panchang.Tables;
import io.github.ishankgupta95.panchang.types.Calendar.BuildFestivalsTableOptions;
import io.github.ishankgupta95.panchang.types.Calendar.TableYearRange;
import io.github.ishankgupta95.panchang.types.FestivalTables.AnyFestivalsFile;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.FestivalRegion;
import io.github.ishankgupta95.panchang.types.Options.Language;

/** A festivals table: made once, kept as a file, and read without any calculation. */
public class Table {
    public static void main(String[] args) {
        GeoLocation pune = new GeoLocation(18.52, 73.86);
        BuildFestivalsTableOptions options = BuildFestivalsTableOptions.of(pune, 330, 2026, 2026)
            .withRegion(FestivalRegion.MAHARASHTRA)
            .withReferenceLocation("Pune");
        String file = new Session().buildFestivalsTable(options).toJson();

        // Here on, the file could as well have come from a disk or from the npm package.
        AnyFestivalsFile table = AnyFestivalsFile.fromJson(file);
        TableYearRange range = Tables.readFestivalsYearRange(table);
        System.out.println(range.start() + " to " + range.end());
        Tables.readFestivalsForDate(table, "2026-03-19", Language.HI)
            .forEach(festival -> System.out.println(festival.key() + ": " + festival.name()));
    }
}

# panchang, Java library

A Hindu calendar (panchang) and Jyotish engine with its own ephemeris: tithi, nakshatra, yoga, karana,
sunrise and moonrise, festivals, muhurta, birth charts, dashas and compatibility. No ephemeris files, no
network and no dependencies.

This is the Java port of [`panchang-ts`](../ts). The TypeScript is canonical, and this library gives the same
results, byte for byte as JSON. That is checked on every change.

**Not published yet.** Until it is, install it from a checkout with `mvn install`:

```xml
<dependency>
  <groupId>io.github.ishankgupta95</groupId>
  <artifactId>panchang</artifactId>
  <version>5.5.0</version>
</dependency>
```

Java 17 or newer. As a module it is `io.github.ishankgupta95.panchang`.

## Quick start

```java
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
```

This prints

```text
sunrise 2025-07-04T06:02:39.922+05:30
Shukla Navami until 2025-07-04T16:32:18.633+05:30
Shukla Dashami until 2025-07-05T06:02:59.370+05:30
Ashadha month
```

There are more programs in [`examples/`](examples): a birth chart with its dasha, a year of festivals and
eclipses, and a table kept as a file. After `mvn compile`, run one with

```bash
java -p target/classes --add-modules io.github.ishankgupta95.panchang examples/Chart.java
```

## How it is laid out

- **`Session`** has everything that looks at the sky or at a time zone. It keeps what it has worked out, so use
  one for many questions. Threads can share it: there is no lock to put around it, and no result depends on
  what was asked before.
- **`Panchang`** has the static methods that need no session: what follows from a chart, a dasha, an index or a
  sunrise that you already have, such as `yogas` or `rahuKalam`. The constants are there too.
- **`Tables`** reads the table files that a session builds, or that the npm package ships. No session either.
- **The package `types`** has every record and enum that these take and return, those that belong together in one
  holder, such as `Jyotish.BirthChart`.

The names are those of the TypeScript without `get` and `compute`: `getDailyPanchang` is
`session.dailyPanchang` and `computeYogas` is `Panchang.yogas`.

## Worth knowing

**An instant is a `java.time.Instant`.** The panchang of a day is for the civil day the instant falls on in the
time zone of the options: midnight UTC on 4 July is still 3 July in New York.

**The library never asks what time it is.** Where a dasha needs to know which period is running, you give the
instant.

**Options are records.** Start from `of` or `defaults` and change them with the methods that begin with `with`.

**`null` is not an error.** A polar day has no sunrise, a day may have no moonrise, a table may not have a date.
What cannot be answered at all throws a `PanchangException`, which has a `code()`. Go by the code, never by the
text.

**A long call can be stopped.** `session.stoppingWhen` takes a function that says when. It is asked between days,
and the call then ends with `CANCELLED`.

**A result as JSON** comes from `Panchang.toJson`, with the keys and the numbers that the TypeScript gives.

**On Android** it runs from API 26 on, also when R8 shrinks it, with the same results and the same JSON. It needs no
keep rules.

## Working on it

`bash ci/java.sh` runs what CI runs. Read [`docs/porting.md`](../../docs/porting.md) before changing any arithmetic.

After a change to a record in `types/`, run `java generate/java/RecordWriters.java` at the root of the repository. It
rewrites the code that puts the records into JSON.

## Licence

MIT. See [LICENSE](LICENSE).

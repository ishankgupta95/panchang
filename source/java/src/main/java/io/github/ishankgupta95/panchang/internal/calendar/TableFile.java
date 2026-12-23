package io.github.ishankgupta95.panchang.internal.calendar;

import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.json.JsonReader;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * What the table files, their builders and their readers share. The TypeScript has a copy of each in every file, so
 * that a program with one reader loads nothing else.
 */
public final class TableFile {
    private TableFile() {
    }

    /** The text of a file: JSON with an indent of two spaces, and a new line at the end. */
    public static String toFile(Object file) {
        return JsonValues.indented(file) + "\n";
    }

    public static List<Language> readLanguages(JsonReader meta) {
        return meta.field("languages").list(at -> at.member(Language.class));
    }

    /** A text in each language of a table, in the order of the file. */
    public static Map<Language, String> readLocalized(JsonReader at) {
        Map<Language, String> texts = new LinkedHashMap<>();
        at.entries((key, text) -> {
            for (Language language : Language.values()) {
                if (language.value().equals(key)) {
                    texts.put(language, text.text());
                    return;
                }
            }
            throw text.fail("under a language, en or hi");
        });
        return texts;
    }

    /** The {@code description} of an entry, which not every one has. */
    public static Map<Language, String> readDescription(JsonReader at) {
        JsonReader description = at.optional("description");
        return description == null ? null : readLocalized(description);
    }

    /** The {@code format} of a table that can be of the first one, which does not say so. */
    public static Integer readFormat(JsonReader meta) {
        JsonReader format = meta.optional("format");
        if (format == null) {
            return null;
        }
        if (format.whole() != 2) {
            throw format.fail("2, the only format with a number");
        }
        return 2;
    }

    /** A year as a key of a file, {@code 2025}, and in no other spelling; else null. */
    private static Integer yearKey(String text) {
        try {
            int year = Integer.parseInt(text);
            return year >= 0 && Integer.toString(year).equals(text) ? year : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** A table's days by year. JavaScript, too, gives keys that are whole numbers from the smallest up. */
    public static <T> Map<Integer, List<T>> readYears(JsonReader file, Function<JsonReader, T> read) {
        Map<Integer, List<T>> years = new TreeMap<>();
        file.field("years").entries((key, days) -> {
            Integer year = yearKey(key);
            if (year == null) {
                throw days.fail("under a year, such as 2025");
            }
            years.put(year, days.list(read));
        });
        return years;
    }

    /** The text in a language, else in the first there is, else nothing. */
    public static String pick(Map<Language, String> texts, Language language) {
        String text = texts.get(language);
        return text != null ? text : texts.values().stream().findFirst().orElse("");
    }

    /** The {@code YYYY-MM-DD} of an instant on a clock so many minutes ahead of UTC. */
    public static String toDateKey(long ms, int offsetMinutes) {
        JsDate.Fields shifted = JsDate.fields(ms + offsetMinutes * 60_000L);
        StringBuilder key = new StringBuilder(10).append(shifted.fullYear());
        for (int part : new int[] {shifted.month() + 1, shifted.date()}) {
            key.append(part < 10 ? "-0" : "-").append(part);
        }
        return key.toString();
    }

    /** The same for a caller's instant, which can be one that JavaScript's {@code Date} cannot hold: no date then. */
    public static String toDateKey(Instant date, int offsetMinutes) {
        return Math.abs(date.getEpochSecond()) > 8_640_000_000_000L
            ? "" : toDateKey(date.toEpochMilli(), offsetMinutes);
    }

    /** The day of a table with this date, or null. */
    public static <T> T dayOn(Map<Integer, List<T>> years, String date, Function<T, String> dateOf) {
        Integer year = date.length() < 4 ? null : yearKey(date.substring(0, 4));
        List<T> days = year == null ? null : years.get(year);
        if (days == null) {
            return null;
        }
        return days.stream().filter(day -> dateOf.apply(day).equals(date)).findFirst().orElse(null);
    }

    /** What a builder has collected by year and date, as the days of the file. The dates sort as text. */
    static <T, D> Map<Integer, List<D>> days(
        Map<Integer, TreeMap<String, List<T>>> byYear, BiFunction<String, List<T>, D> day) {
        Map<Integer, List<D>> years = new TreeMap<>();
        byYear.forEach((year, byDate) -> {
            List<D> days = new ArrayList<>(byDate.size());
            byDate.forEach((date, items) -> days.add(day.apply(date, items)));
            years.put(year, days);
        });
        return years;
    }

    /** The checks every builder begins with. */
    public static void validateYears(int startYear, int endYear) {
        if (startYear > endYear) {
            throw new PanchangException(
                "startYear (" + startYear + ") must be ≤ endYear (" + endYear + ")", PanchangErrorCode.INVALID_INPUT);
        }
    }

    static void validateLanguages(List<Language> languages) {
        if (languages.isEmpty()) {
            throw new PanchangException(
                "languages must contain at least one locale", PanchangErrorCode.INVALID_INPUT);
        }
    }
}

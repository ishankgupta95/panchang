package io.github.ishankgupta95.panchang;

import io.github.ishankgupta95.panchang.internal.astronomy.Eclipse;
import io.github.ishankgupta95.panchang.types.Elements.SyzygyLongitudes;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import java.time.Instant;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.LongToDoubleFunction;
import java.util.function.ToDoubleFunction;

/** Between the public functions, which have {@link Instant}, and the calculations, which count milliseconds. */
final class Edge {
    private Edge() {
    }

    /** An instant further out than a {@code long} of milliseconds is no date of JavaScript's either. */
    static long ms(Instant date, String name) {
        Objects.requireNonNull(date, name);
        try {
            return date.toEpochMilli();
        } catch (ArithmeticException e) {
            throw new PanchangException("Invalid date: " + date, PanchangErrorCode.INVALID_DATE);
        }
    }

    static Instant instant(OptionalLong found) {
        return found.isPresent() ? Instant.ofEpochMilli(found.getAsLong()) : null;
    }

    static LongToDoubleFunction ofMs(ToDoubleFunction<Instant> longitude, String name) {
        Objects.requireNonNull(longitude, name);
        return ms -> longitude.applyAsDouble(Instant.ofEpochMilli(ms));
    }

    static Eclipse.SyzygyLongitudes ofMs(SyzygyLongitudes longitudes) {
        return new Eclipse.SyzygyLongitudes(
            ofMs(longitudes.tropicalMoon(), "tropicalMoon"), ofMs(longitudes.tropicalSun(), "tropicalSun"));
    }
}

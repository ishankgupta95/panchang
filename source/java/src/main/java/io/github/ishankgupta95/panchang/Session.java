package io.github.ishankgupta95.panchang;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.core.Panchang;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Options.InstantPanchangOptions;
import io.github.ishankgupta95.panchang.types.Options.PanchangOptions;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Results.DailyPanchangResult;
import io.github.ishankgupta95.panchang.types.Results.InstantPanchangResult;
import java.time.Instant;

/**
 * Where the calculations are made. It keeps what several of them need, such as the Moon's path over a month, so days
 * near each other are faster on one session than on one each. What it keeps never changes a result, and it stops
 * growing at a few megabytes.
 *
 * <p>Threads can share one: it needs no lock around it.
 */
public final class Session {
    private final Ephemeris ephemeris = new Ephemeris();
    private final Zones zones = Zones.system();

    /** With the time zones of the JDK. */
    public Session() {
    }

    /** An instant further out than a {@code long} of milliseconds is no date of JavaScript's either. */
    private static long toMs(Instant date) {
        try {
            return date.toEpochMilli();
        } catch (ArithmeticException e) {
            throw new PanchangException("Invalid date: " + date, PanchangErrorCode.INVALID_DATE);
        }
    }

    /**
     * The full Hindu Panchang for one local sunrise → next sunrise day.
     *
     * @param date Any instant in the local calendar day wanted; the time is ignored
     * @return Null when the Hindu day cannot be formed: the local calendar day holds no sunrise (polar night or polar
     *     day, including the day each ends, or a fixed offset far from the location's solar time), or no sunset and
     *     next sunrise follow within two days (the last day before polar night or polar day)
     */
    public DailyPanchangResult dailyPanchang(Instant date, GeoLocation location, PanchangOptions options) {
        return Panchang.getDailyPanchang(ephemeris, zones, toMs(date), location, options);
    }

    /**
     * The Panchang elements active at a single instant, not over a sunrise-to-sunrise day.
     *
     * @return Null when the last sunrise at or before the instant, which gives the vara, cannot be settled: none falls
     *     in the 26 h before it, or the last one is not followed by another within two days (polar night or polar day)
     */
    public InstantPanchangResult instantPanchang(
        Instant date, GeoLocation location, InstantPanchangOptions options) {
        return Panchang.getInstantPanchang(ephemeris, toMs(date), location, options);
    }
}

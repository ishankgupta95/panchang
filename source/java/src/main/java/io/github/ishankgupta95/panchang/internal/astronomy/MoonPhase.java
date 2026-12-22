package io.github.ishankgupta95.panchang.internal.astronomy;

import io.github.ishankgupta95.panchang.internal.astronomy.Lunation.MoonQuarter;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Timezones.Window;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.internal.utils.Zones;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseEvent;
import io.github.ishankgupta95.panchang.types.Elements.MoonPhaseName;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.Timezone;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class MoonPhase {
    private static final long DAY_MS = 86_400_000;

    private static final List<MoonPhaseName> QUARTER_TO_PHASE = List.of(
        MoonPhaseName.NEW, MoonPhaseName.FIRST_QUARTER, MoonPhaseName.FULL, MoonPhaseName.LAST_QUARTER);

    private MoonPhase() {
    }

    /** Every lunar-phase event whose instant falls within {@code [startMs, endMs]} inclusive, ascending. */
    public static List<MoonPhaseEvent> computeMoonPhasesInRange(Ephemeris ephemeris, long startMs, long endMs) {
        Validation.validateDate(startMs, Years.SUPPORTED);
        Validation.validateDate(endMs, Years.SUPPORTED);
        if (startMs > endMs) {
            throw new PanchangException(
                "start (" + JsNum.isoString(startMs) + ") must be ≤ end (" + JsNum.isoString(endMs) + ")",
                PanchangErrorCode.INVALID_INPUT);
        }

        List<MoonPhaseEvent> out = new ArrayList<>();

        MoonQuarter quarter = Lunation.searchMoonQuarter(ephemeris, startMs - 31 * DAY_MS);
        long maxSteps = (long) Math.ceil((endMs - startMs) / (double) DAY_MS / 6) + 60;
        for (long step = 0; step < maxSteps; step++) {
            long ms = quarter.time();
            if (ms > endMs) {
                break;
            }
            if (ms >= startMs) {
                out.add(new MoonPhaseEvent(QUARTER_TO_PHASE.get(quarter.quarter()), Instant.ofEpochMilli(ms)));
            }
            quarter = Lunation.nextMoonQuarter(ephemeris, quarter);
        }
        return out;
    }

    /**
     * Every principal phase whose instant falls in local calendar year {@code year}, each boundary at its own offset.
     */
    public static List<MoonPhaseEvent> computeMoonPhasesForYear(
        Ephemeris ephemeris, int year, Timezone timezone, Zones zones) {
        Window window = Timezones.localYearWindow(year, timezone, zones);
        Validation.validateLocalYearWindow(year, window.startMs(), window.endMs());
        return computeMoonPhasesInRange(ephemeris,
            Timezones.clampToSupported(window.startMs()), Timezones.clampToSupported(window.endMs()));
    }
}

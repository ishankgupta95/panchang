package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.BirthChart;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.HouseSystem;

public final class Prashna {
    private Prashna() {
    }

    /**
     * Prashna (horary) chart for the moment a question is asked, with KP defaults ({@code PLACIDUS_KP} houses,
     * {@code KRISHNAMURTI} ayanamsa) that {@code options} can override.
     */
    public static BirthChart computePrashnaChart(
        Ephemeris ephemeris, long questionMoment, GeoLocation location, BirthChartOptions options) {
        BirthChartOptions prashnaOptions = options
            .withHouseSystem(options.houseSystem() == null ? HouseSystem.PLACIDUS_KP : options.houseSystem())
            .withAyanamsa(options.ayanamsa() == null ? AyanamsaType.KRISHNAMURTI : options.ayanamsa());
        return Charts.computeRashiChart(ephemeris, questionMoment, location, prashnaOptions);
    }
}

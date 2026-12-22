package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.astronomy.NewMoon;
import io.github.ishankgupta95.panchang.internal.astronomy.Sun;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.utils.Timezones;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.Elements.SamvatInfo;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import java.util.List;

public final class Samvat {
    private static final long DAY_MS = 86_400_000;

    private static final List<String> SAMVATSARA_NAMES = List.of(
        "Prabhava", "Vibhava", "Shukla", "Pramoda", "Prajapati", "Angirasa",
        "Shrimukha", "Bhava", "Yuva", "Dhata", "Ishvara", "Bahudhanya",
        "Pramathi", "Vikrama", "Vrisha", "Chitrabhanu", "Svabhanu", "Tarana",
        "Parthiva", "Vyaya", "Sarvajit", "Sarvadhari", "Virodhi", "Vikriti",
        "Khara", "Nandana", "Vijaya", "Jaya", "Manmatha", "Durmukhi",
        "Hevilambi", "Vilambi", "Vikari", "Sharvari", "Plava", "Shubhakrit",
        "Shobhakrit", "Krodhi", "Vishvavasu", "Parabhava", "Plavanga", "Kilaka",
        "Saumya", "Sadharana", "Virodhakrit", "Paridhavi", "Pramadi", "Ananda",
        "Rakshasa", "Nala", "Pingala", "Kalayukta", "Siddharthi", "Raudra",
        "Durmati", "Dundubhi", "Rudhirodgari", "Raktakshi", "Krodhana", "Akshaya");

    private Samvat() {
    }

    /** The Chaitra new moon opening the lunar year: the last one before Mesha Sankranti. */
    public static long chaitraNewMoon(Ephemeris ephemeris, int gregYear) {
        return ephemeris.chaitraNewMoon(gregYear, () -> {
            long reference = Timezones.utcDateMs(gregYear, 0, 20);
            for (int i = 0; i < 6; i++) {
                long next = NewMoon.boundingNewMoons(ephemeris, reference).next();
                double sun = Sun.getSiderealSunLongitude(ephemeris, next, AyanamsaType.LAHIRI);
                if (sun >= 330 && sun < 360) {
                    return next;
                }
                reference = next + DAY_MS;
            }
            return Timezones.utcDateMs(gregYear, 2, 22); // fallback; should not be hit
        });
    }

    /**
     * Both eras turn over at Chaitra Shukla Pratipada; the +9 / +11 name offsets encode the 13-position gap between the
     * northern and southern samvatsara lists.
     */
    public static SamvatInfo computeSamvat(Ephemeris ephemeris, long ms) {
        Validation.validateDate(ms, Years.ANY);
        int gregYear = JsDate.utcFullYear(ms);
        boolean pastNewYear = ms >= chaitraNewMoon(ephemeris, gregYear);

        int vikramSamvat = gregYear + (pastNewYear ? 57 : 56);
        int shakaSamvat = gregYear + (pastNewYear ? -78 : -79);

        return new SamvatInfo(vikramSamvat, shakaSamvat,
            SAMVATSARA_NAMES.get(Math.floorMod(vikramSamvat + 9, 60)),
            SAMVATSARA_NAMES.get(Math.floorMod(shakaSamvat + 11, 60)));
    }
}

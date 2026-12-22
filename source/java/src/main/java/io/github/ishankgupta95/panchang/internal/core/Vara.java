package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.i18n.PanchangTranslations.VaraName;
import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.utils.Constants;
import io.github.ishankgupta95.panchang.types.Elements.VaraInfo;
import java.util.List;

public final class Vara {
    private Vara() {
    }

    /** The Hindu day starts at SUNRISE: an instant before it belongs to the previous day's Vara. */
    public static VaraInfo computeVara(long ms, long sunriseMs, List<VaraName> varaNames) {
        int index = JsDate.utcDay(ms < sunriseMs ? ms - 86_400_000 : ms);
        VaraName name = varaNames.get(index);
        return new VaraInfo(index, name.name(), name.shortName(), Constants.ENGLISH_DAY_NAMES.get(index));
    }
}

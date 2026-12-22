package io.github.ishankgupta95.panchang.internal.jyotish;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris;
import io.github.ishankgupta95.panchang.internal.i18n.Resolver;
import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.Jyotish.GrahaPosition;
import io.github.ishankgupta95.panchang.types.Jyotish.LagnaInfo;
import io.github.ishankgupta95.panchang.types.Jyotish.PlanetaryPositions;
import io.github.ishankgupta95.panchang.types.Options.AyanamsaType;
import io.github.ishankgupta95.panchang.types.Options.BirthChartOptions;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.Options.NodeType;
import java.util.List;

/** What every chart of one birth starts from. */
public record NatalBasis(
    long birthDate,
    GeoLocation location,
    AyanamsaType ayanamsaType,
    Language lang,
    NodeType nodeType,
    LagnaInfo lagna,
    PlanetaryPositions positions) {
    public static NatalBasis computeNatalBasis(
        Ephemeris ephemeris, long birthDate, GeoLocation location, BirthChartOptions options) {
        Validation.validateDate(birthDate, Years.SUPPORTED);
        Validation.validateLocation(location);

        AyanamsaType ayanamsaType = options.ayanamsa() == null ? AyanamsaType.LAHIRI : options.ayanamsa();
        Language lang = options.language();
        NodeType nodeType = options.nodeType();

        return new NatalBasis(
            birthDate,
            location,
            ayanamsaType,
            lang,
            nodeType,
            Lagna.computeLagna(ephemeris, birthDate, location, ayanamsaType, lang),
            Planets.computePlanetaryPositions(
                ephemeris,
                birthDate,
                ayanamsaType,
                idx -> Resolver.resolveNakshatraName(idx, lang),
                idx -> Resolver.resolveMasaName(idx, lang),
                nodeType));
    }

    /** Sun to Ketu; each position has its own name. */
    public static List<GrahaPosition> grahaList(NatalBasis basis) {
        PlanetaryPositions p = basis.positions;
        return List.of(p.sun(), p.moon(), p.mars(), p.mercury(), p.jupiter(), p.venus(), p.saturn(), p.rahu(),
            p.ketu());
    }
}

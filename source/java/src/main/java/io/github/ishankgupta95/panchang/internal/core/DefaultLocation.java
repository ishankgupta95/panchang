package io.github.ishankgupta95.panchang.internal.core;

import io.github.ishankgupta95.panchang.internal.utils.Validation;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.References.PanchangReference;
import io.github.ishankgupta95.panchang.types.References.ReferenceMode;
import io.github.ishankgupta95.panchang.types.References.ResolvedLocation;

public final class DefaultLocation {
    /** Ujjain, the classical madhya rekha of the Surya Siddhanta. */
    public static final GeoLocation TRADITIONAL_REFERENCE = new GeoLocation(23.1765, 75.7885, 0.0);

    /** The Central Station, the 1955 Calendar Reform Committee reference for the Rashtriya Panchang. */
    public static final GeoLocation MODERN_REFERENCE = new GeoLocation(23.1833, 82.5, 0.0);

    /** IANA zone for both reference points. */
    public static final String IST_TIMEZONE = "Asia/Kolkata";

    /** The civil offset for either reference point. Exact for the Central Station, civil for Ujjain. */
    public static final int IST_OFFSET_MINUTES = 330;

    private DefaultLocation() {
    }

    /** The reference point for a mode: {@code TRADITIONAL} is Ujjain, {@code MODERN} is the Central Station. */
    public static GeoLocation referenceLocation(ReferenceMode mode) {
        return switch (mode) {
            case TRADITIONAL -> TRADITIONAL_REFERENCE;
            case MODERN -> MODERN_REFERENCE;
        };
    }

    /**
     * Resolves a possibly-absent location and reports which frame the answer is in. A supplied location comes back
     * unchanged as {@code PRACTICAL}; an absent one, null, falls back to {@code mode}. A location out of range throws,
     * and latitude 0 with longitude 0 is the real place it is. The TypeScript's default for {@code mode} is
     * {@code TRADITIONAL}.
     */
    public static ResolvedLocation resolveLocation(GeoLocation location, ReferenceMode mode) {
        if (location == null) {
            PanchangReference reference =
                mode == ReferenceMode.MODERN ? PanchangReference.MODERN : PanchangReference.TRADITIONAL;
            return new ResolvedLocation(referenceLocation(mode), reference);
        }
        Validation.validateLocation(location);
        return new ResolvedLocation(location, PanchangReference.PRACTICAL);
    }
}

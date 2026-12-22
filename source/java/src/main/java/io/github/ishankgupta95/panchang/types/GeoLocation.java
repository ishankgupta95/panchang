package io.github.ishankgupta95.panchang.types;

/**
 * Latitude and longitude in decimal degrees; elevation in metres above sea level.
 *
 * @param elevation null for the default, 0
 */
public record GeoLocation(double latitude, double longitude, @OmittedWhenNull Double elevation) {
    /** At sea level. */
    public GeoLocation(double latitude, double longitude) {
        this(latitude, longitude, null);
    }
}

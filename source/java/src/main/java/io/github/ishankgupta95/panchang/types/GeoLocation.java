package io.github.ishankgupta95.panchang.types;

/**
 * Latitude and longitude in decimal degrees; elevation in metres above sea level.
 *
 * @param latitude geographic latitude in decimal degrees, north positive, -90 to 90
 * @param longitude decimal degrees east of Greenwich, -180 to 180, west negative
 * @param elevation null for the default, 0
 */
public record GeoLocation(double latitude, double longitude, @OmittedWhenNull Double elevation) {
    /**
     * At sea level.
     *
     * @param latitude decimal degrees north, -90 to 90
     * @param longitude decimal degrees east, -180 to 180
     */
    public GeoLocation(double latitude, double longitude) {
        this(latitude, longitude, null);
    }
}

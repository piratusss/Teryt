package pl.apiraszewski.app.teryt.verification.domain.model;

/**
 * Parsed address with coordinates of the most exact part that was found.
 */
public record AddressGeocodingResult(
    GeocodingPrecision precision,
    Double latitude,
    Double longitude,
    AddressParseResult address
) {
}

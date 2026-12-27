package pl.apiraszewski.app.teryt.verification.domain.model;

import lombok.Builder;

/**
 * Domain record containing parsed address components and verification outcome.
 */
@Builder
public record AddressParseResult(
    String rawAddress,
    String postalCode,
    String cityName,
    String simcCode,
    String streetName,
    String streetType,
    String ulicCode,
    String houseNumber,
    String apartmentNumber,
    String tercCode,
    String voivodeship,
    String district,
    String commune,
    Boolean buildingExists,
    String status,
    Double latitude,
    Double longitude
) {
}

package pl.apiraszewski.app.teryt.verification.domain.model;

import lombok.Builder;

/**
 * Domain record containing parsed address components and verification outcome.
 *
 * @param postalCode         code given in the text, not a confirmed one
 * @param corrected          true when a typo in the name of the street or locality was corrected
 * @param wrongPostalCode    true when the given code is not a code of the building or, when that is unknown, belongs to
 *                           another commune
 * @param buildingPostalCode code of the building in PRG, the given one if it is among them; null when the building is not
 *                           confirmed or has no code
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
    Double longitude,
    boolean corrected,
    boolean wrongPostalCode,
    String buildingPostalCode
) {
}

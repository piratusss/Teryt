package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Verified address.
 *
 * @param coordinatesOf BUILDING, STREET or LOCALITY; {@code null} without coordinates
 */
public record AddressCheckDto(
    String status,
    String buildingExists,
    String city,
    String street,
    String houseNumber,
    String postalCode,
    String tercCode,
    String commune,
    String district,
    String voivodeship,
    String simcCode,
    String ulicCode,
    String coordinatesOf,
    Double latitude,
    Double longitude
) {
}

package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Verified address.
 *
 * @param postalCode      code of the building in the register; {@code null} when unknown
 * @param givenPostalCode code from the given text, which is not a confirmation
 * @param coordinatesOf   BUILDING, STREET or LOCALITY; {@code null} without coordinates
 * @param note            what the user has to be told about the found address; {@code null} when it fits the given text
 */
public record AddressCheckDto(
    String status,
    String buildingExists,
    String city,
    String street,
    String houseNumber,
    String postalCode,
    String givenPostalCode,
    String tercCode,
    String commune,
    String district,
    String voivodeship,
    String simcCode,
    String ulicCode,
    String coordinatesOf,
    Double latitude,
    Double longitude,
    String note
) {
}

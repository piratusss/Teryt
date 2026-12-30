package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Verified address.
 *
 * @param coordinatesOf BUILDING, STREET or LOCALITY; {@code null} without coordinates
 * @param note          what the user has to be told about the found address; {@code null} when it fits the given text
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
    Double longitude,
    String note
) {
}

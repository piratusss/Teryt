package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Verified address. SIMC symbols are left out on purpose: they have 7 digits, so the output guardrail would take them
 * for made-up TERC codes.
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
    Double latitude,
    Double longitude
) {
}

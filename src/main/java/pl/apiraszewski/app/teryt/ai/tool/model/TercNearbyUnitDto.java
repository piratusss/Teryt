package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Lightweight item representing a nearby TERC unit returned by {@code findUnitsInRadius}.
 */
public record TercNearbyUnitDto(
    String tercCode,
    String name,
    String type,
    String voivodeship,
    String district,
    double distanceKm
) {
}

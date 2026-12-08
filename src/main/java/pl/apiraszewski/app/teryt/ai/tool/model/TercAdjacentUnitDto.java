package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Lightweight item representing an adjacent same-level TERC unit returned by {@code findAdjacentUnits}.
 */
public record TercAdjacentUnitDto(
    String tercCode,
    String name,
    String type,
    String voivodeship,
    String district
) {
}

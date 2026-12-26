package pl.apiraszewski.app.teryt.ai.tool.model;

import java.util.List;

/**
 * Lightweight response returned by {@code findUnitsInRadius} (capped at 50 units, max 100 km, no raw geometry).
 * {@code note} tells the model how to answer when the list is long: writing out 50 units takes a local model too long.
 */
public record TercUnitsInRadiusDto(
    String sourceTercCode,
    String sourceName,
    String level,
    double radiusKm,
    int maxLimit,
    int count,
    List<TercNearbyUnitDto> units,
    String note
) {
}

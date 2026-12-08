package pl.apiraszewski.app.teryt.ai.tool.model;

import java.util.List;

/**
 * Lightweight response returned by {@code findUnitsInRadius} (capped at 50 units, max 100 km, no raw geometry).
 */
public record TercUnitsInRadiusDto(
    String sourceTercCode,
    String sourceName,
    String level,
    double radiusKm,
    int maxLimit,
    int count,
    List<TercNearbyUnitDto> units
) {
}

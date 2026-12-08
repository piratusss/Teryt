package pl.apiraszewski.app.teryt.ai.tool.model;

import java.util.List;

/**
 * Lightweight response returned by {@code findAdjacentUnits} (same administrative level, no raw geometry).
 */
public record TercAdjacentUnitsDto(
    String sourceTercCode,
    String sourceName,
    String level,
    int count,
    List<TercAdjacentUnitDto> adjacentUnits
) {
}

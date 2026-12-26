package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Lightweight TERC unit details with WGS84 centroid, area and population (no raw geometry).
 */
public record TercUnitDetailsDto(
    String tercCode,
    String name,
    String type,
    String level,
    String voivodeship,
    String district,
    Double centroidLat,
    Double centroidLon,
    Double areaKm2,
    Integer population
) {
}

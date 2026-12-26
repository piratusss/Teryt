package pl.apiraszewski.app.teryt.border.domain.model;

/**
 * Lightweight administrative details, PostGIS centroid, area and population of a single TERC unit.
 * The area is the official one (GUGiK), or computed from the border when there are no statistics.
 */
public record TercUnitSpatialInfo(
    String tercCode,
    String name,
    String type,
    TercSpatialLevel level,
    String voivodeship,
    String district,
    Double centroidLat,
    Double centroidLon,
    Double areaKm2,
    Integer population
) {
  public boolean hasGeometry() {
    return centroidLat != null && centroidLon != null;
  }
}

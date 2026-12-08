package pl.apiraszewski.app.teryt.border.domain.model;

/**
 * Lightweight administrative and PostGIS centroid/area details for a single TERC unit.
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
    Double areaKm2
) {
  public boolean hasGeometry() {
    return centroidLat != null && centroidLon != null;
  }
}

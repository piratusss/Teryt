package pl.apiraszewski.app.teryt.border.domain.model;

/**
 * Lightweight domain record representing a TERC unit found within a spatial radius via PostGIS ST_DWithin.
 */
public record TercNearbyUnitInfo(
    String tercCode,
    String name,
    String type,
    String voivodeship,
    String district,
    double distanceKm
) {
}

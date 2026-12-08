package pl.apiraszewski.app.teryt.border.domain.model;

/**
 * Lightweight domain record representing an adjacent same-level TERC unit found via PostGIS ST_Touches / ST_Intersects.
 */
public record TercAdjacentUnitInfo(
    String tercCode,
    String name,
    String type,
    String voivodeship,
    String district
) {
}

package pl.apiraszewski.app.teryt.search.domain.model;

/**
 * Current SIMC locality with its place in the administrative division.
 *
 * @param mainLocality name of the locality that this one is a part of, {@code null} for an independent one
 * @param latitude     {@code null} when PRNG does not have the locality
 */
public record LocalityMatch(
    String simcCode,
    String name,
    String kind,
    String mainLocality,
    String tercCode,
    String commune,
    String district,
    String voivodeship,
    Double latitude,
    Double longitude
) {
}

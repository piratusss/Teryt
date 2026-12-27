package pl.apiraszewski.app.teryt.search.domain.model;

/** Current ULIC street in one locality. */
public record StreetMatch(
    String ulicCode,
    String street,
    String simcCode,
    String city,
    String tercCode,
    String commune,
    String district,
    String voivodeship
) {
}

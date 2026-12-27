package pl.apiraszewski.app.teryt.search.domain.model;

/**
 * Locality served by a postal code.
 *
 * @param streets number of its streets with this code, 0 when the data has no streets there
 */
public record PostalCodeLocality(
    String simcCode,
    String city,
    String tercCode,
    String commune,
    String voivodeship,
    int streets,
    int year
) {
}

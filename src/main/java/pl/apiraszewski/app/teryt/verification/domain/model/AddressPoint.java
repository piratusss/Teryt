package pl.apiraszewski.app.teryt.verification.domain.model;

/**
 * Official PRG address with its location.
 *
 * @param distanceM distance from the requested point in metres
 */
public record AddressPoint(
    String tercCode,
    String simcCode,
    String cityName,
    String ulicCode,
    String streetName,
    String houseNumber,
    String postalCode,
    double latitude,
    double longitude,
    double distanceM
) {
}

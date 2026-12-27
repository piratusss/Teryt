package pl.apiraszewski.app.teryt.verification.domain.model;

import java.util.List;

/**
 * Addresses around a point and the commune that contains it.
 *
 * @param commune          {@code null} when the point lies outside Poland
 * @param addressesChecked {@code false} when addresses of the voivodeship were not imported, so an empty list means nothing
 */
public record ReverseGeocodingResult(
    double latitude,
    double longitude,
    Commune commune,
    boolean addressesChecked,
    List<AddressPoint> addresses
) {

  public record Commune(String tercCode, String name, String type, String district, String voivodeship) {
  }
}

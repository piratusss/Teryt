package pl.apiraszewski.app.teryt.geocoding.domain.service;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.service.NominatimServiceInterface;
import pl.apiraszewski.app.teryt.geocoding.domain.model.GeoLocalization;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;

@Service
@Slf4j
@AllArgsConstructor
public class GeoCodingService {

  private final NominatimServiceInterface nominatimServiceInterface;

  /**
   * Searches for geographic localizations based on the provided address.
   *
   * @param address The address to search for.
   * @return A list of GeoLocalization objects representing the geographic localizations found.
   */
  @Cacheable(CacheConfig.CACHE_GEOCODING)
  public List<GeoLocalization> searchLocalization(String address) {
    List<Address> search = nominatimServiceInterface.search(address);

    return getGeoLocalizations(search);

  }

  /**
   * Searches for geographic localizations based on the provided address information.
   *
   * @param street      The name of the street.
   * @param houseNumber The house number.
   * @param postCode    The postal code.
   * @param city        The name of the city.
   * @return A list of GeoLocalization objects representing the geographic localizations found.
   */
  @Cacheable(CacheConfig.CACHE_GEOCODING)
  public List<GeoLocalization> searchLocalization(String street, String houseNumber, String postCode, String city) {
    var search = nominatimServiceInterface.search(buildAddress(street, houseNumber, postCode, city));
    return getGeoLocalizations(search);

  }

  /**
   * Retrieves the geolocalizations of a list of addresses.
   *
   * @param search a list of Address objects representing the addresses to retrieve geolocalizations for
   * @return a list of GeoLocalization objects representing the geolocalizations of the addresses, or an empty list if the input search list is empty
   */
  private List<GeoLocalization> getGeoLocalizations(List<Address> search) {
    if (!search.isEmpty()) {
      List<GeoLocalization> geoLocalizations = new LinkedList<>();
      for (Address addressGeo : search) {
        double latitude = addressGeo.getLatitude();
        double longitude = addressGeo.getLongitude();
        geoLocalizations.add(new GeoLocalization(longitude, latitude));
      }
      return geoLocalizations;
    }
    return Collections.emptyList();
  }

  /**
   * Calculates the distance between two sets of latitude and longitude coordinates.
   *
   * @param lat1 The latitude of the first coordinate.
   * @param lon1 The longitude of the first coordinate.
   * @param lat2 The latitude of the second coordinate.
   * @param lon2 The longitude of the second coordinate.
   * @return The distance between the two coordinates in kilometers.
   * @throws IllegalArgumentException when a coordinate is outside its range
   */
  public double distance(double lat1, double lon1, double lat2, double lon2) {
    // negated, so that NaN is rejected too
    if (!(Math.abs(lat1) <= 90 && Math.abs(lat2) <= 90 && Math.abs(lon1) <= 180 && Math.abs(lon2) <= 180)) {
      throw new IllegalArgumentException("Latitude must be between -90 and 90, longitude between -180 and 180");
    }
    double theta = lon1 - lon2;
    double dist = Math.sin(deg2rad(lat1)) * Math.sin(deg2rad(lat2)) + Math.cos(deg2rad(lat1)) * Math.cos(deg2rad(lat2)) * Math.cos(deg2rad(theta));
    // rounding errors can move the value slightly outside [-1, 1], where acos returns NaN
    dist = Math.acos(Math.clamp(dist, -1.0, 1.0));
    dist = rad2deg(dist);
    dist = dist * 60 * 1.1515;
    dist = dist * 1.609344;
    return (dist);
  }

  private double deg2rad(double deg) {
    return (deg * Math.PI / 180.0);
  }

  private double rad2deg(double rad) {
    return (rad * 180.0 / Math.PI);
  }

  /**
   * Builds an address string based on the provided street, house number, postal code, and city.
   *
   * @param street     The name of the street (optional).
   * @param houseNumber The house number (optional).
   * @param postCode    The postal code (not used).
   * @param city        The name of the city (optional).
   * @return The constructed address string.
   */
  String buildAddress(String street, String houseNumber, String postCode, String city) {
    StringBuilder stringBuilder = new StringBuilder();
    if (StringUtils.isNotBlank(houseNumber)) {
      stringBuilder = new StringBuilder();
      stringBuilder.append(houseNumber);
    }

    if (StringUtils.isNotBlank(street)) {
      if (stringBuilder.isEmpty()) {
        stringBuilder = new StringBuilder();
      } else {
        stringBuilder.append(", ");
      }
      stringBuilder.append(street);
    }
    if (StringUtils.isNotBlank(city)) {
      if (stringBuilder.isEmpty()) {
        stringBuilder = new StringBuilder();
      } else {
        stringBuilder.append(", ");
      }
      stringBuilder.append(city);
    }
    if (stringBuilder.isEmpty()) {
      stringBuilder = new StringBuilder();
    } else {
      stringBuilder.append(", ");
    }
    stringBuilder.append("poland");

    return stringBuilder.toString();

  }
}

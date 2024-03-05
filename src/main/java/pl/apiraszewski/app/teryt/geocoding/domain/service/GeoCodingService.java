package pl.apiraszewski.app.teryt.geocoding.domain.service;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.service.NominatimServiceInterface;
import pl.apiraszewski.app.teryt.geocoding.domain.model.GeoLocalization;

@Service
@Slf4j
@AllArgsConstructor
public class GeoCodingService {

  private final NominatimServiceInterface nominatimServiceInterface;

  public List<GeoLocalization> searchLocalization(String address) {
    List<Address> search = nominatimServiceInterface.search(address);

    return getGeoLocalizations(search);

  }

  public List<GeoLocalization> searchLocalization(String street, String houseNumber, String postCode, String city) {
    List<Address> search = nominatimServiceInterface.search(buildAddress(street, houseNumber, postCode, city));
    return getGeoLocalizations(search);

  }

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

  public double distance(double lat1, double lon1, double lat2, double lon2) {
    double theta = lon1 - lon2;
    double dist = Math.sin(deg2rad(lat1)) * Math.sin(deg2rad(lat2)) + Math.cos(deg2rad(lat1)) * Math.cos(deg2rad(lat2)) * Math.cos(deg2rad(theta));
    dist = Math.acos(dist);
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

  private String buildAddress(String street, String houseNumber, String postCode, String city) {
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

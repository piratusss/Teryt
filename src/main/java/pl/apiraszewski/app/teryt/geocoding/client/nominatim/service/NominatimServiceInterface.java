package pl.apiraszewski.app.teryt.geocoding.client.nominatim.service;

import java.util.List;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;

public interface NominatimServiceInterface {

  /**
   * Searches for addresses based on the given address.
   *
   * @param address The address to search for.
   * @return A list of Address objects matching the provided address.
   */
  List<Address> search(String address);
}

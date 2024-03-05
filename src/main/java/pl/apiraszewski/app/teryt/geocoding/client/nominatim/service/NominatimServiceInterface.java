package pl.apiraszewski.app.teryt.geocoding.client.nominatim.service;

import java.util.List;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;

public interface NominatimServiceInterface {

  List<Address> search(String address);
}

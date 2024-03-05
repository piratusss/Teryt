package pl.apiraszewski.app.teryt.geocoding.client.nominatim.service;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.client.HttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.client.JsonNominatimClient;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.client.NominatimClient;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.client.NominatimOptions;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.client.request.paramhelper.PolygonFormat;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;

@Service
@AllArgsConstructor
@Slf4j
public class NominatimService implements NominatimServiceInterface {

  private final String emailAddress = "test@test.pl";

  private NominatimClient getNominatimClient() {
    HttpClient build = HttpClientBuilder.create().build();
    NominatimOptions nominatimOptions = new NominatimOptions();
    nominatimOptions.setAcceptLanguage(new Locale("pl", "PL"));
    nominatimOptions.setPolygonFormat(PolygonFormat.GEO_JSON);
    NominatimClient nominatimClient = new JsonNominatimClient(build, emailAddress, nominatimOptions);
    return nominatimClient;
  }

  @Override
  public List<Address> search(String address) {
    NominatimClient nominatimClient = getNominatimClient();
    try {
      return nominatimClient.search(address);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }
}

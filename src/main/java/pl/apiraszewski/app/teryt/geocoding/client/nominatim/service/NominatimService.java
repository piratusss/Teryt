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

/**
 * This class represents a service that interacts with the Nominatim API to perform address searches.
 *
 * It implements the NominatimServiceInterface interface, which defines the search() method.
 *
 * The NominatimService class uses the NominatimClient class to send requests to the Nominatim API and receive the search results.
 *
 * The email address used for the requests is set as a constant string in the class.
 *
 * The class is annotated with @Service, indicating that it is a Spring service component.
 *
 * The class is dependent on the NominatimClient class, and the dependency is injected through constructor injection using the @AllArgsConstructor annotation provided by the Lombok
 * library.
 *
 * The class also uses the @Slf4j annotation to enable logging using the Simple Logging Facade for Java (SLF4J) library.
 *
 * Example usage:
 *
 * NominatimService nominatimService = new NominatimService();
 * List<Address> searchResults = nominatimService.search("New York");
 *
 * This example creates an instance of the NominatimService class and uses it to search for addresses containing the query "New York".
 * The search results are returned as a list of Address objects.
 *
 * @see NominatimServiceInterface
 * @see NominatimClient
 */
@Service
@AllArgsConstructor
@Slf4j
public class NominatimService implements NominatimServiceInterface {

  private final String emailAddress = "test@test.pl";

  /**
   * This method returns an instance of the NominatimClient to interact with the Nominatim API.
   *
   * The method creates an instance of HttpClient with the default configuration using the HttpClientBuilder class.
   *
   * It also creates an instance of NominatimOptions and sets the accept language to "pl" (Polish) and the polygon format to GeoJSON.
   *
   * Then, it creates an instance of JsonNominatimClient using the HttpClient, email address, and NominatimOptions.
   *
   * @return an instance of NominatimClient
   */
  private NominatimClient getNominatimClient() {
    HttpClient build = HttpClientBuilder.create().build();
    NominatimOptions nominatimOptions = new NominatimOptions();
    nominatimOptions.setAcceptLanguage(new Locale("pl", "PL"));
    nominatimOptions.setPolygonFormat(PolygonFormat.GEO_JSON);
    NominatimClient nominatimClient = new JsonNominatimClient(build, emailAddress, nominatimOptions);
    return nominatimClient;
  }

  /**
   * Searches for addresses using the Nominatim API.
   *
   * @param address The address query to search for.
   * @return A list of Address objects representing the search results.
   * @throws RuntimeException If there is an error during the search process.
   */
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

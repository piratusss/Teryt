package pl.apiraszewski.app.teryt.geocoding.client.nominatim.service;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
 * The email address used for the requests is configurable via property nominatim.email.
 *
 * The class is annotated with @Service, indicating that it is a Spring service component.
 *
 * The class also uses the @Slf4j annotation to enable logging using the Simple Logging Facade for Java (SLF4J) library.
 *
 * @see NominatimServiceInterface
 * @see NominatimClient
 */
@Service
@Slf4j
public class NominatimService implements NominatimServiceInterface {

  @Value("${nominatim.email:contact@teryt.gov.pl}")
  private String emailAddress;

  private volatile NominatimClient nominatimClient;

  /**
   * Returns a singleton instance of the NominatimClient with pooled HttpClient and proper User-Agent.
   *
   * @return an instance of NominatimClient
   */
  private NominatimClient getNominatimClient() {
    if (nominatimClient == null) {
      synchronized (this) {
        if (nominatimClient == null) {
          HttpClient httpClient = HttpClient.newBuilder()
              .connectTimeout(Duration.ofSeconds(5))
              .followRedirects(HttpClient.Redirect.NORMAL)
              .build();
          NominatimOptions nominatimOptions = new NominatimOptions();
          nominatimOptions.setAcceptLanguage(Locale.forLanguageTag("pl-PL"));
          nominatimOptions.setPolygonFormat(PolygonFormat.GEO_JSON);
          String userAgent = "Teryt-Application/1.3.0 (" + emailAddress + ")";
          nominatimClient = new JsonNominatimClient(httpClient, emailAddress, nominatimOptions, userAgent);
        }
      }
    }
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

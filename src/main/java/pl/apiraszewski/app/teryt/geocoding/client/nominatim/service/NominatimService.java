package pl.apiraszewski.app.teryt.geocoding.client.nominatim.service;

import io.github.bucket4j.Bucket;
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
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;
import pl.apiraszewski.app.teryt.infrastructure.exception.SourceUnavailableException;

/**
 * This class represents a service that interacts with the Nominatim API to perform address searches.
 *
 * It implements the NominatimServiceInterface interface, which defines the search() method.
 *
 * The NominatimService class uses the NominatimClient class to send requests to the Nominatim API and receive the search results.
 *
 * The contact address sent with the requests is configurable via property nominatim.email. Nothing is sent when it is empty.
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

  private final String baseUrl;
  private final String emailAddress;
  private final Duration maxWait;
  /** The usage policy of the public server allows one request per second for the whole application. */
  private final Bucket requests = Bucket.builder()
      .addLimit(limit -> limit.capacity(1).refillGreedy(1, Duration.ofSeconds(1)))
      .build();

  public NominatimService(
      @Value("${nominatim.base-url:https://nominatim.openstreetmap.org/}") String baseUrl,
      @Value("${nominatim.email:}") String emailAddress,
      @Value("${nominatim.max-wait:3s}") Duration maxWait) {
    this.baseUrl = baseUrl;
    this.emailAddress = emailAddress.trim();
    this.maxWait = maxWait;
  }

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
          String version = NominatimService.class.getPackage().getImplementationVersion();
          String userAgent = "Teryt-Application/" + (version != null ? version : "dev")
              + (emailAddress.isEmpty() ? "" : " (" + emailAddress + ")");
          nominatimClient = new JsonNominatimClient(baseUrl, httpClient, emailAddress, nominatimOptions, userAgent);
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
   * @throws SourceUnavailableException When Nominatim does not respond.
   * @throws RateLimitExceededException When the request would wait too long for its turn.
   */
  @Override
  public List<Address> search(String address) {
    waitForTurn();
    NominatimClient nominatimClient = getNominatimClient();
    try {
      return nominatimClient.search(address);
    } catch (IOException e) {
      throw new SourceUnavailableException("The geocoding service does not respond", e);
    }
  }

  private void waitForTurn() {
    boolean allowed;
    try {
      allowed = maxWait.isPositive() ? requests.asBlocking().tryConsume(1, maxWait) : requests.tryConsume(1);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      allowed = false;
    }
    if (!allowed) {
      throw new RateLimitExceededException("Too many geocoding requests, try again later", 1);
    }
  }
}

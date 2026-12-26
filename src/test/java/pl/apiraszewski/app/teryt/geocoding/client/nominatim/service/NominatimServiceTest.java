package pl.apiraszewski.app.teryt.geocoding.client.nominatim.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NominatimServiceTest {

  private final List<String> queries = new CopyOnWriteArrayList<>();
  private final List<String> userAgents = new CopyOnWriteArrayList<>();
  private HttpServer server;
  private String url;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/search", exchange -> {
      queries.add(exchange.getRequestURI().getRawQuery());
      userAgents.add(exchange.getRequestHeaders().getFirst("User-Agent"));
      byte[] body = "[]".getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    server.start();
    url = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void sendsNoContactAddressUnlessConfigured() {
    new NominatimService(url, "", Duration.ZERO).search("Warszawa");

    assertThat(queries).singleElement().asString().contains("q=Warszawa").doesNotContain("email");
    assertThat(userAgents).singleElement().asString().startsWith("Teryt-Application/").doesNotContain("1.3.0", "@", "(");
  }

  @Test
  void sendsConfiguredContactAddress() {
    new NominatimService(url, "owner@example.com", Duration.ZERO).search("Warszawa");

    assertThat(queries).singleElement().asString().contains("email=owner%40example.com");
    assertThat(userAgents).singleElement().asString().endsWith("(owner@example.com)");
  }

  @Test
  void sendsAtMostOneRequestPerSecond() {
    NominatimService service = new NominatimService(url, "", Duration.ZERO);
    service.search("Warszawa");

    assertThatThrownBy(() -> service.search("Kraków")).isInstanceOf(RateLimitExceededException.class);
    assertThat(queries).hasSize(1);
  }

  @Test
  void waitsForItsTurn() {
    NominatimService service = new NominatimService(url, "", Duration.ofSeconds(3));

    service.search("Warszawa");
    service.search("Kraków");

    assertThat(queries).hasSize(2);
  }
}

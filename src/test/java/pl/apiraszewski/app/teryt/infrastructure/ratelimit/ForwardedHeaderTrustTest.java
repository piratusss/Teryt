package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.infrastructure.config.AiRateLimitConfig;
import pl.apiraszewski.app.teryt.infrastructure.exception.AppExceptionHandler;
import pl.apiraszewski.app.teryt.infrastructure.metrics.SpatialAiMetrics;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the limiter behind a real Tomcat with the {@code server.*} settings from application.yaml, because MockMvc skips
 * the container layer that interprets forwarded headers. Every request reaches the server from 127.0.0.1.
 */
class ForwardedHeaderTrustTest {

  private static final int BURST = 3;

  private final HttpClient client = HttpClient.newHttpClient();
  private ConfigurableApplicationContext context;

  @AfterEach
  void stopServer() {
    if (context != null) {
      context.close();
    }
  }

  @Test
  void changingXForwardedForDoesNotRaiseTheLimitByDefault() throws Exception {
    startServer("");

    for (int i = 0; i < BURST; i++) {
      assertThat(query("X-Forwarded-For", "203.0.113." + i)).isEqualTo(200);
    }
    assertThat(query("X-Forwarded-For", "203.0.113.200")).isEqualTo(429);
  }

  @Test
  void changingForwardedHeaderDoesNotRaiseTheLimitByDefault() throws Exception {
    startServer("");

    for (int i = 0; i < BURST; i++) {
      assertThat(query("Forwarded", "for=203.0.113." + i)).isEqualTo(200);
    }
    assertThat(query("Forwarded", "for=203.0.113.200")).isEqualTo(429);
  }

  @Test
  void clientsBehindTrustedProxyHaveSeparateLimits() throws Exception {
    startServer("127.0.0.0/8");

    for (int i = 0; i < BURST; i++) {
      assertThat(query("X-Forwarded-For", "203.0.113.1")).isEqualTo(200);
    }
    assertThat(query("X-Forwarded-For", "203.0.113.1")).isEqualTo(429);
    assertThat(query("X-Forwarded-For", "203.0.113.2")).isEqualTo(200);
  }

  @Test
  void entriesPrependedByClientBehindTrustedProxyAreIgnored() throws Exception {
    startServer("10.0.0.0/8, 127.0.0.0/8");

    for (int i = 0; i < BURST; i++) {
      assertThat(query("X-Forwarded-For", "198.51.100." + i + ", 203.0.113.1, 10.0.0.5")).isEqualTo(200);
    }
    assertThat(query("X-Forwarded-For", "198.51.100.200, 203.0.113.1, 10.0.0.5")).isEqualTo(429);
  }

  private void startServer(String trustedProxies) {
    context = new SpringApplicationBuilder(TestApp.class)
        .web(WebApplicationType.SERVLET)
        .run("--server.port=0", "--spring.cloud.config.enabled=false", "--ai.rate-limit.burst=" + BURST,
            "--ai.rate-limit.requests-per-minute=1", "--TRUSTED_PROXIES=" + trustedProxies);
  }

  private int query(String header, String value) throws Exception {
    URI uri = URI.create("http://127.0.0.1:" + context.getEnvironment().getProperty("local.server.port") + "/api/ai/query");
    HttpRequest request = HttpRequest.newBuilder(uri).header(header, value)
        .POST(HttpRequest.BodyPublishers.noBody()).build();
    return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
  }

  @Configuration(proxyBeanMethods = false)
  @ImportAutoConfiguration({TomcatServletWebServerAutoConfiguration.class, DispatcherServletAutoConfiguration.class,
      WebMvcAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class, JacksonAutoConfiguration.class})
  @Import({AiRateLimitConfig.class, AppExceptionHandler.class, QueryStub.class})
  static class TestApp {

    @Bean
    SpatialAiMetrics spatialAiMetrics() {
      return SpatialAiMetrics.noop();
    }
  }

  @RestController
  static class QueryStub {

    @PostMapping("/api/ai/query")
    String query() {
      return "ok";
    }
  }
}

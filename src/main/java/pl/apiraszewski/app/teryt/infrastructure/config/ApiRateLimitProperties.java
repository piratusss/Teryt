package pl.apiraszewski.app.teryt.infrastructure.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Limit of requests per IP address for the public {@code /v1/**} and {@code /v2/**} endpoints, meant for servers
 * available from the internet.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "api.rate-limit")
public class ApiRateLimitProperties {

  private boolean enabled = false;

  @Min(1)
  private long requestsPerMinute = 240;

  @Min(1)
  private long burst = 120;
}

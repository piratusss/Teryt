package pl.apiraszewski.app.teryt.infrastructure.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Limit of requests to the MCP server, counted separately for the administrator and for the API key.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "mcp.rate-limit")
public class McpRateLimitProperties {

  private boolean enabled = true;

  @Min(1)
  private long requestsPerMinute = 120;

  @Min(1)
  private long burst = 60;
}

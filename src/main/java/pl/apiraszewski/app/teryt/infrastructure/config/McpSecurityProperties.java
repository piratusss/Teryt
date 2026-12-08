package pl.apiraszewski.app.teryt.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Optional API key security settings for the MCP Server endpoints ({@code /mcp/**}).
 * When {@code apiKey} is blank (default), MCP endpoints require HTTP Basic authentication with {@code ROLE_ADMIN}.
 * When {@code apiKey} is configured, MCP clients may also authenticate via the configured header
 * (default {@code X-API-Key}) or {@code Authorization: Bearer <key>} with least-privilege {@code ROLE_MCP_CLIENT}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "mcp.security")
public class McpSecurityProperties {

  /**
   * Optional static API key for MCP clients. Leave blank to disable API key auth and require ROLE_ADMIN only.
   */
  private String apiKey = "";

  /**
   * HTTP header name carrying the MCP API key (in addition to Authorization Bearer support).
   */
  private String apiKeyHeader = "X-API-Key";

  public boolean isApiKeyEnabled() {
    return apiKey != null && !apiKey.isBlank();
  }
}

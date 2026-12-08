package pl.apiraszewski.app.teryt.ai.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pl.apiraszewski.app.teryt.ai.tool.TercSpatialTools;

/**
 * Exposes the existing deterministic {@link TercSpatialTools} {@code @Tool} methods
 * to the Spring AI MCP Server without duplicating any domain logic or safety limits.
 */
@Configuration
public class McpServerConfig {

  @Bean
  public ToolCallbackProvider terytSpatialToolCallbackProvider(TercSpatialTools tercSpatialTools) {
    return MethodToolCallbackProvider.builder()
        .toolObjects(tercSpatialTools)
        .build();
  }
}

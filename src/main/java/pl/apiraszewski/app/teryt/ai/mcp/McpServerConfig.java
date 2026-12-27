package pl.apiraszewski.app.teryt.ai.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pl.apiraszewski.app.teryt.ai.tool.RegisterTools;
import pl.apiraszewski.app.teryt.ai.tool.TercDataTools;
import pl.apiraszewski.app.teryt.ai.tool.TercSpatialTools;

/**
 * Exposes the deterministic {@link TercSpatialTools}, {@link TercDataTools} and {@link RegisterTools} {@code @Tool} methods
 * to the Spring AI MCP Server without duplicating any domain logic or safety limits.
 */
@Configuration
public class McpServerConfig {

  @Bean
  public ToolCallbackProvider terytSpatialToolCallbackProvider(TercSpatialTools tercSpatialTools, TercDataTools tercDataTools,
      RegisterTools registerTools) {
    return MethodToolCallbackProvider.builder()
        .toolObjects(tercSpatialTools, tercDataTools, registerTools)
        .build();
  }
}

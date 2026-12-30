package pl.apiraszewski.app.teryt.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pl.apiraszewski.app.teryt.infrastructure.ratelimit.McpRateLimitInterceptor;

/**
 * Registers the rate limit of the MCP server.
 */
@Configuration
@EnableConfigurationProperties(McpRateLimitProperties.class)
@ConditionalOnProperty(name = "mcp.rate-limit.enabled", matchIfMissing = true)
class McpRateLimitConfig implements WebMvcConfigurer {

  private final McpRateLimitInterceptor interceptor;

  McpRateLimitConfig(McpRateLimitProperties properties) {
    this.interceptor = new McpRateLimitInterceptor(properties);
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(interceptor).addPathPatterns("/mcp", "/mcp/**");
  }
}

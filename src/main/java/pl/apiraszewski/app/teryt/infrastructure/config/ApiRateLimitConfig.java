package pl.apiraszewski.app.teryt.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pl.apiraszewski.app.teryt.infrastructure.ratelimit.ApiRateLimitInterceptor;

/**
 * Registers the rate limit of public endpoints when it is turned on.
 */
@Configuration
@ConditionalOnProperty("api.rate-limit.enabled")
class ApiRateLimitConfig implements WebMvcConfigurer {

  private final ApiRateLimitInterceptor interceptor;

  ApiRateLimitConfig(ApiRateLimitProperties properties) {
    this.interceptor = new ApiRateLimitInterceptor(properties);
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(interceptor).addPathPatterns("/v1/**", "/v2/**");
  }
}

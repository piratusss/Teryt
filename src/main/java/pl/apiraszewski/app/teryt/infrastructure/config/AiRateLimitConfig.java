package pl.apiraszewski.app.teryt.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pl.apiraszewski.app.teryt.infrastructure.metrics.SpatialAiMetrics;
import pl.apiraszewski.app.teryt.infrastructure.ratelimit.AiRateLimitInterceptor;
import pl.apiraszewski.app.teryt.infrastructure.ratelimit.LlmDailyLimit;

/**
 * Registers the per-IP rate-limiting interceptor exclusively for {@code /api/ai/query}.
 */
@Configuration
@EnableConfigurationProperties(AiRateLimitProperties.class)
public class AiRateLimitConfig {

  public static final String AI_QUERY_PATH = "/api/ai/query";

  @Bean
  public AiRateLimitInterceptor aiRateLimitInterceptor(
      AiRateLimitProperties properties,
      SpatialAiMetrics spatialAiMetrics
  ) {
    return new AiRateLimitInterceptor(properties, spatialAiMetrics);
  }

  @Bean
  public LlmDailyLimit llmDailyLimit(AiRateLimitProperties properties) {
    return new LlmDailyLimit(properties);
  }

  @Bean
  public WebMvcConfigurer aiRateLimitWebMvcConfigurer(AiRateLimitInterceptor aiRateLimitInterceptor) {
    return new WebMvcConfigurer() {
      @Override
      public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(aiRateLimitInterceptor)
            .addPathPatterns(AI_QUERY_PATH);
      }
    };
  }
}

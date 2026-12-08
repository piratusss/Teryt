package pl.apiraszewski.app.teryt.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiResilienceConfigTest {

  @Test
  void shouldConfigureSpatialAiCircuitBreakerTimeLimiterAndBindPrometheusMetrics() {
    AiResilienceProperties properties = new AiResilienceProperties();
    properties.getCircuitBreaker().setSlidingWindowSize(10);
    properties.getCircuitBreaker().setMinimumNumberOfCalls(5);
    properties.getCircuitBreaker().setFailureRateThreshold(50.0f);
    properties.getCircuitBreaker().setWaitDurationInOpenState(Duration.ofSeconds(30));
    properties.getTimeout().setDuration(Duration.ofSeconds(20));

    PrometheusMeterRegistry prometheusRegistry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
    AiResilienceConfig config = new AiResilienceConfig();

    CircuitBreakerRegistry cbRegistry = config.spatialAiCircuitBreakerRegistry(properties, prometheusRegistry);
    CircuitBreaker circuitBreaker = config.spatialAiLlmCircuitBreaker(cbRegistry);
    TimeLimiterRegistry tlRegistry = config.spatialAiTimeLimiterRegistry(properties, prometheusRegistry);
    TimeLimiter timeLimiter = config.spatialAiLlmTimeLimiter(tlRegistry);

    assertEquals(AiResilienceConfig.SPATIAL_AI_LLM_INSTANCE, circuitBreaker.getName());
    assertEquals(10, circuitBreaker.getCircuitBreakerConfig().getSlidingWindowSize());
    assertEquals(5, circuitBreaker.getCircuitBreakerConfig().getMinimumNumberOfCalls());
    assertEquals(50.0f, circuitBreaker.getCircuitBreakerConfig().getFailureRateThreshold());
    assertEquals(Duration.ofSeconds(20), timeLimiter.getTimeLimiterConfig().getTimeoutDuration());
    assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());

    String scrape = prometheusRegistry.scrape();
    assertTrue(
        scrape.contains("resilience4j_circuitbreaker_state{name=\"spatialAiLlm\",state=\"closed\"} 1.0"),
        scrape
    );
    assertTrue(
        scrape.contains("resilience4j_circuitbreaker_state{name=\"spatialAiLlm\",state=\"open\"} 0.0"),
        scrape
    );
  }
}

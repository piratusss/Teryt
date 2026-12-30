package pl.apiraszewski.app.teryt.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration properties for Spatial AI LLM high-availability resilience
 * (Resilience4j Circuit Breaker, Timeout / TimeLimiter, and optional hybrid fallback).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "ai.resilience")
public class AiResilienceProperties {

  private boolean fallbackEnabled = true;
  private boolean ollamaFallbackEnabled = false;
  private String fallbackOllamaModel = "qwen3.5:9b";
  /** Tool calls that one question may cause, 0 turns the limit off. Every call sends the whole conversation to the model again. */
  private int maxToolCallsPerQuestion = 25;
  /** Longest answer of the fallback model. */
  private int fallbackMaxOutputTokens = 2048;
  private CircuitBreakerProperties circuitBreaker = new CircuitBreakerProperties();
  private TimeoutProperties timeout = new TimeoutProperties();

  @Getter
  @Setter
  public static class CircuitBreakerProperties {
    private int slidingWindowSize = 10;
    private int minimumNumberOfCalls = 5;
    private float failureRateThreshold = 50.0f;
    private Duration waitDurationInOpenState = Duration.ofSeconds(30);
    private int permittedNumberOfCallsInHalfOpenState = 3;
    private boolean automaticTransitionFromOpenToHalfOpenEnabled = true;
  }

  @Getter
  @Setter
  public static class TimeoutProperties {
    private Duration duration = Duration.ofSeconds(45);
    private boolean cancelRunningFuture = true;
  }
}

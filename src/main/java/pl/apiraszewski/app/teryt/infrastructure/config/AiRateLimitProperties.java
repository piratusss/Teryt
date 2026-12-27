package pl.apiraszewski.app.teryt.infrastructure.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuration properties for per-IP rate limiting on {@code POST /api/ai/query}
 * (OWASP LLM10: Unbounded Consumption / Denial-of-Wallet protection).
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "ai.rate-limit")
public class AiRateLimitProperties {

  private boolean enabled = true;

  @Min(1)
  private long requestsPerMinute = 10;

  @Min(1)
  private long burst = 15;

  @NotNull
  private Duration bucketTtl = Duration.ofMinutes(15);

  @Min(1)
  private long maxBuckets = 10_000L;

  /** LLM calls per day for all clients together, 0 turns the limit off. */
  @Min(0)
  private long llmCallsPerDay = 1_000L;

  /** LLM calls running at the same time, 0 turns the limit off. A local model answers one question at a time. */
  @Min(0)
  private int maxConcurrentLlmCalls = 0;
}

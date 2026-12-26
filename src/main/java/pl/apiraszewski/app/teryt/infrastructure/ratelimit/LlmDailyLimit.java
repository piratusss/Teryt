package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import lombok.extern.slf4j.Slf4j;
import pl.apiraszewski.app.teryt.infrastructure.config.AiRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;

import java.time.Duration;

/**
 * Limit of LLM calls per day for all clients together. The limit per IP address does not stop many addresses at once.
 * Counted per application instance, from its start.
 */
@Slf4j
public class LlmDailyLimit {

  private final AiRateLimitProperties properties;
  private final Bucket bucket;

  public LlmDailyLimit(AiRateLimitProperties properties) {
    this.properties = properties;
    long calls = Math.max(1L, properties.getLlmCallsPerDay());
    this.bucket = Bucket.builder().addLimit(limit -> limit.capacity(calls).refillIntervally(calls, Duration.ofDays(1))).build();
  }

  /**
   * Counts one LLM call.
   *
   * @throws RateLimitExceededException when the calls for this day are used up
   */
  public void acquire() {
    if (!properties.isEnabled() || properties.getLlmCallsPerDay() == 0) {
      return;
    }
    ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
    if (!probe.isConsumed()) {
      long retryAfterSeconds = Duration.ofNanos(probe.getNanosToWaitForRefill()).toSeconds() + 1;
      log.warn("DAILY LLM LIMIT EXCEEDED: limit={}, retryAfterSeconds={}", properties.getLlmCallsPerDay(), retryAfterSeconds);
      throw new RateLimitExceededException("Wykorzystano dzienny limit zapytań do modelu AI. Spróbuj ponownie później.", retryAfterSeconds);
    }
  }
}

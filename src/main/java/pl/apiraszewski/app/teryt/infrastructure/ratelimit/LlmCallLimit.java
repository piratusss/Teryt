package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import lombok.extern.slf4j.Slf4j;
import pl.apiraszewski.app.teryt.infrastructure.config.AiRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

/**
 * Limits of LLM calls per day and at the same time for all clients together. The limit per IP address does not stop many addresses at once.
 * Counted per application instance, from its start.
 */
@Slf4j
public class LlmCallLimit {

  private static final long BUSY_RETRY_SECONDS = 15;

  private final AiRateLimitProperties properties;
  private final Bucket bucket;
  private final Semaphore running;

  public LlmCallLimit(AiRateLimitProperties properties) {
    this.properties = properties;
    long calls = Math.max(1L, properties.getLlmCallsPerDay());
    this.bucket = Bucket.builder().addLimit(limit -> limit.capacity(calls).refillIntervally(calls, Duration.ofDays(1))).build();
    this.running = new Semaphore(properties.getMaxConcurrentLlmCalls());
  }

  /**
   * Runs a call, unless too many are running already. A rejected call does not count towards the daily limit.
   *
   * @throws RateLimitExceededException when the model is busy or the calls for this day are used up
   */
  public <T> T call(Supplier<T> llmCall) {
    if (!properties.isEnabled() || properties.getMaxConcurrentLlmCalls() == 0) {
      acquire();
      return llmCall.get();
    }
    if (!running.tryAcquire()) {
      throw new RateLimitExceededException("Model AI odpowiada teraz na inne pytanie. Spróbuj ponownie za " + BUSY_RETRY_SECONDS + " s.",
          BUSY_RETRY_SECONDS);
    }
    try {
      acquire();
      return llmCall.get();
    } finally {
      running.release();
    }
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

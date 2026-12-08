package pl.apiraszewski.app.teryt.infrastructure.exception;

import lombok.Getter;

/**
 * Thrown when a client exceeds the configured request rate limit for a protected endpoint.
 */
@Getter
public class RateLimitExceededException extends RuntimeException {

  private final long retryAfterSeconds;

  public RateLimitExceededException(String message, long retryAfterSeconds) {
    super(message);
    this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
  }
}

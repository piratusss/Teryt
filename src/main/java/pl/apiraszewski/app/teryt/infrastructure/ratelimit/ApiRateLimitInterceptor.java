package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;
import pl.apiraszewski.app.teryt.infrastructure.config.ApiRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;

import java.time.Duration;

/**
 * Limits requests of one client to the public API; exceeding it gives HTTP 429 with {@code Retry-After}.
 */
public class ApiRateLimitInterceptor implements HandlerInterceptor {

  private static final long MAX_CLIENTS = 10_000;

  private final ClientBuckets buckets;

  public ApiRateLimitInterceptor(ApiRateLimitProperties properties) {
    this.buckets = new ClientBuckets(properties.getBurst(), properties.getRequestsPerMinute(), MAX_CLIENTS, Duration.ofMinutes(15));
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    ConsumptionProbe probe = buckets.get(ClientBuckets.resolveClientIp(request)).tryConsumeAndReturnRemaining(1);
    if (probe.isConsumed()) {
      return true;
    }
    long retryAfterSeconds = Duration.ofNanos(probe.getNanosToWaitForRefill()).toSeconds() + 1;
    throw new RateLimitExceededException("Przekroczono limit zapytań. Spróbuj ponownie za " + retryAfterSeconds + " s.", retryAfterSeconds);
  }
}

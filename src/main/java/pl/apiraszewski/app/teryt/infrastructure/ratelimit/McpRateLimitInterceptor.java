package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;
import pl.apiraszewski.app.teryt.infrastructure.config.McpRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;

import java.time.Duration;

/**
 * Limits requests to the MCP server; exceeding it gives HTTP 429 with {@code Retry-After}. A client is the logged in user, not
 * the IP address, so a stolen API key cannot be used from many addresses to get around the limit.
 */
@Slf4j
public class McpRateLimitInterceptor implements HandlerInterceptor {

  private static final long MAX_CLIENTS = 10_000;

  private final ClientBuckets buckets;

  public McpRateLimitInterceptor(McpRateLimitProperties properties) {
    this.buckets = new ClientBuckets(properties.getBurst(), properties.getRequestsPerMinute(), MAX_CLIENTS, Duration.ofMinutes(15));
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    String user = request.getRemoteUser();
    ConsumptionProbe probe = buckets.get(user != null ? user : ClientBuckets.resolveClientIp(request)).tryConsumeAndReturnRemaining(1);
    if (probe.isConsumed()) {
      return true;
    }
    long retryAfterSeconds = Duration.ofNanos(probe.getNanosToWaitForRefill()).toSeconds() + 1;
    log.warn("MCP RATE LIMIT EXCEEDED: retryAfterSeconds={}", retryAfterSeconds);
    throw new RateLimitExceededException("Przekroczono limit zapytań MCP. Spróbuj ponownie za " + retryAfterSeconds + " s.", retryAfterSeconds);
  }
}

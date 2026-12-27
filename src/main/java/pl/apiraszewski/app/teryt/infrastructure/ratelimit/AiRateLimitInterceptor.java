package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import pl.apiraszewski.app.teryt.infrastructure.config.AiRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;
import pl.apiraszewski.app.teryt.infrastructure.metrics.SpatialAiMetrics;

import java.util.Objects;

/**
 * Per-IP token-bucket rate-limiting interceptor protecting {@code POST /api/ai/query}
 * against Denial-of-Wallet attacks (OWASP LLM10: Unbounded Consumption).
 *
 * <p>Buckets are stored in a bounded Caffeine cache with access-based TTL so random or spoofed
 * source IP addresses cannot leak memory. Exceeding the limit throws
 * {@link RateLimitExceededException}, which is centrally translated by {@code AppExceptionHandler}
 * into HTTP {@code 429 Too Many Requests} with a {@code Retry-After} header.
 */
@Slf4j
public class AiRateLimitInterceptor implements HandlerInterceptor {

  public static final String RATE_LIMIT_REMAINING_HEADER = "X-Rate-Limit-Remaining";

  private static final long NANOS_PER_SECOND = 1_000_000_000L;

  private final AiRateLimitProperties properties;
  private final SpatialAiMetrics spatialAiMetrics;
  private final ClientBuckets buckets;

  public AiRateLimitInterceptor(AiRateLimitProperties properties) {
    this(properties, SpatialAiMetrics.noop());
  }

  public AiRateLimitInterceptor(AiRateLimitProperties properties, SpatialAiMetrics spatialAiMetrics) {
    this.properties = properties;
    this.spatialAiMetrics = Objects.requireNonNull(spatialAiMetrics, "spatialAiMetrics must not be null");
    this.buckets = new ClientBuckets(properties.getBurst(), properties.getRequestsPerMinute(), properties.getMaxBuckets(),
        properties.getBucketTtl());
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!properties.isEnabled() || !HttpMethod.POST.matches(request.getMethod())) {
      return true;
    }

    String clientIp = resolveClientIp(request);
    Bucket bucket = buckets.get(clientIp);
    ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);

    if (probe.isConsumed()) {
      response.setHeader(RATE_LIMIT_REMAINING_HEADER, String.valueOf(probe.getRemainingTokens()));
      return true;
    }

    long retryAfterSeconds = Math.max(
        1L,
        (probe.getNanosToWaitForRefill() + NANOS_PER_SECOND - 1L) / NANOS_PER_SECOND
    );
    log.warn("AI RATE LIMIT EXCEEDED: clientIp={}, retryAfterSeconds={}",
        ClientBuckets.sanitizeForLog(clientIp), retryAfterSeconds);
    spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_RATE_LIMIT);
    spatialAiMetrics.recordRequest(SpatialAiMetrics.OUTCOME_RATE_LIMITED, SpatialAiMetrics.PATH_LLM);
    throw new RateLimitExceededException(
        "Przekroczono limit zapytań do usługi Spatial AI. Spróbuj ponownie za " + retryAfterSeconds + " s.",
        retryAfterSeconds
    );
  }

  /** See {@link ClientBuckets#resolveClientIp}. */
  public String resolveClientIp(HttpServletRequest request) {
    return ClientBuckets.resolveClientIp(request);
  }

  public void clearBuckets() {
    buckets.clear();
  }
}

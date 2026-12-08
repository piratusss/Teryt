package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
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

import java.time.Duration;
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

  public static final String X_FORWARDED_FOR_HEADER = "X-Forwarded-For";
  public static final String RATE_LIMIT_REMAINING_HEADER = "X-Rate-Limit-Remaining";

  private static final int MAX_IP_KEY_LENGTH = 64;
  private static final long NANOS_PER_SECOND = 1_000_000_000L;

  private final AiRateLimitProperties properties;
  private final SpatialAiMetrics spatialAiMetrics;
  private final Cache<String, Bucket> buckets;

  public AiRateLimitInterceptor(AiRateLimitProperties properties) {
    this(properties, SpatialAiMetrics.noop());
  }

  public AiRateLimitInterceptor(AiRateLimitProperties properties, SpatialAiMetrics spatialAiMetrics) {
    this.properties = properties;
    this.spatialAiMetrics = Objects.requireNonNull(spatialAiMetrics, "spatialAiMetrics must not be null");
    this.buckets = Caffeine.newBuilder()
        .maximumSize(Math.max(1L, properties.getMaxBuckets()))
        .expireAfterAccess(properties.getBucketTtl())
        .build();
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!properties.isEnabled() || !HttpMethod.POST.matches(request.getMethod())) {
      return true;
    }

    String clientIp = resolveClientIp(request);
    Bucket bucket = buckets.get(clientIp, key -> createBucket());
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
        sanitizeForLog(clientIp), retryAfterSeconds);
    spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_RATE_LIMIT);
    spatialAiMetrics.recordRequest(SpatialAiMetrics.OUTCOME_RATE_LIMITED, SpatialAiMetrics.PATH_LLM);
    throw new RateLimitExceededException(
        "Przekroczono limit zapytań do usługi Spatial AI. Spróbuj ponownie za " + retryAfterSeconds + " s.",
        retryAfterSeconds
    );
  }

  public String resolveClientIp(HttpServletRequest request) {
    String forwardedFor = request.getHeader(X_FORWARDED_FOR_HEADER);
    if (forwardedFor != null && !forwardedFor.isBlank()) {
      String[] parts = forwardedFor.split(",");
      for (String part : parts) {
        String candidate = part.trim();
        if (!candidate.isEmpty()) {
          return truncateKey(candidate);
        }
      }
    }

    String remoteAddr = request.getRemoteAddr();
    if (remoteAddr != null && !remoteAddr.isBlank()) {
      return truncateKey(remoteAddr.trim());
    }

    return "unknown";
  }

  public void clearBuckets() {
    buckets.invalidateAll();
  }

  private Bucket createBucket() {
    long burst = Math.max(1L, properties.getBurst());
    long requestsPerMinute = Math.max(1L, properties.getRequestsPerMinute());
    Bandwidth limit = Bandwidth.builder()
        .capacity(burst)
        .refillGreedy(requestsPerMinute, Duration.ofMinutes(1))
        .build();
    return Bucket.builder()
        .addLimit(limit)
        .build();
  }

  private static String truncateKey(String value) {
    return value.length() <= MAX_IP_KEY_LENGTH ? value : value.substring(0, MAX_IP_KEY_LENGTH);
  }

  private static String sanitizeForLog(String value) {
    return value == null ? null : value.replaceAll("[\\r\\n\\t]", "_");
  }
}

package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Token buckets of clients, kept in a bounded cache, so that many addresses cannot use up the memory.
 */
class ClientBuckets {

  private static final int MAX_IP_KEY_LENGTH = 64;

  private final Cache<String, Bucket> buckets;
  private final long burst;
  private final long requestsPerMinute;

  ClientBuckets(long burst, long requestsPerMinute, long maxBuckets, Duration bucketTtl) {
    this.burst = Math.max(1L, burst);
    this.requestsPerMinute = Math.max(1L, requestsPerMinute);
    this.buckets = Caffeine.newBuilder().maximumSize(Math.max(1L, maxBuckets)).expireAfterAccess(bucketTtl).build();
  }

  Bucket get(String clientIp) {
    return buckets.get(clientIp, key -> Bucket.builder()
        .addLimit(limit -> limit.capacity(burst).refillGreedy(requestsPerMinute, Duration.ofMinutes(1))).build());
  }

  void clear() {
    buckets.invalidateAll();
  }

  /**
   * Returns the client address as established by the web server. Forwarded headers must not be read here: the server
   * already applies them, but only for connections from {@code server.tomcat.remoteip.internal-proxies}. An IPv6 client can
   * use any address of its /64 network, so the whole network counts as one client.
   */
  static String resolveClientIp(HttpServletRequest request) {
    String remoteAddr = request.getRemoteAddr();
    if (remoteAddr == null || remoteAddr.isBlank()) {
      return "unknown";
    }
    String key = ipv6Network(remoteAddr.trim());
    return key.length() <= MAX_IP_KEY_LENGTH ? key : key.substring(0, MAX_IP_KEY_LENGTH);
  }

  private static String ipv6Network(String address) {
    if (!address.contains(":")) {
      return address;
    }
    try {
      byte[] bytes = InetAddress.ofLiteral(address).getAddress();
      return bytes.length == 16 ? HexFormat.ofDelimiter(":").formatHex(bytes, 0, 8) + "::/64" : InetAddress.getByAddress(bytes).getHostAddress();
    } catch (IllegalArgumentException | UnknownHostException e) {
      return address;
    }
  }

  static String sanitizeForLog(String value) {
    return value.replaceAll("[\\r\\n\\t]", "_");
  }
}

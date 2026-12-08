package pl.apiraszewski.app.teryt.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import pl.apiraszewski.app.teryt.infrastructure.config.McpSecurityProperties;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Optional API-key authentication filter scoped strictly to MCP endpoints ({@code /mcp} and {@code /mcp/**}).
 * <p>
 * Active only when {@code mcp.security.api-key} is configured (non-blank). Grants least-privilege
 * {@code ROLE_MCP_CLIENT} so an MCP API key cannot access {@code ROLE_ADMIN} endpoints such as
 * {@code /api/admin/**}, CSV imports, or Actuator.
 */
public class McpApiKeyAuthenticationFilter extends OncePerRequestFilter {

  public static final String MCP_CLIENT_ROLE = "ROLE_MCP_CLIENT";
  private static final String MCP_PATH_PREFIX = "/mcp";
  private static final String BEARER_PREFIX = "Bearer ";

  private final McpSecurityProperties properties;

  public McpApiKeyAuthenticationFilter(McpSecurityProperties properties) {
    this.properties = properties;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    if (!properties.isApiKeyEnabled()) {
      return true;
    }
    String path = resolveApplicationPath(request);
    return !isMcpPath(path);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request,
      HttpServletResponse response,
      FilterChain filterChain
  ) throws ServletException, IOException {
    if (SecurityContextHolder.getContext().getAuthentication() == null) {
      String candidateKey = extractApiKey(request);
      if (candidateKey != null && constantTimeEquals(candidateKey, properties.getApiKey())) {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
            "mcp-api-key-client",
            null,
            List.of(new SimpleGrantedAuthority(MCP_CLIENT_ROLE))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
      }
    }
    filterChain.doFilter(request, response);
  }

  private String extractApiKey(HttpServletRequest request) {
    String headerName = properties.getApiKeyHeader();
    if (headerName != null && !headerName.isBlank()) {
      String headerValue = request.getHeader(headerName);
      if (headerValue != null && !headerValue.isBlank()) {
        return headerValue.trim();
      }
    }

    String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (authorization != null && authorization.length() > BEARER_PREFIX.length()
        && authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
      String token = authorization.substring(BEARER_PREFIX.length()).trim();
      if (!token.isEmpty()) {
        return token;
      }
    }

    return null;
  }

  private static String resolveApplicationPath(HttpServletRequest request) {
    String requestUri = request.getRequestURI();
    if (requestUri == null) {
      return "";
    }
    String contextPath = request.getContextPath();
    if (contextPath != null && !contextPath.isEmpty() && requestUri.startsWith(contextPath)) {
      return requestUri.substring(contextPath.length());
    }
    return requestUri;
  }

  private static boolean isMcpPath(String path) {
    return MCP_PATH_PREFIX.equals(path) || path.startsWith(MCP_PATH_PREFIX + "/");
  }

  private static boolean constantTimeEquals(String a, String b) {
    byte[] aBytes = a.getBytes(StandardCharsets.UTF_8);
    byte[] bBytes = b.getBytes(StandardCharsets.UTF_8);
    return MessageDigest.isEqual(aBytes, bBytes);
  }
}

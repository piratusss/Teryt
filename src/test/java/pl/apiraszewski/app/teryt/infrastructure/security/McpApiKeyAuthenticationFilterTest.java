package pl.apiraszewski.app.teryt.infrastructure.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.apiraszewski.app.teryt.infrastructure.config.McpSecurityProperties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class McpApiKeyAuthenticationFilterTest {

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void shouldDoNothingWhenApiKeyIsNotConfigured() throws Exception {
    McpSecurityProperties properties = new McpSecurityProperties();
    McpApiKeyAuthenticationFilter filter = new McpApiKeyAuthenticationFilter(properties);

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
    request.addHeader("X-API-Key", "any-key");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    assertNull(SecurityContextHolder.getContext().getAuthentication());
    verify(chain).doFilter(request, response);
  }

  @Test
  void shouldAuthenticateMcpRequestWithValidCustomHeaderAndLeastPrivilegeRole() throws Exception {
    McpSecurityProperties properties = new McpSecurityProperties();
    properties.setApiKey("super-secret-mcp-key");
    McpApiKeyAuthenticationFilter filter = new McpApiKeyAuthenticationFilter(properties);

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
    request.addHeader("X-API-Key", "super-secret-mcp-key");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    assertNotNull(auth);
    assertEquals("mcp-api-key-client", auth.getName());
    assertTrue(auth.getAuthorities().stream()
        .anyMatch(a -> McpApiKeyAuthenticationFilter.MCP_CLIENT_ROLE.equals(a.getAuthority())));
    assertFalse(auth.getAuthorities().stream()
        .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
    verify(chain).doFilter(request, response);
  }

  @Test
  void shouldAuthenticateMcpSubpathWithBearerToken() throws Exception {
    McpSecurityProperties properties = new McpSecurityProperties();
    properties.setApiKey("bearer-secret-key");
    McpApiKeyAuthenticationFilter filter = new McpApiKeyAuthenticationFilter(properties);

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp/session");
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer bearer-secret-key");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    verify(chain).doFilter(request, response);
  }

  @Test
  void shouldNotAuthenticateInvalidKeyOrNonMcpEndpoints() throws Exception {
    McpSecurityProperties properties = new McpSecurityProperties();
    properties.setApiKey("valid-key");
    McpApiKeyAuthenticationFilter filter = new McpApiKeyAuthenticationFilter(properties);

    MockHttpServletRequest invalidKeyRequest = new MockHttpServletRequest("POST", "/mcp");
    invalidKeyRequest.addHeader("X-API-Key", "wrong-key");
    filter.doFilter(invalidKeyRequest, new MockHttpServletResponse(), mock(FilterChain.class));
    assertNull(SecurityContextHolder.getContext().getAuthentication());

    MockHttpServletRequest adminRequest = new MockHttpServletRequest("POST", "/api/admin/terc/reindex");
    adminRequest.addHeader("X-API-Key", "valid-key");
    filter.doFilter(adminRequest, new MockHttpServletResponse(), mock(FilterChain.class));
    assertNull(SecurityContextHolder.getContext().getAuthentication());

    MockHttpServletRequest prefixSpoofRequest = new MockHttpServletRequest("POST", "/mcp-other");
    prefixSpoofRequest.addHeader("X-API-Key", "valid-key");
    filter.doFilter(prefixSpoofRequest, new MockHttpServletResponse(), mock(FilterChain.class));
    assertNull(SecurityContextHolder.getContext().getAuthentication());
  }
}

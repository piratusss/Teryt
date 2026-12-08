package pl.apiraszewski.app.teryt.ai.mcp;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "mcp.security.api-key=test-mcp-secret-key")
class SpatialMcpApiKeySecurityTestIT extends BaseIT {

  private static final String MCP_ACCEPT_HEADER = "application/json, text/event-stream";

  private static final String INITIALIZE_REQUEST_JSON = """
      {
        "jsonrpc": "2.0",
        "id": 1,
        "method": "initialize",
        "params": {
          "protocolVersion": "2025-03-26",
          "capabilities": {},
          "clientInfo": {
            "name": "api-key-test-client",
            "version": "1.0.0"
          }
        }
      }
      """;

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private ChatModel chatModel;

  @MockitoBean
  private EmbeddingModel embeddingModel;

  @Test
  void shouldAuthorizeMcpEndpointWithValidApiKeyHeaderOrBearerTokenAndDenyAdminEndpoints() throws Exception {
    // Missing API key -> 401
    mockMvc.perform(post("/mcp")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .content(INITIALIZE_REQUEST_JSON))
        .andExpect(status().isUnauthorized());

    // Wrong API key -> 401
    mockMvc.perform(post("/mcp")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header("X-API-Key", "invalid-key")
            .content(INITIALIZE_REQUEST_JSON))
        .andExpect(status().isUnauthorized());

    // Valid X-API-Key -> 200 OK
    mockMvc.perform(post("/mcp")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header("X-API-Key", "test-mcp-secret-key")
            .content(INITIALIZE_REQUEST_JSON))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("teryt-spatial-mcp")));

    // Valid Authorization: Bearer -> 200 OK
    mockMvc.perform(post("/mcp")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header(HttpHeaders.AUTHORIZATION, "Bearer test-mcp-secret-key")
            .content(INITIALIZE_REQUEST_JSON))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("teryt-spatial-mcp")));

    // Least privilege: valid MCP API key must NOT grant access to ADMIN endpoints
    mockMvc.perform(get("/api/admin/terc/reindex/status")
            .header("X-API-Key", "test-mcp-secret-key"))
        .andExpect(status().isUnauthorized());
  }
}

package pl.apiraszewski.app.teryt.ai.mcp;

import io.modelcontextprotocol.server.McpSyncServer;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.apiraszewski.app.teryt.BaseIT;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SpatialMcpServerTestIT extends BaseIT {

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
            "name": "teryt-integration-test-client",
            "version": "1.0.0"
          }
        }
      }
      """;

  private static final String INITIALIZED_NOTIFICATION_JSON = """
      {
        "jsonrpc": "2.0",
        "method": "notifications/initialized"
      }
      """;

  private static final String TOOLS_LIST_REQUEST_JSON = """
      {
        "jsonrpc": "2.0",
        "id": 2,
        "method": "tools/list",
        "params": {}
      }
      """;

  @Autowired
  private WebApplicationContext webApplicationContext;

  @Autowired
  private ToolCallbackProvider toolCallbackProvider;

  @Autowired
  private McpSyncServer mcpSyncServer;

  @Autowired
  private WebMvcStreamableServerTransportProvider streamableTransportProvider;

  @Autowired
  private McpServerProperties mcpServerProperties;

  @Autowired
  private McpServerStreamableHttpProperties streamableHttpProperties;

  @MockitoBean
  private ChatModel chatModel;

  @MockitoBean
  private EmbeddingModel embeddingModel;

  private MockMvc securedMockMvc() {
    return MockMvcBuilders.webAppContextSetup(webApplicationContext)
        .apply(springSecurity())
        .build();
  }

  @Test
  void contextShouldStartWithStreamableHttpMcpServerAndTercTools() {
    assertNotNull(mcpSyncServer);
    assertNotNull(streamableTransportProvider);
    assertEquals("teryt-spatial-mcp", mcpServerProperties.getName());
    assertEquals("1.7.0", mcpServerProperties.getVersion());
    assertEquals(McpServerProperties.ServerProtocol.STREAMABLE, mcpServerProperties.getProtocol());
    assertEquals("/mcp", streamableHttpProperties.getMcpEndpoint());

    ToolCallback[] callbacks = toolCallbackProvider.getToolCallbacks();
    assertEquals(15, callbacks.length);
    Set<String> names = Arrays.stream(callbacks)
        .map(cb -> cb.getToolDefinition().name())
        .collect(Collectors.toSet());
    assertEquals(
        Set.of("searchTercSemantic", "getUnitDetails", "findUnitsInRadius", "findAdjacentUnits",
            "rankUnits", "getUnitHistory", "verifyAddress",
            "searchLocalities", "searchStreets", "findPostalCodes", "searchCountries", "getRegisterHistory", "findRegisterChanges",
            "findAddressesNear", "getDatasets"),
        names
    );
  }

  @Test
  void mcpEndpointShouldRejectUnauthenticatedRequestsWhilePublicAiQueryRemainsAccessible() throws Exception {
    MockMvc mockMvc = securedMockMvc();

    mockMvc.perform(post("/mcp")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .content(INITIALIZE_REQUEST_JSON))
        .andExpect(status().isUnauthorized());

    mockMvc.perform(get("/mcp")
            .header("Accept", MediaType.TEXT_EVENT_STREAM_VALUE))
        .andExpect(status().isUnauthorized());

    // Public /api/ai/query remains separated and publicly reachable
    mockMvc.perform(post("/api/ai/query")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"question\":\"1465011\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.answer", containsString("Warszawa")));
  }

  @Test
  void mcpEndpointShouldReturnForbiddenForNonAdminUsers() throws Exception {
    securedMockMvc().perform(post("/mcp")
            .with(user("viewer").roles("USER"))
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .content(INITIALIZE_REQUEST_JSON))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminShouldInitializeListAndInvokeToolsOverStreamableHttpWithSafetyLimitsPreserved() throws Exception {
    MockMvc mockMvc = securedMockMvc();

    MvcResult initResult = mockMvc.perform(post("/mcp")
            .with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .content(INITIALIZE_REQUEST_JSON))
        .andExpect(status().isOk())
        .andExpect(header().exists("Mcp-Session-Id"))
        .andReturn();

    String sessionId = initResult.getResponse().getHeader("Mcp-Session-Id");
    String initBody = initResult.getResponse().getContentAsString();
    assertNotNull(sessionId);
    assertFalse(sessionId.isBlank());
    assertTrue(initBody.contains("teryt-spatial-mcp"), "Expected server name in initialize response: " + initBody);
    assertTrue(initBody.contains("1.7.0"), "Expected server version in initialize response: " + initBody);

    mockMvc.perform(post("/mcp")
            .with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header("Mcp-Session-Id", sessionId)
            .content(INITIALIZED_NOTIFICATION_JSON))
        .andExpect(status().isAccepted());

    MvcResult toolsListResult = mockMvc.perform(post("/mcp")
            .with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header("Mcp-Session-Id", sessionId)
            .content(TOOLS_LIST_REQUEST_JSON))
        .andExpect(status().isOk())
        .andReturn();

    String toolsListBody = toolsListResult.getResponse().getContentAsString();
    assertTrue(toolsListBody.contains("searchTercSemantic"), toolsListBody);
    assertTrue(toolsListBody.contains("getUnitDetails"), toolsListBody);
    assertTrue(toolsListBody.contains("findUnitsInRadius"), toolsListBody);
    assertTrue(toolsListBody.contains("findAdjacentUnits"), toolsListBody);

    // Invoke getUnitDetails over MCP protocol -> lightweight PostGIS DTO without raw geometry
    String callDetailsJson = """
        {
          "jsonrpc": "2.0",
          "id": 3,
          "method": "tools/call",
          "params": {
            "name": "getUnitDetails",
            "arguments": {
              "tercCode": "1465011"
            }
          }
        }
        """;
    MvcResult detailsResult = mockMvc.perform(post("/mcp")
            .with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header("Mcp-Session-Id", sessionId)
            .content(callDetailsJson))
        .andExpect(status().isOk())
        .andReturn();

    String detailsBody = detailsResult.getResponse().getContentAsString();
    assertTrue(detailsBody.contains("Warszawa"), detailsBody);
    assertTrue(detailsBody.contains("1465011"), detailsBody);
    assertTrue(detailsBody.contains("centroidLat"), detailsBody);
    assertFalse(detailsBody.contains("MultiPolygon"), "Raw GeoJSON geometry must never leak via MCP");
    assertFalse(detailsBody.contains("coordinates"), "Raw GeoJSON coordinates must never leak via MCP");

    // Verify safety limit: radiusKm > 100 must be rejected over MCP
    String oversizedRadiusCallJson = """
        {
          "jsonrpc": "2.0",
          "id": 4,
          "method": "tools/call",
          "params": {
            "name": "findUnitsInRadius",
            "arguments": {
              "tercCode": "1465011",
              "radiusKm": 150.0
            }
          }
        }
        """;
    MvcResult radiusResult = mockMvc.perform(post("/mcp")
            .with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header("Mcp-Session-Id", sessionId)
            .content(oversizedRadiusCallJson))
        .andExpect(status().isOk())
        .andReturn();

    String radiusBody = radiusResult.getResponse().getContentAsString();
    assertTrue(radiusBody.contains("100.0") || radiusBody.contains("\"isError\":true"), radiusBody);

    // Verify safety limit: query > 500 chars must be rejected over MCP
    String oversizedQueryCallJson = """
        {
          "jsonrpc": "2.0",
          "id": 5,
          "method": "tools/call",
          "params": {
            "name": "searchTercSemantic",
            "arguments": {
              "query": "%s"
            }
          }
        }
        """.formatted("a".repeat(501));
    MvcResult queryResult = mockMvc.perform(post("/mcp")
            .with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", MCP_ACCEPT_HEADER)
            .header("Mcp-Session-Id", sessionId)
            .content(oversizedQueryCallJson))
        .andExpect(status().isOk())
        .andReturn();

    String queryBody = queryResult.getResponse().getContentAsString();
    assertTrue(queryBody.contains("500") || queryBody.contains("\"isError\":true"), queryBody);
  }
}

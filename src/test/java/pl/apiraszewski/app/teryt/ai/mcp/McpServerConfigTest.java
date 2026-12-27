package pl.apiraszewski.app.teryt.ai.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import pl.apiraszewski.app.teryt.ai.tool.RegisterTools;
import pl.apiraszewski.app.teryt.ai.tool.TercDataTools;
import pl.apiraszewski.app.teryt.ai.tool.TercSpatialTools;
import pl.apiraszewski.app.teryt.border.domain.model.repository.TercSpatialRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@ExtendWith(MockitoExtension.class)
class McpServerConfigTest {

  @Mock
  private EmbeddingModel embeddingModel;

  @Mock
  private TercEmbeddingRepository tercEmbeddingRepository;

  @Mock
  private TercSpatialRepository tercSpatialRepository;

  @Mock
  private TercRepository tercRepository;

  @Mock
  private TercYearRepository tercYearRepository;

  @Test
  void shouldExposeAllDeterministicToolsViaToolCallbackProvider() {
    TercSpatialTools tools = new TercSpatialTools(
        embeddingModel,
        tercEmbeddingRepository,
        tercSpatialRepository,
        tercRepository,
        tercYearRepository
    );

    McpServerConfig config = new McpServerConfig();
    ToolCallbackProvider provider = config.terytSpatialToolCallbackProvider(tools, new TercDataTools(null, null, null),
        new RegisterTools(null, null, null, null, null, null));

    ToolCallback[] callbacks = provider.getToolCallbacks();
    assertEquals(15, callbacks.length);

    Set<String> toolNames = Arrays.stream(callbacks)
        .map(cb -> cb.getToolDefinition().name())
        .collect(Collectors.toSet());
    assertEquals(
        Set.of("searchTercSemantic", "getUnitDetails", "findUnitsInRadius", "findAdjacentUnits",
            "rankUnits", "getUnitHistory", "verifyAddress",
            "searchLocalities", "searchStreets", "findPostalCodes", "searchCountries", "getRegisterHistory", "findRegisterChanges",
            "findAddressesNear", "getDatasets"),
        toolNames
    );

    for (ToolCallback callback : callbacks) {
      assertNotNull(callback.getToolDefinition().description());
      assertFalse(callback.getToolDefinition().description().isBlank());
      assertNotNull(callback.getToolDefinition().inputSchema());
      assertFalse(callback.getToolDefinition().inputSchema().isBlank());
    }
  }
}

package pl.apiraszewski.app.teryt.ai.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import pl.apiraszewski.app.teryt.ai.tool.RegisterTools;
import pl.apiraszewski.app.teryt.ai.tool.SafeToolCallback;
import pl.apiraszewski.app.teryt.ai.tool.TercDataTools;
import pl.apiraszewski.app.teryt.ai.tool.TercSpatialTools;
import pl.apiraszewski.app.teryt.border.domain.model.repository.TercSpatialRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.time.Year;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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

  @Test
  void toolErrorsShouldNotShowInternalsButShouldExplainWrongParameters() {
    when(tercYearRepository.existsById(any(Year.class))).thenThrow(new IllegalStateException("SQL [SELECT * FROM secret_table]"));
    TercSpatialTools tools = new TercSpatialTools(embeddingModel, tercEmbeddingRepository, tercSpatialRepository, tercRepository, tercYearRepository);
    ToolCallback[] callbacks = new McpServerConfig().terytSpatialToolCallbackProvider(tools, new TercDataTools(null, null, null),
        new RegisterTools(null, null, null, null, null, null)).getToolCallbacks();

    assertFalse(errorOf(callbacks, "getUnitDetails", "{\"tercCode\":\"1465011\"}").contains("secret_table"));
    assertTrue(errorOf(callbacks, "findUnitsInRadius", "{\"tercCode\":\"1465011\",\"radiusKm\":500}").contains("radiusKm=500"));
    String wrongType = errorOf(callbacks, "findUnitsInRadius", "{\"tercCode\":\"1465011\",\"radiusKm\":\"abc\"}");
    assertEquals(SafeToolCallback.ERROR_MESSAGE, wrongType);
  }

  private static String errorOf(ToolCallback[] callbacks, String name, String input) {
    ToolCallback tool = Arrays.stream(callbacks).filter(callback -> callback.getToolDefinition().name().equals(name)).findFirst().orElseThrow();
    return assertThrows(RuntimeException.class, () -> tool.call(input)).getMessage();
  }
}

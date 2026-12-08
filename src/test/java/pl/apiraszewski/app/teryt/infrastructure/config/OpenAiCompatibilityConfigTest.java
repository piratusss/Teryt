package pl.apiraszewski.app.teryt.infrastructure.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiCompatibilityConfigTest {

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final OpenAiCompatibilityConfig.EmbeddingsUsageFallbackInterceptor interceptor =
      new OpenAiCompatibilityConfig.EmbeddingsUsageFallbackInterceptor(objectMapper);

  @Test
  void shouldInjectDefaultUsageWhenEmbeddingsResponseOmitsUsageField() throws Exception {
    String googleAiStudioPayload = """
        {"object":"list","model":"gemini-embedding-001","data":[{"object":"embedding","index":0,"embedding":[0.1,0.2]}]}
        """;

    String normalized = interceptor.normalizeEmbeddingsResponse(googleAiStudioPayload);
    JsonNode root = objectMapper.readTree(normalized);

    assertTrue(root.hasNonNull("usage"));
    assertEquals(0, root.get("usage").get("prompt_tokens").asInt());
    assertEquals(0, root.get("usage").get("total_tokens").asInt());
    assertEquals("gemini-embedding-001", root.get("model").asText());
  }

  @Test
  void shouldPreserveExistingUsageWhenProviderAlreadyReturnsIt() {
    String openAiPayload = """
        {"object":"list","model":"text-embedding-3-small","data":[],"usage":{"prompt_tokens":12,"total_tokens":12}}
        """;

    String normalized = interceptor.normalizeEmbeddingsResponse(openAiPayload);

    assertEquals(openAiPayload, normalized);
  }
}

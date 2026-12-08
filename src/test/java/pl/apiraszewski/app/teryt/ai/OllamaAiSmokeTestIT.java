package pl.apiraszewski.app.teryt.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.ollama.autoconfigure.OllamaChatProperties;
import org.springframework.ai.model.ollama.autoconfigure.OllamaThinkProperties;
import org.springframework.ai.vectorstore.pgvector.autoconfigure.PgVectorStoreAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.ActiveProfiles;

/**
 * Live AI smoke test verifying ChatClient (qwen3.5:9b, think=false) and EmbeddingModel (bge-m3, 1024 dims)
 * connectivity against Ollama configured in the `local` profile.
 *
 * <p>Excluded from default Maven test runs; run explicitly with:
 * {@code ./mvnw test -Dgroups=ai-smoke -Dsurefire.excludedGroups=}
 */
@Tag("ai-smoke")
@ActiveProfiles("local")
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    classes = OllamaAiSmokeTestIT.SmokeTestConfig.class
)
class OllamaAiSmokeTestIT {

  @Autowired
  private ChatClient.Builder chatClientBuilder;

  @Autowired
  private EmbeddingModel embeddingModel;

  @Autowired
  private OllamaChatProperties ollamaChatProperties;

  @Test
  void shouldVerifyLocalOllamaChatConfiguration() {
    assertEquals("qwen3.5:9b", ollamaChatProperties.getModel());
    assertEquals(0.0, ollamaChatProperties.getTemperature());
    assertEquals(8192, ollamaChatProperties.getNumCtx());
    assertEquals(OllamaThinkProperties.FALSE, ollamaChatProperties.getThink());
  }

  @Test
  void shouldConnectToOllamaViaChatClient() {
    ChatClient chatClient = chatClientBuilder.build();

    String response = chatClient.prompt()
        .user("Odpowiedz jednym słowem: OK")
        .call()
        .content();

    assertNotNull(response);
    assertFalse(response.isBlank(), "Expected non-blank response from Ollama ChatClient");
  }

  @Test
  void shouldGenerate1024DimEmbeddingViaOllama() {
    float[] embedding = embeddingModel.embed("Warszawa, województwo mazowieckie");

    assertNotNull(embedding);
    assertEquals(1024, embedding.length, "bge-m3 should produce 1024-dimensional embeddings");

    boolean hasNonZero = false;
    for (float v : embedding) {
      if (v != 0.0f) {
        hasNonZero = true;
        break;
      }
    }
    assertTrue(hasNonZero, "Expected non-zero embedding vector from bge-m3");
  }

  @Configuration
  @EnableAutoConfiguration(exclude = {
      DataSourceAutoConfiguration.class,
      HibernateJpaAutoConfiguration.class,
      FlywayAutoConfiguration.class,
      PgVectorStoreAutoConfiguration.class
  })
  static class SmokeTestConfig {
  }
}

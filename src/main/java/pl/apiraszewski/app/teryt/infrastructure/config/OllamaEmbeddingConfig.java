package pl.apiraszewski.app.teryt.infrastructure.config;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.model.ollama.autoconfigure.OllamaEmbeddingProperties;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import org.springframework.ai.ollama.management.ModelManagementOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Replaces the auto-configured embedding model when {@code ollama.embedding-num-gpu} is set, because Spring AI has no
 * property for it. With embeddings on the processor (0) the chat model can stay in the memory of the graphics card.
 */
@Configuration
@EnableConfigurationProperties(OllamaEmbeddingProperties.class)
public class OllamaEmbeddingConfig {

  @Bean
  @ConditionalOnProperty(name = "spring.ai.model.embedding", havingValue = "ollama", matchIfMissing = true)
  @ConditionalOnExpression("'${ollama.embedding-num-gpu:}' != ''")
  public OllamaEmbeddingModel ollamaEmbeddingModel(
      OllamaApi ollamaApi,
      OllamaEmbeddingProperties properties,
      @Value("${ollama.embedding-num-gpu}") int numGpu,
      ObjectProvider<ObservationRegistry> observationRegistry
  ) {
    OllamaEmbeddingOptions options = OllamaEmbeddingOptions.builder()
        .model(properties.getModel())
        .keepAlive(properties.getKeepAlive())
        .truncate(properties.getTruncate())
        .numGPU(numGpu)
        .build();
    return new ConfiguredOllamaEmbeddingModel(
        ollamaApi, options, observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP));
  }

  /**
   * Spring AI 2.1.0 drops the configured Ollama options when a request has only general ones,
   * and {@code embed(String)} always sends such a request.
   */
  private static final class ConfiguredOllamaEmbeddingModel extends OllamaEmbeddingModel {

    private final OllamaEmbeddingOptions options;

    private ConfiguredOllamaEmbeddingModel(OllamaApi api, OllamaEmbeddingOptions options, ObservationRegistry registry) {
      super(api, options, registry, ModelManagementOptions.defaults());
      this.options = options;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
      EmbeddingOptions requested = request.getOptions();
      boolean nothingRequested = requested == null || (!(requested instanceof OllamaEmbeddingOptions)
          && requested.getModel() == null && requested.getDimensions() == null);
      return super.call(nothingRequested ? new EmbeddingRequest(request.getInstructions(), options) : request);
    }
  }
}

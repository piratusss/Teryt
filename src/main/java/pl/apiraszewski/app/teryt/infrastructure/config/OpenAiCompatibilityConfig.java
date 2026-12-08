package pl.apiraszewski.app.teryt.infrastructure.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Compatibility interceptor for OpenAI-compatible cloud providers (such as Google AI Studio)
 * whose {@code /embeddings} responses omit the {@code usage} object required by Spring AI 2.1.0's
 * {@code OpenAiEmbeddingModel} / OpenAI Java SDK.
 */
@Configuration
@ConditionalOnClass(OpenAiHttpClientBuilderCustomizer.class)
public class OpenAiCompatibilityConfig {

  @Bean
  public OpenAiHttpClientBuilderCustomizer openAiCompatibilityHttpClientCustomizer(ObjectMapper objectMapper) {
    return builder -> builder.interceptor(new EmbeddingsUsageFallbackInterceptor(objectMapper));
  }

  static final class EmbeddingsUsageFallbackInterceptor implements Interceptor {

    private final ObjectMapper objectMapper;

    EmbeddingsUsageFallbackInterceptor(ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
      Response response = chain.proceed(chain.request());
      if (!response.isSuccessful() || !chain.request().url().encodedPath().endsWith("/embeddings")) {
        return response;
      }

      ResponseBody body = response.body();
      if (body == null) {
        return response;
      }

      MediaType contentType = body.contentType();
      String rawJson = body.string();
      String normalizedJson = normalizeEmbeddingsResponse(rawJson);

      return response.newBuilder()
          .body(ResponseBody.create(normalizedJson, contentType))
          .build();
    }

    String normalizeEmbeddingsResponse(String rawJson) {
      if (rawJson == null || rawJson.isBlank()) {
        return rawJson;
      }
      try {
        JsonNode root = objectMapper.readTree(rawJson);
        if (root instanceof ObjectNode objectNode && !objectNode.hasNonNull("usage")) {
          ObjectNode usage = objectNode.putObject("usage");
          usage.put("prompt_tokens", 0);
          usage.put("total_tokens", 0);
          return objectMapper.writeValueAsString(objectNode);
        }
      } catch (IOException ignored) {
        // Leave non-JSON or malformed payloads untouched for upstream SDK error handling.
      }
      return rawJson;
    }
  }
}

package pl.apiraszewski.app.teryt.infrastructure.config;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.ollama.autoconfigure.OllamaApiAutoConfiguration;
import org.springframework.ai.model.ollama.autoconfigure.OllamaEmbeddingAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OllamaEmbeddingConfigTest {

  private final AtomicReference<String> requestBody = new AtomicReference<>();
  private HttpServer ollama;
  private ApplicationContextRunner runner;

  @BeforeEach
  void startOllamaStub() throws IOException {
    ollama = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    ollama.createContext("/api/embed", exchange -> {
      requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
      byte[] response = "{\"model\":\"bge-m3\",\"embeddings\":[[0.5,0.25]]}".getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, response.length);
      exchange.getResponseBody().write(response);
      exchange.close();
    });
    ollama.start();
    runner = new ApplicationContextRunner()
        .withUserConfiguration(OllamaEmbeddingConfig.class)
        .withConfiguration(AutoConfigurations.of(OllamaApiAutoConfiguration.class, OllamaEmbeddingAutoConfiguration.class))
        .withPropertyValues(
            "spring.ai.ollama.base-url=http://" + ollama.getAddress().getAddress().getHostAddress() + ":" + ollama.getAddress().getPort(),
            "spring.ai.ollama.embedding.model=bge-m3");
  }

  @AfterEach
  void stopOllamaStub() {
    ollama.stop(0);
  }

  @Test
  void sendsConfiguredNumberOfGpuLayers() {
    runner.withPropertyValues("ollama.embedding-num-gpu=0").run(context -> {
      assertArrayEquals(new float[]{0.5f, 0.25f}, context.getBean(EmbeddingModel.class).embed("Karpacz"));
      assertTrue(requestBody.get().contains("\"num_gpu\":0"), requestBody.get());
      assertTrue(requestBody.get().contains("\"model\":\"bge-m3\""), requestBody.get());
    });
  }

  @Test
  void leavesTheChoiceToOllamaByDefault() {
    runner.withPropertyValues("ollama.embedding-num-gpu=").run(context -> {
      context.getBean(EmbeddingModel.class).embed("Karpacz");
      assertFalse(requestBody.get().contains("num_gpu"), requestBody.get());
    });
  }

  @Test
  void doesNotAddAnOllamaModelForOtherProviders() {
    runner.withPropertyValues("ollama.embedding-num-gpu=0", "spring.ai.model.embedding=openai")
        .run(context -> assertEquals(0, context.getBeansOfType(EmbeddingModel.class).size()));
  }
}

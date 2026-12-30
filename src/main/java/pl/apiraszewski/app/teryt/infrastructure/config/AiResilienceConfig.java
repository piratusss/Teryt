package pl.apiraszewski.app.teryt.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedTimeLimiterMetrics;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Configures Resilience4j {@link CircuitBreaker} and {@link TimeLimiter} for the Spatial AI LLM layer,
 * binds their state and call metrics to Micrometer/Prometheus, and optionally exposes a hybrid local Ollama
 * {@code fallbackChatModel} bean.
 */
@Configuration
@EnableConfigurationProperties(AiResilienceProperties.class)
public class AiResilienceConfig {

  public static final String SPATIAL_AI_LLM_INSTANCE = "spatialAiLlm";
  public static final String FALLBACK_CHAT_MODEL_BEAN = "fallbackChatModel";
  public static final String LLM_EXECUTOR_BEAN = "spatialAiLlmExecutor";

  @Bean
  public CircuitBreakerRegistry spatialAiCircuitBreakerRegistry(
      AiResilienceProperties properties,
      MeterRegistry meterRegistry
  ) {
    AiResilienceProperties.CircuitBreakerProperties cbProps = properties.getCircuitBreaker();
    int slidingWindowSize = Math.max(1, cbProps.getSlidingWindowSize());
    int minimumCalls = Math.min(slidingWindowSize, Math.max(1, cbProps.getMinimumNumberOfCalls()));

    CircuitBreakerConfig config = CircuitBreakerConfig.custom()
        .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
        .slidingWindowSize(slidingWindowSize)
        .minimumNumberOfCalls(minimumCalls)
        .failureRateThreshold(cbProps.getFailureRateThreshold())
        .waitDurationInOpenState(cbProps.getWaitDurationInOpenState())
        .permittedNumberOfCallsInHalfOpenState(Math.max(1, cbProps.getPermittedNumberOfCallsInHalfOpenState()))
        .automaticTransitionFromOpenToHalfOpenEnabled(cbProps.isAutomaticTransitionFromOpenToHalfOpenEnabled())
        .build();

    CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(config);
    registry.circuitBreaker(SPATIAL_AI_LLM_INSTANCE, config);
    TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(registry).bindTo(meterRegistry);
    return registry;
  }

  @Bean(SPATIAL_AI_LLM_INSTANCE)
  public CircuitBreaker spatialAiLlmCircuitBreaker(CircuitBreakerRegistry spatialAiCircuitBreakerRegistry) {
    return spatialAiCircuitBreakerRegistry.circuitBreaker(SPATIAL_AI_LLM_INSTANCE);
  }

  @Bean
  public TimeLimiterRegistry spatialAiTimeLimiterRegistry(
      AiResilienceProperties properties,
      MeterRegistry meterRegistry
  ) {
    AiResilienceProperties.TimeoutProperties timeoutProps = properties.getTimeout();
    TimeLimiterConfig config = TimeLimiterConfig.custom()
        .timeoutDuration(timeoutProps.getDuration())
        .cancelRunningFuture(timeoutProps.isCancelRunningFuture())
        .build();

    TimeLimiterRegistry registry = TimeLimiterRegistry.of(config);
    registry.timeLimiter(SPATIAL_AI_LLM_INSTANCE, config);
    TaggedTimeLimiterMetrics.ofTimeLimiterRegistry(registry).bindTo(meterRegistry);
    return registry;
  }

  @Bean("spatialAiLlmTimeLimiter")
  public TimeLimiter spatialAiLlmTimeLimiter(TimeLimiterRegistry spatialAiTimeLimiterRegistry) {
    return spatialAiTimeLimiterRegistry.timeLimiter(SPATIAL_AI_LLM_INSTANCE);
  }

  @Bean(name = LLM_EXECUTOR_BEAN, destroyMethod = "close")
  public ExecutorService spatialAiLlmExecutor() {
    return Executors.newVirtualThreadPerTaskExecutor();
  }

  /**
   * Optional hybrid fallback {@link ChatModel} backed by local Ollama when cloud LLM fails
   * or the {@code spatialAiLlm} circuit breaker is open.
   *
   * <p>Marked {@code defaultCandidate = false} so Spring AI's {@code ChatClientAutoConfiguration}
   * continues to inject the primary {@link ChatModel} unambiguously while {@code SpatialAiOrchestrator}
   * selects this bean explicitly via {@code @Qualifier("fallbackChatModel")}.
   */
  @Bean(name = FALLBACK_CHAT_MODEL_BEAN, defaultCandidate = false)
  @ConditionalOnClass(OllamaChatModel.class)
  @ConditionalOnProperty(name = "ai.resilience.ollama-fallback-enabled", havingValue = "true")
  @ConditionalOnMissingBean(name = FALLBACK_CHAT_MODEL_BEAN)
  public ChatModel fallbackOllamaChatModel(
      OllamaProperties ollamaProperties,
      AiResilienceProperties resilienceProperties
  ) {
    OllamaApi ollamaApi = OllamaApi.builder()
        .baseUrl(ollamaProperties.getBaseUrl())
        .build();
    OllamaChatOptions options = OllamaChatOptions.builder()
        .model(resilienceProperties.getFallbackOllamaModel())
        .temperature(0.0)
        .numCtx(8192)
        .numPredict(resilienceProperties.getFallbackMaxOutputTokens())
        .disableThinking()
        .build();
    return OllamaChatModel.builder()
        .ollamaApi(ollamaApi)
        .options(options)
        .build();
  }
}

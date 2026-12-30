package pl.apiraszewski.app.teryt.infrastructure.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.composite.CompositeMeterRegistry;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

/**
 * Dedicated LLMOps and FinOps Micrometer metrics component for the Spatial AI layer.
 *
 * <p>Exposes Prometheus-compatible metrics under {@code /actuator/prometheus}:
 * <ul>
 *   <li>{@code teryt_ai_requests_total{outcome, path}} — request counter by outcome and execution path,</li>
 *   <li>{@code teryt_ai_guardrail_blocks_total{layer}} — security/safety block counter (input, output, rate_limit),</li>
 *   <li>{@code teryt_ai_tool_calls_total{tool}} — deterministic {@code @Tool} invocation counter,</li>
 *   <li>{@code teryt_ai_query_duration_seconds{path}} — query latency timer publishing p50, p95, and p99 percentiles,</li>
 *   <li>{@code teryt_ai_tokens_total{type}} — prompt/completion token counter recorded when provider usage is present.</li>
 * </ul>
 */
@Component
public class SpatialAiMetrics {

  public static final String METRIC_REQUESTS = "teryt_ai_requests_total";
  public static final String METRIC_GUARDRAIL_BLOCKS = "teryt_ai_guardrail_blocks_total";
  public static final String METRIC_TOOL_CALLS = "teryt_ai_tool_calls_total";
  public static final String METRIC_QUERY_DURATION = "teryt_ai_query_duration_seconds";
  public static final String METRIC_TOKENS = "teryt_ai_tokens_total";

  public static final String TAG_OUTCOME = "outcome";
  public static final String TAG_PATH = "path";
  public static final String TAG_LAYER = "layer";
  public static final String TAG_TOOL = "tool";
  public static final String TAG_TYPE = "type";

  public static final String OUTCOME_SUCCESS = "success";
  public static final String OUTCOME_INPUT_BLOCKED = "input_blocked";
  public static final String OUTCOME_OUTPUT_BLOCKED = "output_blocked";
  /** The model answered without calling any tool. */
  public static final String OUTCOME_NO_REGISTER_DATA = "no_register_data";
  public static final String OUTCOME_RATE_LIMITED = "rate_limited";
  public static final String OUTCOME_ERROR = "error";

  public static final String PATH_LLM = "llm";
  public static final String PATH_FAST_PATH = "fast_path";
  public static final String PATH_CACHE = "cache";

  public static final String LAYER_INPUT = "input";
  public static final String LAYER_OUTPUT = "output";
  public static final String LAYER_RATE_LIMIT = "rate_limit";

  public static final String TOKEN_TYPE_PROMPT = "prompt";
  public static final String TOKEN_TYPE_COMPLETION = "completion";

  public static final double[] DURATION_PERCENTILES = {0.5, 0.95, 0.99};

  private final MeterRegistry meterRegistry;
  private final ConcurrentMap<String, Timer> durationTimers = new ConcurrentHashMap<>();

  public SpatialAiMetrics(MeterRegistry meterRegistry) {
    this.meterRegistry = Objects.requireNonNull(meterRegistry, "meterRegistry must not be null");
  }

  /**
   * Creates a zero-overhead no-op instance backed by an empty {@link CompositeMeterRegistry}.
   * Useful for standalone unit tests that do not assert on Micrometer metrics.
   */
  public static SpatialAiMetrics noop() {
    return new SpatialAiMetrics(new CompositeMeterRegistry());
  }

  public void recordRequest(String outcome, String path) {
    Counter.builder(METRIC_REQUESTS)
        .description("Total Spatial AI requests partitioned by outcome and execution path")
        .tag(TAG_OUTCOME, outcome)
        .tag(TAG_PATH, path)
        .register(meterRegistry)
        .increment();
  }

  public void recordGuardrailBlock(String layer) {
    Counter.builder(METRIC_GUARDRAIL_BLOCKS)
        .description("Total Spatial AI requests blocked by input/output guardrails or rate limiter")
        .tag(TAG_LAYER, layer)
        .register(meterRegistry)
        .increment();
  }

  public void recordToolCall(String toolName) {
    if (toolName == null || toolName.isBlank()) {
      return;
    }
    Counter.builder(METRIC_TOOL_CALLS)
        .description("Total deterministic Spatial AI tool invocations")
        .tag(TAG_TOOL, toolName)
        .register(meterRegistry)
        .increment();
  }

  public void recordQueryDuration(String path, long durationNanos) {
    long safeNanos = Math.max(0L, durationNanos);
    durationTimers.computeIfAbsent(path, key ->
        Timer.builder(METRIC_QUERY_DURATION)
            .description("Spatial AI query execution latency by path")
            .tag(TAG_PATH, key)
            .publishPercentiles(DURATION_PERCENTILES)
            .register(meterRegistry)
    ).record(safeNanos, TimeUnit.NANOSECONDS);
  }

  public void recordTokenUsage(Usage usage) {
    if (usage == null) {
      return;
    }
    Integer promptTokens = usage.getPromptTokens();
    if (promptTokens != null && promptTokens > 0) {
      recordTokens(TOKEN_TYPE_PROMPT, promptTokens);
    }
    Integer completionTokens = usage.getCompletionTokens();
    if (completionTokens != null && completionTokens > 0) {
      recordTokens(TOKEN_TYPE_COMPLETION, completionTokens);
    }
  }

  public void recordTokens(String type, long count) {
    if (count <= 0L || type == null || type.isBlank()) {
      return;
    }
    Counter.builder(METRIC_TOKENS)
        .description("Total LLM prompt and completion tokens consumed by Spatial AI")
        .tag(TAG_TYPE, type)
        .register(meterRegistry)
        .increment(count);
  }
}

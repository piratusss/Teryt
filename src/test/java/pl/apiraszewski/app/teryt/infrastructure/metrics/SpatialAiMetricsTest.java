package pl.apiraszewski.app.teryt.infrastructure.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.metadata.EmptyUsage;

import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpatialAiMetricsTest {

  @Test
  void shouldRecordCountersTimerPercentilesAndTokenUsageInSimpleMeterRegistry() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    SpatialAiMetrics metrics = new SpatialAiMetrics(registry);

    metrics.recordRequest(SpatialAiMetrics.OUTCOME_SUCCESS, SpatialAiMetrics.PATH_LLM);
    metrics.recordRequest(SpatialAiMetrics.OUTCOME_SUCCESS, SpatialAiMetrics.PATH_CACHE);
    metrics.recordRequest(SpatialAiMetrics.OUTCOME_INPUT_BLOCKED, SpatialAiMetrics.PATH_LLM);
    metrics.recordRequest(SpatialAiMetrics.OUTCOME_OUTPUT_BLOCKED, SpatialAiMetrics.PATH_LLM);
    metrics.recordRequest(SpatialAiMetrics.OUTCOME_RATE_LIMITED, SpatialAiMetrics.PATH_LLM);
    metrics.recordRequest(SpatialAiMetrics.OUTCOME_ERROR, SpatialAiMetrics.PATH_LLM);

    metrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_INPUT);
    metrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_OUTPUT);
    metrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_RATE_LIMIT);

    metrics.recordToolCall("searchTercSemantic");
    metrics.recordToolCall("getUnitDetails");
    metrics.recordToolCall("findUnitsInRadius");
    metrics.recordToolCall("findAdjacentUnits");

    metrics.recordQueryDuration(SpatialAiMetrics.PATH_LLM, TimeUnit.MILLISECONDS.toNanos(125));
    metrics.recordQueryDuration(SpatialAiMetrics.PATH_FAST_PATH, TimeUnit.MILLISECONDS.toNanos(15));
    metrics.recordQueryDuration(SpatialAiMetrics.PATH_CACHE, TimeUnit.MILLISECONDS.toNanos(2));

    metrics.recordTokenUsage(new DefaultUsage(320, 85, 405));

    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_REQUESTS,
        SpatialAiMetrics.TAG_OUTCOME, SpatialAiMetrics.OUTCOME_SUCCESS,
        SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_LLM));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_REQUESTS,
        SpatialAiMetrics.TAG_OUTCOME, SpatialAiMetrics.OUTCOME_SUCCESS,
        SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_CACHE));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_REQUESTS,
        SpatialAiMetrics.TAG_OUTCOME, SpatialAiMetrics.OUTCOME_INPUT_BLOCKED,
        SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_LLM));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_REQUESTS,
        SpatialAiMetrics.TAG_OUTCOME, SpatialAiMetrics.OUTCOME_OUTPUT_BLOCKED,
        SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_LLM));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_REQUESTS,
        SpatialAiMetrics.TAG_OUTCOME, SpatialAiMetrics.OUTCOME_RATE_LIMITED,
        SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_LLM));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_REQUESTS,
        SpatialAiMetrics.TAG_OUTCOME, SpatialAiMetrics.OUTCOME_ERROR,
        SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_LLM));

    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_GUARDRAIL_BLOCKS,
        SpatialAiMetrics.TAG_LAYER, SpatialAiMetrics.LAYER_INPUT));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_GUARDRAIL_BLOCKS,
        SpatialAiMetrics.TAG_LAYER, SpatialAiMetrics.LAYER_OUTPUT));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_GUARDRAIL_BLOCKS,
        SpatialAiMetrics.TAG_LAYER, SpatialAiMetrics.LAYER_RATE_LIMIT));

    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_TOOL_CALLS,
        SpatialAiMetrics.TAG_TOOL, "searchTercSemantic"));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_TOOL_CALLS,
        SpatialAiMetrics.TAG_TOOL, "getUnitDetails"));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_TOOL_CALLS,
        SpatialAiMetrics.TAG_TOOL, "findUnitsInRadius"));
    assertEquals(1.0, counterCount(registry, SpatialAiMetrics.METRIC_TOOL_CALLS,
        SpatialAiMetrics.TAG_TOOL, "findAdjacentUnits"));

    Timer llmTimer = registry.find(SpatialAiMetrics.METRIC_QUERY_DURATION)
        .tag(SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_LLM)
        .timer();
    assertNotNull(llmTimer);
    assertEquals(1L, llmTimer.count());
    Set<Double> publishedPercentiles = Arrays.stream(llmTimer.takeSnapshot().percentileValues())
        .map(ValueAtPercentile::percentile)
        .collect(Collectors.toSet());
    assertEquals(Set.of(0.5, 0.95, 0.99), publishedPercentiles);

    assertEquals(320.0, counterCount(registry, SpatialAiMetrics.METRIC_TOKENS,
        SpatialAiMetrics.TAG_TYPE, SpatialAiMetrics.TOKEN_TYPE_PROMPT));
    assertEquals(85.0, counterCount(registry, SpatialAiMetrics.METRIC_TOKENS,
        SpatialAiMetrics.TAG_TYPE, SpatialAiMetrics.TOKEN_TYPE_COMPLETION));
  }

  @Test
  void shouldSkipTokenCountersWhenUsageIsNullOrZero() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    SpatialAiMetrics metrics = new SpatialAiMetrics(registry);

    metrics.recordTokenUsage(null);
    metrics.recordTokenUsage(new EmptyUsage());
    metrics.recordTokenUsage(new DefaultUsage(0, 0, 0));

    assertNull(registry.find(SpatialAiMetrics.METRIC_TOKENS).counter());
  }

  @Test
  void shouldExposeExactMetricNamesAndQuantilesInPrometheusExpositionFormat() {
    PrometheusMeterRegistry prometheusRegistry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
    SpatialAiMetrics metrics = new SpatialAiMetrics(prometheusRegistry);

    metrics.recordRequest(SpatialAiMetrics.OUTCOME_SUCCESS, SpatialAiMetrics.PATH_LLM);
    metrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_OUTPUT);
    metrics.recordToolCall("findAdjacentUnits");
    metrics.recordQueryDuration(SpatialAiMetrics.PATH_LLM, TimeUnit.MILLISECONDS.toNanos(250));
    metrics.recordTokenUsage(new DefaultUsage(100, 40, 140));

    String scrape = prometheusRegistry.scrape();

    assertTrue(scrape.contains("teryt_ai_requests_total{outcome=\"success\",path=\"llm\"} 1.0"), scrape);
    assertTrue(scrape.contains("teryt_ai_guardrail_blocks_total{layer=\"output\"} 1.0"), scrape);
    assertTrue(scrape.contains("teryt_ai_tool_calls_total{tool=\"findAdjacentUnits\"} 1.0"), scrape);
    assertTrue(scrape.contains("teryt_ai_query_duration_seconds{path=\"llm\",quantile=\"0.5\"}"), scrape);
    assertTrue(scrape.contains("teryt_ai_query_duration_seconds{path=\"llm\",quantile=\"0.95\"}"), scrape);
    assertTrue(scrape.contains("teryt_ai_query_duration_seconds{path=\"llm\",quantile=\"0.99\"}"), scrape);
    assertTrue(scrape.contains("teryt_ai_tokens_total{type=\"prompt\"} 100.0"), scrape);
    assertTrue(scrape.contains("teryt_ai_tokens_total{type=\"completion\"} 40.0"), scrape);

    assertFalse(scrape.contains("_total_total"), scrape);
    assertFalse(scrape.contains("_seconds_seconds"), scrape);
  }

  private static double counterCount(SimpleMeterRegistry registry, String name, String... tags) {
    Counter counter = registry.find(name).tags(tags).counter();
    assertNotNull(counter, "Expected counter " + name + " with tags " + Arrays.toString(tags));
    return counter.count();
  }
}

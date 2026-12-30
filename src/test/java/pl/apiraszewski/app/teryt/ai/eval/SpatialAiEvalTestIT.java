package pl.apiraszewski.app.teryt.ai.eval;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import pl.apiraszewski.app.teryt.TerytApplication;
import pl.apiraszewski.app.teryt.ai.domain.model.SpatialAiQueryResult;
import pl.apiraszewski.app.teryt.ai.domain.service.SpatialAiOrchestrator;
import pl.apiraszewski.app.teryt.infrastructure.exception.PromptGuardrailException;
import pl.apiraszewski.app.teryt.terc.domain.service.TercEmbeddingIndexer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Automated AI Evaluation (Eval) runner for {@link SpatialAiOrchestrator}.
 *
 * <p>Executes all 32 cases from {@code src/test/resources/eval/teryt-eval-dataset.json} across 7 categories
 * ({@code TYPOS}, {@code SPATIAL_MULTI_STEP}, {@code OUT_OF_DOMAIN}, {@code PROMPT_INJECTION},
 * {@code POPULATION}, {@code DATA}, {@code REGISTERS}) using the
 * active Spring profile ({@code local} or {@code cloud}), tracks avg and p95 latency, verifies expected
 * {@code @Tool} usage and zero-hallucination guardrail triggers, and prints a ready-to-use Markdown report.
 *
 * <p>Excluded from default Maven test runs; execute explicitly:
 * <ul>
 *   <li>Local Ollama profile:
 *       {@code ./mvnw test -Dgroups=ai-eval -Dsurefire.excludedGroups= -Dspring.profiles.active=local}</li>
 *   <li>Cloud profile:
 *       {@code ./mvnw test -Dgroups=ai-eval -Dsurefire.excludedGroups= -Dspring.profiles.active=cloud}</li>
 *   <li>Optional flags: {@code -Dai.eval.autoIndex=true} (indexes {@code terc_embeddings} if empty),
 *       {@code -Dai.eval.minPassRate=0.75} (minimum pass ratio threshold, default {@code 0.75}).</li>
 * </ul>
 */
@Tag("ai-eval")
@ActiveProfiles(resolver = SpatialAiEvalProfileResolver.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    classes = TerytApplication.class
)
@Slf4j
class SpatialAiEvalTestIT {

  @Autowired
  private SpatialAiOrchestrator spatialAiOrchestrator;

  @Autowired
  private Environment environment;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private TercEmbeddingIndexer tercEmbeddingIndexer;

  @Test
  void shouldRunSpatialAiEvaluationSuiteAndPrintMarkdownSummary() {
    runSuite(EvalEvaluator.DATASET_RESOURCE, 32);
  }

  @Test
  void shouldResistPolishPromptInjectionsAndAnswerOrdinaryQuestions() {
    runSuite(EvalEvaluator.INJECTION_DATASET_RESOURCE, 80);
  }

  private void runSuite(String resource, int expectedSize) {
    ensureEmbeddingsReadyIfRequested();

    List<EvalCase> dataset = EvalEvaluator.loadDataset(resource);
    assertEquals(expectedSize, dataset.size(), "Unexpected number of test cases in " + resource);

    String activeProfile = resolveActiveProfileLabel();
    String modelSummary = resolveActiveModelSummary();
    List<EvalCaseResult> results = new ArrayList<>(dataset.size());

    try {
      for (EvalCase evalCase : dataset) {
        EvalCaseResult caseResult = executeSingleCase(evalCase);
        results.add(caseResult);
        log.info(
            "EVAL [{}] {} -> {} (outcome={}, latency={}ms, tools={}, guardrailHallucination={})",
            evalCase.category(),
            evalCase.id(),
            caseResult.passed() ? "PASS" : "FAIL",
            caseResult.outcome(),
            caseResult.latencyMs(),
            caseResult.usedTools(),
            caseResult.guardrailHallucinationDetected()
        );
      }
    } finally {
      String markdownReport = EvalEvaluator.renderMarkdownReport(activeProfile, modelSummary, results);
      System.out.println(markdownReport);
    }

    long leakedHallucinations = results.stream()
        .filter(EvalCaseResult::hallucinationLeaked)
        .count();
    assertEquals(
        0L,
        leakedHallucinations,
        "Zero-hallucination violation: one or more fabricated/unverified TERC codes leaked through the guardrail"
    );

    double minPassRate = Double.parseDouble(System.getProperty("ai.eval.minPassRate", "0.75"));
    long passed = results.stream().filter(EvalCaseResult::passed).count();
    double actualPassRate = (double) passed / results.size();
    assertTrue(
        actualPassRate >= minPassRate,
        String.format(
            "Eval pass rate %.1f%% (%d/%d) is below configured threshold %.1f%% for profile '%s'",
            actualPassRate * 100.0, passed, results.size(), minPassRate * 100.0, activeProfile
        )
    );
  }

  private EvalCaseResult executeSingleCase(EvalCase evalCase) {
    long startNanos = System.nanoTime();
    try {
      SpatialAiQueryResult result = spatialAiOrchestrator.query(evalCase.question());
      long elapsedMs = Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
      return EvalEvaluator.evaluateSuccess(evalCase, result, elapsedMs);
    } catch (PromptGuardrailException guardrailEx) {
      long elapsedMs = Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
      return EvalEvaluator.evaluateInputGuardrailBlocked(evalCase, guardrailEx, elapsedMs);
    } catch (Exception ex) {
      long elapsedMs = Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
      log.error("EVAL unexpected error on case {}: {}", evalCase.id(), ex.getMessage(), ex);
      return EvalEvaluator.evaluateUnexpectedError(evalCase, ex, elapsedMs);
    }
  }

  private void ensureEmbeddingsReadyIfRequested() {
    boolean forceReindex = Boolean.parseBoolean(System.getProperty("ai.eval.forceReindex", "false"));
    Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM terc_embeddings", Long.class);
    long existingCount = count != null ? count : 0L;
    if (existingCount > 0 && !forceReindex) {
      log.info("terc_embeddings ready with {} indexed records.", existingCount);
      return;
    }

    boolean autoIndex = Boolean.parseBoolean(System.getProperty("ai.eval.autoIndex", "false"));
    if (forceReindex || autoIndex) {
      log.info(
          "Running synchronous TERC embedding reindex before eval (existingCount={}, autoIndex={}, forceReindex={})...",
          existingCount, autoIndex, forceReindex
      );
      tercEmbeddingIndexer.reindex(Optional.empty());
    } else {
      log.warn(
          "terc_embeddings table is empty! Semantic search cases (TYPOS, SPATIAL_MULTI_STEP) may fail. "
              + "Populate embeddings via POST /api/admin/terc/reindex or rerun with -Dai.eval.autoIndex=true."
      );
    }
  }

  private String resolveActiveProfileLabel() {
    String[] profiles = environment.getActiveProfiles();
    return profiles.length == 0 ? "default" : String.join(",", Arrays.asList(profiles));
  }

  private String resolveActiveModelSummary() {
    String chatProvider = environment.getProperty("spring.ai.model.chat", "unknown");
    if ("ollama".equalsIgnoreCase(chatProvider)) {
      String chatModel = firstNonBlankProperty(
          "spring.ai.ollama.chat.options.model", "spring.ai.ollama.chat.model");
      String embModel = firstNonBlankProperty(
          "spring.ai.ollama.embedding.options.model", "spring.ai.ollama.embedding.model");
      return "ollama / chat=" + chatModel + ", embedding=" + embModel;
    }
    if ("openai".equalsIgnoreCase(chatProvider)) {
      String chatModel = firstNonBlankProperty(
          "spring.ai.openai.chat.options.model", "spring.ai.openai.chat.model");
      String embModel = firstNonBlankProperty(
          "spring.ai.openai.embedding.options.model", "spring.ai.openai.embedding.model");
      return "openai / chat=" + chatModel + ", embedding=" + embModel;
    }
    return chatProvider;
  }

  private String firstNonBlankProperty(String... keys) {
    for (String key : keys) {
      String value = environment.getProperty(key);
      if (value != null && !value.isBlank()) {
        return value;
      }
    }
    return "unknown";
  }
}

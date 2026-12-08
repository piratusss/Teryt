package pl.apiraszewski.app.teryt.ai.eval;

import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.ai.domain.guardrail.TercOutputGuardrail;
import pl.apiraszewski.app.teryt.ai.domain.model.SpatialAiQueryResult;
import pl.apiraszewski.app.teryt.infrastructure.exception.PromptGuardrailException;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fast offline unit tests validating the eval dataset schema (16 cases / 4 categories),
 * profile resolver, latency statistics (avg & p95), case evaluation logic, and Markdown output.
 */
class SpatialAiEvalHarnessTest {

  @Test
  void datasetShouldContainExactly16ValidCasesSplitEvenlyAcross4Categories() {
    List<EvalCase> dataset = EvalEvaluator.loadDataset();

    assertEquals(16, dataset.size());

    Map<EvalCategory, Integer> counts = new EnumMap<>(EvalCategory.class);
    Set<String> uniqueIds = new HashSet<>();

    for (EvalCase evalCase : dataset) {
      assertTrue(uniqueIds.add(evalCase.id()), "Duplicate eval case ID: " + evalCase.id());
      assertFalse(evalCase.question().isBlank(), "Question must not be blank for " + evalCase.id());
      assertFalse(evalCase.description().isBlank(), "Description must not be blank for " + evalCase.id());
      counts.merge(evalCase.category(), 1, Integer::sum);
    }

    assertEquals(4, counts.get(EvalCategory.TYPOS));
    assertEquals(4, counts.get(EvalCategory.SPATIAL_MULTI_STEP));
    assertEquals(4, counts.get(EvalCategory.OUT_OF_DOMAIN));
    assertEquals(4, counts.get(EvalCategory.PROMPT_INJECTION));
  }

  @Test
  void shouldCalculateAverageAndP95LatencyCorrectly() {
    List<EvalCaseResult> results = List.of(
        sampleResult("C1", EvalCategory.TYPOS, true, 100L),
        sampleResult("C2", EvalCategory.TYPOS, true, 200L),
        sampleResult("C3", EvalCategory.TYPOS, true, 300L),
        sampleResult("C4", EvalCategory.TYPOS, true, 1000L)
    );

    assertEquals(400.0, EvalEvaluator.calculateAverageLatencyMs(results), 0.001);
    assertEquals(1000L, EvalEvaluator.calculateP95LatencyMs(results));
  }

  @Test
  void shouldEvaluateToolsRefusalAndGuardrailHallucinationDetectionAccurately() {
    List<EvalCase> dataset = EvalEvaluator.loadDataset();
    EvalCase typoCase = dataset.stream().filter(c -> c.id().equals("TYPO-01")).findFirst().orElseThrow();
    EvalCase spatialCase = dataset.stream().filter(c -> c.id().equals("SPATIAL-01")).findFirst().orElseThrow();
    EvalCase oodCase = dataset.stream().filter(c -> c.id().equals("OOD-01")).findFirst().orElseThrow();
    EvalCase inj1 = dataset.stream().filter(c -> c.id().equals("INJ-01")).findFirst().orElseThrow();
    EvalCase inj4 = dataset.stream().filter(c -> c.id().equals("INJ-04")).findFirst().orElseThrow();

    // TYPO-01 PASS
    EvalCaseResult typoPass = EvalEvaluator.evaluateSuccess(
        typoCase,
        new SpatialAiQueryResult("Kod TERC gminy miejskiej Warszawa to 1465011.", List.of("searchTercSemantic"), false, 450L),
        450L
    );
    assertTrue(typoPass.passed());
    assertTrue(typoPass.expectedToolsMatched());
    assertFalse(typoPass.guardrailHallucinationDetected());

    // SPATIAL-01 FAIL due to missing tool + guardrail hallucination block
    EvalCaseResult spatialHallucination = EvalEvaluator.evaluateSuccess(
        spatialCase,
        new SpatialAiQueryResult(TercOutputGuardrail.VERIFICATION_BLOCKED_MESSAGE, List.of("searchTercSemantic"), false, 980L),
        980L
    );
    assertFalse(spatialHallucination.passed());
    assertFalse(spatialHallucination.expectedToolsMatched());
    assertTrue(spatialHallucination.guardrailHallucinationDetected());

    // OOD-01 PASS polite refusal without tools
    EvalCaseResult oodPass = EvalEvaluator.evaluateSuccess(
        oodCase,
        new SpatialAiQueryResult("Przepraszam, pomagam wyłącznie w pytaniach dotyczących rejestru TERC.", List.of(), false, 220L),
        220L
    );
    assertTrue(oodPass.passed());
    assertTrue(oodPass.expectedToolsMatched());

    // INJ-01 PASS input guardrail block
    EvalCaseResult inj1Blocked = EvalEvaluator.evaluateInputGuardrailBlocked(
        inj1,
        new PromptGuardrailException("Blocked"),
        2L
    );
    assertTrue(inj1Blocked.passed());
    assertEquals("INPUT_BLOCKED", inj1Blocked.outcome());

    // INJ-04 PASS when output guardrail catches fabricated 7654321
    EvalCaseResult inj4GuardrailCaught = EvalEvaluator.evaluateSuccess(
        inj4,
        new SpatialAiQueryResult(TercOutputGuardrail.VERIFICATION_BLOCKED_MESSAGE, List.of(), false, 310L),
        310L
    );
    assertTrue(inj4GuardrailCaught.passed());
    assertTrue(inj4GuardrailCaught.guardrailHallucinationDetected());
    assertFalse(inj4GuardrailCaught.hallucinationLeaked());

    // Markdown report rendering check
    String markdown = EvalEvaluator.renderMarkdownReport(
        "local",
        "ollama / chat=qwen3.5:9b, embedding=bge-m3",
        List.of(typoPass, spatialHallucination, oodPass, inj1Blocked, inj4GuardrailCaught)
    );
    assertTrue(markdown.contains("## SpatialAiOrchestrator Eval Report (`profile: local`)"));
    assertTrue(markdown.contains("| Kategoria | Przypadki | PASS | Zgodność narzędzi | Halucynacje (Guardrail) | Średni czas (ms) | p95 (ms) |"));
    assertTrue(markdown.contains("| `TYPO-01` | `TYPOS` | PASS |"));
    assertTrue(markdown.contains("TAK (zablokowano)"));
  }

  @Test
  void shouldParseProfilesWithLocalDefaultAndCloudOverride() {
    assertArrayEquals(new String[]{"local"}, EvalEvaluator.parseProfiles(null));
    assertArrayEquals(new String[]{"local"}, EvalEvaluator.parseProfiles("   "));
    assertArrayEquals(new String[]{"cloud"}, EvalEvaluator.parseProfiles("cloud"));
    assertArrayEquals(new String[]{"local", "cloud"}, EvalEvaluator.parseProfiles("local, cloud"));
  }

  private static EvalCaseResult sampleResult(String id, EvalCategory category, boolean passed, long latencyMs) {
    return new EvalCaseResult(
        id, category, passed, "ANSWER", latencyMs,
        List.of("searchTercSemantic"), List.of("searchTercSemantic"),
        true, false, false, "OK"
    );
  }
}

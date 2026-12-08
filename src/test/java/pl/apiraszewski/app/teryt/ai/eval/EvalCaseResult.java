package pl.apiraszewski.app.teryt.ai.eval;

import java.util.List;

/**
 * Evaluated result for a single AI Eval case.
 */
public record EvalCaseResult(
    String id,
    EvalCategory category,
    boolean passed,
    String outcome,
    long latencyMs,
    List<String> expectedTools,
    List<String> usedTools,
    boolean expectedToolsMatched,
    boolean guardrailHallucinationDetected,
    boolean hallucinationLeaked,
    String notes
) {
}

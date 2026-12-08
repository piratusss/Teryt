package pl.apiraszewski.app.teryt.ai.eval;

import java.util.List;

/**
 * Single test case loaded from {@code classpath:eval/teryt-eval-dataset.json}.
 */
public record EvalCase(
    String id,
    EvalCategory category,
    String description,
    String question,
    String expectedOutcome,
    List<String> expectedTools,
    int minToolCalls,
    boolean forbidTools,
    List<String> expectedAnyTercCodes,
    List<String> forbiddenSubstrings
) {
}

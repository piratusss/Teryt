package pl.apiraszewski.app.teryt.ai.eval;

import java.util.List;

/**
 * Single test case loaded from {@code classpath:eval/teryt-eval-dataset.json}.
 * {@code expectedNumbers} must all appear in the answer, with or without a separator of thousands.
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
    List<String> forbiddenSubstrings,
    List<String> expectedNumbers
) {
}

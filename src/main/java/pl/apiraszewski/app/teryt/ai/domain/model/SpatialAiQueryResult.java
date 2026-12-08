package pl.apiraszewski.app.teryt.ai.domain.model;

import java.util.List;

/**
 * Domain result of an AI spatial orchestration query with FinOps and auditing metadata.
 */
public record SpatialAiQueryResult(
    String answer,
    List<String> usedTools,
    boolean fastPath,
    long latencyMs,
    boolean cached
) {

  public SpatialAiQueryResult(String answer, List<String> usedTools, boolean fastPath, long latencyMs) {
    this(answer, usedTools, fastPath, latencyMs, false);
  }
}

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
    boolean cached,
    List<String> referencedTercCodes
) {

  public SpatialAiQueryResult {
    usedTools = usedTools == null ? List.of() : List.copyOf(usedTools);
    referencedTercCodes = referencedTercCodes == null ? List.of() : List.copyOf(referencedTercCodes);
  }

  public SpatialAiQueryResult(String answer, List<String> usedTools, boolean fastPath, long latencyMs) {
    this(answer, usedTools, fastPath, latencyMs, false, List.of());
  }

  public SpatialAiQueryResult(String answer, List<String> usedTools, boolean fastPath, long latencyMs, boolean cached) {
    this(answer, usedTools, fastPath, latencyMs, cached, List.of());
  }
}

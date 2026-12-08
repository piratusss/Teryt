package pl.apiraszewski.app.teryt.ai.endpoint.model;

import java.util.List;

/**
 * Response body for {@code POST /api/ai/query} including execution metadata.
 */
public record SpatialAiQueryResponse(
    String answer,
    List<String> usedTools,
    boolean fastPath,
    long latencyMs,
    boolean cached,
    List<String> referencedTercCodes,
    boolean degraded
) {

  public SpatialAiQueryResponse(
      String answer,
      List<String> usedTools,
      boolean fastPath,
      long latencyMs,
      boolean cached,
      List<String> referencedTercCodes
  ) {
    this(answer, usedTools, fastPath, latencyMs, cached, referencedTercCodes, false);
  }
}

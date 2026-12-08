package pl.apiraszewski.app.teryt.ai.endpoint.model;

/**
 * Request body for {@code POST /api/ai/query}.
 */
public record SpatialAiQueryRequest(
    String question
) {
}

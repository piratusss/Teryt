package pl.apiraszewski.app.teryt.ai.tool.model;

/**
 * Lightweight semantic search candidate returned by {@code searchTercSemantic}.
 */
public record TercSemanticCandidate(
    String tercCode,
    String name,
    String type,
    String voivodeship,
    double score
) {
}

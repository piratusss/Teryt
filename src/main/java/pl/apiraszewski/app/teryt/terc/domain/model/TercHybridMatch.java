package pl.apiraszewski.app.teryt.terc.domain.model;

import java.util.UUID;

/**
 * Result of a hybrid search combining pgvector cosine similarity and {@code pg_trgm} + {@code immutable_unaccent}
 * lexical search via Reciprocal Rank Fusion (RRF).
 *
 * @param tercCode           trimmed TERC code (e.g. {@code "1465011"}, {@code "0201"}, {@code "14"})
 * @param tercId             linked temporal {@code terc} record ID (if available)
 * @param name               territorial unit name from {@code terc}
 * @param type               territorial unit type from {@code terc}
 * @param voivodeship        voivodeship name in lowercase Polish (if resolved)
 * @param content            vectorized rich text description from {@code terc_embeddings} (null for lexical-only matches)
 * @param rrfScore           combined Reciprocal Rank Fusion score (higher is better)
 * @param semanticSimilarity cosine similarity in {@code [-1.0, 1.0]} from pgvector (null if not in semantic TOP 20)
 * @param semanticRank       1-based rank in semantic TOP 20 (null if not matched semantically)
 * @param lexicalSimilarity  {@code pg_trgm} similarity in {@code [0.0, 1.0]} on unaccented name (null if not in lexical TOP 20)
 * @param lexicalRank        1-based rank in lexical TOP 20 (null if not matched lexically)
 */
public record TercHybridMatch(
    String tercCode,
    UUID tercId,
    String name,
    String type,
    String voivodeship,
    String content,
    double rrfScore,
    Double semanticSimilarity,
    Integer semanticRank,
    Double lexicalSimilarity,
    Integer lexicalRank
) {
}

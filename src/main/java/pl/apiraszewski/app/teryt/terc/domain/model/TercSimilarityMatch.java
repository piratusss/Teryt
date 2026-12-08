package pl.apiraszewski.app.teryt.terc.domain.model;

import java.util.UUID;

/**
 * Result of a semantic vector similarity search against {@code terc_embeddings}.
 *
 * @param id          primary key of the {@code terc_embeddings} row
 * @param tercCode    trimmed TERC code (e.g. {@code "1465011"}, {@code "0201"}, {@code "14"})
 * @param tercId      optional foreign key to the linked temporal {@code terc} record
 * @param name        territorial unit name from {@code terc} (if linked)
 * @param type        territorial unit type from {@code terc} (if linked)
 * @param voivodeship voivodeship name in lowercase Polish (if resolved)
 * @param content     vectorized rich text description
 * @param similarity  cosine similarity in {@code [-1.0, 1.0]} (higher is more similar)
 */
public record TercSimilarityMatch(
    UUID id,
    String tercCode,
    UUID tercId,
    String name,
    String type,
    String voivodeship,
    String content,
    double similarity
) {
}

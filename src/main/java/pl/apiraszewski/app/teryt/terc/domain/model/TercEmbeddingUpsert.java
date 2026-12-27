package pl.apiraszewski.app.teryt.terc.domain.model;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

/**
 * Payload representing a single TERC territorial unit embedding to be upserted into {@code terc_embeddings}.
 */
public record TercEmbeddingUpsert(
    String tercCode,
    UUID tercId,
    String content,
    float[] embedding
) {
  public TercEmbeddingUpsert {
    Objects.requireNonNull(tercCode, "tercCode must not be null");
    Objects.requireNonNull(content, "content must not be null");
    Objects.requireNonNull(embedding, "embedding must not be null");
    if (tercCode.isBlank()) {
      throw new IllegalArgumentException("tercCode must not be blank");
    }
    if (content.isBlank()) {
      throw new IllegalArgumentException("content must not be blank");
    }
    if (embedding.length == 0) {
      throw new IllegalArgumentException("embedding must not be empty");
    }
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof TercEmbeddingUpsert upsert && tercCode.equals(upsert.tercCode) && Objects.equals(tercId, upsert.tercId)
        && content.equals(upsert.content) && Arrays.equals(embedding, upsert.embedding);
  }

  @Override
  public int hashCode() {
    return 31 * Objects.hash(tercCode, tercId, content) + Arrays.hashCode(embedding);
  }

  @Override
  public String toString() {
    return "TercEmbeddingUpsert[tercCode=" + tercCode + ", tercId=" + tercId + ", content=" + content + ", dimensions=" + embedding.length + "]";
  }
}

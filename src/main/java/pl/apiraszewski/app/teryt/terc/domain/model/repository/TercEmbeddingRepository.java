package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.terc.domain.model.TercEmbeddingUpsert;
import pl.apiraszewski.app.teryt.terc.domain.model.TercSimilarityMatch;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository managing pgvector semantic embeddings in the {@code terc_embeddings} table.
 */
@Repository
@RequiredArgsConstructor
public class TercEmbeddingRepository {

  private static final Locale PL_LOCALE = Locale.forLanguageTag("pl-PL");

  private static final String UPSERT_SQL = """
      INSERT INTO terc_embeddings (terc_code, terc_id, content, embedding, updated_at)
      VALUES (?, ?, ?, CAST(? AS vector), CURRENT_TIMESTAMP)
      ON CONFLICT (terc_code)
      DO UPDATE SET
          terc_id    = EXCLUDED.terc_id,
          content    = EXCLUDED.content,
          embedding  = EXCLUDED.embedding,
          updated_at = CURRENT_TIMESTAMP
      """;

  private static final String FIND_TOP_K_SIMILAR_SQL = """
      SELECT te.id,
             TRIM(te.terc_code) AS terc_code,
             te.terc_id,
             t.name,
             t.type,
             tv.name AS voivodeship,
             te.content,
             1 - (te.embedding <=> CAST(? AS vector)) AS similarity
      FROM terc_embeddings te
      LEFT JOIN terc t ON t.id = te.terc_id
      LEFT JOIN LATERAL (
          SELECT v.name
          FROM terc v
          WHERE v.voivodeship = COALESCE(t.voivodeship, SUBSTRING(TRIM(te.terc_code), 1, 2))
            AND v.district IS NULL
            AND v.community IS NULL
          ORDER BY (v.year_to IS NULL) DESC, v.year_from DESC
          LIMIT 1
      ) tv ON true
      ORDER BY te.embedding <=> CAST(? AS vector) ASC
      LIMIT ?
      """;

  private static final RowMapper<TercSimilarityMatch> SIMILARITY_ROW_MAPPER = (rs, rowNum) -> {
    String rawVoivodeship = rs.getString("voivodeship");
    String voivodeship = rawVoivodeship != null ? rawVoivodeship.trim().toLowerCase(PL_LOCALE) : null;
    return new TercSimilarityMatch(
        rs.getObject("id", UUID.class),
        rs.getString("terc_code"),
        rs.getObject("terc_id", UUID.class),
        rs.getString("name"),
        rs.getString("type"),
        voivodeship,
        rs.getString("content"),
        rs.getDouble("similarity")
    );
  };

  private final JdbcTemplate jdbcTemplate;

  /**
   * Idempotently upserts a single TERC embedding keyed by {@code terc_code}.
   *
   * @param item embedding payload to upsert
   */
  @Transactional
  public void upsert(TercEmbeddingUpsert item) {
    upsertBatch(List.of(item));
  }

  /**
   * Idempotently upserts a batch of TERC embeddings keyed by {@code terc_code}.
   *
   * @param items list of embedding payloads to upsert
   * @return number of upserted items
   */
  @Transactional
  public int upsertBatch(List<TercEmbeddingUpsert> items) {
    if (items == null || items.isEmpty()) {
      return 0;
    }

    List<String> vectorLiterals = items.stream()
        .map(item -> toVectorLiteral(item.embedding()))
        .toList();

    jdbcTemplate.batchUpdate(UPSERT_SQL, new BatchPreparedStatementSetter() {
      @Override
      public void setValues(PreparedStatement ps, int i) throws SQLException {
        TercEmbeddingUpsert item = items.get(i);
        ps.setString(1, item.tercCode());
        if (item.tercId() != null) {
          ps.setObject(2, item.tercId());
        } else {
          ps.setNull(2, Types.OTHER);
        }
        ps.setString(3, item.content());
        ps.setString(4, vectorLiterals.get(i));
      }

      @Override
      public int getBatchSize() {
        return items.size();
      }
    });

    return items.size();
  }

  /**
   * Finds the top {@code limit} most semantically similar TERC units using pgvector cosine similarity
   * ({@code 1 - (embedding <=> query)}). Ordering by cosine distance ASC leverages the HNSW index.
   *
   * @param embedding query embedding vector (e.g. 1024-dim {@code bge-m3} vector)
   * @param limit     maximum number of results to return (must be positive)
   * @return ordered list of most similar TERC units with cosine similarity scores
   */
  @Transactional(readOnly = true)
  public List<TercSimilarityMatch> findTopKSimilar(float[] embedding, int limit) {
    if (limit <= 0) {
      throw new IllegalArgumentException("Limit must be greater than 0");
    }
    String vectorLiteral = toVectorLiteral(embedding);
    return jdbcTemplate.query(
        FIND_TOP_K_SIMILAR_SQL,
        SIMILARITY_ROW_MAPPER,
        vectorLiteral,
        vectorLiteral,
        limit
    );
  }

  @Transactional(readOnly = true)
  public long count() {
    Long result = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM terc_embeddings", Long.class);
    return result != null ? result : 0L;
  }

  @Transactional(readOnly = true)
  public Optional<String> findContentByTercCode(String tercCode) {
    if (tercCode == null || tercCode.isBlank()) {
      return Optional.empty();
    }
    List<String> results = jdbcTemplate.query(
        "SELECT content FROM terc_embeddings WHERE terc_code = ?",
        (rs, rowNum) -> rs.getString("content"),
        tercCode
    );
    return results.stream().findFirst();
  }

  static String toVectorLiteral(float[] embedding) {
    if (embedding == null || embedding.length == 0) {
      throw new IllegalArgumentException("Embedding vector must not be null or empty");
    }
    StringBuilder sb = new StringBuilder(embedding.length * 10 + 2);
    sb.append('[');
    for (int i = 0; i < embedding.length; i++) {
      float value = embedding[i];
      if (!Float.isFinite(value)) {
        throw new IllegalArgumentException("Embedding vector contains non-finite value at index " + i);
      }
      if (i > 0) {
        sb.append(',');
      }
      sb.append(value);
    }
    sb.append(']');
    return sb.toString();
  }
}

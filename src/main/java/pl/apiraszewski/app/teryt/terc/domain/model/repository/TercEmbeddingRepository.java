package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.terc.domain.model.TercEmbeddingUpsert;
import pl.apiraszewski.app.teryt.terc.domain.model.TercHybridMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.TercSimilarityMatch;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository managing pgvector semantic embeddings in the {@code terc_embeddings} table
 * and hybrid semantic + lexical (pg_trgm + immutable_unaccent) search using Reciprocal Rank Fusion (RRF).
 */
@Repository
@RequiredArgsConstructor
public class TercEmbeddingRepository {

  public static final int DEFAULT_RRF_K = 60;
  public static final int DEFAULT_HYBRID_CANDIDATE_LIMIT = 20;
  public static final int DEFAULT_HYBRID_LIMIT = 5;

  /**
   * Number of candidates pgvector tracks while walking the HNSW graph. With the pgvector default of 40, 3-6.5% of queries
   * on real {@code bge-m3} TERC embeddings missed the best match; with 200 none did, for about 2 ms more per query.
   */
  private static final int HNSW_EF_SEARCH = 200;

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

  private static final String DELETE_NOT_ACTIVE_SQL = """
      DELETE FROM terc_embeddings te
      WHERE NOT EXISTS (
          SELECT 1 FROM terc t
          WHERE t.code = te.terc_code
            AND t.year_from <= ?
            AND (t.year_to IS NULL OR t.year_to >= ?)
      )
      """;

  private static final String FIND_TOP_K_HYBRID_SQL = """
      WITH latest_year AS (
          SELECT COALESCE(MAX(year), EXTRACT(YEAR FROM CURRENT_DATE)::smallint) AS year
          FROM terc_year
      ),
      semantic_search AS (
          SELECT TRIM(sc.terc_code) AS terc_code,
                 sc.terc_id,
                 sc.content,
                 sc.semantic_similarity,
                 ROW_NUMBER() OVER (ORDER BY sc.cosine_distance ASC, sc.terc_code ASC)::integer AS rank
          FROM (
              SELECT te.terc_code,
                     te.terc_id,
                     te.content,
                     (1 - (te.embedding <=> CAST(:embedding AS vector)))::double precision AS semantic_similarity,
                     (te.embedding <=> CAST(:embedding AS vector)) AS cosine_distance
              FROM terc_embeddings te
              ORDER BY te.embedding <=> CAST(:embedding AS vector) ASC
              LIMIT :candidateLimit
          ) sc
      ),
      lexical_search AS (
          SELECT TRIM(lc.code) AS terc_code,
                 lc.id AS terc_id,
                 lc.name,
                 lc.type,
                 lc.voivodeship,
                 lc.lexical_similarity,
                 ROW_NUMBER() OVER (
                     ORDER BY lc.lexical_similarity DESC,
                              lc.exact_match DESC,
                              TRIM(lc.code) ASC
                 )::integer AS rank
          FROM (
              SELECT t.code,
                     t.id,
                     t.name,
                     t.type,
                     t.voivodeship,
                     similarity(immutable_unaccent(lower(t.name)), immutable_unaccent(lower(:query)))::double precision AS lexical_similarity,
                     (immutable_unaccent(lower(t.name)) = immutable_unaccent(lower(:query))) AS exact_match
              FROM terc t
              CROSS JOIN latest_year ly
              WHERE t.year_from <= ly.year
                AND (t.year_to IS NULL OR t.year_to >= ly.year)
                AND immutable_unaccent(lower(t.name)) % immutable_unaccent(lower(:query))
              ORDER BY lexical_similarity DESC,
                       exact_match DESC,
                       TRIM(t.code) ASC
              LIMIT :candidateLimit
          ) lc
      ),
      rrf_combined AS (
          SELECT COALESCE(s.terc_code, l.terc_code) AS terc_code,
                 COALESCE(l.terc_id, s.terc_id) AS terc_id,
                 l.name AS lexical_name,
                 l.type AS lexical_type,
                 l.voivodeship AS lexical_voivodeship,
                 s.content,
                 s.semantic_similarity,
                 s.rank AS semantic_rank,
                 l.lexical_similarity,
                 l.rank AS lexical_rank,
                 (COALESCE(1.0 / (:rrfK + s.rank), 0.0) + COALESCE(1.0 / (:rrfK + l.rank), 0.0))::double precision AS rrf_score
          FROM semantic_search s
          FULL OUTER JOIN lexical_search l ON s.terc_code = l.terc_code
      )
      SELECT r.terc_code,
             COALESCE(r.terc_id, t.id) AS terc_id,
             COALESCE(r.lexical_name, t.name) AS name,
             COALESCE(r.lexical_type, t.type) AS type,
             tv.name AS voivodeship,
             r.content,
             r.rrf_score,
             r.semantic_similarity,
             r.semantic_rank,
             r.lexical_similarity,
             r.lexical_rank
      FROM rrf_combined r
      LEFT JOIN LATERAL (
          SELECT tt.id, tt.name, tt.type, tt.voivodeship
          FROM terc tt
          CROSS JOIN latest_year ly
          WHERE r.lexical_name IS NULL
            AND (
                (r.terc_id IS NOT NULL AND tt.id = r.terc_id)
                OR (
                    r.terc_id IS NULL
                    AND tt.code = RPAD(r.terc_code, 7, ' ')
                    AND tt.year_from <= ly.year
                    AND (tt.year_to IS NULL OR tt.year_to >= ly.year)
                )
            )
          LIMIT 1
      ) t ON true
      LEFT JOIN LATERAL (
          SELECT v.name
          FROM terc v
          CROSS JOIN latest_year ly
          WHERE v.voivodeship = COALESCE(r.lexical_voivodeship, t.voivodeship, SUBSTRING(r.terc_code, 1, 2))
            AND v.district IS NULL
            AND v.community IS NULL
            AND v.year_from <= ly.year
            AND (v.year_to IS NULL OR v.year_to >= ly.year)
          ORDER BY (v.year_to IS NULL) DESC, v.year_from DESC
          LIMIT 1
      ) tv ON true
      ORDER BY r.rrf_score DESC,
               GREATEST(COALESCE(r.semantic_similarity, -1.0), COALESCE(r.lexical_similarity, -1.0)) DESC,
               COALESCE(r.lexical_similarity, -1.0) DESC,
               COALESCE(r.semantic_similarity, -1.0) DESC,
               r.terc_code ASC
      LIMIT :limit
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

  private static final RowMapper<TercHybridMatch> HYBRID_ROW_MAPPER = (rs, rowNum) -> {
    String rawVoivodeship = rs.getString("voivodeship");
    String voivodeship = rawVoivodeship != null ? rawVoivodeship.trim().toLowerCase(PL_LOCALE) : null;
    return new TercHybridMatch(
        rs.getString("terc_code"),
        rs.getObject("terc_id", UUID.class),
        rs.getString("name"),
        rs.getString("type"),
        voivodeship,
        rs.getString("content"),
        rs.getDouble("rrf_score"),
        rs.getObject("semantic_similarity", Double.class),
        rs.getObject("semantic_rank", Integer.class),
        rs.getObject("lexical_similarity", Double.class),
        rs.getObject("lexical_rank", Integer.class)
    );
  };

  private final JdbcTemplate jdbcTemplate;
  private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

  /**
   * Deletes embeddings of units that do not exist in the given year, so that search does not return abolished units.
   *
   * @return number of deleted embeddings
   */
  @Transactional
  public int deleteNotActiveIn(int year) {
    return jdbcTemplate.update(DELETE_NOT_ACTIVE_SQL, year, year);
  }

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
    configureHnswSearch();
    return jdbcTemplate.query(
        FIND_TOP_K_SIMILAR_SQL,
        SIMILARITY_ROW_MAPPER,
        vectorLiteral,
        vectorLiteral,
        limit
    );
  }

  /**
   * Executes Hybrid Search combining pgvector HNSW cosine similarity (TOP 20) and {@code pg_trgm} +
   * {@code immutable_unaccent} lexical matching on active TERC units (TOP 20) via Reciprocal Rank Fusion
   * ({@code k = 60}), returning the default TOP {@value #DEFAULT_HYBRID_LIMIT} matches.
   *
   * @param query     user query text for lexical trigram/unaccent matching
   * @param embedding query embedding vector (e.g. 1024-dim {@code bge-m3} vector)
   * @return ordered list of top hybrid matches sorted by descending RRF score
   */
  @Transactional(readOnly = true)
  public List<TercHybridMatch> findTopKHybrid(String query, float[] embedding) {
    return findTopKHybrid(query, embedding, DEFAULT_HYBRID_LIMIT);
  }

  /**
   * Executes Hybrid Search combining pgvector HNSW cosine similarity (TOP 20) and {@code pg_trgm} +
   * {@code immutable_unaccent} lexical matching on active TERC units (TOP 20) via Reciprocal Rank Fusion
   * ({@code k = 60}).
   *
   * @param query     user query text for lexical trigram/unaccent matching
   * @param embedding query embedding vector (e.g. 1024-dim {@code bge-m3} vector)
   * @param limit     maximum number of fused results to return (must be positive)
   * @return ordered list of top hybrid matches sorted by descending RRF score
   */
  @Transactional(readOnly = true)
  public List<TercHybridMatch> findTopKHybrid(String query, float[] embedding, int limit) {
    if (query == null || query.isBlank()) {
      throw new IllegalArgumentException("Query text must not be null or blank");
    }
    if (limit <= 0) {
      throw new IllegalArgumentException("Limit must be greater than 0");
    }
    String vectorLiteral = toVectorLiteral(embedding);
    configureHnswSearch();
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("query", query.trim())
        .addValue("embedding", vectorLiteral)
        .addValue("candidateLimit", DEFAULT_HYBRID_CANDIDATE_LIMIT)
        .addValue("rrfK", DEFAULT_RRF_K)
        .addValue("limit", limit);

    return namedParameterJdbcTemplate.query(FIND_TOP_K_HYBRID_SQL, params, HYBRID_ROW_MAPPER);
  }

  /**
   * Raises HNSW search accuracy (see {@link #HNSW_EF_SEARCH}) and enables iterative index scanning in strict distance
   * order for the current transaction. Iterative scanning prevents dead MVCC tuples in the HNSW graph (for example after full reindex upserts prior to VACUUM
   * or rolled-back transactions) from truncating TOP-K vector results below the requested limit.
   */
  private void configureHnswSearch() {
    jdbcTemplate.execute("SET LOCAL hnsw.ef_search = " + HNSW_EF_SEARCH);
    jdbcTemplate.execute("SET LOCAL hnsw.iterative_scan = strict_order");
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

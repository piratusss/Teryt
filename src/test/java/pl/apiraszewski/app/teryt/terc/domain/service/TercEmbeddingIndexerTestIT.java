package pl.apiraszewski.app.teryt.terc.domain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.terc.domain.model.TercReindexResult;
import pl.apiraszewski.app.teryt.terc.domain.model.TercSimilarityMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;

import java.time.Year;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TercEmbeddingIndexerTestIT extends BaseIT {

  private static final int DIMENSIONS = 1024;

  @Autowired
  private TercEmbeddingIndexer tercEmbeddingIndexer;

  @Autowired
  private TercEmbeddingRepository tercEmbeddingRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private WebApplicationContext webApplicationContext;

  @MockitoBean
  private EmbeddingModel embeddingModel;

  @BeforeEach
  void stubEmbeddingModel() {
    when(embeddingModel.embed(anyList())).thenAnswer(invocation -> {
      List<String> texts = invocation.getArgument(0);
      List<float[]> vectors = new ArrayList<>(texts.size());
      for (String text : texts) {
        vectors.add(deterministicEmbedding(text));
      }
      return vectors;
    });
  }

  @Test
  void reindexShouldIndexAllActiveTercRecordsIdempotentlyAndSupportSimilaritySearch() {
    TercReindexResult firstRun = tercEmbeddingIndexer.reindex(Optional.of(Year.of(2021)));

    assertEquals(2021, firstRun.year());
    assertTrue(firstRun.indexedRecords() > 4000, "Expected >4000 TERC records indexed");
    assertEquals(firstRun.totalRecords(), firstRun.indexedRecords());
    assertEquals((int) Math.ceil(firstRun.totalRecords() / (double) TercEmbeddingIndexer.BATCH_SIZE),
        firstRun.batchesProcessed());
    assertEquals(firstRun.indexedRecords(), tercEmbeddingRepository.count());

    String mokotowContent = tercEmbeddingRepository.findContentByTercCode("1465058").orElseThrow();
    assertEquals(
        "dzielnica Mokotów, powiat Warszawa, województwo mazowieckie, kod TERC 1465058",
        mokotowContent
    );

    // Second run must be idempotent (no duplicate rows)
    TercReindexResult secondRun = tercEmbeddingIndexer.reindex(Optional.of(Year.of(2021)));
    assertEquals(firstRun.indexedRecords(), secondRun.indexedRecords());
    assertEquals(firstRun.indexedRecords(), tercEmbeddingRepository.count());

    // Semantic search for Mokotów's embedding returns Mokotów as top-1 match with similarity ~1.0
    float[] queryVector = deterministicEmbedding(mokotowContent);
    List<TercSimilarityMatch> matches = tercEmbeddingRepository.findTopKSimilar(queryVector, 5);
    assertEquals(5, matches.size());
    assertEquals("1465058", matches.get(0).tercCode());
    assertEquals("Mokotów", matches.get(0).name());
    assertEquals(1.0, matches.get(0).similarity(), 1e-5);

    // The HNSW index is approximate, but it must stay close to the exact nearest neighbours.
    // Checked here because building the index takes most of this test's time.
    double recall = averageRecall(50, 20);
    assertTrue(recall >= 0.85, "Expected at least 85% of the exact TOP 20, got " + recall);
  }

  @Test
  void adminReindexEndpointShouldEnforceAdminSecurityAndReturnReportWhenSync() throws Exception {
    MockMvc securedMockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
        .apply(springSecurity())
        .build();

    securedMockMvc.perform(post("/api/admin/terc/reindex"))
        .andExpect(status().isUnauthorized());

    securedMockMvc.perform(post("/api/admin/terc/reindex").with(user("user").roles("USER")))
        .andExpect(status().isForbidden());

    securedMockMvc.perform(post("/api/admin/terc/reindex")
            .param("async", "false")
            .param("year", "2021")
            .with(user("admin").roles("ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.year").value(2021))
        .andExpect(jsonPath("$.indexedRecords").isNumber())
        .andExpect(jsonPath("$.batchesProcessed").isNumber());

    assertFalse(tercEmbeddingIndexer.isReindexInProgress());
  }

  /**
   * Average share of the exact TOP {@code k} that the index returns, over evenly spread stored records.
   */
  private double averageRecall(int queries, int k) {
    Map<String, float[]> vectors = new LinkedHashMap<>();
    jdbcTemplate.query("SELECT TRIM(terc_code) AS code, content FROM terc_embeddings ORDER BY terc_code",
        rs -> {
          vectors.put(rs.getString("code"), deterministicEmbedding(rs.getString("content")));
        });
    List<float[]> all = List.copyOf(vectors.values());

    long found = 0;
    for (int i = 0; i < queries; i++) {
      float[] query = all.get(i * all.size() / queries);
      Map<String, Double> similarities = new HashMap<>();
      vectors.forEach((code, vector) -> similarities.put(code, dot(query, vector)));
      Set<String> exact = similarities.entrySet().stream()
          .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
          .limit(k)
          .map(Map.Entry::getKey)
          .collect(Collectors.toSet());
      found += tercEmbeddingRepository.findTopKSimilar(query, k).stream()
          .filter(match -> exact.contains(match.tercCode()))
          .count();
    }
    return (double) found / (queries * k);
  }

  private static double dot(float[] a, float[] b) {
    double sum = 0;
    for (int i = 0; i < a.length; i++) {
      sum += a[i] * b[i];
    }
    return sum;
  }

  /**
   * Dense unit vector seeded by the text. Sparse vectors with a few non-zero values must not be used here: they form
   * isolated groups that an HNSW graph cannot reliably navigate, whatever its search settings.
   */
  private static float[] deterministicEmbedding(String text) {
    Random random = new Random(text.hashCode());
    float[] vec = new float[DIMENSIONS];
    double norm = 0;
    for (int i = 0; i < DIMENSIONS; i++) {
      vec[i] = (float) random.nextGaussian();
      norm += vec[i] * vec[i];
    }
    for (int i = 0; i < DIMENSIONS; i++) {
      vec[i] /= (float) Math.sqrt(norm);
    }
    return vec;
  }
}

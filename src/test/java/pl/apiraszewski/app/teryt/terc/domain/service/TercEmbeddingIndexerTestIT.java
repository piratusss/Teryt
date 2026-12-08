package pl.apiraszewski.app.teryt.terc.domain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.terc.domain.model.TercReindexResult;
import pl.apiraszewski.app.teryt.terc.domain.model.TercSimilarityMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;

import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

  private static float[] deterministicEmbedding(String text) {
    float[] vec = new float[DIMENSIONS];
    int h = text.hashCode();
    int primary = Math.floorMod(h, DIMENSIONS);
    int secondary = Math.floorMod(h * 31 + text.length(), DIMENSIONS);
    int tertiary = Math.floorMod(h * 131 + 17, DIMENSIONS);
    vec[primary] += 1.0f;
    vec[secondary] += 0.5f;
    vec[tertiary] += 0.25f;
    return vec;
  }
}

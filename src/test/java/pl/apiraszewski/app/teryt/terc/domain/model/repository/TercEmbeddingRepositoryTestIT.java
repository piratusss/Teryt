package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercEmbeddingUpsert;
import pl.apiraszewski.app.teryt.terc.domain.model.TercHybridMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.TercSimilarityMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;

import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TercEmbeddingRepositoryTestIT extends BaseIT {

  private static final int DIMENSIONS = 1024;

  @Autowired
  private TercEmbeddingRepository tercEmbeddingRepository;

  @Autowired
  private TercRepository tercRepository;

  @Test
  void upsertBatchShouldBeIdempotentByTercCode() {
    TercEntity warszawa = tercRepository.findByCodeAndYear(new TercCode("1465011"), Year.of(2021)).orElseThrow();

    float[] firstVector = unitVector(0);
    float[] updatedVector = unitVector(1);

    tercEmbeddingRepository.upsertBatch(List.of(
        new TercEmbeddingUpsert(warszawa.getCode().code(), warszawa.getId(), "Initial description", firstVector)
    ));
    long countAfterFirst = tercEmbeddingRepository.count();
    assertEquals("Initial description", tercEmbeddingRepository.findContentByTercCode("1465011").orElseThrow());

    tercEmbeddingRepository.upsertBatch(List.of(
        new TercEmbeddingUpsert(
            warszawa.getCode().code(),
            warszawa.getId(),
            "gmina miejska, miasto stołeczne Warszawa, powiat Warszawa, województwo mazowieckie, kod TERC 1465011",
            updatedVector
        )
    ));

    assertEquals(countAfterFirst, tercEmbeddingRepository.count());
    assertEquals(
        "gmina miejska, miasto stołeczne Warszawa, powiat Warszawa, województwo mazowieckie, kod TERC 1465011",
        tercEmbeddingRepository.findContentByTercCode("1465011").orElseThrow()
    );
  }

  @Test
  void findTopKSimilarShouldReturnOrderedMatchesWithCosineSimilarity() {
    TercEntity warszawa = tercRepository.findByCodeAndYear(new TercCode("1465011"), Year.of(2021)).orElseThrow();
    TercEntity krakow = tercRepository.findByCodeAndYear(new TercCode("1261011"), Year.of(2021)).orElseThrow();
    TercEntity wroclaw = tercRepository.findByCodeAndYear(new TercCode("0264011"), Year.of(2021)).orElseThrow();

    float[] exactMatchVec = unitVector(0);
    float[] partialMatchVec = new float[DIMENSIONS];
    partialMatchVec[0] = 0.6f;
    partialMatchVec[1] = 0.8f; // cosine similarity with unitVector(0) = 0.6
    float[] orthogonalVec = unitVector(2); // cosine similarity with unitVector(0) = 0.0

    tercEmbeddingRepository.upsertBatch(List.of(
        new TercEmbeddingUpsert(warszawa.getCode().code(), warszawa.getId(), "Warszawa desc", exactMatchVec),
        new TercEmbeddingUpsert(krakow.getCode().code(), krakow.getId(), "Kraków desc", partialMatchVec),
        new TercEmbeddingUpsert(wroclaw.getCode().code(), wroclaw.getId(), "Wrocław desc", orthogonalVec)
    ));

    List<TercSimilarityMatch> top2 = tercEmbeddingRepository.findTopKSimilar(exactMatchVec, 2);

    assertEquals(2, top2.size());

    TercSimilarityMatch first = top2.get(0);
    assertNotNull(first.id());
    assertEquals("1465011", first.tercCode());
    assertEquals(warszawa.getId(), first.tercId());
    assertEquals("Warszawa", first.name());
    assertEquals("gmina miejska, miasto stołeczne", first.type());
    assertEquals("mazowieckie", first.voivodeship());
    assertEquals("Warszawa desc", first.content());
    assertEquals(1.0, first.similarity(), 1e-6);

    TercSimilarityMatch second = top2.get(1);
    assertEquals("1261011", second.tercCode());
    assertEquals("Kraków", second.name());
    assertEquals("małopolskie", second.voivodeship());
    assertEquals(0.6, second.similarity(), 1e-6);
    assertTrue(first.similarity() > second.similarity());
  }

  @Test
  void findTopKHybridShouldFindUnaccentedRareNameAndRespectTemporalActiveRecords() {
    TercEntity warszawa = tercRepository.findByCodeAndYear(new TercCode("1465011"), Year.of(2021)).orElseThrow();
    tercEmbeddingRepository.upsertBatch(List.of(
        new TercEmbeddingUpsert(warszawa.getCode().code(), warszawa.getId(), "Warszawa desc", unitVector(0))
    ));

    // Query without Polish diacritics ("Zolynia" -> "Żołynia"), with orthogonal query vector
    List<TercHybridMatch> matches = tercEmbeddingRepository.findTopKHybrid("Zolynia", unitVector(5));

    assertFalse(matches.isEmpty());
    TercHybridMatch top = matches.get(0);
    assertEquals("1810072", top.tercCode());
    assertEquals("Żołynia", top.name());
    assertEquals("gmina wiejska", top.type());
    assertEquals("podkarpackie", top.voivodeship());
    assertNull(top.semanticRank());
    assertNull(top.semanticSimilarity());
    assertEquals(1, top.lexicalRank());
    assertEquals(1.0, top.lexicalSimilarity(), 1e-6);
    assertEquals(1.0 / (TercEmbeddingRepository.DEFAULT_RRF_K + 1), top.rrfScore(), 1e-6);

    // Temporal check: powiat 0206 was renamed from "jeleniogórski" (year_to=2020) to "karkonoski" (year_to IS NULL)
    List<TercHybridMatch> retiredMatches = tercEmbeddingRepository.findTopKHybrid("jeleniogorski", unitVector(5));
    assertTrue(
        retiredMatches.stream().noneMatch(m -> "0206".equals(m.tercCode())),
        "Retired temporal record 0206 (jeleniogórski, year_to=2020) must not be matched lexically"
    );

    List<TercHybridMatch> activeMatches = tercEmbeddingRepository.findTopKHybrid("karkonoski", unitVector(5));
    assertFalse(activeMatches.isEmpty());
    assertEquals("0206", activeMatches.get(0).tercCode());
    assertEquals("karkonoski", activeMatches.get(0).name());
    assertEquals("dolnośląskie", activeMatches.get(0).voivodeship());
  }

  @Test
  void findTopKHybridShouldCombineSemanticAndLexicalRankingsWithRrfFormula() {
    TercEntity warszawa = tercRepository.findByCodeAndYear(new TercCode("1465011"), Year.of(2021)).orElseThrow();
    TercEntity zolynia = tercRepository.findByCodeAndYear(new TercCode("1810072"), Year.of(2021)).orElseThrow();
    TercEntity msciwojow = tercRepository.findByCodeAndYear(new TercCode("0205042"), Year.of(2021)).orElseThrow();

    float[] queryVec = unitVector(0);
    float[] partialMatchVec = new float[DIMENSIONS];
    partialMatchVec[0] = 0.6f;
    partialMatchVec[1] = 0.8f; // cosine similarity with unitVector(0) = 0.6 -> semantic rank 2
    float[] orthogonalVec = unitVector(2); // cosine similarity = 0.0 -> semantic rank 3

    tercEmbeddingRepository.upsertBatch(List.of(
        new TercEmbeddingUpsert(warszawa.getCode().code(), warszawa.getId(), "Warszawa desc", queryVec),
        new TercEmbeddingUpsert(zolynia.getCode().code(), zolynia.getId(), "Żołynia desc", partialMatchVec),
        new TercEmbeddingUpsert(msciwojow.getCode().code(), msciwojow.getId(), "Mściwojów desc", orthogonalVec)
    ));

    List<TercHybridMatch> matches = tercEmbeddingRepository.findTopKHybrid("Zolynia", queryVec, 5);

    assertTrue(matches.size() >= 3);

    // Żołynia is semantic rank 2 + lexical rank 1 -> highest RRF score (1/62 + 1/61)
    TercHybridMatch first = matches.get(0);
    assertEquals("1810072", first.tercCode());
    assertEquals("Żołynia", first.name());
    assertEquals("podkarpackie", first.voivodeship());
    assertEquals("Żołynia desc", first.content());
    assertEquals(2, first.semanticRank());
    assertEquals(0.6, first.semanticSimilarity(), 1e-6);
    assertEquals(1, first.lexicalRank());
    assertEquals(1.0, first.lexicalSimilarity(), 1e-6);
    assertEquals((1.0 / 62.0) + (1.0 / 61.0), first.rrfScore(), 1e-6);

    // Warszawa is semantic rank 1 only -> RRF score (1/61)
    TercHybridMatch second = matches.get(1);
    assertEquals("1465011", second.tercCode());
    assertEquals(1, second.semanticRank());
    assertEquals(1.0, second.semanticSimilarity(), 1e-6);
    assertNull(second.lexicalRank());
    assertNull(second.lexicalSimilarity());
    assertEquals(1.0 / 61.0, second.rrfScore(), 1e-6);

    // Mściwojów is semantic rank 3 only -> RRF score (1/63)
    TercHybridMatch third = matches.get(2);
    assertEquals("0205042", third.tercCode());
    assertEquals(3, third.semanticRank());
    assertNull(third.lexicalRank());
    assertEquals(1.0 / 63.0, third.rrfScore(), 1e-6);

    assertTrue(first.rrfScore() > second.rrfScore());
    assertTrue(second.rrfScore() > third.rrfScore());
  }

  @Test
  void findTopKSimilarShouldValidateArguments() {
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(null, 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(new float[0], 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(unitVector(0), 0));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(unitVector(0), -1));

    float[] nanVector = unitVector(0);
    nanVector[5] = Float.NaN;
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(nanVector, 5));
  }

  @Test
  void findTopKHybridShouldValidateArguments() {
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKHybrid(null, unitVector(0), 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKHybrid("   ", unitVector(0), 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKHybrid("Warszawa", null, 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKHybrid("Warszawa", new float[0], 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKHybrid("Warszawa", unitVector(0), 0));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKHybrid("Warszawa", unitVector(0), -1));

    float[] nanVector = unitVector(0);
    nanVector[5] = Float.NaN;
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKHybrid("Warszawa", nanVector, 5));
  }

  private static void assertInvalidArgument(org.junit.jupiter.api.function.Executable executable) {
    org.springframework.dao.InvalidDataAccessApiUsageException ex =
        assertThrows(org.springframework.dao.InvalidDataAccessApiUsageException.class, executable);
    assertTrue(ex.getCause() instanceof IllegalArgumentException);
  }

  private static float[] unitVector(int hotIndex) {
    float[] vec = new float[DIMENSIONS];
    vec[hotIndex] = 1.0f;
    return vec;
  }
}

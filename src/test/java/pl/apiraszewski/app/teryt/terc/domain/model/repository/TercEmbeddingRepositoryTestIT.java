package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercEmbeddingUpsert;
import pl.apiraszewski.app.teryt.terc.domain.model.TercSimilarityMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;

import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
  void findTopKSimilarShouldValidateArguments() {
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(null, 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(new float[0], 5));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(unitVector(0), 0));
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(unitVector(0), -1));

    float[] nanVector = unitVector(0);
    nanVector[5] = Float.NaN;
    assertInvalidArgument(() -> tercEmbeddingRepository.findTopKSimilar(nanVector, 5));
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

package pl.apiraszewski.app.teryt.terc.domain.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import pl.apiraszewski.app.teryt.BaseIT;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

/** Runs without the test-managed transaction, because reindexing starts only after a real commit. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = "terc.reindex-after-import=true")
class TercReindexAfterImportTestIT extends BaseIT {

  private static final int YEAR = 2050;
  private static final String CODE = "9901011";

  @MockitoBean
  private EmbeddingModel embeddingModel;
  @Autowired
  private TercImportService importService;
  @Autowired
  private TercEmbeddingIndexer indexer;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private TransactionTemplate transactionTemplate;

  @BeforeEach
  void stubEmbeddings() {
    restoreRegister();
    when(embeddingModel.embed(anyList())).thenAnswer(invocation -> {
      List<?> texts = invocation.getArgument(0);
      return texts.stream().map(text -> {
        float[] vector = new float[1024];
        Arrays.fill(vector, 0.03f);
        return vector;
      }).toList();
    });
  }

  @AfterEach
  void restoreRegister() {
    jdbcTemplate.update("DELETE FROM terc_embeddings WHERE terc_code IN (?, '0201011')", CODE);
    jdbcTemplate.update("DELETE FROM terc WHERE year_from = ?", YEAR);
    jdbcTemplate.update("UPDATE terc SET year_to = NULL WHERE year_to = ?", YEAR - 1);
    jdbcTemplate.update("DELETE FROM terc_year WHERE year = ?", YEAR);
  }

  /** Importing the same year again deletes its records, and their embeddings disappear with them. */
  @Test
  void repeatedImportRestoresEmbeddingsOfReplacedUnits() throws Exception {
    importUnit("Testowo");
    assertEquals("gmina wiejska Testowo, kod TERC " + CODE, awaitEmbeddingContent());

    importUnit("Zmienione");
    assertEquals("gmina wiejska Zmienione, kod TERC " + CODE, awaitEmbeddingContent());
  }

  /** Otherwise the assistant would keep finding a unit that no longer exists. */
  @Test
  void importRemovesEmbeddingsOfAbolishedUnits() throws Exception {
    jdbcTemplate.update("""
        INSERT INTO terc_embeddings (terc_code, terc_id, content, embedding)
        SELECT code, id, 'abolished', array_fill(0.03::real, ARRAY[1024])::vector FROM terc
        WHERE code = '0201011' AND year_to IS NULL""");

    importUnit("Testowo");
    awaitEmbeddingContent();

    assertEquals(0, jdbcTemplate.queryForObject("SELECT count(*) FROM terc_embeddings WHERE terc_code = '0201011'", Integer.class));
  }

  @Test
  void rolledBackImportDoesNotStartReindexing() {
    transactionTemplate.executeWithoutResult(status -> {
      importUnit("Testowo");
      status.setRollbackOnly();
    });

    assertFalse(indexer.isReindexInProgress());
    assertTrue(embeddingContent().isEmpty());
  }

  private void importUnit(String name) {
    try {
      importService.importTerc(new StringReader("WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n"
          + "99;01;01;1;" + name + ";gmina wiejska;" + YEAR + "-01-01\n"));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private String awaitEmbeddingContent() throws InterruptedException {
    for (int i = 0; i < 100; i++) {
      List<String> content = embeddingContent();
      if (!content.isEmpty() && !indexer.isReindexInProgress()) {
        return content.getFirst();
      }
      Thread.sleep(100);
    }
    return null;
  }

  private List<String> embeddingContent() {
    return jdbcTemplate.queryForList("SELECT content FROM terc_embeddings WHERE terc_code = ?", String.class, CODE);
  }
}

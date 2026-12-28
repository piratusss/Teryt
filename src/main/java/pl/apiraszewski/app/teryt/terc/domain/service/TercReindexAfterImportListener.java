package pl.apiraszewski.app.teryt.terc.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import pl.apiraszewski.app.teryt.terc.domain.model.TercImportedEvent;

/**
 * Refreshes embeddings after a TERC import. An import deletes and replaces records, and the database deletes
 * their embeddings together with them, so without this semantic search would miss the changed units.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "terc.reindex-after-import", havingValue = "true", matchIfMissing = true)
class TercReindexAfterImportListener {

  private final TercEmbeddingIndexer tercEmbeddingIndexer;

  /** The import is already committed, so a problem here must not be reported as a failed import. */
  @TransactionalEventListener
  void onTercImported(TercImportedEvent event) {
    try {
      tercEmbeddingIndexer.requestReindex(event.year());
    } catch (RuntimeException e) {
      log.error("TERC {} was imported, but reindexing did not start. Run POST /api/admin/terc/reindex", event.year(), e);
    }
  }
}

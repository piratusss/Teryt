package pl.apiraszewski.app.teryt.terc.domain.model;

/**
 * Summary report of a completed TERC embedding reindexing run.
 */
public record TercReindexResult(
    int year,
    long totalRecords,
    int indexedRecords,
    int batchesProcessed,
    long durationMs
) {
}

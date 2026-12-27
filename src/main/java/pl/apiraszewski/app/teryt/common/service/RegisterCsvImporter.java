package pl.apiraszewski.app.teryt.common.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.common.model.TemporalRecord;
import pl.apiraszewski.app.teryt.infrastructure.cache.AfterCommitCacheEvictor;
import pl.apiraszewski.app.teryt.infrastructure.exception.NewerYearImportedException;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Imports a yearly CSV file of a register as differences to the previous year (SCD-2): changed and removed records are
 * closed, new versions are added, unchanged records stay as they are. Subclasses define the register and the
 * transaction of synchronous imports.
 *
 * @param <E> entity of the register
 */
@Slf4j
public abstract class RegisterCsvImporter<E extends TemporalRecord> {

  private static final int BATCH_SIZE = 1000;
  private static final int MIN_RECORD_SIZE = 7;
  private static final String COL_WOJ = "WOJ";
  private static final String BOM = "\uFEFF";

  private final String register;
  private final ImportJobTracker jobTracker;
  private final TransactionTemplate transactionTemplate;
  private final AfterCommitCacheEvictor cacheEvictor;
  private final String[] dependentCaches;

  @PersistenceContext
  private EntityManager entityManager;

  protected RegisterCsvImporter(String register, ImportJobTracker jobTracker, TransactionTemplate transactionTemplate,
      AfterCommitCacheEvictor cacheEvictor, String... dependentCaches) {
    this.register = register;
    this.jobTracker = jobTracker;
    this.transactionTemplate = transactionTemplate;
    this.cacheEvictor = cacheEvictor;
    this.dependentCaches = dependentCaches;
  }

  protected abstract List<Year> findImportedYears();

  protected abstract void saveImportedYear(Year year);

  protected abstract Collection<E> findActiveByYear(Year year);

  protected abstract Collection<E> findByYearFrom(Year year);

  protected abstract List<E> findByYearTo(Year year);

  protected abstract void deleteAll(Collection<E> records);

  /** Identifies the same place or street in files of different years. */
  protected abstract String keyOf(E entity);

  protected abstract boolean isChanged(E existing, E incoming);

  protected abstract E toEntity(CSVRecord csvRecord, Year year);

  protected void importFile(MultipartFile file) throws IOException {
    try (Reader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
      importRecords(reader, null);
    }
  }

  /**
   * Runs the import and reports it to the job. The job status is set outside the transaction, so a failure rolls
   * everything back and COMPLETED is reported only after a successful commit.
   */
  protected void importForJob(byte[] fileBytes, UUID jobId) {
    try {
      jobTracker.updateProgress(jobId, 0, 0, "Reading and parsing CSV records...");
      ImportSummary summary = transactionTemplate.execute(status -> {
        try (Reader in = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(fileBytes), StandardCharsets.UTF_8))) {
          return importRecords(in, jobId);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      });
      jobTracker.completeJob(jobId, summary.records(), summary.message());
    } catch (Exception e) {
      log.error("Async {} import failed for job {}", register, jobId, e);
      jobTracker.failJob(jobId, "Import failed: " + e.getMessage());
    }
  }

  protected ImportSummary importRecords(Reader reader, UUID jobId) throws IOException {
    List<CSVRecord> records = CSVFormat.newFormat(';').withFirstRecordAsHeader().parse(reader).stream()
        .filter(csvRecord -> csvRecord.size() >= MIN_RECORD_SIZE)
        .toList();
    if (records.isEmpty()) {
      return new ImportSummary(0, "Empty CSV file");
    }

    Year targetYear = Year.of(Integer.parseInt(records.getFirst().get("STAN_NA").substring(0, 4)));
    log.info("Starting {} import for year {} ({} records)", register, targetYear, records.size());
    if (jobId != null) {
      jobTracker.updateProgress(jobId, 0, records.size(), "Processing " + records.size() + " records for year " + targetYear);
    }

    List<Year> importedYears = findImportedYears();
    NewerYearImportedException.throwIfAnyNewer(register, targetYear, importedYears);
    if (importedYears.contains(targetYear)) {
      undoImport(targetYear);
    }

    List<Year> priorYears = importedYears.stream().filter(year -> year.isBefore(targetYear)).toList();
    List<E> incoming = records.stream().map(csvRecord -> toEntity(csvRecord, targetYear)).toList();
    List<E> changes = priorYears.isEmpty() ? incoming : findChanges(incoming, priorYears.getLast(), targetYear);
    log.info("Saving {} {} records for year {}", changes.size(), register, targetYear);
    saveInBatches(changes);

    saveImportedYear(targetYear);
    cacheEvictor.evict(dependentCaches);
    log.info("{} import completed successfully for year {}", register, targetYear);
    return new ImportSummary(records.size(), register + " import completed for year " + targetYear);
  }

  private void undoImport(Year year) {
    log.info("Re-importing {} year {}. Cleaning up previous records for this year.", register, year);
    deleteAll(findByYearFrom(year));
    List<E> closed = findByYearTo(year.minusYears(1));
    closed.forEach(entity -> entity.setYearTo(null));
    saveInBatches(closed);
  }

  private List<E> findChanges(List<E> incomingRecords, Year priorYear, Year targetYear) {
    Map<String, E> active = new HashMap<>();
    findActiveByYear(priorYear).forEach(entity -> active.put(keyOf(entity), entity));

    Year closeYear = targetYear.minusYears(1);
    List<E> changes = new ArrayList<>();
    for (E incoming : incomingRecords) {
      E existing = active.remove(keyOf(incoming));
      if (existing == null) {
        changes.add(incoming);
      } else if (isChanged(existing, incoming)) {
        existing.setYearTo(closeYear);
        changes.add(existing);
        changes.add(incoming);
      }
    }
    // the remaining records are missing in the new file
    active.values().forEach(removed -> {
      removed.setYearTo(closeYear);
      changes.add(removed);
    });
    return changes;
  }

  private void saveInBatches(List<E> entities) {
    for (int i = 0; i < entities.size(); i++) {
      E entity = entities.get(i);
      if (entity.getId() == null) {
        entityManager.persist(entity);
      } else {
        entities.set(i, entityManager.merge(entity));
      }
      if ((i + 1) % BATCH_SIZE == 0) {
        entityManager.flush();
        entityManager.clear();
      }
    }
    entityManager.flush();
    entityManager.clear();
  }

  /** The first column, whose header may start with a byte order mark. */
  protected static String voivodeshipOf(CSVRecord csvRecord) {
    if (csvRecord.isMapped(BOM + COL_WOJ)) {
      return csvRecord.get(BOM + COL_WOJ);
    }
    return csvRecord.isMapped(COL_WOJ) ? csvRecord.get(COL_WOJ) : csvRecord.get(0);
  }

  protected static Character firstCharacter(String value) {
    return value == null || value.isBlank() ? null : value.charAt(0);
  }

  protected record ImportSummary(int records, String message) {
  }
}

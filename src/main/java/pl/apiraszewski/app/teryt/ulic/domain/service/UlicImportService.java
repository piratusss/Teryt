package pl.apiraszewski.app.teryt.ulic.domain.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.cache.AfterCommitCacheEvictor;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.infrastructure.exception.NewerYearImportedException;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicYearEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicYearRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Service for importing ULIC data applying temporal delta SCD-2 logic with chunked batch processing.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UlicImportService {

  private static final int BATCH_SIZE = 1000;

  private final UlicRepository ulicRepository;
  private final UlicYearRepository ulicYearRepository;
  private final ImportJobTracker jobTracker;
  private final TransactionTemplate transactionTemplate;
  private final AfterCommitCacheEvictor cacheEvictor;

  @PersistenceContext
  private EntityManager entityManager;

  /**
   * Synchronous import for MultipartFile (backwards compatibility).
   */
  @Transactional(rollbackFor = Exception.class)
  public void importUlic(MultipartFile file) throws IOException {
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
      importUlic(reader);
    }
  }

  /**
   * Asynchronous import returning job UUID for status polling. The job status is set outside the transaction,
   * so a failure rolls everything back and COMPLETED is reported only after a successful commit.
   */
  @Async("importTaskExecutor")
  public CompletableFuture<UUID> importUlicAsync(byte[] fileBytes, UUID jobId) {
    try {
      jobTracker.updateProgress(jobId, 0, 0, "Reading and parsing CSV records...");
      ImportSummary summary = transactionTemplate.execute(status -> {
        try (Reader in = new BufferedReader(new InputStreamReader(new java.io.ByteArrayInputStream(fileBytes), StandardCharsets.UTF_8))) {
          return importUlicInternal(in, jobId);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      });
      jobTracker.completeJob(jobId, summary.records(), summary.message());
    } catch (Exception e) {
      log.error("Async ULIC import failed for job {}", jobId, e);
      jobTracker.failJob(jobId, "Import failed: " + e.getMessage());
    }
    return CompletableFuture.completedFuture(jobId);
  }

  @Transactional(rollbackFor = Exception.class)
  public void importUlic(Reader reader) throws IOException {
    importUlicInternal(reader, null);
  }

  private ImportSummary importUlicInternal(Reader reader, UUID jobId) throws IOException {
    Iterable<CSVRecord> records = CSVFormat.newFormat(';').withFirstRecordAsHeader().parse(reader);
    List<CSVRecord> recordsList = StreamSupport.stream(records.spliterator(), false)
        .filter(record -> record.size() >= 7)
        .collect(Collectors.toList());

    if (recordsList.isEmpty()) {
      return new ImportSummary(0, "Empty CSV file");
    }

    Year targetYear = retrieveYearFromRecord(recordsList.get(0));
    log.info("Starting ULIC import for year {} ({} records)", targetYear, recordsList.size());
    if (jobId != null) {
      jobTracker.updateProgress(jobId, 0, recordsList.size(), "Processing " + recordsList.size() + " records for year " + targetYear);
    }

    List<Year> importedYears = ulicYearRepository.findAllYearsOrdered();
    NewerYearImportedException.throwIfAnyNewer("ULIC", targetYear, importedYears);

    // Handle re-import for the same year
    if (importedYears.contains(targetYear)) {
      log.info("Re-importing ULIC year {}. Cleaning up previous records for this year.", targetYear);
      Set<UlicEntity> currentYearEntities = ulicRepository.findByYearFrom(targetYear);
      ulicRepository.deleteAll(currentYearEntities);

      Year prevYear = Year.of(targetYear.getValue() - 1);
      List<UlicEntity> closedEntities = ulicRepository.findAll().stream()
          .filter(e -> Objects.equals(e.getYearTo(), prevYear))
          .collect(Collectors.toList());
      for (UlicEntity closed : closedEntities) {
        closed.setYearTo(null);
      }
      saveInBatches(closedEntities);
    }

    List<Year> priorYears = importedYears.stream()
        .filter(y -> y.isBefore(targetYear))
        .collect(Collectors.toList());

    if (priorYears.isEmpty()) {
      log.info("Performing initial ULIC import for year {}", targetYear);
      List<UlicEntity> entitiesToSave = new ArrayList<>(recordsList.size());
      for (CSVRecord record : recordsList) {
        entitiesToSave.add(createUlicEntityFromRecord(record, targetYear));
      }
      saveInBatches(entitiesToSave);
      if (jobId != null) {
        jobTracker.updateProgress(jobId, entitiesToSave.size(), recordsList.size(), "Saved initial records");
      }
    } else {
      Year latestPriorYear = priorYears.get(priorYears.size() - 1);
      log.info("Applying delta changes for ULIC year {} based on prior year {}", targetYear, latestPriorYear);

      Map<String, UlicEntity> activeEntities = new HashMap<>();
      for (UlicEntity entity : ulicRepository.findActiveByYear(latestPriorYear)) {
        activeEntities.put(entity.getSym() + "_" + entity.getSymUl(), entity);
      }

      Year closeYear = Year.of(targetYear.getValue() - 1);
      List<UlicEntity> entitiesToSave = new ArrayList<>();

      for (CSVRecord record : recordsList) {
        UlicEntity incoming = createUlicEntityFromRecord(record, targetYear);
        String key = incoming.getSym() + "_" + incoming.getSymUl();
        UlicEntity existing = activeEntities.remove(key);

        if (existing == null) {
          entitiesToSave.add(incoming);
        } else if (isRecordChanged(existing, incoming)) {
          existing.setYearTo(closeYear);
          entitiesToSave.add(existing);
          entitiesToSave.add(incoming);
        }
      }

      // Remaining records were removed in the new year
      for (UlicEntity deleted : activeEntities.values()) {
        deleted.setYearTo(closeYear);
        entitiesToSave.add(deleted);
      }

      log.info("Saving {} ULIC entities (delta) for year {}", entitiesToSave.size(), targetYear);
      saveInBatches(entitiesToSave);
    }

    ulicYearRepository.save(new UlicYearEntity(targetYear));
    log.info("ULIC import completed successfully for year {}", targetYear);
    cacheEvictor.evict(CacheConfig.CACHE_ULIC_STREETS, CacheConfig.CACHE_AUTOCOMPLETE);
    return new ImportSummary(recordsList.size(), "ULIC import completed for year " + targetYear);
  }

  private record ImportSummary(int records, String message) {
  }

  private void saveInBatches(List<UlicEntity> entities) {
    for (int i = 0; i < entities.size(); i++) {
      UlicEntity entity = entities.get(i);
      if (entity.getId() == null) {
        entityManager.persist(entity);
      } else {
        entity = entityManager.merge(entity);
      }
      if ((i + 1) % BATCH_SIZE == 0) {
        entityManager.flush();
        entityManager.clear();
      }
    }
    entityManager.flush();
    entityManager.clear();
  }

  private boolean isRecordChanged(UlicEntity existing, UlicEntity incoming) {
    return !Objects.equals(existing.getName1(), incoming.getName1())
        || !Objects.equals(blankToNull(existing.getName2()), blankToNull(incoming.getName2()))
        || !Objects.equals(existing.getType(), incoming.getType())
        || !Objects.equals(existing.getCode(), incoming.getCode())
        || !Objects.equals(existing.getCategory(), incoming.getCategory())
        || !Objects.equals(existing.getVoivodeship(), incoming.getVoivodeship())
        || !Objects.equals(existing.getDistrict(), incoming.getDistrict())
        || !Objects.equals(existing.getCommunity(), incoming.getCommunity());
  }

  /** Records loaded by SQL migrations have an empty second name where this importer stores null. */
  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  private Year retrieveYearFromRecord(CSVRecord record) {
    String date = record.get("STAN_NA");
    return Year.of(Integer.valueOf(date.substring(0, 4)));
  }

  private UlicEntity createUlicEntityFromRecord(CSVRecord record, Year year) {
    String woj = record.isMapped("\uFEFFWOJ") ? record.get("\uFEFFWOJ") : (record.isMapped("WOJ") ? record.get("WOJ") : record.get(0));
    String pow = record.get("POW");
    String gmi = record.get("GMI");
    String rodz = record.get("RODZ_GMI");
    String sym = record.get("SYM");
    String symUl = record.get("SYM_UL");
    String cecha = record.get("CECHA");
    String nazwa1 = record.get("NAZWA_1");
    String nazwa2 = record.get("NAZWA_2");

    UlicEntity ulic = new UlicEntity();
    ulic.setSym(sym);
    ulic.setSymUl(symUl);
    ulic.setYearFrom(year);
    ulic.setYearTo(null);
    ulic.setCategory((rodz == null || rodz.isBlank()) ? null : rodz.charAt(0));
    ulic.setVoivodeship(woj);
    ulic.setDistrict(pow);
    ulic.setCommunity(gmi);
    ulic.setName1(nazwa1);
    ulic.setName2(blankToNull(nazwa2));
    ulic.setType(cecha);
    ulic.setCode(woj + pow + gmi + (rodz != null ? rodz : ""));
    return ulic;
  }
}

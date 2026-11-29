package pl.apiraszewski.app.teryt.simc.domain.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.cache.annotation.CacheEvict;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcYearEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcRepository;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcYearRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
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
 * Service for importing SIMC data applying temporal delta SCD-2 logic with chunked batch processing.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SimcImportService {

  private static final int BATCH_SIZE = 1000;

  private final SimcRepository simcRepository;
  private final SimcYearRepository simcYearRepository;
  private final ImportJobTracker jobTracker;

  @PersistenceContext
  private EntityManager entityManager;

  /**
   * Synchronous import for MultipartFile (backwards compatibility).
   */
  @CacheEvict(value = CacheConfig.CACHE_SIMC_CITIES, allEntries = true)
  @Transactional(rollbackFor = Exception.class)
  public void importSimc(MultipartFile file) throws IOException {
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
      importSimc(reader);
    }
  }

  /**
   * Asynchronous import returning job UUID for status polling.
   */
  @Async("importTaskExecutor")
  @Transactional
  public CompletableFuture<UUID> importSimcAsync(byte[] fileBytes, UUID jobId) {
    try {
      jobTracker.updateProgress(jobId, 0, 0, "Reading and parsing CSV records...");
      try (Reader in = new BufferedReader(new InputStreamReader(new java.io.ByteArrayInputStream(fileBytes), StandardCharsets.UTF_8))) {
        importSimcInternal(in, jobId);
      }
      return CompletableFuture.completedFuture(jobId);
    } catch (Exception e) {
      log.error("Async SIMC import failed for job {}", jobId, e);
      jobTracker.failJob(jobId, "Import failed: " + e.getMessage());
      return CompletableFuture.completedFuture(jobId);
    }
  }

  @CacheEvict(value = CacheConfig.CACHE_SIMC_CITIES, allEntries = true)
  @Transactional(rollbackFor = Exception.class)
  public void importSimc(Reader reader) throws IOException {
    importSimcInternal(reader, null);
  }

  private void importSimcInternal(Reader reader, UUID jobId) throws IOException {
    Iterable<CSVRecord> records = CSVFormat.newFormat(';').withFirstRecordAsHeader().parse(reader);
    List<CSVRecord> recordsList = StreamSupport.stream(records.spliterator(), false)
        .filter(record -> record.size() >= 7)
        .collect(Collectors.toList());

    if (recordsList.isEmpty()) {
      if (jobId != null) jobTracker.completeJob(jobId, 0, "Empty CSV file");
      return;
    }

    Year targetYear = retrieveYearFromRecord(recordsList.get(0));
    log.info("Starting SIMC import for year {} ({} records)", targetYear, recordsList.size());
    if (jobId != null) {
      jobTracker.updateProgress(jobId, 0, recordsList.size(), "Processing " + recordsList.size() + " records for year " + targetYear);
    }

    // Handle re-import for the same year
    if (simcYearRepository.existsById(targetYear)) {
      log.info("Re-importing SIMC year {}. Cleaning up previous records for this year.", targetYear);
      Set<SimcEntity> currentYearEntities = simcRepository.findByYearFrom(targetYear);
      simcRepository.deleteAll(currentYearEntities);

      Year prevYear = Year.of(targetYear.getValue() - 1);
      List<SimcEntity> closedEntities = simcRepository.findAll().stream()
          .filter(e -> Objects.equals(e.getYearTo(), prevYear))
          .collect(Collectors.toList());
      for (SimcEntity closed : closedEntities) {
        closed.setYearTo(null);
      }
      saveInBatches(closedEntities);
    }

    List<Year> priorYears = simcYearRepository.findAllYearsOrdered().stream()
        .filter(y -> y.isBefore(targetYear))
        .collect(Collectors.toList());

    if (priorYears.isEmpty()) {
      log.info("Performing initial SIMC import for year {}", targetYear);
      List<SimcEntity> entitiesToSave = new ArrayList<>(recordsList.size());
      for (CSVRecord record : recordsList) {
        entitiesToSave.add(createSimcEntityFromRecord(record, targetYear));
      }
      saveInBatches(entitiesToSave);
      if (jobId != null) {
        jobTracker.updateProgress(jobId, entitiesToSave.size(), recordsList.size(), "Saved initial records");
      }
    } else {
      Year latestPriorYear = priorYears.get(priorYears.size() - 1);
      log.info("Applying delta changes for SIMC year {} based on prior year {}", targetYear, latestPriorYear);

      Map<String, SimcEntity> activeEntities = new HashMap<>();
      for (SimcEntity entity : simcRepository.findActiveByYear(latestPriorYear)) {
        activeEntities.put(entity.getSymbol() + "_" + entity.getSymbolPod(), entity);
      }

      Year closeYear = Year.of(targetYear.getValue() - 1);
      List<SimcEntity> entitiesToSave = new ArrayList<>();

      for (CSVRecord record : recordsList) {
        SimcEntity incoming = createSimcEntityFromRecord(record, targetYear);
        String key = incoming.getSymbol() + "_" + incoming.getSymbolPod();
        SimcEntity existing = activeEntities.remove(key);

        if (existing == null) {
          entitiesToSave.add(incoming);
        } else if (isRecordChanged(existing, incoming)) {
          existing.setYearTo(closeYear);
          entitiesToSave.add(existing);
          entitiesToSave.add(incoming);
        }
      }

      // Remaining records were removed in the new year
      for (SimcEntity deleted : activeEntities.values()) {
        deleted.setYearTo(closeYear);
        entitiesToSave.add(deleted);
      }

      log.info("Saving {} SIMC entities (delta) for year {}", entitiesToSave.size(), targetYear);
      saveInBatches(entitiesToSave);
    }

    simcYearRepository.save(new SimcYearEntity(targetYear));
    log.info("SIMC import completed successfully for year {}", targetYear);
    if (jobId != null) {
      jobTracker.completeJob(jobId, recordsList.size(), "SIMC import completed for year " + targetYear);
    }
  }

  private void saveInBatches(List<SimcEntity> entities) {
    for (int i = 0; i < entities.size(); i++) {
      SimcEntity entity = entities.get(i);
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

  private boolean isRecordChanged(SimcEntity existing, SimcEntity incoming) {
    return !Objects.equals(existing.getName(), incoming.getName())
        || !Objects.equals(existing.getCode(), incoming.getCode())
        || !Objects.equals(existing.getCategory(), incoming.getCategory())
        || !Objects.equals(existing.getRm(), incoming.getRm())
        || !Objects.equals(existing.getMz(), incoming.getMz())
        || !Objects.equals(existing.getVoivodeship(), incoming.getVoivodeship())
        || !Objects.equals(existing.getDistrict(), incoming.getDistrict())
        || !Objects.equals(existing.getCommunity(), incoming.getCommunity());
  }

  private Year retrieveYearFromRecord(CSVRecord record) {
    String date = record.get("STAN_NA");
    return Year.of(Integer.valueOf(date.substring(0, 4)));
  }

  private SimcEntity createSimcEntityFromRecord(CSVRecord record, Year year) {
    String woj = record.isMapped("\uFEFFWOJ") ? record.get("\uFEFFWOJ") : (record.isMapped("WOJ") ? record.get("WOJ") : "");
    String pow = record.get("POW");
    String gmi = record.get("GMI");
    String rodz = record.get("RODZ_GMI");
    String rm = record.get("RM");
    String mz = record.get("MZ");
    String nazwa = record.get("NAZWA");
    String sym = record.get("SYM");
    String symPod = record.get("SYMPOD");

    SimcEntity simc = new SimcEntity();
    simc.setSymbol(sym);
    simc.setSymbolPod(symPod);
    simc.setYearFrom(year);
    simc.setYearTo(null);
    simc.setCategory((rodz == null || rodz.isBlank()) ? null : rodz.charAt(0));
    simc.setVoivodeship(woj);
    simc.setDistrict(pow);
    simc.setCommunity(gmi);
    simc.setName(nazwa);
    simc.setRm(rm);
    simc.setMz((mz == null || mz.isBlank()) ? null : mz.charAt(0));
    simc.setCode(woj + pow + gmi + (rodz != null ? rodz : ""));
    return simc;
  }
}

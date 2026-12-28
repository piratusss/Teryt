package pl.apiraszewski.app.teryt.terc.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.exception.ReindexInProgressException;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.terc.domain.model.TercEmbeddingUpsert;
import pl.apiraszewski.app.teryt.terc.domain.model.TercReindexResult;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.time.Year;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Indexes TERC territorial units from the database into {@code terc_embeddings} in batches of 200
 * using Spring AI {@link EmbeddingModel} ({@code bge-m3}).
 */
@Service
@Slf4j
public class TercEmbeddingIndexer {

  public static final int BATCH_SIZE = 200;
  public static final int EMBEDDING_API_BATCH_SIZE = 100;
  public static final String JOB_TYPE = "TERC_EMBEDDING";

  private static final Locale PL_LOCALE = Locale.forLanguageTag("pl-PL");

  private final TercRepository tercRepository;
  private final TercYearRepository tercYearRepository;
  private final TercEmbeddingRepository tercEmbeddingRepository;
  private final EmbeddingModel embeddingModel;
  private final ImportJobTracker jobTracker;
  private final Executor embeddingTaskExecutor;

  private final AtomicBoolean reindexInProgress = new AtomicBoolean(false);
  /** Year waiting for reindexing until the current run ends. */
  private final AtomicReference<Year> pendingYear = new AtomicReference<>();

  public TercEmbeddingIndexer(
      TercRepository tercRepository,
      TercYearRepository tercYearRepository,
      TercEmbeddingRepository tercEmbeddingRepository,
      EmbeddingModel embeddingModel,
      ImportJobTracker jobTracker,
      @Qualifier("embeddingTaskExecutor") Executor embeddingTaskExecutor
  ) {
    this.tercRepository = tercRepository;
    this.tercYearRepository = tercYearRepository;
    this.tercEmbeddingRepository = tercEmbeddingRepository;
    this.embeddingModel = embeddingModel;
    this.jobTracker = jobTracker;
    this.embeddingTaskExecutor = embeddingTaskExecutor;
  }

  /**
   * Synchronously reindexes all active TERC units for the specified year (or latest available year)
   * in batches of {@value #BATCH_SIZE}.
   *
   * @param optionalYear optional target TERC year
   * @return summary report containing indexed record counts and elapsed duration
   */
  public TercReindexResult reindex(Optional<Year> optionalYear) {
    Year targetYear = resolveYear(optionalYear);
    if (!reindexInProgress.compareAndSet(false, true)) {
      throw new ReindexInProgressException("TERC embedding reindexing is already in progress");
    }
    try {
      return executeReindex(targetYear, null);
    } finally {
      finishReindex();
    }
  }

  /**
   * Starts asynchronous reindexing of active TERC units for the specified year (or latest available year)
   * and returns job metadata for progress polling.
   *
   * @param optionalYear optional target TERC year
   * @return created {@link ImportJobInfo} representing the background indexing job
   */
  public ImportJobInfo startReindexAsync(Optional<Year> optionalYear) {
    Year targetYear = resolveYear(optionalYear);
    if (!reindexInProgress.compareAndSet(false, true)) {
      throw new ReindexInProgressException("TERC embedding reindexing is already in progress");
    }
    return submitReindex(targetYear);
  }

  /**
   * Reindexes the given year in the background. When another run is in progress, this one starts after it,
   * because that run may have already read records that have changed since.
   */
  public void requestReindex(Year year) {
    pendingYear.set(year);
    startPendingReindex();
  }

  private void startPendingReindex() {
    while (pendingYear.get() != null && reindexInProgress.compareAndSet(false, true)) {
      Year year = pendingYear.getAndSet(null);
      if (year != null) {
        submitReindex(year);
        return;
      }
      reindexInProgress.set(false);
    }
  }

  private void finishReindex() {
    reindexInProgress.set(false);
    startPendingReindex();
  }

  /** The caller must have set {@link #reindexInProgress}. */
  private ImportJobInfo submitReindex(Year targetYear) {
    ImportJobInfo job = jobTracker.createJob(JOB_TYPE);
    try {
      embeddingTaskExecutor.execute(() -> {
        try {
          TercReindexResult result = executeReindex(targetYear, job.getJobId());
          jobTracker.completeJob(
              job.getJobId(),
              result.indexedRecords(),
              String.format(
                  "Indexed %d TERC records for year %d in %d batches (%d ms)",
                  result.indexedRecords(),
                  result.year(),
                  result.batchesProcessed(),
                  result.durationMs()
              )
          );
        } catch (Exception e) {
          log.error("Async TERC embedding reindex failed for job {} (year {})", job.getJobId(), targetYear, e);
          jobTracker.failJob(job.getJobId(), "Reindex failed: " + e.getMessage());
        } finally {
          finishReindex();
        }
      });
    } catch (RuntimeException e) {
      reindexInProgress.set(false);
      jobTracker.failJob(job.getJobId(), "Failed to schedule reindex: " + e.getMessage());
      throw e;
    }

    return job;
  }

  public Optional<ImportJobInfo> getReindexStatus(UUID jobId) {
    return jobTracker.getJob(jobId);
  }

  public boolean isReindexInProgress() {
    return reindexInProgress.get();
  }

  /**
   * Builds a rich Polish textual description for a TERC unit suitable for semantic vectorization.
   *
   * <p>Examples:
   * <ul>
   *   <li>Voivodeship: {@code "województwo dolnośląskie, kod TERC 02"}</li>
   *   <li>District: {@code "powiat bolesławiecki, województwo dolnośląskie, kod TERC 0201"}</li>
   *   <li>Commune: {@code "gmina miejska Bolesławiec, powiat bolesławiecki, województwo dolnośląskie, kod TERC 0201011"}</li>
   * </ul>
   */
  public String buildDescription(
      TercEntity entity,
      Map<String, String> voivodeshipNames,
      Map<String, String> districtNames
  ) {
    String type = StringUtils.trimToEmpty(entity.getType());
    String name = StringUtils.trimToEmpty(entity.getName());
    String code = entity.getCode().toString();

    String voivodeshipCode = StringUtils.trimToEmpty(entity.getVoivodeship());
    String districtCode = StringUtils.trimToNull(entity.getDistrict());
    String communityCode = StringUtils.trimToNull(entity.getCommunity());

    StringBuilder sb = new StringBuilder();
    if (districtCode == null && communityCode == null) {
      sb.append(type).append(' ').append(name.toLowerCase(PL_LOCALE));
    } else if (communityCode == null) {
      sb.append(type).append(' ').append(name);
      String voivodeshipName = voivodeshipNames.get(voivodeshipCode);
      if (StringUtils.isNotBlank(voivodeshipName)) {
        sb.append(", województwo ").append(voivodeshipName);
      }
    } else {
      sb.append(type).append(' ').append(name);
      if (districtCode != null) {
        String districtName = districtNames.get(voivodeshipCode + districtCode);
        if (StringUtils.isNotBlank(districtName)) {
          sb.append(", powiat ").append(districtName);
        }
      }
      String voivodeshipName = voivodeshipNames.get(voivodeshipCode);
      if (StringUtils.isNotBlank(voivodeshipName)) {
        sb.append(", województwo ").append(voivodeshipName);
      }
    }

    sb.append(", kod TERC ").append(code);
    return sb.toString();
  }

  private TercReindexResult executeReindex(Year year, UUID jobId) {
    long startNanos = System.nanoTime();
    Map<String, String> voivodeshipNames = loadVoivodeshipNames(year);
    Map<String, String> districtNames = loadDistrictNames(year);

    int pageNumber = 0;
    int indexedRecords = 0;
    int batchesProcessed = 0;
    long totalRecords = 0;
    int totalPages = 0;

    while (true) {
      Page<TercEntity> page = tercRepository.findActiveByYear(year, PageRequest.of(pageNumber, BATCH_SIZE));
      if (pageNumber == 0) {
        totalRecords = page.getTotalElements();
        totalPages = page.getTotalPages();
        log.info("Starting TERC embedding reindex for year {} ({} records, {} batches of up to {})",
            year, totalRecords, totalPages, BATCH_SIZE);
        if (jobId != null) {
          jobTracker.updateProgress(
              jobId,
              0,
              (int) totalRecords,
              String.format("Indexing %d TERC records for year %d", totalRecords, year.getValue())
          );
        }
      }

      List<TercEntity> batch = page.getContent();
      if (batch.isEmpty()) {
        break;
      }

      List<String> descriptions = new ArrayList<>(batch.size());
      for (TercEntity entity : batch) {
        descriptions.add(buildDescription(entity, voivodeshipNames, districtNames));
      }

      List<float[]> vectors = embedDescriptions(descriptions, pageNumber);

      List<TercEmbeddingUpsert> upserts = new ArrayList<>(batch.size());
      for (int i = 0; i < batch.size(); i++) {
        TercEntity entity = batch.get(i);
        upserts.add(new TercEmbeddingUpsert(
            entity.getCode().code(),
            entity.getId(),
            descriptions.get(i),
            vectors.get(i)
        ));
      }

      tercEmbeddingRepository.upsertBatch(upserts);

      indexedRecords += upserts.size();
      batchesProcessed++;

      log.info("TERC embedding indexing progress [year={}]: batch {}/{} completed ({}/{} records indexed)",
          year, batchesProcessed, totalPages, indexedRecords, totalRecords);

      if (jobId != null) {
        jobTracker.updateProgress(
            jobId,
            indexedRecords,
            (int) totalRecords,
            String.format("Indexed batch %d/%d (%d/%d records)", batchesProcessed, totalPages, indexedRecords, totalRecords)
        );
      }

      if (!page.hasNext()) {
        break;
      }
      pageNumber++;
    }

    // A year without any units means missing data, not a country without communes
    int removed = indexedRecords > 0 ? tercEmbeddingRepository.deleteNotActiveIn(year.getValue()) : 0;
    if (removed > 0) {
      log.info("Removed embeddings of {} units that do not exist in {}", removed, year);
    }

    long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    log.info("Completed TERC embedding reindex for year {}: indexed {}/{} records across {} batches in {} ms",
        year, indexedRecords, totalRecords, batchesProcessed, durationMs);

    return new TercReindexResult(year.getValue(), totalRecords, indexedRecords, batchesProcessed, durationMs);
  }

  private List<float[]> embedDescriptions(List<String> descriptions, int pageNumber) {
    List<float[]> allVectors = new ArrayList<>(descriptions.size());
    for (int fromIndex = 0; fromIndex < descriptions.size(); fromIndex += EMBEDDING_API_BATCH_SIZE) {
      int toIndex = Math.min(fromIndex + EMBEDDING_API_BATCH_SIZE, descriptions.size());
      List<String> chunk = descriptions.subList(fromIndex, toIndex);
      List<float[]> chunkVectors = embeddingModel.embed(chunk);
      if (chunkVectors == null || chunkVectors.size() != chunk.size()) {
        int actualSize = chunkVectors == null ? 0 : chunkVectors.size();
        throw new IllegalStateException(String.format(
            "EmbeddingModel returned %d vectors for batch of %d TERC records (page %d)",
            actualSize, chunk.size(), pageNumber
        ));
      }
      allVectors.addAll(chunkVectors);
    }
    return allVectors;
  }

  private Map<String, String> loadVoivodeshipNames(Year year) {
    Set<TercEntity> voivodeships = tercRepository.findVoivodeshipsByYear(year);
    Map<String, String> map = new HashMap<>(voivodeships.size());
    for (TercEntity voivodeship : voivodeships) {
      if (voivodeship.getVoivodeship() != null && voivodeship.getName() != null) {
        map.put(voivodeship.getVoivodeship().trim(), voivodeship.getName().trim().toLowerCase(PL_LOCALE));
      }
    }
    return map;
  }

  private Map<String, String> loadDistrictNames(Year year) {
    Set<TercEntity> districts = tercRepository.findDistrictsByYear(year);
    Map<String, String> map = new HashMap<>(districts.size());
    for (TercEntity district : districts) {
      if (district.getVoivodeship() != null && district.getDistrict() != null && district.getName() != null) {
        String key = district.getVoivodeship().trim() + district.getDistrict().trim();
        map.put(key, district.getName().trim());
      }
    }
    return map;
  }

  private Year resolveYear(Optional<Year> optionalYear) {
    if (optionalYear.isPresent()) {
      Year requested = optionalYear.get();
      if (!tercYearRepository.existsById(requested)) {
        throw new YearDataNotExistsException("Not found data in TERC for year: " + requested, UUID.randomUUID());
      }
      return requested;
    }
    Year currentYear = Year.now();
    if (tercYearRepository.existsById(currentYear)) {
      return currentYear;
    }
    List<Year> allYears = tercYearRepository.findAllYearsOrdered();
    if (!allYears.isEmpty()) {
      return allYears.get(allYears.size() - 1);
    }
    return currentYear;
  }
}

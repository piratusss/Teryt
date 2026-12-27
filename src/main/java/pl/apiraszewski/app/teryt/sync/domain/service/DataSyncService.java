package pl.apiraszewski.app.teryt.sync.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.dataset.domain.model.Dataset;
import pl.apiraszewski.app.teryt.dataset.domain.model.DatasetInfo;
import pl.apiraszewski.app.teryt.dataset.domain.service.DatasetService;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.infrastructure.exception.ImportInProgressException;
import pl.apiraszewski.app.teryt.infrastructure.exception.ImportRejectedException;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterDiff;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterFile;
import pl.apiraszewski.app.teryt.sync.domain.model.SourceCheck;
import pl.apiraszewski.app.teryt.sync.domain.model.repository.SourceCheckRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Finds newer data in the official sources. It never imports anything on its own: an administrator starts the import of
 * the version that was checked.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataSyncService {

  /** Data sets whose source is one file with a date. */
  private static final List<Dataset> FILES = List.of(Dataset.BORDER, Dataset.BUILDINGS, Dataset.SIMC_GEOGRAPHY);

  private final SourceClient sourceClient;
  private final RegisterDiffService diffService;
  private final RegisterSyncImporter importer;
  private final DatasetService datasetService;
  private final SourceCheckRepository repository;
  private final ImportJobTracker jobTracker;

  private final AtomicBoolean running = new AtomicBoolean();

  @Scheduled(cron = "${sync.cron:-}", zone = "Europe/Warsaw")
  void checkOnSchedule() {
    try {
      checkAll().stream().filter(check -> check.error() != null || Boolean.TRUE.equals(check.updateAvailable()))
          .forEach(check -> log.warn("Source of {}: {}", check.dataset(), check.error() != null
              ? "check failed, " + check.error()
              : "newer data from " + check.availableDate() + ", see /api/admin/sync"));
    } catch (ImportInProgressException e) {
      log.info("Scheduled check of sources skipped: {}", e.getMessage());
    }
  }

  public List<SourceCheck> findChecks() {
    return repository.findAll();
  }

  /** Checks every source; a source that fails does not stop the others. */
  public List<SourceCheck> checkAll() {
    acquire();
    try {
      List<DatasetInfo> datasets = datasetService.findAll();
      for (Dataset dataset : FILES) {
        repository.save(checkFile(dataset, datasets));
      }
      for (Register register : Register.values()) {
        repository.save(checkRegister(register));
      }
      return repository.findAll();
    } finally {
      running.set(false);
    }
  }

  /** Differences between the file published now and the served data. */
  public RegisterDiff preview(Register register) {
    return diffService.compare(register, sourceClient.downloadRegister(register).csv());
  }

  public RegisterDiff preview(Register register, byte[] csv) {
    return diffService.compare(register, csv);
  }

  /**
   * Starts an import of the published file in the background.
   *
   * @param version version that the administrator has checked; when GUS has published another one since, nothing is imported
   * @param force   imports the file also when suspiciously many records differ
   */
  public ImportJobInfo startImport(Register register, String version, boolean force) {
    acquire();
    try {
      RegisterFile file = sourceClient.downloadRegister(register);
      RegisterDiff diff = diffService.compare(register, file.csv());
      if (!diff.version().equals(version)) {
        throw new ImportRejectedException("The published " + register + " file has version " + diff.version()
            + ", not the checked " + version + ". Check the differences again.");
      }
      if (!diff.hasDifferences()) {
        throw new ImportRejectedException("The " + register + " data is already up to date.");
      }
      if (diff.suspicious() && !force) {
        throw new ImportRejectedException("%s%% of %s records would change, which is more than usual. Check the differences and use force=true."
            .formatted(diff.changedPercent(), register));
      }
      ImportJobInfo job = jobTracker.createJob(register + "_SYNC");
      importer.importInBackground(register, file, job.getJobId()).whenComplete((result, error) -> running.set(false));
      return job;
    } catch (RuntimeException e) {
      running.set(false);
      throw e;
    }
  }

  private void acquire() {
    if (!running.compareAndSet(false, true)) {
      throw new ImportInProgressException("A check or an import of source data is already running");
    }
  }

  private SourceCheck checkFile(Dataset dataset, List<DatasetInfo> datasets) {
    try {
      LocalDate available = sourceClient.findFileDate(dataset.getSourceUrl());
      LocalDate current = datasets.stream().filter(info -> info.id().equals(dataset.name())).findFirst()
          .map(DataSyncService::dateOf).orElse(null);
      return new SourceCheck(dataset, available, null, current == null || available.isAfter(current), null, null, null, LocalDateTime.now());
    } catch (RuntimeException e) {
      return failed(dataset, e);
    }
  }

  private static LocalDate dateOf(DatasetInfo info) {
    if (info.sourceDate() != null) {
      return info.sourceDate();
    }
    return info.loadedAt() == null ? null : info.loadedAt().toLocalDate();
  }

  private SourceCheck checkRegister(Register register) {
    Dataset dataset = Dataset.valueOf(register.name());
    try {
      RegisterFile file = sourceClient.downloadRegister(register);
      RegisterDiff diff = diffService.compare(register, file.csv());
      return new SourceCheck(dataset, file.date(), diff.version(), diff.hasDifferences(), diff.added() + diff.changed() + diff.removed(),
          diff.suspicious(), null, LocalDateTime.now());
    } catch (RuntimeException e) {
      return failed(dataset, e);
    }
  }

  private static SourceCheck failed(Dataset dataset, RuntimeException e) {
    log.warn("Check of {} failed", dataset, e);
    return new SourceCheck(dataset, null, null, null, null, null, e.getMessage(), LocalDateTime.now());
  }
}

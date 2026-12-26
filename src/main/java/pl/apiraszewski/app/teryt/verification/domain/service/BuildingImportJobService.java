package pl.apiraszewski.app.teryt.verification.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.config.PrgImportProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.ImportInProgressException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/**
 * Runs the PRG address import in the background, voivodeship by voivodeship. Finished voivodeships stay imported
 * when a later one fails.
 */
@Service
@Slf4j
public class BuildingImportJobService {

  private static final String JOB_TYPE = "BUILDINGS";
  /** For example 16_opolskie_23.12.2026_12.42.12.gml. */
  private static final Pattern ENTRY_NAME = Pattern.compile("(\\d{2})_.*\\.gml");

  private final BuildingImportService importService;
  private final ImportJobTracker jobTracker;
  private final PrgImportProperties properties;
  private final Executor executor;
  private final AtomicBoolean running = new AtomicBoolean();

  public BuildingImportJobService(BuildingImportService importService, ImportJobTracker jobTracker,
      PrgImportProperties properties, @Qualifier("importTaskExecutor") Executor executor) {
    this.importService = importService;
    this.jobTracker = jobTracker;
    this.properties = properties;
    this.executor = executor;
  }

  /**
   * @param file          name of an archive in the configured directory
   * @param voivodeships  two-digit codes, empty for every voivodeship in the archive
   * @throws IllegalArgumentException  when the archive or a requested voivodeship does not exist
   * @throws ImportInProgressException when another import is running
   */
  public ImportJobInfo start(String file, Set<String> voivodeships) {
    Path archive = findArchive(file);
    SortedMap<String, String> entries = listEntries(archive);
    List<String> missing = voivodeships.stream().filter(code -> !entries.containsKey(code)).sorted().toList();
    if (!missing.isEmpty() || entries.isEmpty()) {
      throw new IllegalArgumentException("Voivodeships missing in the archive: " + (missing.isEmpty() ? "all" : missing));
    }
    if (!voivodeships.isEmpty()) {
      entries.keySet().retainAll(voivodeships);
    }

    if (!running.compareAndSet(false, true)) {
      throw new ImportInProgressException("PRG address import is already in progress");
    }
    ImportJobInfo job = jobTracker.createJob(JOB_TYPE);
    try {
      executor.execute(() -> {
        try {
          run(archive, entries, job.getJobId());
        } finally {
          running.set(false);
        }
      });
    } catch (RuntimeException e) {
      running.set(false);
      jobTracker.failJob(job.getJobId(), "Could not schedule the import: " + e.getMessage());
      throw e;
    }
    return job;
  }

  private void run(Path archive, SortedMap<String, String> entries, UUID jobId) {
    List<String> finished = new ArrayList<>();
    int loaded = 0;
    int rejected = 0;
    try (ZipFile zip = new ZipFile(archive.toFile())) {
      for (var entry : entries.entrySet()) {
        jobTracker.updateProgress(jobId, loaded, 0,
            "Importing voivodeship %s (%d of %d)".formatted(entry.getKey(), finished.size() + 1, entries.size()));
        try (InputStream gml = zip.getInputStream(zip.getEntry(entry.getValue()))) {
          var report = importService.importVoivodeship(entry.getKey(), archive.getFileName().toString(), gml);
          loaded += report.loaded();
          rejected += report.rejected();
        }
        finished.add(entry.getKey());
      }
      jobTracker.completeJob(jobId, loaded, "Loaded %d addresses, rejected %d, voivodeships: %s".formatted(loaded, rejected, finished));
    } catch (Exception e) {
      log.error("PRG address import failed for job {}", jobId, e);
      jobTracker.failJob(jobId, "Import failed: %s. Voivodeships imported before: %s".formatted(e.getMessage(), finished));
    } catch (Error e) {
      jobTracker.failJob(jobId, "Import failed: %s. Voivodeships imported before: %s".formatted(e, finished));
      throw e;
    }
  }

  private Path findArchive(String file) {
    Path directory = properties.getDirectory().toAbsolutePath().normalize();
    Path archive = directory.resolve(file).normalize();
    if (!archive.startsWith(directory) || !Files.isRegularFile(archive)) {
      throw new IllegalArgumentException("File not found in the import directory");
    }
    return archive;
  }

  private static SortedMap<String, String> listEntries(Path archive) {
    SortedMap<String, String> entries = new TreeMap<>();
    try (ZipFile zip = new ZipFile(archive.toFile())) {
      zip.stream().forEach(entry -> {
        Matcher name = ENTRY_NAME.matcher(entry.getName());
        if (name.matches() && entries.put(name.group(1), entry.getName()) != null) {
          throw new IllegalArgumentException("More than one file for voivodeship " + name.group(1));
        }
      });
    } catch (IOException e) {
      throw new IllegalArgumentException("File is not a readable ZIP archive", e);
    }
    return entries;
  }
}

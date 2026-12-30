package pl.apiraszewski.app.teryt.verification.domain.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Scheduler;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.config.AddressBatchProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.ImportInProgressException;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressBatchSummary;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Verifies addresses of a CSV file in the background. The result has all columns of the file and the found codes.
 * Results are kept in temporary files and deleted after {@link AddressBatchProperties#getResultTtl()}.
 */
@Service
@Slf4j
public class AddressBatchService {

  private static final String JOB_TYPE = "ADDRESS_BATCH";
  private static final int PROGRESS_STEP = 100;
  private static final int MAX_RESULTS = 20;
  private static final String ERROR = "ERROR";
  private static final String[] RESULT_COLUMNS = {"teryt_status", "teryt_budynek_istnieje", "teryt_kod_pocztowy", "teryt_miejscowosc",
      "teryt_ulica", "teryt_numer", "teryt_lokal", "teryt_wojewodztwo", "teryt_powiat", "teryt_gmina", "teryt_terc", "teryt_simc",
      "teryt_ulic", "teryt_szerokosc", "teryt_dlugosc", "teryt_poprawiono_literowke"};

  private final AddressVerificationService verificationService;
  private final ImportJobTracker jobTracker;
  private final AddressBatchProperties properties;
  private final Executor executor;
  private final AtomicBoolean running = new AtomicBoolean();
  private final Cache<UUID, Path> results;

  public AddressBatchService(AddressVerificationService verificationService, ImportJobTracker jobTracker,
      AddressBatchProperties properties, @Qualifier("importTaskExecutor") Executor executor) {
    this.verificationService = verificationService;
    this.jobTracker = jobTracker;
    this.properties = properties;
    this.executor = executor;
    this.results = Caffeine.newBuilder()
        .maximumSize(MAX_RESULTS)
        .expireAfterWrite(properties.getResultTtl())
        .scheduler(Scheduler.systemScheduler())
        .removalListener((UUID jobId, Path file, com.github.benmanes.caffeine.cache.RemovalCause cause) -> delete(file))
        .build();
  }

  /**
   * @param column name of the address column, may be blank
   * @throws IllegalArgumentException  when the file is not a CSV with an address column
   * @throws ImportInProgressException when another file is being verified
   */
  public ImportJobInfo start(byte[] file, String column) {
    AddressCsv csv = AddressCsv.parse(file, column, properties.getMaxRows());
    if (!running.compareAndSet(false, true)) {
      throw new ImportInProgressException("Another address file is being verified");
    }
    ImportJobInfo job = jobTracker.createJob(JOB_TYPE);
    try {
      executor.execute(() -> {
        try {
          run(csv, job.getJobId());
        } finally {
          running.set(false);
        }
      });
    } catch (RuntimeException e) {
      running.set(false);
      jobTracker.failJob(job.getJobId(), "Could not schedule the verification: " + e.getMessage());
      throw e;
    }
    return job;
  }

  /** Returns the CSV with results, empty when the job is unknown, unfinished or its result has expired. */
  public Optional<Path> findResult(UUID jobId) {
    return Optional.ofNullable(results.getIfPresent(jobId)).filter(Files::isRegularFile);
  }

  @PreDestroy
  void deleteResults() {
    results.asMap().values().forEach(AddressBatchService::delete);
  }

  // createTempFile makes the file readable only by the user of the application
  @SuppressWarnings("java:S5443")
  private void run(AddressCsv csv, UUID jobId) {
    Path file = null;
    try {
      file = Files.createTempFile("teryt-addresses-", ".csv");
      AddressBatchSummary summary = verify(csv, file, jobId);
      results.put(jobId, file);
      jobTracker.completeJob(jobId, summary.rows(), summary.toString());
    } catch (IOException | RuntimeException e) {
      log.error("Address verification failed for job {}", jobId, e);
      delete(file);
      jobTracker.failJob(jobId, "Verification failed: " + e.getMessage());
    }
  }

  private AddressBatchSummary verify(AddressCsv csv, Path file, UUID jobId) throws IOException {
    int confirmed = 0;
    int missing = 0;
    int total = csv.rows().size();
    CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(csv.separator()).get();
    try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
      // Excel recognises UTF-8 only with a byte order mark
      writer.write('\uFEFF');
      CSVPrinter printer = new CSVPrinter(writer, format);
      List<String> header = new ArrayList<>(csv.header());
      Collections.addAll(header, RESULT_COLUMNS);
      printer.printRecord(header);
      for (int i = 0; i < total; i++) {
        if (i % PROGRESS_STEP == 0) {
          jobTracker.updateProgress(jobId, i, total, "Verifying addresses");
        }
        CSVRecord row = csv.rows().get(i);
        AddressParseResult result = verifyRow(csv.addressColumn() < row.size() ? row.get(csv.addressColumn()) : "");
        if (Boolean.TRUE.equals(result.buildingExists())) {
          confirmed++;
        } else if (Boolean.FALSE.equals(result.buildingExists())) {
          missing++;
        }
        printer.printRecord(toCells(csv, row, result));
      }
      printer.flush();
    }
    return new AddressBatchSummary(total, confirmed, missing, total - confirmed - missing);
  }

  /** One wrong row must not stop the whole file. */
  private AddressParseResult verifyRow(String address) {
    try {
      return verificationService.parseAndVerifyAddress(address);
    } catch (RuntimeException e) {
      log.warn("Could not verify an address of the file: {}", e.getClass().getSimpleName());
      return AddressParseResult.builder().rawAddress(address).status(ERROR).build();
    }
  }

  private static List<Object> toCells(AddressCsv csv, CSVRecord row, AddressParseResult result) {
    List<Object> cells = new ArrayList<>();
    for (int i = 0; i < csv.header().size(); i++) {
      cells.add(i < row.size() ? row.get(i) : "");
    }
    String exists = result.buildingExists() == null ? "nie sprawdzono" : result.buildingExists() ? "tak" : "nie";
    Collections.addAll(cells, result.status(), exists, result.postalCode(), result.cityName(), result.streetName(), result.houseNumber(),
        result.apartmentNumber(), result.voivodeship(), result.district(), result.commune(), result.tercCode(), result.simcCode(),
        result.ulicCode(), result.latitude(), result.longitude(),
        result.corrected() ? "tak" : "nie");
    return cells;
  }

  private static void delete(Path file) {
    try {
      if (file != null) {
        Files.deleteIfExists(file);
      }
    } catch (IOException e) {
      log.warn("Could not delete a result of address verification: {}", e.getMessage());
    }
  }
}

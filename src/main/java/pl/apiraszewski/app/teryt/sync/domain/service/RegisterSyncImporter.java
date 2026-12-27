package pl.apiraszewski.app.teryt.sync.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.input.BOMInputStream;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.dataset.domain.model.Dataset;
import pl.apiraszewski.app.teryt.dataset.domain.model.repository.DatasetRepository;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcImportService;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterFile;
import pl.apiraszewski.app.teryt.terc.domain.service.TercImportService;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicImportService;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Imports a downloaded register file and remembers its date in one transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class RegisterSyncImporter {

  private final TercImportService tercImportService;
  private final SimcImportService simcImportService;
  private final UlicImportService ulicImportService;
  private final DatasetRepository datasetRepository;
  private final ImportJobTracker jobTracker;
  private final TransactionTemplate transactionTemplate;

  @Async("importTaskExecutor")
  public CompletableFuture<Void> importInBackground(Register register, RegisterFile file, UUID jobId) {
    try {
      jobTracker.updateProgress(jobId, 0, 0, "Importing " + register + " from " + file.date());
      transactionTemplate.executeWithoutResult(status -> importFile(register, file));
      jobTracker.completeJob(jobId, 0, register + " from " + file.date() + " imported"
          + (register == Register.TERC ? "; run /api/admin/terc/reindex to refresh the search of the assistant" : ""));
    } catch (Exception e) {
      log.error("Import of {} from {} failed", register, file.date(), e);
      jobTracker.failJob(jobId, "Import failed: " + e.getMessage());
    }
    return CompletableFuture.completedFuture(null);
  }

  private void importFile(Register register, RegisterFile file) {
    try (Reader reader = new InputStreamReader(
        BOMInputStream.builder().setInputStream(new ByteArrayInputStream(file.csv())).get(), StandardCharsets.UTF_8)) {
      switch (register) {
        case TERC -> tercImportService.importTerc(reader);
        case SIMC -> simcImportService.importSimc(reader);
        case ULIC -> ulicImportService.importUlic(reader);
      }
      datasetRepository.saveVersion(Dataset.valueOf(register.name()), file.date());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}

package pl.apiraszewski.app.teryt.sync.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterDiff;
import pl.apiraszewski.app.teryt.sync.domain.model.SourceCheck;
import pl.apiraszewski.app.teryt.sync.domain.service.DataSyncService;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Administrative endpoints for keeping data up to date with official sources (require {@code ADMIN} role).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/sync")
@Tag(name = "Data synchronisation", description = "Checking official sources and importing newer registers")
public class DataSyncController {

  private final DataSyncService service;
  private final ImportJobTracker jobTracker;

  @GetMapping
  @Operation(summary = "Get the last check of every source")
  public List<SourceCheck> getChecks() {
    return service.findChecks();
  }

  @PostMapping("/check")
  @Operation(summary = "Check all sources now",
      description = "Reads dates of GUGiK files and compares registers published by GUS with the served data. Imports nothing. "
          + "Takes up to a few minutes; 409 when another check or import is running.")
  public List<SourceCheck> check() {
    return service.checkAll();
  }

  @GetMapping("/{register}/diff")
  @Operation(summary = "Compare the register published by GUS with the served data")
  public RegisterDiff getDifferences(@PathVariable Register register) {
    return service.preview(register);
  }

  @PostMapping("/{register}/diff")
  @Operation(summary = "Compare an uploaded register file with the served data", description = "Imports nothing.")
  public RegisterDiff compareFile(@PathVariable Register register, @RequestParam("file") MultipartFile file) throws IOException {
    return service.preview(register, file.getBytes());
  }

  @PostMapping("/{register}/import")
  @Operation(summary = "Import the register published by GUS in the background",
      description = "Returns 202 with a job. 409 when the published file is not the checked version, when it changes nothing, "
          + "when suspiciously many records would change (unless force=true), or when another check or import is running.")
  public ResponseEntity<ImportJobInfo> startImport(
      @PathVariable Register register,
      @Parameter(description = "Version of the file from the check or comparison") @RequestParam String version,
      @RequestParam(defaultValue = "false") boolean force
  ) {
    return ResponseEntity.accepted().body(service.startImport(register, version, force));
  }

  @GetMapping("/status/{jobId}")
  @Operation(summary = "Get the status of an import job")
  public ResponseEntity<ImportJobInfo> getStatus(@PathVariable UUID jobId) {
    return jobTracker.getJob(jobId).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
  }
}

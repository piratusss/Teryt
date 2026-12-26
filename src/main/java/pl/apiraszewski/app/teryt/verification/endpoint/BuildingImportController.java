package pl.apiraszewski.app.teryt.verification.endpoint;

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
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.verification.domain.model.BuildingImportReport;
import pl.apiraszewski.app.teryt.verification.domain.service.BuildingImportJobService;
import pl.apiraszewski.app.teryt.verification.domain.service.BuildingImportService;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Administrative endpoints for loading official PRG addresses (require {@code ADMIN} role).
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/admin/buildings/import")
@Tag(name = "Buildings Admin", description = "Import of official PRG addresses used by address verification")
public class BuildingImportController {

  private final BuildingImportJobService jobService;
  private final BuildingImportService importService;
  private final ImportJobTracker jobTracker;

  @PostMapping
  @Operation(summary = "Import PRG addresses in the background",
      description = "Replaces the addresses of each imported voivodeship. Returns 202 with a job, 400 when the file or "
          + "voivodeship does not exist, 409 when another import is running.")
  public ResponseEntity<ImportJobInfo> startImport(
      @Parameter(description = "Name of a PRG archive in the import directory on the server")
      @RequestParam String file,
      @Parameter(description = "Two-digit voivodeship codes, all when omitted")
      @RequestParam(defaultValue = "") Set<String> voivodeships
  ) {
    return ResponseEntity.accepted().body(jobService.start(file, voivodeships));
  }

  @GetMapping("/status/{jobId}")
  @Operation(summary = "Get the status of an import job")
  public ResponseEntity<ImportJobInfo> getStatus(@PathVariable UUID jobId) {
    return jobTracker.getJob(jobId).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
  }

  @GetMapping("/report")
  @Operation(summary = "Get the latest import of every voivodeship with rejected addresses")
  public List<BuildingImportReport> getReports() {
    return importService.getReports();
  }
}

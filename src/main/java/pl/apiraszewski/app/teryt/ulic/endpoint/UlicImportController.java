package pl.apiraszewski.app.teryt.ulic.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicImportService;

import java.io.IOException;
import java.util.UUID;

/**
 * Controller class for importing ULIC data from CSV files synchronously or asynchronously.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/ulic/csv")
@Slf4j
@Tag(name = "ULIC Import", description = "Endpoints for importing ULIC street catalogs")
public class UlicImportController {

    private final UlicImportService ulicImportService;
    private final ImportJobTracker jobTracker;

    @PostMapping("/upload")
    @Operation(summary = "Upload and import ULIC CSV synchronously")
    public ResponseEntity<Void> importUlic(@RequestParam("file") MultipartFile file) throws IOException {
        ulicImportService.importUlic(file);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/upload-async")
    @Operation(summary = "Upload and import ULIC CSV asynchronously in background")
    public ResponseEntity<ImportJobInfo> importUlicAsync(@RequestParam("file") MultipartFile file) throws IOException {
        ImportJobInfo job = jobTracker.createJob("ULIC");
        ulicImportService.importUlicAsync(file.getBytes(), job.getJobId());
        return ResponseEntity.accepted().body(job);
    }

    @GetMapping("/status/{jobId}")
    @Operation(summary = "Get the status and progress of an import job")
    public ResponseEntity<ImportJobInfo> getStatus(@PathVariable UUID jobId) {
        return jobTracker.getJob(jobId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}

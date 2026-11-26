package pl.apiraszewski.app.teryt.simc.endpoint;

import io.swagger.v3.oas.annotations.Operation;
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
import pl.apiraszewski.app.teryt.simc.domain.service.SimcImportService;

import java.io.IOException;
import java.util.UUID;

/**
 * Controller class for importing SIMC data from CSV files synchronously or asynchronously.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/simc/csv")
@Tag(name = "SIMC Import", description = "Endpoints for importing SIMC locality catalogs")
public class SimcImportController {

    private final SimcImportService simcImportService;
    private final ImportJobTracker jobTracker;

    @PostMapping("/upload")
    @Operation(summary = "Upload and import SIMC CSV synchronously")
    public ResponseEntity<Void> uploadSimc(@RequestParam("file") MultipartFile file) throws IOException {
        simcImportService.importSimc(file);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/upload-async")
    @Operation(summary = "Upload and import SIMC CSV asynchronously in background")
    public ResponseEntity<ImportJobInfo> uploadSimcAsync(@RequestParam("file") MultipartFile file) throws IOException {
        ImportJobInfo job = jobTracker.createJob("SIMC");
        simcImportService.importSimcAsync(file.getBytes(), job.getJobId());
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

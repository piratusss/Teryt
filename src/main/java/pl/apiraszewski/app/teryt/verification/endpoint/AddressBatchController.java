package pl.apiraszewski.app.teryt.verification.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import pl.apiraszewski.app.teryt.verification.domain.service.AddressBatchService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Verification of address files (requires {@code ADMIN} role).
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/admin/addresses/verify")
@Tag(name = "Address files", description = "Verification of addresses from CSV files")
public class AddressBatchController {

  private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

  private final AddressBatchService batchService;
  private final ImportJobTracker jobTracker;

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(summary = "Verify addresses of a CSV file in the background",
      description = "The file needs a header. Returns 202 with a job, 400 for a wrong file, 409 when another file is being verified.")
  public ResponseEntity<ImportJobInfo> start(
      @RequestParam("file") MultipartFile file,
      @Parameter(description = "Address column; by default 'adres' or 'address', or the only column") @RequestParam(required = false) String column
  ) throws IOException {
    return ResponseEntity.accepted().body(batchService.start(file.getBytes(), column));
  }

  @GetMapping("/status/{jobId}")
  @Operation(summary = "Get the progress of a verification")
  public ResponseEntity<ImportJobInfo> getStatus(@PathVariable UUID jobId) {
    return jobTracker.getJob(jobId).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
  }

  @GetMapping("/result/{jobId}")
  @Operation(summary = "Download the file with results", description = "404 until the job is finished and after the result has expired.")
  public ResponseEntity<Resource> getResult(@PathVariable UUID jobId) {
    return batchService.findResult(jobId)
        .map(file -> ResponseEntity.ok()
            .contentType(CSV)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("adresy-wynik.csv").build().toString())
            .<Resource>body(new FileSystemResource(file)))
        .orElse(ResponseEntity.notFound().build());
  }
}

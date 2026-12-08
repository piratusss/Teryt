package pl.apiraszewski.app.teryt.terc.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.terc.domain.model.TercReindexResult;
import pl.apiraszewski.app.teryt.terc.domain.service.TercEmbeddingIndexer;

import java.time.Year;
import java.util.Optional;
import java.util.UUID;

/**
 * Administrative endpoints for managing TERC semantic embeddings (requires {@code ADMIN} role).
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/admin/terc")
@Tag(name = "TERC Admin", description = "Administrative endpoints for TERC semantic embedding indexing")
public class TercAdminController {

  private final TercEmbeddingIndexer tercEmbeddingIndexer;

  @PostMapping(value = "/reindex", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(
      summary = "Reindex TERC semantic embeddings",
      description = "Generates and idempotently upserts bge-m3 embeddings for TERC units into terc_embeddings in batches of 200. "
          + "Runs asynchronously by default (202 Accepted with job ID) or synchronously when async=false (200 OK with indexing report)."
  )
  @ApiResponses({
      @ApiResponse(responseCode = "202", description = "Async reindexing job started"),
      @ApiResponse(responseCode = "200", description = "Synchronous reindexing completed with report"),
      @ApiResponse(responseCode = "401", description = "Authentication required"),
      @ApiResponse(responseCode = "403", description = "ADMIN role required"),
      @ApiResponse(responseCode = "404", description = "Requested TERC year does not exist"),
      @ApiResponse(responseCode = "409", description = "Reindexing is already in progress")
  })
  public ResponseEntity<Object> reindex(
      @Parameter(description = "Optional TERC year to index (defaults to latest available year)")
      @RequestParam(required = false) Optional<Integer> year,
      @Parameter(description = "Whether to execute reindexing asynchronously (true) or synchronously (false)")
      @RequestParam(defaultValue = "true") boolean async
  ) {
    Optional<Year> targetYear = year != null ? year.map(Year::of) : Optional.empty();
    if (async) {
      ImportJobInfo job = tercEmbeddingIndexer.startReindexAsync(targetYear);
      return ResponseEntity.accepted().body(job);
    }
    TercReindexResult result = tercEmbeddingIndexer.reindex(targetYear);
    return ResponseEntity.ok(result);
  }

  @GetMapping(value = "/reindex/status/{jobId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get status and progress of an asynchronous TERC embedding reindex job")
  public ResponseEntity<ImportJobInfo> getReindexStatus(@PathVariable UUID jobId) {
    return tercEmbeddingIndexer.getReindexStatus(jobId)
        .map(ResponseEntity::ok)
        .orElse(ResponseEntity.notFound().build());
  }
}

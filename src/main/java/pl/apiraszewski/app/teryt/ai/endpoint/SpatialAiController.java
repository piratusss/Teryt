package pl.apiraszewski.app.teryt.ai.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.ai.domain.model.SpatialAiQueryResult;
import pl.apiraszewski.app.teryt.ai.domain.service.SpatialAiOrchestrator;
import pl.apiraszewski.app.teryt.ai.endpoint.model.SpatialAiQueryRequest;
import pl.apiraszewski.app.teryt.ai.endpoint.model.SpatialAiQueryResponse;

/**
 * REST endpoint exposing safe AI orchestration over the Polish TERC register and PostGIS spatial tools.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/ai")
@Tag(name = "TERC Spatial AI", description = "Safe AI query orchestration over the Polish TERC register")
public class SpatialAiController {

  private final SpatialAiOrchestrator spatialAiOrchestrator;

  @PostMapping(
      value = "/query",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE
  )
  @Operation(
      summary = "Query Polish TERC register using Spatial AI orchestrator",
      description = "Executes a natural-language TERC/spatial query with input guardrails, FinOps fast-path for "
          + "standalone 7-digit TERC codes, audited @Tool execution, and zero-hallucination output verification."
  )
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Query processed with answer and execution metadata"),
      @ApiResponse(responseCode = "400", description = "Input rejected by safety guardrails (blank, > 500 chars, or prompt injection)"),
      @ApiResponse(responseCode = "429", description = "Per-IP rate limit exceeded; retry after the duration in the Retry-After header"),
      @ApiResponse(responseCode = "503", description = "LLM provider temporarily unavailable or circuit breaker open without healthy fallback")
  })
  public ResponseEntity<SpatialAiQueryResponse> query(@RequestBody(required = false) SpatialAiQueryRequest request) {
    String question = request != null ? request.question() : null;
    SpatialAiQueryResult result = spatialAiOrchestrator.query(question);
    return ResponseEntity.ok(new SpatialAiQueryResponse(
        result.answer(),
        result.usedTools(),
        result.fastPath(),
        result.latencyMs(),
        result.cached(),
        result.referencedTercCodes(),
        result.degraded()
    ));
  }
}

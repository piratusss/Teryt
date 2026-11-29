package pl.apiraszewski.app.teryt.terc.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercListResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercResponse;

import java.time.Year;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static pl.apiraszewski.app.teryt.terc.endpoint.mapper.TercMapper.TERC_MAPPER;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v2/terc")
@Tag(name = "TERC V2", description = "TERC V2 Temporal & Hierarchical API")
public class TercV2Controller {

  private final TercService tercService;

  @GetMapping(value = "/voivodeships", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get list of voivodeships for specified year or latest available")
  public ResponseEntity<TercListResponse> getVoivodeships(
      @Parameter(description = "Year filter") @RequestParam(required = false) Optional<Integer> year) {
    Set<TercDetails> voivodeships = tercService.voivodeships(year.map(Year::of));
    TercListResponse response = new TercListResponse();
    response.setItems(voivodeships.stream().map(TERC_MAPPER::toTercResponse).collect(Collectors.toList()));
    return ResponseEntity.ok(response);
  }

  @GetMapping(value = "/{code}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get details of a territorial unit by TERC code")
  public ResponseEntity<TercResponse> getByCode(
      @PathVariable String code,
      @Parameter(description = "Year filter") @RequestParam(required = false) Optional<Integer> year) {
    TercDetails details = tercService.getByTercCode(new TercCode(code), year.map(Year::of));
    if (details == null) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(TERC_MAPPER.toTercResponse(details));
  }

  @GetMapping(value = "/tree", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get full administrative tree (Voivodeships -> Districts -> Communes)")
  public ResponseEntity<java.util.List<pl.apiraszewski.app.teryt.terc.domain.model.TercTreeNode>> getTree(
      @Parameter(description = "Year filter") @RequestParam(required = false) Optional<Integer> year) {
    java.util.List<pl.apiraszewski.app.teryt.terc.domain.model.TercTreeNode> tree = tercService.getTree(year.map(Year::of));
    return ResponseEntity.ok(tree);
  }

  @GetMapping(value = "/{code}/children", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get children of a territorial unit (Voivodeship -> Districts, District -> Communes)")
  public ResponseEntity<TercListResponse> getChildren(
      @PathVariable String code,
      @Parameter(description = "Year filter") @RequestParam(required = false) Optional<Integer> year) {
    Set<TercDetails> children = tercService.getChildren(new TercCode(code), year.map(Year::of));
    TercListResponse response = new TercListResponse();
    response.setItems(children.stream().map(TERC_MAPPER::toTercResponse).collect(Collectors.toList()));
    return ResponseEntity.ok(response);
  }
}

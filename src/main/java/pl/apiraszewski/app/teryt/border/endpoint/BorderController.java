package pl.apiraszewski.app.teryt.border.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.border.domain.service.BorderService;
import pl.apiraszewski.app.teryt.border.endpoint.mapper.BorderResponseMapper;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderResponse;
import pl.apiraszewski.app.teryt.border.domain.model.Border;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderListResponse;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.time.Year;
import java.util.List;
import java.util.Optional;

/**
 * This class is a controller that handles requests related to borders.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/border")
@Slf4j
public class BorderController {

  private final BorderService borderService;

  private final BorderResponseMapper borderResponseMapper;

  /**
   * Retrieves the list of voivodeships with their respective borders.
   *
   * @param year an optional parameter representing the year for which the borders are requested
   * @return a ResponseEntity containing the BorderListResponse with the list of voivodeships and their borders
   */
  @Operation(summary = "Retrieve voivodeships' borders")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200",
                   description = "Found the voivodeships",
                   content = { @Content(mediaType = "application/json",
                                        schema = @Schema(implementation = BorderListResponse.class)) }),
      @ApiResponse(responseCode = "404", description = "Voivodeships not found",
                   content = @Content)
  })
  @GetMapping("/voivodeships")
  public ResponseEntity<BorderListResponse> getVoivodeships(@RequestParam(required = false) Optional<Integer> year) {
    List<Border> voivodeships = this.borderService.voivodeships(Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(voivodeships);
    return ResponseEntity.ok(borderListResponse);
  }

  /**
   * Retrieves the districts within a given voivodeship.
   *
   * @param voivodeshipId the identifier of the voivodeship for which to retrieve the districts
   * @param year          the optional year parameter for filtering the districts by a specific year
   * @return the ResponseEntity containing the BorderListResponse of districts within the voivodeship
   */
  @Operation(
      summary = "Retrieve districts for a specific voivodeship",
      responses = {
          @ApiResponse(responseCode = "200", description = "List of districts retrieved",
                       content = @Content(mediaType = "application/json",
                                          schema = @Schema(implementation = BorderListResponse.class))),
          @ApiResponse(responseCode = "400", description = "Invalid voivodeship entered",
                       content = @Content),
          @ApiResponse(responseCode = "404", description = "Voivodeship not found",
                       content = @Content)
      },
      parameters = {
          @Parameter(name = "voivodeshipId", description = "Unique ID of the voivodeship to retrieve"),
          @Parameter(name = "year", description = "Optional year filter, to retrieve districts of the specific year")
      }
  )
  @GetMapping("/voivodeships/{voivodeshipId}/districts")
  public ResponseEntity<BorderListResponse> getDistricts(@PathVariable String voivodeshipId, @RequestParam(required = false) Optional<Integer> year) {
    List<Border> districts = this.borderService.districts(new TercCode(voivodeshipId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(districts);
    return ResponseEntity.ok(borderListResponse);
  }

  /**
   * Retrieves the list of communes based on the given voivodeship and district IDs.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param districtId    The ID of the district.
   * @param year          The optional year parameter used for filtering the communes. If provided, only communes from the specified year will be returned. If
   *                      not provided, all communes will be returned.
   * @return A ResponseEntity containing the list of communes as a BorderListResponse object.
   */
  @GetMapping("/voivodeships/{voivodeshipId}/districts/{districtId}/communes")
  public ResponseEntity<BorderListResponse> getCommunes(@PathVariable String voivodeshipId, @PathVariable String districtId,
      @RequestParam(required = false) Optional<Integer> year) {
    List<Border> communes = this.borderService.communes(new TercCode(districtId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(communes);
    return ResponseEntity.ok(borderListResponse);
  }

  @GetMapping("/voivodeships/{voivodeshipId}/communes")
  public ResponseEntity<BorderListResponse> getCommunes(@PathVariable String voivodeshipId, @RequestParam(required = false) Optional<Integer> year) {
    List<Border> borders = this.borderService.communes(new TercCode(voivodeshipId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(borders);
    return ResponseEntity.ok(borderListResponse);
  }

  @GetMapping("/{tercCode}")
  public ResponseEntity<BorderResponse> getBorder(
      @RequestParam(required = false) Optional<Integer> year,
      @PathVariable String tercCode,
      @RequestParam(required = false, defaultValue = "0") double simplify
  ) {
    Border border = this.borderService.getByTercCode(new TercCode(tercCode), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())), simplify);
    if (border == null) {
      return ResponseEntity.notFound().build();
    }
    var borderResponse = this.borderResponseMapper.mapBorderToBorderListResponse(border);
    return ResponseEntity.ok(borderResponse);
  }

  /**
   * Retrieves the border information for a given territory code and optional year.
   *
   * @param year     An optional parameter indicating the year for which the border information is requested. If not provided, the border information for all
   *                 years will be retrieved .
   * @param tercCode The territory code for which the border information is requested.
   * @return A ResponseEntity object containing the border information for the specified territory code and year if available, or a not found response
   * otherwise.
   */
  @GetMapping("/{tercCode}/find")
  public ResponseEntity getFindBorder(@RequestParam(required = false) Optional<Integer> year, @PathVariable String tercCode) {
    final var border = this.borderService.findByTercCode(tercCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    if (border != null) {
      return ResponseEntity.ok().build();
    } else {
      return ResponseEntity.notFound().build();
    }
  }

  /**
   * Finds borders containing the specified GPS coordinates using PostGIS ST_Contains.
   *
   * @param lat Latitude in WGS84
   * @param lon Longitude in WGS84
   * @return A ResponseEntity containing the BorderListResponse with borders covering this location
   */
  @Operation(summary = "Find borders covering the specified GPS coordinates (PostGIS Point-in-Polygon)")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Found borders containing the point",
                   content = { @Content(mediaType = "application/json", schema = @Schema(implementation = BorderListResponse.class)) })
  })
  @GetMapping("/locate")
  public ResponseEntity<BorderListResponse> locate(
      @RequestParam double lat,
      @RequestParam double lon
  ) {
    List<Border> borders = this.borderService.findByCoordinates(lat, lon);
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(borders);
    return ResponseEntity.ok(borderListResponse);
  }

  /**
   * Finds borders within the specified radius of GPS coordinates using PostGIS ST_DWithin.
   *
   * @param lat Latitude in WGS84
   * @param lon Longitude in WGS84
   * @param radiusKm Radius in kilometers (default: 10.0)
   * @param limit Maximum results (default: 10)
   * @return A ResponseEntity containing the BorderListResponse with nearby borders
   */
  @Operation(summary = "Find borders within radius of GPS coordinates (PostGIS ST_DWithin)")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Found nearby borders",
                   content = { @Content(mediaType = "application/json", schema = @Schema(implementation = BorderListResponse.class)) })
  })
  @GetMapping("/nearby")
  public ResponseEntity<BorderListResponse> getNearby(
      @RequestParam double lat,
      @RequestParam double lon,
      @RequestParam(required = false, defaultValue = "10.0") double radiusKm,
      @RequestParam(required = false, defaultValue = "10") int limit
  ) {
    List<Border> borders = this.borderService.findNearby(lat, lon, radiusKm, limit);
    var borderListResponse = this.borderResponseMapper.mapBorderToBorderListResponse(borders);
    return ResponseEntity.ok(borderListResponse);
  }
}

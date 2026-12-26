package pl.apiraszewski.app.teryt.simc.endpoint;

import pl.apiraszewski.app.teryt.common.util.SearchPaging;
import org.springframework.data.domain.Slice;
import static pl.apiraszewski.app.teryt.simc.endpoint.mapper.SimcMapper.SIMC_MAPPER;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcListResponse;
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcLocalityResponse;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;

import java.time.Year;
import java.util.Optional;
import java.util.Set;

/**
 * This class is the controller for the Simc API. It provides the endpoints for retrieving cities
 * based on different criteria.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/simc")
@Tag(name = "Simc", description = "Simc API")
public class SimcController {

  private final SimcService simcService;

  /**
   * Retrieves a set of cities in a specific voivodeship.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param year          An optional parameter specifying a specific year. If provided, only cities from that year will be returned. If not provided, cities
   *                      from all years will be returned.
   * @param basic         A boolean value indicating whether to return basic details or full details of the cities. If true, only basic details will be
   *                      returned. If false, full details will be returned.
   * @return A response entity containing a list of cities in the specified voivodeship.
   */
  @Operation(summary = "Retrieve cities by voivodeship",
             description = "Retrieves a set of cities in a specific voivodeship, with an optional specification of a specific year and level of detail.")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Successful operation"),
      @ApiResponse(responseCode = "404", description = "Voivodeship not found")
  })
  @GetMapping("/voivodeships/{voivodeshipId}/cities")
  public ResponseEntity<SimcListResponse> getCitiesByVoivodeship(
      @Parameter(description = "The ID of the voivodeship.") @PathVariable String voivodeshipId,
      @Parameter(description = "An optional parameter specifying a specific year.") @RequestParam(required = false) Integer year,
      @Parameter(description = "A boolean value indicating whether to return basic details or full details of the cities.") @RequestParam(required = false,
                                                                                                                                          defaultValue = "false") Boolean basic
  ) {
    final Set<SimcDetails> cities =
        simcService.voivodeshipCities(voivodeshipId, Optional.ofNullable(getQueryYear(year)), basic);
    return ResponseEntity.ok(mapCitiesToResponse(cities));
  }

  /**
   * Retrieves a list of cities belonging to a specific district, identified by the provided voivodeship ID and district ID.
   *
   * @param voivodeshipId The ID of the voivodeship to retrieve cities from. (required)
   * @param districtId    The ID of the district to retrieve cities from. (required)
   * @param year          An optional parameter specifying a specific year. If provided, only cities from that year will be returned. If not provided, cities from all years will be
   * returned. (optional)
   * @param basic         A boolean value indicating whether to return basic information of the cities. If true, only basic details will be returned. If false, full details will be
   * returned. (optional)
   * @return A ResponseEntity containing a SimcListResponse, which holds a list of cities in the specified district.
   *
   * @throws IllegalArgumentException if voivodeshipId or districtId is null.
   */
  @GetMapping("/voivodeships/{voivodeshipId}/district/{districtId}/cities")
  @Operation(summary = "Retrieve cities by district",
             responses = {
                 @ApiResponse(responseCode = "200", description = "A list of cities"),
                 @ApiResponse(responseCode = "404", description = "Invalid ID supplied"),
                 @ApiResponse(responseCode = "500", description = "Server error")
             }
  )
  public ResponseEntity<SimcListResponse> getCitiesByDistrict(
      @Parameter(description = "ID of voivodeship to return", required = true)
      @PathVariable String voivodeshipId,

      @Parameter(description = "ID of district to return", required = true)
      @PathVariable String districtId,

      @Parameter(description = "Year of the city date", required = false)
      @RequestParam(required = false) Integer year,

      @Parameter(description = "To get basic information", required = false)
      @RequestParam(required = false, defaultValue = "false") Boolean basic) {

    final Set<SimcDetails> cities = this.simcService.districtCities(voivodeshipId, districtId, Optional.ofNullable(getQueryYear(year)), basic);
    return ResponseEntity.ok(mapCitiesToResponse(cities));
  }
  /**
   * Retrieves cities by community.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param districtId    The ID of the district.
   * @param communesId    The ID of the community.
   * @param year          An optional parameter specifying the year of data collection.
   * @param basic         A boolean parameter indicating whether to return basic details or full details of the cities.
   * @return A ResponseEntity containing a SimcListResponse, which holds a list of cities in the specified community.
   */
  @Operation(summary = "Retrieve cities by community",
             responses = {
                 @ApiResponse(responseCode = "200", description = "A list of cities"),
                 @ApiResponse(responseCode = "404", description = "Invalid ID supplied"),
                 @ApiResponse(responseCode = "500", description = "Server error")
             }
  )
  @GetMapping("/voivodeships/{voivodeshipId}/district/{districtId}/communes/{communesId}/cities")
  public ResponseEntity<SimcListResponse> getCitiesByCommunity(
      @Parameter(required = true, description = "Voivodeship id")
      @PathVariable String voivodeshipId,
      @Parameter(required = true, description = "District id")
      @PathVariable String districtId,
      @Parameter(required = true, description = "Communes id")
      @PathVariable String communesId,
      @Parameter(description = "which year the data is collected")
      @RequestParam(required = false) Optional<Integer> year,
      @Parameter(description = "The basic parameter is equal to true, it is responsible for showing the basic cities from the simc system. So the symbol field equals the value in the symbol_pod field ")
      @RequestParam(required = false, defaultValue = "false") Boolean basic) {

    Set<SimcDetails> cities = this.simcService.communesCitiesByYear(communesId, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())),
        basic.booleanValue());

    return ResponseEntity.ok(mapCitiesToResponse(cities));
  }

  /**
   * Retrieves cities by symbol and year.
   *
   * @param tercCode The tercCode from the terc database.
   * @param year     An optional parameter specifying a specific year. If provided, only cities from that year will be returned.
   *                 If not provided, cities from all years will be returned.
   * @param basic    A boolean value indicating whether to return basic details or full details of the cities.
   *                 If true, only basic details will be returned. If false, full details will be returned.
   * @return A ResponseEntity containing a SimcListResponse, which holds a list of cities matching the specified symbol and year.
   */
  @GetMapping("/{tercCode}")
  public ResponseEntity<SimcListResponse> getCitiesBySymbolByYear(
      @Parameter(required = true, allowEmptyValue = false, description = "Variable tercCode from the terc database")
      @PathVariable String tercCode, @RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = false, defaultValue = "false") Boolean basic) {

    Set<SimcDetails> cities = this.simcService.citiesByCodeAndYear(tercCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())),
        basic.booleanValue());
    return ResponseEntity.ok(mapCitiesToResponse(cities));
  }

  /**
   * Searches for cities based on the given parameters.
   *
   * @param year (optional) The year of the cities to search for
   * @param phrase (required) The search term to match against city names
   * @param basic (optional) A flag indicating whether to return basic city details or full details. Defaults to false.
   * @return A ResponseEntity containing a SimcListResponse, which holds a list of cities matching the search criteria
   */
  @GetMapping(value = "/search")
  public ResponseEntity<SimcListResponse> search(@RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = true) Optional<String> phrase,
      @RequestParam(required = false, defaultValue = "false") Boolean basic,
      @Parameter(description = "Page number, starting from 0") @RequestParam(required = false, defaultValue = "0") int page,
      @Parameter(description = "Maximum number of items, 1-1000") @RequestParam(required = false, defaultValue = SearchPaging.DEFAULT_LIMIT) int limit) {
    Slice<SimcDetails> cities = this.simcService.search(phrase, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())), basic,
        SearchPaging.of(page, limit));
    return ResponseEntity.ok().header(SearchPaging.HAS_NEXT_HEADER, String.valueOf(cities.hasNext())).body(SIMC_MAPPER.toSimcListResponse(cities.getContent()));

  }

  @Operation(summary = "Retrieve a locality with its coordinates and inflection",
             description = "Coordinates and inflection come from the National Register of Geographical Names (PRNG) and are null when it does not have the locality.")
  @GetMapping("/localities/{symbol}")
  public ResponseEntity<SimcLocalityResponse> getLocality(
      @Parameter(description = "SIMC symbol", example = "0918123") @PathVariable String symbol) {
    return ResponseEntity.of(simcService.getLocality(symbol).map(SIMC_MAPPER::toSimcLocalityResponse));
  }

  private Year getQueryYear(Integer year) {
    return year == null ? null : Year.of(year);
  }

  private SimcListResponse mapCitiesToResponse(Set<SimcDetails> districtCities) {
    return SIMC_MAPPER.toSimcListResponse(districtCities);
  }

}

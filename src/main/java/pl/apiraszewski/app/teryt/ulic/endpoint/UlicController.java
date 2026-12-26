package pl.apiraszewski.app.teryt.ulic.endpoint;

import static pl.apiraszewski.app.teryt.ulic.endpoint.mapper.UlicMapper.TERC_MAPPER;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;
import pl.apiraszewski.app.teryt.ulic.endpoint.mapper.UlicMapper;
import pl.apiraszewski.app.teryt.ulic.endpoint.model.UlicListResponse;

import java.time.Year;
import java.util.Optional;
import java.util.Set;

/**
 * UlicController is a REST controller that provides endpoints for retrieving information about streets.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/ulic")
@Tag(name = "Ulic", description = "Ulic API")
public class UlicController {

  private final UlicService ulicService;


  /**
   * Retrieves the streets in a specific voivodeship.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param year Optional: The year for which to retrieve the data. If not provided, the current year will be used.
   * @return The ResponseEntity containing UlicListResponse object representing the streets in the voivodeship.
   */
  @GetMapping("/voivodeship/{voivodeshipId}/streets")
  public ResponseEntity<UlicListResponse> getStreetsByVoivodeship(@PathVariable String voivodeshipId, @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> voivodeshipStreets = this.ulicService.voivodeshipStreets(voivodeshipId,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(voivodeshipStreets);

    return ResponseEntity.ok(response);
  }

  /**
   * Retrieves the streets in a specific district.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param districtId The ID of the district.
   * @param year Optional: The year for which to retrieve the data. If not provided, the current year will be used.
   * @return The ResponseEntity containing UlicListResponse object representing the streets in the district.
   */
  @GetMapping("/voivodeship/{voivodeshipId}/district/{districtId}/streets")
  public ResponseEntity<UlicListResponse> getStreetsByDistrict(@PathVariable String voivodeshipId, @PathVariable String districtId,
      @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> districtStreets = this.ulicService.districtStreets(voivodeshipId, districtId,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(districtStreets);

    return ResponseEntity.ok(response);
  }

  /**
   * Retrieves the streets in a specific community based on the provided voivodeship ID, district ID, and commune ID.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param districtId The ID of the district.
   * @param communesId The ID of the commune.
   * @param year Optional: The year for which to retrieve the data. If not provided, the current year will be used.
   * @return The ResponseEntity containing UlicListResponse object representing the streets in the community.
   */
  @GetMapping("/voivodeship/{voivodeshipId}/district/{districtId}/communes/{communesId}/streets")
  public ResponseEntity<UlicListResponse> getStreetsByCommunity(@PathVariable String voivodeshipId, @PathVariable String districtId,
      @PathVariable String communesId, @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> communityStreets = this.ulicService.communesStreets(communesId,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(communityStreets);

    return ResponseEntity.ok(response);
  }

  /**
   * Retrieves the streets in a specific community based on the provided TERC code.
   *
   * @param tercCode The TERC code of the community.
   * @param year an optional year, the current register when missing
   * @return The ResponseEntity containing UlicListResponse representing the streets in the community.
   */
  @GetMapping("/code/{tercCode}")
  public ResponseEntity<UlicListResponse> getStreetsByTercCode(@PathVariable String tercCode, @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> communityStreets = this.ulicService.communesStreets(tercCode, year.map(Year::of));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(communityStreets);

    return ResponseEntity.ok(response);
  }

  /**
   * Retrieves the streets with the given symbol and year.
   *
   * @param symbol the symbol from the simc database
   * @param year an optional integer specifying the year to filter the streets by
   * @return a ResponseEntity object containing UlicListResponse representing the streets matching the given symbol and year
   */
  @GetMapping("/{symbol}")
  public ResponseEntity<UlicListResponse> getStreetsBySymbolByYear(
      @Parameter(required = true, allowEmptyValue = false, description = "Symbol from the simc database ") @PathVariable String symbol,
      @RequestParam(required = false) Optional<Integer> year) {

    final Set<UlicDetails> streetsByCodeAndYear = this.ulicService.streetsBySymAndYear(symbol,
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    final UlicListResponse response = TERC_MAPPER.mapUlicDetailsToUlicListResponse(streetsByCodeAndYear);

    return ResponseEntity.ok(response);
  }

}

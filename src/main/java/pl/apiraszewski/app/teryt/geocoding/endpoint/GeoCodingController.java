package pl.apiraszewski.app.teryt.geocoding.endpoint;

import static pl.apiraszewski.app.teryt.geocoding.endpoint.mapper.GeoLocalizationMapper.GEO_LOCALIZATION_MAPPER;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.geocoding.domain.model.GeoLocalization;
import pl.apiraszewski.app.teryt.geocoding.domain.service.GeoCodingService;
import pl.apiraszewski.app.teryt.geocoding.endpoint.mapper.GeoLocalizationMapper;
import pl.apiraszewski.app.teryt.geocoding.endpoint.model.GeoLocalizationListResponse;

import java.io.IOException;
import java.util.List;

/**
 * This class serves as the controller for handling geographic coding operations.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/geocoding")
public class GeoCodingController {

  private final GeoCodingService geoCodingService;

  /**
   * Retrieves the geographic localization based on the provided address.
   *
   * @param address The address to search for
   * @return A ResponseEntity containing the GeoLocalizationListResponse, or a ResponseEntity with status code 404 if no localization is found
   */
  @Operation(summary = "Get geographic localization", description = "Retrieves the geographic localization based on the provided address.")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Found the geographic localization"),
      @ApiResponse(responseCode = "404", description = "GeoLocalization not found")
  })
  @GetMapping("/general")
  public ResponseEntity<GeoLocalizationListResponse> getGeoLocalization(
      @Parameter(description = "The address to search for") @RequestParam(value = "address", required = true) String address) {

    List<GeoLocalization> geoLocalization = geoCodingService.searchLocalization(address);
    if (geoLocalization.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(new GeoLocalizationListResponse(GEO_LOCALIZATION_MAPPER.toGeoLocalizationResponse(geoLocalization)));
  }

  /**
   * Retrieves the geographic localization based on the provided address information.
   *
   * @param street      The name of the street.
   * @param houseNumber The house number.
   * @param postCode    The postal code.
   * @param city        The name of the city.
   * @return A ResponseEntity containing the GeoLocalizationListResponse, or a ResponseEntity with status code 404 if no localization is found
   */
  @Operation(summary = "Get geolocalization by address")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Found the location"),
      @ApiResponse(responseCode = "404", description = "Location not found")
  })
  @GetMapping("")
  public ResponseEntity<GeoLocalizationListResponse> getGeoLocalizationAddress(
      @Parameter(description = "The name of the street") @RequestParam(value = "street", required = false) String street,
      @Parameter(description = "The house number") @RequestParam(value = "house_number", required = false) String houseNumber,
      @Parameter(description = "The postal code") @RequestParam(value = "post_code", required = false) String postCode,
      @Parameter(description = "The name of the city") @RequestParam(value = "city", required = false) String city) {

    List<GeoLocalization> geoLocalization = geoCodingService.searchLocalization(street, houseNumber, postCode, city);
    if (geoLocalization.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(new GeoLocalizationListResponse(GEO_LOCALIZATION_MAPPER.toGeoLocalizationResponse(geoLocalization)));
  }

  /**
   * Retrieves the distance between two sets of latitude and longitude coordinates.
   *
   * @param lat1 The latitude of the first coordinate.
   * @param lon1 The longitude of the first coordinate.
   * @param lat2 The latitude of the second coordinate.
   * @param lon2 The longitude of the second coordinate.
   * @return The distance between the two coordinates in kilometers.
   */
  @GetMapping("/distance")
  @Operation(summary = "Calculate distance", description = "Retrieves the distance between two sets of latitude and longitude coordinates.")

  public ResponseEntity<Double> getDistance(
      @Parameter(description = "The latitude of the first coordinate.", required = true)
      @RequestParam Double lat1,
      @Parameter(description = "The longitude of the first coordinate.", required = true)
      @RequestParam Double lon1,
      @Parameter(description = "The latitude of the second coordinate.", required = true)
      @RequestParam Double lat2,
      @Parameter(description = "The longitude of the second coordinate.", required = true)
      @RequestParam Double lon2) {

    if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) {
      ResponseEntity.badRequest().build();
    }
    Double distance = geoCodingService.distance(lat1, lon1, lat2, lon2);
    if (distance == null) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(distance);
  }
}

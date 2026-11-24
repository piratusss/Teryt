package pl.apiraszewski.app.teryt.country.endpoint;

import static pl.apiraszewski.app.teryt.country.endpoint.mapper.CountryMapper.COUNTRY_MAPPER;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;
import pl.apiraszewski.app.teryt.country.domain.service.CountryService;
import pl.apiraszewski.app.teryt.country.endpoint.mapper.CountryMapper;
import pl.apiraszewski.app.teryt.country.endpoint.model.CountryListResponse;

import java.util.List;
import java.util.Optional;

/**
 * The CountryController class provides API endpoints for retrieving country information.
 */
@RestController
@Slf4j
@AllArgsConstructor
@RequestMapping("/v1/countries")
@Tag(name = "Country", description = "Country API")
public class CountryController {

  private final CountryService countryService;

  /**
   * Retrieves all country details from the database.
   *
   * @return The ResponseEntity object containing the CountryListResponse representing all the countries.
   */
  @Operation(summary = "Get all countries", description = "This operation retrieves all countries from the database.")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Successful retrieval of countries list",
                   content = { @Content(mediaType = "application/json", schema = @Schema(implementation = CountryListResponse.class)) }),
      @ApiResponse(responseCode = "400", description = "Bad Request",
                   content = @Content),
      @ApiResponse(responseCode = "500", description = "Server error",
                   content = @Content),
  })
  @GetMapping(value = "")
  public ResponseEntity<CountryListResponse> getAllCountries() {
    var allCountry = countryService.getAllCountry();
    var countryListResponse = COUNTRY_MAPPER.toCountryListResponse(allCountry);
    return ResponseEntity.ok(countryListResponse);
  }

  /**
   * Searches for country details based on the given search phrase and language. If the language is English, it searches for country details by English name. If
   * the language is not provided or not English, it searches for country details by Polish name.
   *
   * @param phrase An Optional string representing the search phrase.
   * @param lang   An Optional string representing the language. Allowed values are "pl" and "en". If the language is not provided or not English, Polish name
   *               search will be performed.
   * @return A ResponseEntity object containing the CountryListResponse representing the countries that match the search criteria.
   */
  @ApiResponses({
      @ApiResponse(responseCode = "200",
                   description = "Successful operation",
                   content = @Content(schema = @Schema(implementation = CountryListResponse.class))),
      @ApiResponse(responseCode = "400", description = "Bad Request"),
  })
  @GetMapping(value = "/search")
  public ResponseEntity<CountryListResponse> search(
      @Parameter(description = "The search phrase", required = true, example = "Poland")
      @RequestParam(required = true) Optional<String> phrase,
      @Parameter(description = "Language. Allowed values are 'pl' (for Polish) and 'en' (for English)", required = false, example = "en")
      @RequestParam(required = false) Optional<String> lang) {
    if (lang.isEmpty()) {
      return ResponseEntity.badRequest().build();
    }
    List<CountryDetails> searchResult = performSearch(phrase, lang.get());
    if (searchResult == null) {
      return ResponseEntity.badRequest().build();
    }

    CountryListResponse countryListResponse = COUNTRY_MAPPER.toCountryListResponse(searchResult);
    return ResponseEntity.ok(countryListResponse);
  }

  private List<CountryDetails> performSearch(Optional<String> phrase, String lang) {
    if (lang.equalsIgnoreCase("en")) {
      return countryService.searchByEnglishName(phrase);
    } else if (lang.equalsIgnoreCase("pl")) {
      return countryService.searchByPolishName(phrase);
    }
    return null;
  }
}

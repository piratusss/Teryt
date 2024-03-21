package pl.apiraszewski.app.teryt.country.endpoint;

import static pl.apiraszewski.app.teryt.country.endpoint.mapper.CountryMapper.COUNTRY_MAPPER;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
  @Operation(summary = "Get all countries")
  @ApiResponses()
  @GetMapping(value = "")
  public ResponseEntity<CountryListResponse> getAllCountries() {
    List<CountryDetails> allCountry = countryService.getAllCountry();
    CountryListResponse countryListResponse = COUNTRY_MAPPER.toCountryListResponse(allCountry);
    return ResponseEntity.ok(countryListResponse);
  }

  /**
   * Searches for country details based on the given search phrase and language.
   * If the language is English, it searches for country details by English name.
   * If the language is not provided or not English, it searches for country details by Polish name.
   *
   * @param phrase An Optional string representing the search phrase.
   * @param lang   An Optional string representing the language.
   *               Allowed values are "pl" and "en".
   *               If the language is not provided or not English, Polish name search will be performed.
   * @return A ResponseEntity object containing the CountryListResponse representing the countries that match the search criteria.
   */
  @ApiResponses()
  @GetMapping(value = "/search")
  public ResponseEntity<CountryListResponse> search(@Parameter(description = "phrase", required = true) @RequestParam(required = true) Optional<String> phrase,
      @Parameter(description = "lang", required = false, allowEmptyValue = true, example = "pl, en") @RequestParam(required = false) Optional<String> lang) {
    if (lang.isPresent() && lang.get().startsWith("en")) {
      return ResponseEntity.ok(COUNTRY_MAPPER.toCountryListResponse(countryService.searchByEnglishName(phrase)));
    }
    List<CountryDetails> search = countryService.searchByPolishName(phrase);
    CountryListResponse countryListResponse = COUNTRY_MAPPER.toCountryListResponse(search);
    return ResponseEntity.ok(countryListResponse);
  }
}

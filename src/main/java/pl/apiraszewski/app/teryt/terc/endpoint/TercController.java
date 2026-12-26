package pl.apiraszewski.app.teryt.terc.endpoint;

import pl.apiraszewski.app.teryt.common.util.SearchPaging;
import org.springframework.data.domain.Slice;
import static pl.apiraszewski.app.teryt.terc.endpoint.mapper.TercMapper.TERC_MAPPER;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Year;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.infrastructure.validation.annotation.Teryt;
import pl.apiraszewski.app.teryt.terc.domain.model.CommuneDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.terc.endpoint.model.CommuneDetailListResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercDetailResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercListResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercListWithPathResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercStatisticsResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercWithPathResponse;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/terc")
@Tag(name = "Terc", description = "Terc API")
public class TercController {

  private final TercService tercService;

  /**
   * Retrieves a list of all voivodeships.
   *
   * @param year an optional representing the year of the Terc bases
   * @return a ResponseEntity containing a TercListResponse object
   */
  @Operation(summary = "Retrieve a list of all voivodeships",
             description = "An optional year parameter can be provided to filter the voivodeships by the year of the Terc bases")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Success"),
      @ApiResponse(responseCode = "404", description = "Not found"),
      @ApiResponse(responseCode = "500", description = "Internal server error")
  })
  @GetMapping("/voivodeships")
  public ResponseEntity<TercListResponse> getVoivodeships(@RequestParam(required = false) Optional<Integer> year) {
    final Set<TercDetails> voivodeships = this.tercService.voivodeships(Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    return ResponseEntity.ok(TERC_MAPPER.mapTercDetailsToTercListResponse(voivodeships));
  }

  @Operation(summary = "Get full administrative tree (Voivodeships -> Districts -> Communes)")
  @GetMapping("/tree")
  public ResponseEntity<List<pl.apiraszewski.app.teryt.terc.domain.model.TercTreeNode>> getTree(
      @RequestParam(required = false) Optional<Integer> year
  ) {
    List<pl.apiraszewski.app.teryt.terc.domain.model.TercTreeNode> tree = this.tercService.getTree(year.map(Year::of));
    return ResponseEntity.ok(tree);
  }

  @Operation(summary = "Get children of a territorial unit (Voivodeship -> Districts, District -> Communes)")
  @GetMapping("/{code}/children")
  public ResponseEntity<TercListResponse> getChildren(
      @PathVariable String code,
      @RequestParam(required = false) Optional<Integer> year
  ) {
    Set<TercDetails> children = this.tercService.getChildren(new TercCode(code), year.map(Year::of));
    TercListResponse response = new TercListResponse();
    response.setItems(children.stream().map(TERC_MAPPER::toTercResponse).toList());
    return ResponseEntity.ok(response);
  }

  /**
   * Get all districts in voivodeship.
   *
   * @param voivodeshipId Voivodeship Id. Integer value. (required)
   * @param year          The year of Terc bases. If the value is empty, it will get the data from the last one available. (optional)
   * @return ResponseEntity containing a TercListResponse object.
   */
  @Operation(summary = "Get all districts in voivodeship")
  @GetMapping("/voivodeships/{voivodeshipId}/districts")
  public ResponseEntity<TercListResponse> getDistricts(
      @Parameter(description = "Voivodeship Id. Integer value",
                 required = true)
      @PathVariable String voivodeshipId,
      @Parameter(description = "The year of Terc bases. If the value is empty, it will get the data from the last one available  ",
                 required = false)
      @RequestParam(required = false) Optional<Integer> year) {
    Set<TercDetails> districts = this.tercService.districts(new TercCode(voivodeshipId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    TercListResponse tercListResponse = TERC_MAPPER.mapTercDetailsToTercListResponse(districts);
    return ResponseEntity.ok(tercListResponse);
  }

  /**
   * Get all communes in districts.
   *
   * @param voivodeshipId Voivodeship Id. Integer value (required)
   * @param districtId    District Id. Integer value (required)
   * @param year          The year of Terc bases. If the value is empty, it will get the data from the last one available (optional)
   * @param simc          Boolean value indicating whether to include simc or not. Default is true (optional)
   * @return ResponseEntity with TercListResponse containing the list of communes
   */
  @Operation(summary = "Get all communes in districts")
  @GetMapping("/voivodeships/{voivodeshipId}/districts/{districtId}/communes")
  public ResponseEntity<TercListResponse> getCommunes(@Parameter(description = "Voivodeship Id. Integer value",
                                                                 required = true) @PathVariable String voivodeshipId,
      @Parameter(description = "District Id. Integer value",
                 required = true)
      @PathVariable String districtId,
      @Parameter(description = "The year of Terc bases. If the value is empty, it will get the data from the last one available  ",
                 required = false)
      @RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = false, defaultValue = "true") Boolean simc) {
    Set<TercDetails> communes = this.tercService.communes(new TercCode(districtId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())), simc);
    TercListResponse tercListResponse = TERC_MAPPER.mapTercDetailsToTercListResponse(communes);
    return ResponseEntity.ok(tercListResponse);
  }

  /**
   * Get all communes in a specific voivodeship.
   *
   * @param voivodeshipId Voivodeship ID (Integer value)
   * @param year          The year of Terc bases. If the value is empty, it will get the data from the last one available (optional)
   * @param simc          A flag indicating whether to include SIMC codes or not (default: true)
   * @return ResponseEntity<TercListResponse> A response entity with the list of communes in the specified voivodeship
   */
  @Operation(summary = "Get all communes in voivodeship")
  @GetMapping("/voivodeships/{voivodeshipId}/communes")
  public ResponseEntity<TercListResponse> getCommunes(@Parameter(description = "Voivodeship Id. Integer value ") @PathVariable String voivodeshipId,
      @Parameter(description = "The year of Terc bases. If the value is empty, it will get the data from the last one available  ",
                 required = false)
      @RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = false, defaultValue = "true") Boolean simc) {
    Set<TercDetails> communes = this.tercService.communes(new TercCode(voivodeshipId), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())), simc);
    TercListResponse tercListResponse = TERC_MAPPER.mapTercDetailsToTercListResponse(communes);
    return ResponseEntity.ok(tercListResponse);
  }

  /**
   * This method retrieves Terc details based on the provided year and tercCode. The year parameter is optional and represents the year of the Terc bases. The
   * tercCode parameter is a string representing the tercCode. If the tercCode does not match a specific pattern, a ResponseEntity with a not found status is
   * returned. If no Terc details are found for the given tercCode and year, a ResponseEntity with a not found status is returned. Otherwise, the Terc details
   * are mapped to a TercDetailResponse object using the TERC_MAPPER and returned as a ResponseEntity.
   *
   * @param year     an optional representing the year of the Terc bases
   * @param tercCode a string representing the tercCode
   * @return a ResponseEntity containing a TercDetailResponse object
   */
  @Operation(summary = "Get Terc details")
  @GetMapping("/{tercCode}")
  public ResponseEntity<TercDetailResponse> get(@RequestParam(required = false) Optional<Integer> year, @Teryt @PathVariable String tercCode) {
    final TercDetails terc = this.tercService.getByTercCode(new TercCode(tercCode), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    return ResponseEntity.ok(TERC_MAPPER.toTercDetailsResponse(terc));
  }

  /**
   * This method finds a list of TercDetails based on the provided year and tercCode. It checks if the tercCode matches a specific pattern and if not, returns a
   * ResponseEntity with a not found status. Then it calls the tercService match method to retrieve the TercDetails based on the tercCode and year. If no
   * TercDetails are found, it returns a ResponseEntity with a not found status. Finally, it maps the TercDetails to TercDetailResponse objects using the
   * TERC_MAPPER and returns a ResponseEntity with the list of TercDetailResponse.
   *
   * @param year     an Optional representing the year of the Terc bases
   * @param tercCode a String representing the tercCode
   * @return a ResponseEntity containing a list of TercDetailResponse objects
   */
  @GetMapping("/{tercCode}/communes/find")
  public ResponseEntity<List<TercDetailResponse>> find(@RequestParam(required = false) Optional<Integer> year, @PathVariable String tercCode) {
    final Matcher matcher = Pattern.compile("(\\d{6,}+).*").matcher(tercCode);
    if (matcher.find() == false) {
      return ResponseEntity.notFound().build();
    }
    Set<TercDetails> terc = this.tercService.match(tercCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    if (terc.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    List<TercDetailResponse> tercResponse = TERC_MAPPER.toTercDetailsResponse(terc);
    return ResponseEntity.ok(tercResponse);

  }

  /**
   * Retrieves a list of communes with details.
   *
   * @param year           The year of Terc bases. If the value is empty, it will get the data from the last one available.
   * @param parentTercCode The code of the parent Terc. If the value is empty, it will retrieve all communes.
   * @return A ResponseEntity object containing the list of CommuneDetails.
   */

  @Operation(summary = "Get all communes with details")
  @GetMapping(value = "/communes/list")
  public ResponseEntity<CommuneDetailListResponse> getList(
      @Parameter(description = "The year of Terc bases. If the value is empty, it will get the data from the last one available  ")
      @RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = false) Optional<String> parentTercCode) {
    List<CommuneDetails> terc = this.tercService.getCommunesListWithParent(Optional.ofNullable(parentTercCode.isEmpty() ? null : parentTercCode.get()),
        Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    return ResponseEntity.ok(TERC_MAPPER.toCommuneDetailListResponse(terc));
  }

  /**
   * Searches for Terc details based on the provided year and phrase. If the year is not provided, it will get the data from the last available year.
   *
   * @param year   an optional representing the year of the Terc bases
   * @param phrase an optional representing the phrase to search for in Terc details
   * @return a ResponseEntity containing a TercListResponse object
   */
  @GetMapping(value = "/search")
  public ResponseEntity<TercListResponse> search(
      @Parameter(description = "The year of Terc bases. If the value is empty, it will get the data from the last one available")
      @RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = false) Optional<String> phrase,
      @Parameter(description = "Page number, starting from 0") @RequestParam(required = false, defaultValue = "0") int page,
      @Parameter(description = "Maximum number of items, 1-1000") @RequestParam(required = false, defaultValue = SearchPaging.DEFAULT_LIMIT) int limit) {
    final Slice<TercDetails> terc = this.tercService.search(phrase, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())),
        SearchPaging.of(page, limit));
    return ResponseEntity.ok().header(SearchPaging.HAS_NEXT_HEADER, String.valueOf(terc.hasNext())).body(TERC_MAPPER.mapTercDetailsToTercListResponse(terc.getContent()));

  }

  /**
   * Adds the voivodeship and district information to each element in the given list of TercDetails. The voivodeship and district names are obtained from the
   * TercCode of each element using the specified year if available. If the communesLimit parameter is true, only elements that don't exceed the limit will be
   * included in the result.
   *
   * @param year             an Optional representing the year of the Terc bases
   * @param communesLimit    a Boolean indicating whether to apply the communes limit filter
   * @param terc             a List of TercDetails objects to modify
   * @param tercListResponse a TercListWithPathResponse object representing the response
   */
  @GetMapping(value = "/search/details", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TercListWithPathResponse> searchWithPath(
      @Parameter(description = "The year of Terc bases. If the value is empty, it will get the data from the last one available  ") @RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = false) Optional<String> phrase, @RequestParam(required = true, defaultValue = "false") Boolean communesLimit,
      @Parameter(description = "Page number, starting from 0") @RequestParam(required = false, defaultValue = "0") int page,
      @Parameter(description = "Maximum number of items, 1-1000") @RequestParam(required = false, defaultValue = SearchPaging.DEFAULT_LIMIT) int limit) {
    final Slice<TercDetails> terc = this.tercService.search(phrase, Optional.ofNullable(getQueryYear(year.orElse(null))),
        SearchPaging.of(page, limit));
    final TercListWithPathResponse tercListResponse = new TercListWithPathResponse();
    tercListResponse.setItems(new LinkedList<>());
    addTercPath(year, communesLimit, terc.getContent(), tercListResponse);
    return ResponseEntity.ok().header(SearchPaging.HAS_NEXT_HEADER, String.valueOf(terc.hasNext())).body(tercListResponse);
  }

  private Year getQueryYear(Integer year) {
    return year == null ? null : Year.of(year);
  }

  /**
   * Adds the voivodeship and district information to each element in the given list of TercDetails. The voivodeship and district names are obtained from the
   * TercCode of each element using the specified year if available. If the communesLimit parameter is true, only elements that don't exceed the limit will be
   * included in the result.
   *
   * @param year             an Optional representing the year of the Terc bases
   * @param communesLimit    a Boolean indicating whether to apply the communes limit filter
   * @param terc             a List of TercDetails objects to modify
   * @param tercListResponse a TercListWithPathResponse object representing the response
   */
  private void addTercPath(Optional<Integer> year, Boolean communesLimit, List<TercDetails> terc, TercListWithPathResponse tercListResponse) {
    java.util.Set<TercCode> codesToResolve = new java.util.HashSet<>();
    for (TercDetails tercDetails : terc) {
      codesToResolve.add(tercDetails.code().voivodeship());
      tercDetails.code().district().ifPresent(codesToResolve::add);
    }
    Optional<Year> queryYear = Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get()));
    java.util.Map<String, String> namesMap = tercService.getNamesByTercCodes(codesToResolve, queryYear);

    for (TercDetails tercDetails : terc) {
      TercWithPathResponse tercResponse = TERC_MAPPER.toTercWithPathResponse(tercDetails);
      if (tercDetails.level().equals(TercLevel.VOIVODESHIP)) {

      } else if (tercDetails.level().equals(TercLevel.DISTRICT) || tercDetails.level().equals(TercLevel.CAPITAL_AS_DISTRICT) || tercDetails.level()
          .equals(TercLevel.CITY_AS_DISTRICT)) {
        tercResponse.setVoivodeshipName(namesMap.get(tercDetails.code().voivodeship().toString()));
      } else {

        if (communesLimit) {
          boolean b = tercListResponse.getItems().stream().anyMatch(tercWithPathResponse -> {

            if (tercWithPathResponse.getId().length() != 6) {
              return false;
            }
            if (tercDetails.code().toString().length() != 7) {
              return false;
            }
            if (tercWithPathResponse.getId().equalsIgnoreCase(tercDetails.code().toString().substring(0, 6))) {
              return true;
            }
            return false;

          });

          if (b) {
            continue;
          }
        }
        tercResponse.setVoivodeshipName(namesMap.get(tercDetails.code().voivodeship().toString()));
        tercDetails.code().district().ifPresent(d -> tercResponse.setDistrictName(namesMap.get(d.toString())));

        if (communesLimit) {
          tercResponse.setId(tercResponse.getId().substring(0, 6));
        }

      }
      tercListResponse.getItems().add(tercResponse);
    }
  }

  @Operation(summary = "Retrieve area and population of a unit",
             description = "Area from GUGiK, population from Statistics Poland (GUS). Works for voivodeships, districts and communes.")
  @GetMapping("/{tercCode}/statistics")
  public ResponseEntity<TercStatisticsResponse> getStatistics(@PathVariable String tercCode) {
    return ResponseEntity.of(tercService.getStatistics(new TercCode(tercCode)).map(TercStatisticsResponse::of));
  }

}

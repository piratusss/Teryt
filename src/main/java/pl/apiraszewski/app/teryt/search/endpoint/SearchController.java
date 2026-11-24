package pl.apiraszewski.app.teryt.search.endpoint;

import static pl.apiraszewski.app.teryt.simc.endpoint.mapper.SimcMapper.SIMC_MAPPER;
import static pl.apiraszewski.app.teryt.terc.endpoint.mapper.TercMapper.TERC_MAPPER;

import java.time.Year;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.search.endpoint.model.SearchListWithPathResponse;
import pl.apiraszewski.app.teryt.search.endpoint.model.SearchResponse;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

/**
 * The SearchController class handles search requests for TERC and SIMC data.
 * It provides an endpoint that returns search results along with path information.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/search")
@Transactional(readOnly = true)
public class SearchController {

  private final TercService tercService;
  private final SimcService simcService;

  /**
   * Searches for items with path based on the given parameters.
   *
   * @param year          an optional integer representing the year
   * @param phrase        a required string representing the search phrase
   * @param communesLimit an optional boolean indicating whether to limit the communes
   * @param basic         an optional boolean indicating whether to perform a basic search
   *
   * @return a ResponseEntity object with the search results
   */
  @GetMapping(value = "/details", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<SearchListWithPathResponse> searchWithPath(@RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = true) Optional<String> phrase,
      @RequestParam(required = false, defaultValue = "false") Boolean communesLimit,
      @RequestParam(required = false, defaultValue = "false") Boolean basic
  ) {
    Optional<Year> yearOptional = getYearOptional(year);
    List<TercDetails> terc = this.tercService.search(phrase, yearOptional);
    Set<SimcDetails> search = simcService.search(phrase, yearOptional, basic);
    SearchListWithPathResponse searchListWithPathResponse = new SearchListWithPathResponse();
    searchListWithPathResponse.setItems(new LinkedList<SearchResponse>());
    addTercPath(year, communesLimit, terc, searchListWithPathResponse);
    addTercPath(year, search, searchListWithPathResponse);
    return ResponseEntity.ok(searchListWithPathResponse);
  }

  /**
   * Returns an Optional Year object based on the provided optional integer representing the year.
   *
   * @param year an optional integer representing the year
   * @return an Optional Year object containing the year if it is present, otherwise an empty Optional
   */
  private Optional<Year> getYearOptional(Optional<Integer> year) {
    return year.isEmpty() ? Optional.empty() : Optional.of(Year.of(year.get()));
  }

  private void addTercPath(Optional<Integer> year, Collection<SimcDetails> simcDetails, SearchListWithPathResponse searchListWithPathResponse) {
    Optional<Year> optionalYear = year.isEmpty() ? Optional.empty() : Optional.of(Year.of(year.get()));

    for (SimcDetails details : simcDetails) {
      SearchResponse searchResponse = SIMC_MAPPER.toSearchResponse(details);
      TercCode tercCode = new TercCode(details.code());
      setNameIfNotEmpty(Optional.of(tercCode.voivodeship()), optionalYear, searchResponse::setVoivodeshipName);
      setNameIfNotEmpty(tercCode.district().or(() -> Optional.empty()), optionalYear, searchResponse::setDistrictName);
      setNameIfNotEmpty(Optional.of(tercCode), optionalYear, searchResponse::setCommuneName);
      searchListWithPathResponse.getItems().add(searchResponse);
    }
  }

  private void setNameIfNotEmpty(Optional<TercCode> tercCode, Optional<Year> optionalYear, Consumer<String> consumer) {
    tercCode.ifPresent(tc -> {
      TercDetails byTercCode = tercService.getByTercCode(tc, optionalYear);
      if (byTercCode != null) {
        consumer.accept(byTercCode.name());
      }
    });
  }

  private void addTercPath(Optional<Integer> year, Boolean communesLimit, Collection<TercDetails> terc, SearchListWithPathResponse tercListResponse) {
    Year optionalYear = year.isEmpty() ? null : Year.of(year.get());

    for (TercDetails tercDetails : terc) {
      SearchResponse tercResponse = TERC_MAPPER.toSearchResponse(tercDetails);
      TercCode voivodeshipTercCode = tercDetails.code().voivodeship();

      if (!tercDetails.level().equals(TercLevel.VOIVODESHIP)) {
        TercDetails byTercCode;
        if (isDistrictOrEquivalent(tercDetails)) {
           updateVoivodeshipNameIfExists(optionalYear, tercResponse, voivodeshipTercCode);
        } else {
          if (isCommuneLimitPassed(communesLimit, tercListResponse, tercDetails)) {
            continue;
          }

          updateVoivodeshipNameIfExists(optionalYear, tercResponse, voivodeshipTercCode);
          updateDistrictNameIfExists(optionalYear, tercResponse, tercDetails.code().district().orElse(null));

          if (communesLimit) {
            trimCodeTerc(tercResponse);
          }
        }
      }
      tercListResponse.getItems().add(tercResponse);
    }
  }

  private boolean isDistrictOrEquivalent(TercDetails tercDetails) {
    return tercDetails.level().equals(TercLevel.DISTRICT) || tercDetails.level().equals(TercLevel.CAPITAL_AS_DISTRICT)
        || tercDetails.level().equals(TercLevel.CITY_AS_DISTRICT);
  }

  private boolean isCommuneLimitPassed(Boolean communesLimit, SearchListWithPathResponse tercListResponse, TercDetails tercDetails) {
    return communesLimit && tercListResponse.getItems().stream().anyMatch(tercWithPathResponse -> {
      String codeTerc = tercWithPathResponse.getCodeTerc();
      String tercDetailsCode = tercDetails.code().toString();
      return codeTerc.length() == 6 && tercDetailsCode.length() == 7 && codeTerc.equalsIgnoreCase(tercDetailsCode.substring(0, 6));
    });
  }

  private TercDetails updateVoivodeshipNameIfExists(Year optionalYear, SearchResponse tercResponse, TercCode voivodeshipTercCode) {
    TercDetails byTercCode = tercService.getByTercCode(voivodeshipTercCode, Optional.ofNullable(optionalYear));
    if (byTercCode != null) {
      tercResponse.setVoivodeshipName(byTercCode.name());
    }
    return byTercCode;
  }

  private void updateDistrictNameIfExists(Year optionalYear, SearchResponse tercResponse, TercCode districtTercCode) {
    TercDetails byTercCode = tercService.getByTercCode(districtTercCode, Optional.ofNullable(optionalYear));
    if (byTercCode != null) {
      tercResponse.setDistrictName(byTercCode.name());
    }
  }

  private void trimCodeTerc(SearchResponse tercResponse) {
    tercResponse.setCodeTerc(tercResponse.getCodeTerc().substring(0, 6));
  }
}

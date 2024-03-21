package pl.apiraszewski.app.teryt.search.endpoint;

import static pl.apiraszewski.app.teryt.simc.endpoint.mapper.SimcMapper.SIMC_MAPPER;
import static pl.apiraszewski.app.teryt.terc.enpoint.mapper.TercMapper.TERC_MAPPER;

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

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/search")
@Transactional(readOnly = true)
public class SearchController {

  private final TercService tercService;
  private final SimcService simcService;

  @GetMapping(value = "/details", produces = MediaType.APPLICATION_JSON_UTF8_VALUE)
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
    for (TercDetails tercDetails : terc) {
      SearchResponse tercResponse = TERC_MAPPER.toSearchResponse(tercDetails);
      if (!tercDetails.level().equals(TercLevel.VOIVODESHIP)) {
        if (tercDetails.level().equals(TercLevel.DISTRICT) || tercDetails.level().equals(TercLevel.CAPITAL_AS_DISTRICT) || tercDetails.level()
            .equals(TercLevel.CITY_AS_DISTRICT)) {
          TercDetails byTercCode = tercService.getByTercCode(tercDetails.code().voivodeship(),
              Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
          if (byTercCode != null) {
            tercResponse.setVoivodeshipName(byTercCode.name());
          }
        } else {
          if (communesLimit) {
            boolean b = tercListResponse.getItems().stream().anyMatch(tercWithPathResponse -> {

              if (tercWithPathResponse.getCodeTerc().length() != 6) {
                return false;
              }
              if (tercDetails.code().toString().length() != 7) {
                return false;
              }
              if (tercWithPathResponse.getCodeTerc().equalsIgnoreCase(tercDetails.code().toString().substring(0, 6))) {
                return true;
              }
              return false;

            });

            if (b) {
              continue;
            }
          }
          TercDetails byTercCode = tercService.getByTercCode(tercDetails.code().voivodeship(),
              Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
          if (byTercCode != null) {
            tercResponse.setVoivodeshipName(byTercCode.name());
          }
          byTercCode = tercService.getByTercCode(tercDetails.code().district().get(), Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
          if (byTercCode != null) {
            tercResponse.setDistrictName(byTercCode.name());
          }

          if (communesLimit) {
            tercResponse.setCodeTerc(tercResponse.getCodeTerc().substring(0, 6));
          }

        }
      }
      tercListResponse.getItems().add(tercResponse);
    }
  }
}

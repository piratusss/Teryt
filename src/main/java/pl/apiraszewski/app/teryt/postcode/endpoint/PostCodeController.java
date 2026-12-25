package pl.apiraszewski.app.teryt.postcode.endpoint;

import java.util.LinkedHashSet;
import pl.apiraszewski.app.teryt.common.util.SearchPaging;
import org.springframework.data.domain.Slice;
import static pl.apiraszewski.app.teryt.postcode.endpoint.mapper.PostCodeMapper.POST_CODE_MAPPER;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.postcode.domain.service.PostCodeService;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeDetailsListResponse;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeDetailsResponse;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeListResponse;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;

import java.time.Year;
import java.util.Optional;
import java.util.Set;

/**
 * Controller class for handling post code related requests.
 */
@RestController
@Slf4j
@RequestMapping("/v1/postcode")
@Transactional(readOnly = true)
@AllArgsConstructor
public class PostCodeController {

  private final PostCodeService postCodeService;
  private final TercService tercService;
  private final SimcService simcService;
  private final UlicService ulicService;

  @Operation(summary = "Get all city by post code / zip code")
  @GetMapping("/{postCode}")
  public ResponseEntity<PostCodeListResponse> getCityByPostCode(@Parameter(required = true,
                                                                           allowEmptyValue = false,
                                                                           example = "05-300",
                                                                           description = "Variable postCode from the post code database ") @PathVariable String postCode,
      @Parameter(description = "Year") @RequestParam(required = false) Optional<Integer> year) {

    Set<PostCodeDetails> byPostCode = this.postCodeService.getByPostCode(postCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    PostCodeListResponse postCodeListResponse = POST_CODE_MAPPER.mapPostCodeDetailsToSPostCodeListResponse(byPostCode);
    return ResponseEntity.ok(postCodeListResponse);
  }

  @Operation(summary = "Search all city by post code / zip code")
  @GetMapping("/search/{postCode}")
  public ResponseEntity<PostCodeListResponse> searchCityByPostCode(@Parameter(required = true,
                                                                              allowEmptyValue = false,
                                                                              example = "05-300",
                                                                              description = "Variable postCode from the post code database ") @PathVariable String postCode,
      @Parameter(description = "Year") @RequestParam(required = false) Optional<Integer> year,
      @Parameter(description = "Page number, starting from 0") @RequestParam(required = false, defaultValue = "0") int page,
      @Parameter(description = "Maximum number of items, 1-1000") @RequestParam(required = false, defaultValue = SearchPaging.DEFAULT_LIMIT) int limit) {

    Slice<PostCodeDetails> byPostCode = this.postCodeService.searchByPostCode(postCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())),
        SearchPaging.of(page, limit));
    PostCodeListResponse postCodeListResponse = POST_CODE_MAPPER.mapPostCodeDetailsToSPostCodeListResponse(new LinkedHashSet<>(byPostCode.getContent()));
    return ResponseEntity.ok().header(SearchPaging.HAS_NEXT_HEADER, String.valueOf(byPostCode.hasNext())).body(postCodeListResponse);
  }

  @GetMapping("/{postCode}/details")
  public ResponseEntity<PostCodeDetailsListResponse> getCityByPostCodeDetails(@Parameter(required = true,
                                                                                         allowEmptyValue = false,
                                                                                         example = "05-300",
                                                                                         description = "Variable postCode from the post code database ") @PathVariable String postCode,
      @Parameter(description = "Year") @RequestParam(required = false) Optional<Integer> year) {

    Set<PostCodeDetails> byPostCode = this.postCodeService.getByPostCode(postCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    PostCodeDetailsListResponse postCodeListResponse = POST_CODE_MAPPER.mapPostCodeDetailsToSPostCodeDetailsListResponse(byPostCode);
    addDetails(postCodeListResponse, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    return ResponseEntity.ok(postCodeListResponse);
  }

  /**
   * Adds details to the PostCodeDetailsListResponse object.
   *
   * @param postCodeDetailsListResponse The PostCodeDetailsListResponse object to add details to.
   * @param year                        An optional Year object representing the year for which the details should be retrieved.
   */
  private void addDetails(PostCodeDetailsListResponse postCodeDetailsListResponse, Optional<Year> year) {
    for (PostCodeDetailsResponse detailsResponse : postCodeDetailsListResponse.getItems()) {
      if (detailsResponse.getTercCode() != null) {
        Optional<TercDetails> byTercCode = Optional.of(tercService.getByTercCode(new TercCode(detailsResponse.getTercCode()), year));
        if (byTercCode.isPresent()) {
          detailsResponse.setTercName(byTercCode.get().name());
        } else {
          log.warn("Not found terc details in terc db for code " + detailsResponse.getTercCode());
        }

      }
      if (detailsResponse.getSimcCode() != null) {
        Optional<SimcDetails> byTercCode = simcService.getBySimcCode(detailsResponse.getSimcCode(), year);
        if (byTercCode.isPresent()) {
          detailsResponse.setSimcName(byTercCode.get().name());
        } else {
          log.warn("Not found simc details in simc db for code " + detailsResponse.getSimcCode());
        }
      }
      if (detailsResponse.getUlicCode() != null && detailsResponse.getSimcCode() != null) {
        Optional<UlicDetails> byTercCode = ulicService.getByUlicCode(detailsResponse.getSimcCode(), detailsResponse.getUlicCode(), year);
        if (byTercCode.isPresent()) {
          detailsResponse.setUlicName(byTercCode.get().getFullName());
        } else {
          log.warn("Not found ulic details in ulic db for code " + detailsResponse.getUlicCode());
        }
      }
    }
  }
}

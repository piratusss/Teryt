package pl.apiraszewski.app.teryt.postcode.endpoint;

import java.time.Year;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import pl.apiraszewski.app.teryt.common.util.SearchPaging;
import org.springframework.data.domain.Slice;
import static pl.apiraszewski.app.teryt.postcode.endpoint.mapper.PostCodeMapper.POST_CODE_MAPPER;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.AllArgsConstructor;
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
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;


/**
 * Controller class for handling post code related requests.
 */
@RestController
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
      @Parameter(description = "Year; by default each post code comes from the newest year that has it") @RequestParam(required = false) Optional<Integer> year) {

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
      @Parameter(description = "Year; by default each post code comes from the newest year that has it") @RequestParam(required = false) Optional<Integer> year,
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
      @Parameter(description = "Year; by default each post code comes from the newest year that has it") @RequestParam(required = false) Optional<Integer> year) {

    Set<PostCodeDetails> byPostCode = this.postCodeService.getByPostCode(postCode, Optional.ofNullable(year.isEmpty() ? null : Year.of(year.get())));
    PostCodeDetailsListResponse postCodeListResponse = POST_CODE_MAPPER.mapPostCodeDetailsToSPostCodeDetailsListResponse(byPostCode);
    addDetails(postCodeListResponse);
    return ResponseEntity.ok(postCodeListResponse);
  }

  /**
   * Adds names to the entries, taken from the registers of the same year as the entry.
   *
   * @param postCodeDetailsListResponse The PostCodeDetailsListResponse object to add details to.
   */
  private void addDetails(PostCodeDetailsListResponse postCodeDetailsListResponse) {
    postCodeDetailsListResponse.getItems().stream()
        .collect(Collectors.groupingBy(PostCodeDetailsResponse::getYear))
        .forEach((year, items) -> addNames(items, Optional.of(Year.of(year))));
  }

  private void addNames(List<PostCodeDetailsResponse> items, Optional<Year> year) {
    Set<TercCode> tercCodes = codes(items, PostCodeDetailsResponse::getTercCode).stream().map(TercCode::new).collect(Collectors.toSet());
    Map<String, String> tercNames = tercService.getNamesByTercCodes(tercCodes, year);
    Map<String, String> simcNames = simcService.getNamesBySymbols(codes(items, PostCodeDetailsResponse::getSimcCode), year);
    Map<String, String> ulicNames = ulicService.getFullNamesByCodes(codes(items, PostCodeDetailsResponse::getUlicCode), year);
    for (PostCodeDetailsResponse item : items) {
      item.setTercName(tercNames.get(item.getTercCode()));
      item.setSimcName(item.getSimcCode() == null ? null : simcNames.get(item.getSimcCode()));
      item.setUlicName(item.getUlicCode() == null ? null : ulicNames.get(item.getUlicCode()));
    }
  }

  private static Set<String> codes(List<PostCodeDetailsResponse> items, Function<PostCodeDetailsResponse, String> code) {
    return items.stream().map(code).filter(Objects::nonNull).collect(Collectors.toSet());
  }
}

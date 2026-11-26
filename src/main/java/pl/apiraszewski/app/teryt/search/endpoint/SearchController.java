package pl.apiraszewski.app.teryt.search.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.search.domain.model.SearchItem;
import pl.apiraszewski.app.teryt.search.domain.service.SearchService;
import pl.apiraszewski.app.teryt.search.endpoint.mapper.SearchResponseMapper;
import pl.apiraszewski.app.teryt.search.endpoint.model.SearchListWithPathResponse;

import java.util.List;
import java.util.Optional;

/**
 * REST controller handling search requests for TERC and SIMC data with resolved hierarchical paths.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/search")
@Transactional(readOnly = true)
@Tag(name = "Search", description = "Global Search API")
public class SearchController {

  private final SearchService searchService;
  private final SearchResponseMapper searchResponseMapper;

  /**
   * Searches for items with hierarchical paths based on the given parameters.
   *
   * @param year          an optional integer representing the year
   * @param phrase        a required string representing the search phrase
   * @param communesLimit an optional boolean indicating whether to limit the communes
   * @param basic         an optional boolean indicating whether to perform a basic search
   * @return a ResponseEntity object with the search results
   */
  @GetMapping(value = "/details", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Search TERC and SIMC items with resolved hierarchical paths")
  public ResponseEntity<SearchListWithPathResponse> searchWithPath(
      @RequestParam(required = false) Optional<Integer> year,
      @RequestParam(required = true) Optional<String> phrase,
      @RequestParam(required = false, defaultValue = "false") Boolean communesLimit,
      @RequestParam(required = false, defaultValue = "false") Boolean basic
  ) {
    List<SearchItem> items = searchService.searchWithPath(phrase, year, communesLimit, basic);
    SearchListWithPathResponse response = new SearchListWithPathResponse();
    response.setItems(searchResponseMapper.toResponseList(items));
    return ResponseEntity.ok(response);
  }
}

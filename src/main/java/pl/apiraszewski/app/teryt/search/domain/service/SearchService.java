package pl.apiraszewski.app.teryt.search.domain.service;

import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.cache.annotation.Cacheable;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.search.domain.model.AutocompleteItem;
import pl.apiraszewski.app.teryt.search.domain.model.SearchItem;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;

import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Domain service for performing territorial and locality searches with resolved hierarchical paths.
 * Resolves paths in a single batch query without N+1 overhead.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SearchService {

  private final TercService tercService;
  private final SimcService simcService;
  private final UlicService ulicService;

  /**
   * Searches TERC and SIMC and resolves hierarchical paths. The page applies to each register separately, so the result
   * holds at most twice the page size; it has a next page when either register has one.
   */
  public Slice<SearchItem> searchWithPath(
      Optional<String> phrase,
      Optional<Integer> year,
      Boolean communesLimit,
      Boolean basic,
      Pageable pageable
  ) {
    Optional<Year> yearOptional = year.map(Year::of);
    Slice<TercDetails> tercPage = tercService.search(phrase, yearOptional, pageable);
    Slice<SimcDetails> simcPage = simcService.search(phrase, yearOptional, basic, pageable);

    boolean filterCommunes = communesLimit != null && communesLimit;
    List<TercDetails> filteredTerc = new ArrayList<>();
    for (TercDetails details : tercPage) {
      if (filterCommunes && (details.level().getCode().isEmpty() || details.level().getCode().get() == 3)) {
        continue;
      }
      filteredTerc.add(details);
    }

    // Collect all distinct TercCodes across all results to fetch in a single batch
    Set<TercCode> allCodes = new HashSet<>();
    for (TercDetails details : filteredTerc) {
      TercCode code = details.code();
      allCodes.add(code.voivodeship());
      code.district().ifPresent(allCodes::add);
      allCodes.add(code);
    }
    for (SimcDetails details : simcPage) {
      TercCode code = new TercCode(details.code());
      allCodes.add(code.voivodeship());
      code.district().ifPresent(allCodes::add);
      allCodes.add(code);
    }

    // 1 single batch query to resolve all names
    Map<String, String> namesMap = tercService.getNamesByTercCodes(allCodes, yearOptional);

    List<SearchItem> results = new ArrayList<>(filteredTerc.size() + simcPage.getNumberOfElements());

    // Map TERC items
    for (TercDetails details : filteredTerc) {
      TercCode code = details.code();
      boolean isCommuneOrLower = code.toString().length() > 4;
      results.add(SearchItem.builder()
          .codeTerc(code.toString())
          .name(details.name())
          .levelName(details.level().name())
          .voivodeshipName(namesMap.get(code.voivodeship().toString()))
          .districtName(code.district().map(d -> namesMap.get(d.toString())).orElse(null))
          .communeName(isCommuneOrLower ? namesMap.get(code.toString()) : null)
          .source("TERC")
          .build());
    }

    // Map SIMC items
    for (SimcDetails details : simcPage) {
      TercCode code = new TercCode(details.code());
      results.add(SearchItem.builder()
          .codeTerc(code.toString())
          .codeSimc(details.symbol())
          .codeSimcPod(details.symbolPod())
          .name(details.name())
          .levelName(details.rm())
          .voivodeshipName(namesMap.get(code.voivodeship().toString()))
          .districtName(code.district().map(d -> namesMap.get(d.toString())).orElse(null))
          .communeName(namesMap.get(code.toString()))
          .source("SIMC")
          .build());
    }

    return new SliceImpl<>(results, pageable, tercPage.hasNext() || simcPage.hasNext());
  }

  /**
   * Fast autocomplete / typeahead search across TERC, SIMC and ULIC with trigram matching and limit.
   *
   * @param phrase Search query
   * @param year Optional year
   * @param limit Max results (1-50)
   * @param type Filter by type: ALL, TERC, SIMC, ULIC
   * @return List of AutocompleteItem suggestions
   */
  @Cacheable(value = CacheConfig.CACHE_AUTOCOMPLETE, key = "#phrase + '_' + (#year != null && #year.isPresent() ? #year.get().toString() : 'CURRENT') + '_' + #limit + '_' + (#type != null ? #type : 'ALL')")
  public List<AutocompleteItem> autocomplete(String phrase, Optional<Integer> year, int limit, String type) {
    if (phrase == null) {
      return Collections.emptyList();
    }
    String trimmed = phrase.trim();
    if (trimmed.length() < 2) {
      return Collections.emptyList();
    }
    if (trimmed.length() > 100) {
      throw new IllegalArgumentException("Autocomplete phrase must not exceed 100 characters");
    }
    int maxLimit = Math.min(Math.max(limit, 1), 50);
    Optional<Year> yearOptional = year.map(Year::of);
    String searchType = type != null ? type.toUpperCase() : "ALL";

    List<AutocompleteItem> items = new ArrayList<>();
    Set<TercCode> codesToResolve = new HashSet<>();

    List<TercEntity> tercMatches = Collections.emptyList();
    if ("ALL".equals(searchType) || "TERC".equals(searchType)) {
      tercMatches = tercService.autocompleteByName(phrase.trim(), yearOptional, maxLimit);
    }

    List<SimcEntity> simcMatches = Collections.emptyList();
    if ("ALL".equals(searchType) || "SIMC".equals(searchType)) {
      simcMatches = simcService.autocompleteByName(phrase.trim(), yearOptional, maxLimit);
    }

    List<UlicEntity> ulicMatches = Collections.emptyList();
    if ("ALL".equals(searchType) || "ULIC".equals(searchType)) {
      ulicMatches = ulicService.autocompleteByName(phrase.trim(), yearOptional, maxLimit);
    }

    int[] shares = shareLimit(maxLimit, tercMatches.size(), simcMatches.size(), ulicMatches.size());
    tercMatches = tercMatches.subList(0, shares[0]);
    simcMatches = simcMatches.subList(0, shares[1]);
    ulicMatches = ulicMatches.subList(0, shares[2]);

    for (TercEntity t : tercMatches) {
      TercCode code = t.getCode();
      codesToResolve.add(code.voivodeship());
      code.district().ifPresent(codesToResolve::add);
    }
    for (SimcEntity s : simcMatches) {
      TercCode code = new TercCode(s.getCode());
      codesToResolve.add(code.voivodeship());
      code.district().ifPresent(codesToResolve::add);
      codesToResolve.add(code);
    }

    Map<String, String> namesMap = tercService.getNamesByTercCodes(codesToResolve, yearOptional);

    for (TercEntity t : tercMatches) {
      TercCode code = t.getCode();
      String voi = namesMap.get(code.voivodeship().toString());
      String pow = code.district().map(d -> namesMap.get(d.toString())).orElse(null);
      String sublabel = buildSublabel(voi, pow, null);
      items.add(AutocompleteItem.builder()
          .id(code.toString())
          .type(t.toTercDetails().level().name())
          .label(t.getName())
          .sublabel(sublabel)
          .tercCode(code.toString())
          .build());
    }

    for (SimcEntity s : simcMatches) {
      TercCode code = new TercCode(s.getCode());
      String voi = namesMap.get(code.voivodeship().toString());
      String pow = code.district().map(d -> namesMap.get(d.toString())).orElse(null);
      String gmi = namesMap.get(code.toString());
      String sublabel = buildSublabel(voi, pow, gmi);
      items.add(AutocompleteItem.builder()
          .id(s.getSymbol())
          .type("CITY")
          .label(s.getName())
          .sublabel(sublabel)
          .tercCode(s.getCode())
          .simcCode(s.getSymbol())
          .build());
    }

    for (UlicEntity u : ulicMatches) {
      String streetName = (u.getType() != null ? u.getType() + " " : "") + u.getName1() + (u.getName2() != null ? " " + u.getName2() : "");
      items.add(AutocompleteItem.builder()
          .id(u.getSymUl())
          .type("STREET")
          .label(streetName)
          .sublabel("kod terc: " + u.getCode())
          .tercCode(u.getCode())
          .simcCode(u.getSym())
          .ulicCode(u.getSymUl())
          .build());
    }

    return items;
  }

  /**
   * Splits the limit evenly between registers, so none of them can hide the others. Places that a register cannot fill
   * go to the remaining ones.
   */
  private static int[] shareLimit(int limit, int... available) {
    int[] shares = new int[available.length];
    int left = Math.min(limit, IntStream.of(available).sum());
    for (int i = 0; left > 0; i = (i + 1) % available.length) {
      if (shares[i] < available[i]) {
        shares[i]++;
        left--;
      }
    }
    return shares;
  }

  private String buildSublabel(String voi, String pow, String gmi) {
    List<String> parts = new ArrayList<>();
    if (gmi != null && !gmi.isBlank()) {
      parts.add("gm. " + gmi);
    }
    if (pow != null && !pow.isBlank()) {
      parts.add("pow. " + pow);
    }
    if (voi != null && !voi.isBlank()) {
      parts.add("woj. " + voi);
    }
    return String.join(", ", parts);
  }
}

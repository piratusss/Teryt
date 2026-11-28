package pl.apiraszewski.app.teryt.search.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.search.domain.model.SearchItem;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.time.Year;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

  public List<SearchItem> searchWithPath(
      Optional<String> phrase,
      Optional<Integer> year,
      Boolean communesLimit,
      Boolean basic
  ) {
    Optional<Year> yearOptional = year.map(Year::of);
    List<TercDetails> tercList = tercService.search(phrase, yearOptional);
    Set<SimcDetails> simcSet = simcService.search(phrase, yearOptional, basic);

    boolean filterCommunes = communesLimit != null && communesLimit;
    List<TercDetails> filteredTerc = new ArrayList<>();
    for (TercDetails details : tercList) {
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
    for (SimcDetails details : simcSet) {
      TercCode code = new TercCode(details.code());
      allCodes.add(code.voivodeship());
      code.district().ifPresent(allCodes::add);
      allCodes.add(code);
    }

    // 1 single batch query to resolve all names
    Map<String, String> namesMap = tercService.getNamesByTercCodes(allCodes, yearOptional);

    List<SearchItem> results = new ArrayList<>(filteredTerc.size() + simcSet.size());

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
    for (SimcDetails details : simcSet) {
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

    return results;
  }
}

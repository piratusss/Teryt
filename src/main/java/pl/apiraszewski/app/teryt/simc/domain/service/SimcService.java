package pl.apiraszewski.app.teryt.simc.domain.service;

import java.util.Collection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.cache.annotation.Cacheable;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcLocality;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcRepository;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcYearRepository;

import java.time.Year;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * SimcService is a service class that provides methods for retrieving cities and details about cities.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SimcService {

  private static final Set<String> CITY_DISTRICT_KINDS = Set.of("95", "98");
  private static final String CITY_KIND = "96";

  private final SimcRepository repository;
  private final SimcYearRepository simcYearRepository;

  /**
   * Retrieves a set of SimcDetails representing the cities in a specific voivodeship.
   */
  @Cacheable(value = CacheConfig.CACHE_SIMC_CITIES, key = "#voivodeshipId + '_' + (#year != null && #year.isPresent() ? #year.get().toString() : 'CURRENT') + '_' + #basic")
  public Set<SimcDetails> voivodeshipCities(final String voivodeshipId, final Optional<Year> year, final boolean basic) {
    return getConvertedCitySet(repository.findByVoivodeshipAndYear(voivodeshipId, getYear(year)), basic);
  }

  /**
   * Retrieves a set of cities belonging to a specific district.
   */
  public Set<SimcDetails> districtCities(final String voivodeshipId, final String districtId, final Optional<Year> year, boolean basic) {
    if (voivodeshipId == null || districtId == null) {
      return Collections.emptySet();
    }
    final Set<SimcEntity> communityCities = repository.findByVoivodeshipAndDistrictAndYear(voivodeshipId, processDistrictId(districtId), getYear(year));
    return getConvertedCitySet(communityCities, basic);
  }

  /**
   * Retrieves the set of commune cities by year.
   */
  public Set<SimcDetails> communesCitiesByYear(final String communityId, final Optional<Year> year, final boolean basic) {
    return getConvertedCitySet(repository.findByCodeAndYear(communityId, getYear(year)), basic);
  }

  /**
   * Retrieves the set of cities filtered by code, year and basic flag.
   */
  public Set<SimcDetails> citiesByCodeAndYear(final String code, final Optional<Year> year, final boolean basic) {
    final var communityCitiesByYear = repository.findByCodeAndYear(code, getYear(year));
    return filterBasicCities(communityCitiesByYear, basic).stream().map(SimcEntity::toSimcDetails).collect(Collectors.toSet());
  }

  /**
   * Searches for SimcDetails based on the given parameters, returning a single page ordered by name.
   */
  public Slice<SimcDetails> search(final Optional<String> search, final Optional<Year> optionalYear, final Boolean basic, final Pageable pageable) {
    if (search == null || search.isEmpty()) {
      throw new IllegalArgumentException("Search phrase must not be empty");
    }
    String trimmed = search.get().trim();
    if (trimmed.length() < 2 || trimmed.length() > 100) {
      throw new IllegalArgumentException("Search phrase length must be between 2 and 100 characters");
    }
    if (basic != null && basic.booleanValue()) {
      return repository.searchByNameBasic(trimmed, getYear(optionalYear).getValue(), pageable).map(SimcEntity::toSimcDetails);
    }
    return repository.searchByName(trimmed, getYear(optionalYear).getValue(), pageable).map(SimcEntity::toSimcDetails);
  }

  /**
   * Retrieves the details of a SimcEntity based on the provided Simc code and year.
   */
  public Optional<SimcDetails> getBySimcCode(final String simcCode, final Optional<Year> year) {
    var bySymbolAndYear = repository.findBySymbolAndYear(simcCode, getYear(year));
    return bySymbolAndYear.map(SimcEntity::toSimcDetails);
  }

  /** Finds a current locality with its location and inflection. */
  public Optional<SimcLocality> getLocality(final String symbol) {
    return repository.findLocality(symbol);
  }

  /** Returns names of localities by their symbols. */
  public Map<String, String> getNamesBySymbols(final Collection<String> symbols, final Optional<Year> year) {
    if (symbols.isEmpty()) {
      return Map.of();
    }
    return repository.findBySymbolsAndYear(symbols, getYear(year)).stream()
        .collect(Collectors.toMap(SimcEntity::getSymbol, SimcEntity::getName, (first, second) -> first));
  }

  public List<SimcEntity> autocompleteByName(final String phrase, final Optional<Year> year, final int limit) {
    return repository.autocompleteByName(phrase, getYear(year).getValue(), limit);
  }

  /**
   * Finds localities by exact names given in lower case and without diacritics.
   */
  public List<SimcEntity> findByNormalizedNames(final Collection<String> names, final Optional<Year> year) {
    return repository.findByNormalizedNames(names, getYear(year).getValue());
  }

  /**
   * Finds districts and delegations of cities (rm 95 and 98) by 4-digit TERC codes. In Warszawa, Kraków, Łódź, Poznań
   * and Wrocław the ULIC register assigns streets to them, not to the city.
   */
  public List<SimcEntity> findCityDistricts(final Collection<String> districtCodes, final Optional<Year> year) {
    return repository.findCityDistricts(districtCodes, getYear(year));
  }

  /**
   * Finds a locality in the current SIMC register by its symbol.
   */
  public Optional<SimcEntity> findCurrentBySymbol(final String symbol) {
    return repository.findFirstBySymbolAndYearToIsNull(symbol);
  }

  /**
   * Returns the city of a city district or delegation (rm 95 and 98), any other locality unchanged.
   */
  public SimcEntity cityOf(final SimcEntity place) {
    if (!CITY_DISTRICT_KINDS.contains(place.getRm())) {
      return place;
    }
    return repository.findFirstByVoivodeshipAndDistrictAndRmAndYearToIsNull(place.getVoivodeship(), place.getDistrict(), CITY_KIND)
        .orElse(place);
  }

  private Set<SimcDetails> getConvertedCitySet(final Set<SimcEntity> cityEntities, final boolean basic) {
    return filterBasicCities(cityEntities, basic).stream().map(SimcEntity::toSimcDetails).collect(Collectors.toSet());
  }

  private String processDistrictId(String districtId) {
    if (districtId.length() == 4) {
      return districtId.substring(2);
    }
    return districtId;
  }

  /**
   * Retrieves the year to be used in the current context.
   */
  private Year getYear(final Optional<Year> optionalYear) {
    if (optionalYear.isPresent()) {
      if (!simcYearRepository.existsById(optionalYear.get())) {
        throw new YearDataNotExistsException("Not found data in SIMC for year: " + optionalYear.get(), UUID.randomUUID());
      }
      return optionalYear.get();
    } else {
      if (!simcYearRepository.existsById(Year.now())) {
        List<Year> allYears = simcYearRepository.findAllYearsOrdered();
        if (!allYears.isEmpty()) {
          return allYears.get(allYears.size() - 1);
        }
      }
      return Year.now();
    }
  }

  /**
   * Filters the basic cities from a set of SimcEntity objects.
   */
  private Set<SimcEntity> filterBasicCities(final Set<SimcEntity> simcEntities, final boolean basic) {
    if (simcEntities == null || simcEntities.isEmpty()) {
      return Collections.emptySet();
    }
    if (!basic) {
      return simcEntities;
    }
    return simcEntities.stream()
        .filter(simcEntity -> simcEntity.getSymbol().equalsIgnoreCase(simcEntity.getSymbolPod()))
        .collect(Collectors.toSet());
  }
}

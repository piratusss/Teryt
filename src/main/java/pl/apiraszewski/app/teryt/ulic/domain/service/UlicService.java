package pl.apiraszewski.app.teryt.ulic.domain.service;

import java.util.Collection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.cache.annotation.Cacheable;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicYearRepository;

import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * UlicService is a service class that provides methods to retrieve information about streets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class UlicService {

  private final UlicRepository repository;
  private final UlicYearRepository ulicYearRepository;

  /**
   * Retrieves the set of street details for a given voivodeship and optional year.
   */
  @Cacheable(value = CacheConfig.CACHE_ULIC_STREETS, key = "#voivodeshipId + '_' + (#year != null && #year.isPresent() ? #year.get().toString() : 'CURRENT')")
  public Set<UlicDetails> voivodeshipStreets(String voivodeshipId, Optional<Year> year) {
    final Set<UlicEntity> voivodeshipStreets = repository.findByVoivodeshipAndYear(voivodeshipId, getYear(year));
    return voivodeshipStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Retrieves the streets in a specific district.
   */
  public Set<UlicDetails> districtStreets(String voivodeshipId, String districtId, Optional<Year> year) {
    String processedDistrict = districtId.length() > 2 ? districtId.substring(2) : districtId;
    final Set<UlicEntity> districtStreets = repository.findByVoivodeshipAndDistrictAndYear(voivodeshipId, processedDistrict, getYear(year));
    return districtStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Retrieves the streets of a given community.
   */
  public Set<UlicDetails> communesStreets(String communityId, Optional<Year> year) {
    final Set<UlicEntity> communityStreets = repository.findByCodeAndYear(communityId, getYear(year));
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Returns a set of UlicDetails objects representing streets with the given symbol and year.
   */
  public Set<UlicDetails> streetsBySymAndYear(final String sym, final Optional<Year> year) {
    final Set<UlicEntity> communityStreets = repository.findBySymAndYear(sym, getYear(year));
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  public Optional<UlicDetails> getByUlicCode(String simcCode, String ulicCode, Optional<Year> year) {
    Optional<UlicEntity> bySymAndSymUl = repository.findBySymAndSymUlAndYear(simcCode, ulicCode, getYear(year));
    return bySymAndSymUl.map(UlicEntity::toUlicDetails);
  }

  /** Returns full street names by street codes, which mean the same name in every locality. */
  public Map<String, String> getFullNamesByCodes(final Collection<String> codes, final Optional<Year> year) {
    if (codes.isEmpty()) {
      return Map.of();
    }
    return repository.findOneByEachCode(codes.stream().distinct().toArray(String[]::new), getYear(year).getValue()).stream()
        .collect(Collectors.toMap(UlicEntity::getSymUl, street -> street.toUlicDetails().getFullName()));
  }

  public List<UlicEntity> autocompleteByName(final String phrase, final Optional<Year> year, final int limit) {
    return repository.autocompleteByName(phrase, getYear(year).getValue(), limit);
  }

  /**
   * Finds streets of the given localities by the exact main part of the name (name_1), given in lower case and without
   * diacritics, dots, quotation marks and apostrophes.
   */
  public List<UlicDetails> findByNormalizedNames(final Collection<String> syms, final Collection<String> names, final Optional<Year> year) {
    return repository.findBySymsAndNormalizedNames(syms, names, getYear(year).getValue()).stream()
        .map(UlicEntity::toUlicDetails)
        .toList();
  }

  /** Finds all streets of the given localities. */
  public List<UlicDetails> findByLocalities(final Collection<String> syms, final Optional<Year> year) {
    return repository.findBySymsAndYear(syms, getYear(year)).stream()
        .map(UlicEntity::toUlicDetails)
        .toList();
  }

  /** Checks whether any street in the country has this main name, given in lower case and without diacritics. */
  public boolean existsByNormalizedName(final String name, final Optional<Year> year) {
    return repository.existsByNormalizedName(name, getYear(year).getValue());
  }

  /**
   * Retrieves the year to be used for data retrieval.
   */
  private Year getYear(Optional<Year> optionalYear) {
    if (optionalYear.isPresent()) {
      if (!ulicYearRepository.existsById(optionalYear.get())) {
        throw new YearDataNotExistsException("Not found data in ULIC for year: " + optionalYear.get(), UUID.randomUUID());
      }
      return optionalYear.get();
    } else {
      if (!ulicYearRepository.existsById(Year.now())) {
        List<Year> allYears = ulicYearRepository.findAllYearsOrdered();
        if (!allYears.isEmpty()) {
          return allYears.get(allYears.size() - 1);
        }
      }
      return Year.now();
    }
  }
}

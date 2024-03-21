package pl.apiraszewski.app.teryt.simc.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcRepository;

import java.time.Year;
import java.util.Collections;
import java.util.List;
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


  private final SimcRepository repository;

  /**
   * Retrieves a set of SimcDetails representing the cities in a specific voivodeship.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param year         An optional parameter specifying a specific year. If provided, only cities
   *                     from that year will be returned. If not provided, cities from all years will be returned.
   * @param basic        A boolean value indicating whether to return basic details or full details of the cities.
   *                     If true, only basic details will be returned. If false, full details will be returned.
   * @return A set of SimcDetails representing the cities in the specified voivodeship.
   */
  public Set<SimcDetails> voivodeshipCities(final String voivodeshipId, final Optional<Year> year, final boolean basic) {
    return getConverterdCitySet(repository.findByVoivodeshipAndIdYear(voivodeshipId, getYear(year)), basic);
  }

  /**
   * Retrieves a set of cities belonging to a specific district,
   * identified by the provided voivodeship ID and district ID.
   *
   * @param voivodeshipId the ID of the voivodeship
   * @param districtId the ID of the district
   * @param year an optional year filter
   * @param basic a flag indicating whether to include only basic information
   * @return a set of SimcDetails representing the cities in the district,
   *         or an empty set if either voivodeshipId or districtId is null
   */
  public Set<SimcDetails> districtCities(final String voivodeshipId, final String districtId, final Optional<Year> year, boolean basic) {
    if (voivodeshipId == null || districtId == null) {
      return Collections.emptySet();
    }
    final Set<SimcEntity> communityCities = repository.findByVoivodeshipAndDistrictAndIdYear(voivodeshipId, processDistrictId(districtId), getYear(year));
    return getConverterdCitySet(communityCities, basic);
  }

  /**
   * Retrieves the set of commune cities by year.
   *
   * @param communityId the ID of the community
   * @param year        the optional year, if provided
   * @param basic       specifies whether to include basic details of the cities
   * @return the set of commune cities by year
   */
  public Set<SimcDetails> communesCitiesByYear(final String communityId, final Optional<Year> year, final boolean basic) {
    return getConverterdCitySet(repository.findByCodeAndIdYear(communityId, getYear(year)), basic);
  }

  /**
   * Retrieves the set of cities filtered by code, year and basic flag.
   *
   * @param code   the code to filter cities by
   * @param year   the optional year to filter cities by
   * @param basic  the flag indicating whether to include only basic city details or not
   * @return the set of cities filtered by code, year and basic flag
   */
  public Set<SimcDetails> citiesByCodeAndYear(final String code, final Optional<Year> year, final boolean basic) {
    final var communityCitiesByYear = repository.findByCodeAndIdYear(code, getYear(year));
    return filterBasicCities(communityCitiesByYear, basic).stream().map(SimcEntity::toSimcDetails).collect(Collectors.toSet());
  }


  /**
   * Searches for SimcDetails based on the given parameters.
   *
   * @param search        an optional String representing the search term
   * @param optionalYear  an optional Year representing the year
   * @param basic         a boolean indicating whether to perform a basic search
   *
   * @return a Set of SimcDetails that match the search criteria
   *
   * @throws IllegalArgumentException if the search term is empty
   */
  public Set<SimcDetails> search(final Optional<String> search, final Optional<Year> optionalYear, final Boolean basic) {
    if (search.isEmpty()) {
      throw new IllegalArgumentException();
    }
    if (basic != null && basic.booleanValue()) {
      final var communityCitiesByYear = repository.searchByNameBasic(search.get(), getYear(optionalYear).getValue());
      return communityCitiesByYear.stream().map(SimcEntity::toSimcDetails).collect(Collectors.toSet());
    }
    final var communityCitiesByYear = repository.searchByName(search.get(), getYear(optionalYear).getValue());
    return communityCitiesByYear.stream().map(SimcEntity::toSimcDetails).collect(Collectors.toSet());

  }

  /**
   * Retrieves the details of a SimcEntity based on the provided Simc code and year.
   *
   * @param simcCode The Simc code for which to retrieve the details.
   * @param year An optional year value to filter the results.
   * @return An optional SimcDetails object representing the details of the SimcEntity,
   *         or an empty Optional if no matching SimcEntity is found.
   */
  public Optional<SimcDetails> getBySimcCode(final String simcCode, final Optional<Year> year) {
    var byIdSymbolAndIdYear = repository.findByIdSymbolAndIdYear(simcCode, getYear(year));
    return byIdSymbolAndIdYear.map(SimcEntity::toSimcDetails);
  }

  private Set<SimcDetails> getConverterdCitySet(final Set<SimcEntity> cityEntities, final boolean basic) {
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
   *
   * @param optionalYear An optional Year object representing the desired year. If present, it will be validated for existence in the repository.
   * @return The Year object to be used. If optionalYear is present and exists in the repository, it is returned. Otherwise, the current year or the earliest year in the repository
   * is returned as a fallback.
   * @throws YearDataNotExistsException If optionalYear is present but does not exist in the repository.
   */
  private Year getYear(final Optional<Year> optionalYear) {
    Year year = Year.now();
    if (optionalYear.isPresent()) {
      if (!repository.existsByIdYear(optionalYear.get())) {
        throw new YearDataNotExistsException("Not found data in SIMC for year: " + optionalYear.get(), UUID.randomUUID());
      } else {
        year = optionalYear.get();
      }
    } else {
      if (!repository.existsByIdYear(year)) {
        List<Integer> allYearOrderByYear = repository.getAllYearOrderByYear();
        year = Year.of(allYearOrderByYear.get(0));
      }
    }
    return year;
  }

  /**
   * Filters the basic cities from a set of SimcEntity objects.
   *
   * @param simcEntities The set of SimcEntity objects to filter.
   * @param basic        A boolean flag indicating whether to filter for basic cities.
   *                     If true, only basic cities will be included in the result set;
   *                     if false, all cities will be included.
   * @return A filtered set of SimcEntity objects, containing only basic cities if the
   *         basic flag is true, or all cities if the basic flag is false.
   */
  private Set<SimcEntity> filterBasicCities(final Set<SimcEntity> simcEntities, final boolean basic) {
    if (simcEntities == null || simcEntities.isEmpty()) {
      return Collections.emptySet();
    }
    if (!basic) {
      return simcEntities;
    }
    return simcEntities.stream()
        .filter(simcEntity -> simcEntity.getId().getSymbol().equalsIgnoreCase(simcEntity.getId().getSymbol_pod()))
        .collect(Collectors.toSet());

  }
}

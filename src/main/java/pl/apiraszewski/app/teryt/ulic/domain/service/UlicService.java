package pl.apiraszewski.app.teryt.ulic.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;

import java.time.Year;
import java.util.List;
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
public class UlicService {

  private final UlicRepository repository;

  /**
   * Retrieves the set of street details for a given voivodeship and optional year.
   *
   * @param voivodeshipId The ID of the voivodeship.
   * @param year         Optional: The year for which to retrieve the data. If not provided, the current year will be used.
   * @return The set of UlicDetails objects representing the streets.
   */
  public Set<UlicDetails> voivodeshipStreets(String voivodeshipId, Optional<Year> year) {
    final Set<UlicEntity> voivodeshipStreets = repository.findByVoivodeshipAndIdYear(voivodeshipId, getYear(year));
    return voivodeshipStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Retrieves the streets in a specific district.
   *
   * @param voivodeshipId the ID of the voivodeship
   * @param districtId the ID of the district
   * @param year an optional year to filter the streets (default is the current year)
   * @return a set of UlicDetails objects representing the streets in the district
   */
  public Set<UlicDetails> districtStreets(String voivodeshipId, String districtId, Optional<Year> year) {
    final Set<UlicEntity> districtStreets = repository.findByVoivodeshipAndDistrictAndIdYear(voivodeshipId, districtId.substring(2), getYear(year));
    return districtStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Retrieves the streets of a given community.
   *
   * @param communityId The ID of the community to retrieve streets from.
   * @param year Optional parameter specifying the year of streets data to retrieve. If not provided, the latest year will be used.
   * @return A set of UlicDetails objects representing the streets of the given community.
   */
  public Set<UlicDetails> communesStreets(String communityId, Optional<Year> year) {
    final Set<UlicEntity> communityStreets = repository.findByCodeAndIdYear(communityId, getYear(year));
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Retrieves the details of streets in a community based on the provided TERC code.
   *
   * @param tercCode the TERC code of the community
   * @return a set of UlicDetails objects representing the streets in the community
   */
  public Set<UlicDetails> streetsByTercCode(final String tercCode) {
    final Set<UlicEntity> communityStreets = repository.findByCode(tercCode);
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Returns a set of UlicDetails objects representing streets with the given symbol and year.
   *
   * @param sym  the symbol to search for
   * @param year an optional Year object specifying the year to filter the streets by
   * @return a set of UlicDetails objects representing the streets matching the given symbol and year
   */
  public Set<UlicDetails> streetsBySymAndYear(final String sym, final Optional<Year> year) {
    final Set<UlicEntity> communityStreets = repository.findByIdSymAndIdYear(sym, getYear(year));
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  /**
   * Retrieves the year to be used for data retrieval. If an optional year parameter is provided,
   * it is checked if the data exists for that year in the repository. If not found, an exception is thrown.
   * Otherwise, the provided year is returned.
   * If no optional year parameter is provided, the current year is used as the default.
   * If the default year is not found in the repository, the earliest available year is used instead.
   *
   * @param optionalYear An optional year parameter (can be null)
   * @return The year to be used for data retrieval
   * @throws YearDataNotExistsException If the data for the optional year does not exist in the repository
   */
  private Year getYear(Optional<Year> optionalYear) {
    Year year = Year.now();
    if (optionalYear.isPresent()) {
      if (!repository.existsByIdYear(optionalYear.get())) {
        throw new YearDataNotExistsException("Not found data in ULIC for year: " + optionalYear.get(), UUID.randomUUID());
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

  public Optional<UlicDetails> getByUlicCode(String simcCode, String ulicCode, Optional<Year> year) {
    Optional<UlicEntity> byIdSymAndIdSymUlAndIdYear = repository.findByIdSymAndIdSymUlAndIdYear(simcCode, ulicCode, getYear(year));
    return byIdSymAndIdSymUlAndIdYear.isEmpty() ? Optional.empty() : Optional.of(byIdSymAndIdSymUlAndIdYear.get().toUlicDetails());
  }
}

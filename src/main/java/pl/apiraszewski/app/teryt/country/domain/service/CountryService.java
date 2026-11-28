package pl.apiraszewski.app.teryt.country.domain.service;

import java.util.function.Function;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;
import pl.apiraszewski.app.teryt.country.domain.model.entity.CountryEntity;
import pl.apiraszewski.app.teryt.country.domain.model.repository.CountryRepository;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * CountryService class provides methods to interact with the country data in the database.
 */
@Service
@Slf4j
@AllArgsConstructor
@Transactional(readOnly = true)
public class CountryService {

  private final CountryRepository countryRepository;

  /**
   * Retrieves all country details from the database.
   *
   * @return A list of CountryDetails objects representing all the countries.
   */
  @Cacheable(CacheConfig.CACHE_COUNTRIES)
  public List<CountryDetails> getAllCountry() {
    var all = countryRepository.findAll();
    return convertEntitiesToDetails(all);
  }

  /**
   * Searches for country details by Polish name.
   *
   * @param phrase An optional string representing the search phrase for Polish name.
   * @return A list of CountryDetails objects representing the countries that match the search phrase.
   */
  public List<CountryDetails> searchByPolishName(final Optional<String> phrase) {
    return searchByPhrase(phrase, countryRepository::findByPolishNameContainsIgnoreCase);
  }

  /**
   * Searches for country details by English name.
   *
   * @param phrase An optional string representing the search phrase for English name.
   * @return A list of CountryDetails objects representing the countries that match the search phrase.
   */
  public List<CountryDetails> searchByEnglishName(final Optional<String> phrase) {
    return searchByPhrase(phrase, countryRepository::findByEnglishNameContainsIgnoreCase);
  }

  /**
   * Converts a list of CountryEntity objects to a list of CountryDetails objects.
   *
   * @param entities The list of CountryEntity objects to be converted.
   * @return A list of CountryDetails objects representing the converted entities.
   */
  private List<CountryDetails> convertEntitiesToDetails(final List<CountryEntity> entities) {
    return entities.stream().map(CountryEntity::toCountryDetails).toList();
  }

  /**
   * Searches for country details by a given search phrase using the specified search strategy.
   *
   * @param phrase           An optional string representing the search phrase.
   * @param searchStrategy   A function that specifies the search strategy by taking a search phrase and returning a list of CountryEntity.
   * @return A list of CountryDetails objects representing the countries that match the search phrase.
   */
  private List<CountryDetails> searchByPhrase(final Optional<String> phrase, final Function<String, List<CountryEntity>> searchStrategy) {
    if (phrase.isEmpty()) {
      return Collections.emptyList();
    }
    var countryEntities = searchStrategy.apply(phrase.get());
    return convertEntitiesToDetails(countryEntities);
  }
}

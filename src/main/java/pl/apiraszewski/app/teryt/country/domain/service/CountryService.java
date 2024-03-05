package pl.apiraszewski.app.teryt.country.domain.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;
import pl.apiraszewski.app.teryt.country.domain.model.entity.CountryEntity;
import pl.apiraszewski.app.teryt.country.domain.model.repositry.CountryRepository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@AllArgsConstructor
@Transactional(readOnly = true)
public class CountryService {

  private final CountryRepository countryRepository;

  public List<CountryDetails> getAllCountry() {
    var all = countryRepository.findAll();
    return all.stream().map(CountryEntity::toCountryDetails).toList();
  }

  public List<CountryDetails> searchByPolishName(final Optional<String> phrase) {
    if (phrase.isEmpty()) {
      return Collections.emptyList();
    }
    var countryEntities = countryRepository.findByPolishNameContainsIgnoreCase(phrase.get());
    return countryEntities.stream().map(CountryEntity::toCountryDetails).toList();
  }

  public List<CountryDetails> searchByEnglishName(final Optional<String> phrase) {
    if (phrase.isEmpty()) {
      return Collections.emptyList();
    }
    var countryEntities = countryRepository.findByEnglishNameContainsIgnoreCase(phrase.get());
    return countryEntities.stream().map(CountryEntity::toCountryDetails).toList();
  }
}

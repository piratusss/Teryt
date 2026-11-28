package pl.apiraszewski.app.teryt.country.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;
import pl.apiraszewski.app.teryt.country.domain.model.entity.CountryEntity;
import pl.apiraszewski.app.teryt.country.domain.model.repository.CountryRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * This class tests the functionality of methods within the CountryService class.
 */
@ExtendWith(MockitoExtension.class)
public class CountryServiceTest {

  /**
   * This class tests the functionality of methods within the CountryService class.
   */

  @Mock
  private CountryRepository countryRepository;

  private CountryService countryService;

  @BeforeEach
  public void setup() {
    countryService = new CountryService(countryRepository);
  }

  /**
   * This method tests the getAllCountry() method of the CountryService class.
   * It emulates the expected behavior, performs the action to test, and asserts the returned results.
   */
  @Test
  void testGetAllCountry() {

    // Emulate expected behavior
    var mockedEntities = new ArrayList<CountryEntity>();
    var testCountryEntity = new CountryEntity();
    testCountryEntity.setPolishName("Polska");
    testCountryEntity.setEnglishName("Poland");
    mockedEntities.add(testCountryEntity);
    Mockito.when(countryRepository.findAll()).thenReturn(mockedEntities);

    // Perform the action to test
    List<CountryDetails> returnedCountries = countryService.getAllCountry();

    // Assertions
    Assertions.assertFalse(returnedCountries.isEmpty(), "Check if returned country list is not empty");
    Assertions.assertEquals(returnedCountries.get(0).getPolishName(), "Polska", "Check if first result has correct polish name");
    Assertions.assertEquals(returnedCountries.get(0).getEnglishName(), "Poland", "Check if first result has correct english name");
  }

  /**
   * Test case: When the provided optional string phrase is empty, the method `searchByEnglishName` should return an empty list.
   */
  @Test
  public void testEmptySearchPhrase() {

    // Act
    var resultList = countryService.searchByEnglishName(Optional.empty());

    // Assert
    assertThat(resultList).isEmpty();
  }

  /**
   * Test case: When the provided optional string phrase is not empty, but no matching countries are found, the method `searchByEnglishName` should return an
   * empty list.
   */
  @Test
  public void testNonMatchingSearchPhrase() {
    // Arrange
    var countryRepository = Mockito.mock(CountryRepository.class);
    when(countryRepository.findByEnglishNameContainsIgnoreCase(anyString()))
        .thenReturn(List.of());
    var countryService = new CountryService(countryRepository);

    // Act
    var resultList = countryService.searchByEnglishName(Optional.of("NonExistingCountry"));

    // Assert
    assertThat(resultList).isEmpty();
  }

  /**
   * Test case: When a valid and matching optional string phrase is provided, the method `searchByEnglishName` should return a list of matching CountryDetails.
   */
  @Test
  public void testMatchingSearchPhrase() {
    // Arrange
    var countryEntity = Mockito.mock(CountryEntity.class);
    var countryDetails = Mockito.mock(CountryDetails.class);
    when(countryEntity.toCountryDetails()).thenReturn(countryDetails);
    when(countryRepository.findByEnglishNameContainsIgnoreCase(anyString()))
        .thenReturn(List.of(countryEntity));
    var countryService = new CountryService(countryRepository);

    // Act
    var resultList = countryService.searchByEnglishName(Optional.of("United"));

    // Assert
    assertThat(resultList)
        .isNotEmpty()
        .containsExactly(countryDetails);
  }

  @Test
  public void testSearchByPolishNameEmptyPhrase() {
    List<CountryDetails> countryDetails = countryService.searchByPolishName(Optional.empty());
    assertTrue(countryDetails.isEmpty(), "Should return an empty list when phrase is null.");
  }

  @Test
  public void testSearchByPolishNameExistingPhrase() {
    List<CountryEntity> mockedCountryEntityList = List.of(new CountryEntity());
    when(countryRepository.findByPolishNameContainsIgnoreCase(anyString())).thenReturn(mockedCountryEntityList);
    List<CountryDetails> countryDetails = countryService.searchByPolishName(Optional.of("existing"));
    assertTrue(!countryDetails.isEmpty(), "Should not return an empty list when phrase exists.");
  }

  @Test
  public void testSearchByPolishNameNonExistingPhrase() {
    when(countryRepository.findByPolishNameContainsIgnoreCase(anyString())).thenReturn(Collections.emptyList());
    List<CountryDetails> countryDetails = countryService.searchByPolishName(Optional.of("non-existing"));
    assertTrue(countryDetails.isEmpty(), "Should return an empty list when phrase does not exist.");
  }
}

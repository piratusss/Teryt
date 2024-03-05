package pl.apiraszewski.app.teryt.country.domain.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;

import java.util.List;
import java.util.Optional;

@SpringBootTest
@ActiveProfiles("test")
class CountryServiceTestIT extends BaseIT {

  @Autowired
  private CountryService countryService;

  @Test
  void testGetAllCountry() {
    List<CountryDetails> allCountry = countryService.getAllCountry();
    Assertions.assertNotNull(allCountry);
    Assertions.assertEquals(249, allCountry.size());
  }

  @Test
  void testSearchCountryByPolishName() {
    List<CountryDetails> search = countryService.searchByPolishName(Optional.of("Polska"));
    Assertions.assertNotNull(search);
    Assertions.assertEquals(1, search.size());
    Assertions.assertEquals("Polska", search.get(0).getPolishName());
    Assertions.assertEquals("Poland", search.get(0).getEnglishName());
    Assertions.assertEquals("616", search.get(0).getCode());
    Assertions.assertEquals("PL", search.get(0).getAlpha2());
    Assertions.assertEquals("POL", search.get(0).getAlpha3());
  }

  @Test
  void testSearchCountryByEnglishName() {
    List<CountryDetails> search = countryService.searchByEnglishName(Optional.of("Poland"));
    Assertions.assertNotNull(search);
    Assertions.assertEquals(1, search.size());
    Assertions.assertEquals("Polska", search.get(0).getPolishName());
    Assertions.assertEquals("Poland", search.get(0).getEnglishName());
    Assertions.assertEquals("616", search.get(0).getCode());
    Assertions.assertEquals("PL", search.get(0).getAlpha2());
    Assertions.assertEquals("POL", search.get(0).getAlpha3());
  }
}

package pl.apiraszewski.app.teryt.ulic.domain.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;

import java.time.Year;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
public class UlicServiceTestIT extends BaseIT {

  @Autowired
  private UlicService ulicService;

  @Test
  void testGetVoivodeshipStreets() {
    String voivodeship = "02";
    Set<UlicDetails> ulicDetails = ulicService.voivodeshipStreets(voivodeship, Optional.of(Year.of(2021)));
    Assertions.assertNotNull(ulicDetails);
    assertEquals(2828, ulicDetails.size());
  }

  @Test
  void testGetStreetsByCodeAndYear() {
    String sym = "0984657";
    Set<UlicDetails> ulicDetails = ulicService.streetsBySymAndYear(sym, Optional.of(Year.of(2021)));
    Assertions.assertNotNull(ulicDetails);
    assertEquals(104, ulicDetails.size());
  }

  @Test
  void testGetStreetsByCodeAndYearNotExist() {
    String sym = "0984657";
    Exception exception = assertThrows(YearDataNotExistsException.class, () -> {
      ulicService.streetsBySymAndYear(sym, Optional.of(Year.of(1000)));
    });
  }

  @Test
  void testGetCommunesStreets() {
    String sym = "0984657";
    Set<UlicDetails> ulicDetails = ulicService.communesStreets( "0201011", Optional.of(Year.of(2021)));
    Assertions.assertNotNull(ulicDetails);
    assertEquals(195, ulicDetails.size());
  }

}

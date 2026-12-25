package pl.apiraszewski.app.teryt.simc.domain.service;

import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;


public class SimcServiceTestIT extends BaseIT {

  @Autowired
  private SimcService simcService;

  @Test
  public void testGetCitiesByVoivodeshipNotExist() {
    String voivodeship = "99";
    Set<SimcDetails> simcDetails = simcService.voivodeshipCities(voivodeship, Optional.of(Year.of(2021)), false);
    Assertions.assertNotNull(simcDetails);
    Assertions.assertEquals(0, simcDetails.size());
  }

  @Test
  public void testGetCitiesByVoivodeship() {
    String voivodeship = "02";
    Set<SimcDetails> simcDetails = simcService.voivodeshipCities(voivodeship, Optional.of(Year.of(2021)), false);
    Assertions.assertNotNull(simcDetails);
    Assertions.assertEquals(3568, simcDetails.size());
  }

  @Test
  public void testGetCitiesByDistrict() {
    String voivodeship = "02";
    String district = "01";
    Set<SimcDetails> simcDetails = simcService.districtCities(voivodeship, district, Optional.of(Year.of(2021)), false);
    Assertions.assertNotNull(simcDetails);
    Assertions.assertEquals(111, simcDetails.size());
  }

  @Test
  public void testGetCitiesByDistrictWithNullParameter() {
    Set<SimcDetails> simcDetails = simcService.districtCities(null, null, Optional.of(Year.of(2021)), false);
    Assertions.assertNotNull(simcDetails);
    Assertions.assertEquals(0, simcDetails.size());
  }

  @Test
  public void testGetCitiesByCommunity() {
    String community = "0201011";
    Set<SimcDetails> simcDetails = simcService.communesCitiesByYear(community, Optional.of(Year.of(2021)), false);
    Assertions.assertNotNull(simcDetails);
    Assertions.assertEquals(3, simcDetails.size());
  }

  @Test
  public void testGetBasicCitiesByCommunity() {
    String community = "0201011";
    Set<SimcDetails> simcDetails = simcService.communesCitiesByYear(community, Optional.of(Year.of(2021)), true);
    Assertions.assertNotNull(simcDetails);
    Assertions.assertEquals(1, simcDetails.size());
    List<SimcDetails> collect = simcDetails.stream().toList();
    Assertions.assertEquals("Bolesławiec", collect.get(0).name());
    Assertions.assertEquals("0201011", collect.get(0).code());
    Assertions.assertEquals("0935989", collect.get(0).symbol());
    Assertions.assertEquals("96", collect.get(0).rm());
    Assertions.assertEquals("0935989", collect.get(0).symbolPod());
  }

  @Test
  public void testGetCommunityCitiesYearNotExist() {
    String community = "0201011";
    YearDataNotExistsException thrown = Assertions.assertThrows(YearDataNotExistsException.class, () -> {
      simcService.communesCitiesByYear(community, Optional.of(Year.of(1000)), false);
    });
    Assertions.assertEquals("Not found data in SIMC for year: 1000", thrown.getMessage());

  }

  @Test
  public void testSearchLasek() {
    List<SimcDetails> byTercCode = simcService.search(Optional.of("Lasek"), Optional.empty(), false, PageRequest.of(0, 10)).getContent();
    Assertions.assertNotNull(byTercCode);
    Assertions.assertEquals(3, byTercCode.size());
  }

  @Test
  public void testSearchEmptyValue() {
    Exception exception = assertThrows(IllegalArgumentException.class, () -> {
      simcService.search(Optional.empty(), Optional.empty(), false, PageRequest.of(0, 10));
    });
    Assertions.assertNotNull(exception);
  }

  @Test
  public void testSearchBasicLasek() {
    List<SimcDetails> byTercCode = simcService.search(Optional.of("Lasek"), Optional.empty(), true, PageRequest.of(0, 10)).getContent();
    Assertions.assertNotNull(byTercCode);
    Assertions.assertEquals(2, byTercCode.size());
  }

}

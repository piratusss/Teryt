package pl.apiraszewski.app.teryt.terc.domain.service;

import org.junit.Ignore;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
class TercServiceTestIT extends BaseIT {

  @Autowired
  private TercService tercService;

  @Test
  public void testGetVoivodeship() {
    TercDetails byTercCode = tercService.getByTercCode(new TercCode("02"), Optional.empty());
    Assertions.assertNotNull(byTercCode);
    Assertions.assertEquals(byTercCode.code().toString(), "02");
    Assertions.assertEquals(byTercCode.code().voivodeshipPart(), "02");
    Assertions.assertEquals(byTercCode.name(), "DOLNOŚLĄSKIE");
  }

  @Test
  public void testGetVoivodeshipFuture() {
    Exception exception = assertThrows(YearDataNotExistsException.class, () -> {
      tercService.getByTercCode(new TercCode("02"), Optional.of(Year.of(2099)));
    });
    Assertions.assertNotNull(exception);
    Assertions.assertEquals(exception.getMessage().toString(), "Not found data in TERC for year: 2099");
  }

  @Test
  public void testGetDistrict() {
    TercDetails byTercCode = tercService.getByTercCode(new TercCode("0201"), Optional.of(Year.of(2021)));
    Assertions.assertNotNull(byTercCode);
    Assertions.assertEquals(byTercCode.code().toString(), "0201");
    Assertions.assertEquals(byTercCode.code().voivodeshipPart(), "02");
    Assertions.assertEquals(byTercCode.code().districtPart(), "01");
    Assertions.assertEquals(byTercCode.name(), "bolesławiecki");
  }

  @Test
  public void testGetCommunity() {
    TercDetails byTercCode = tercService.getByTercCode(new TercCode("0201011"), Optional.empty());
    Assertions.assertNotNull(byTercCode);
    Assertions.assertEquals(byTercCode.code().toString(), "0201011");
    Assertions.assertEquals(byTercCode.code().voivodeshipPart(), "02");
    Assertions.assertEquals(byTercCode.code().districtPart(), "01");
    Assertions.assertEquals(byTercCode.name(), "Bolesławiec");
  }

  @Test
  public void testGetCommunityShoert() {
    TercDetails byTercCode = tercService.getByTercCode(new TercCode("020101"), Optional.empty());
    Assertions.assertNotNull(byTercCode);
    Assertions.assertEquals(byTercCode.code().toString(), "0201011");
    Assertions.assertEquals(byTercCode.code().voivodeshipPart(), "02");
    Assertions.assertEquals(byTercCode.code().districtPart(), "01");
    Assertions.assertEquals(byTercCode.name(), "Bolesławiec");
  }

  @Test
  public void testGetAllVoivodeships() {
    Set<TercDetails> communes = tercService.voivodeships(Optional.empty());
    Assertions.assertNotNull(communes);
    Assertions.assertEquals(16, communes.size());
  }

  @Test
  public void testGetAllDistricts() {
    Set<TercDetails> communes = tercService.districts(new TercCode("0201011"), Optional.empty());
    Assertions.assertNotNull(communes);
    Assertions.assertEquals(30, communes.size());
  }

  @Test
  @Ignore
  public void testGetAllCommunities() {
    Set<TercDetails> communes = tercService.communes(new TercCode("0201"), Optional.empty(), false);
    Assertions.assertNotNull(communes);
    Assertions.assertEquals(8, communes.size());

  }

  @Test
  public void testFindByMatchPattern() {
    Set<TercDetails> communes = tercService.match("0201", Optional.empty());
    Assertions.assertNotNull(communes);
    Assertions.assertEquals(9, communes.size());
  }

  @Test
  public void testSearch() {
    List<TercDetails> search = tercService.search(Optional.of("warszawa"), Optional.empty());
    Assertions.assertNotNull(search);
    Assertions.assertEquals(2, search.size());
  }

}

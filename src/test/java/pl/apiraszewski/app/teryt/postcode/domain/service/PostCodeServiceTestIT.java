package pl.apiraszewski.app.teryt.postcode.domain.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;

import java.time.Year;
import java.util.Optional;
import java.util.Set;

@SpringBootTest
@ActiveProfiles("test")
class PostCodeServiceTestIT extends BaseIT {

  @Autowired
  private PostCodeService postCodeService;

  @Test
  public void testGetByPostCode() {
    Set<PostCodeDetails> byPostCode = postCodeService.getByPostCode("05-311", Optional.of(Year.of(2021)));
    Assertions.assertNotNull(byPostCode);
    Assertions.assertEquals(10, byPostCode.size());
  }

  @Test
  public void testGetByPostCodeNullParameter() {
    Set<PostCodeDetails> byPostCode = postCodeService.getByPostCode("", Optional.of(Year.of(2021)));
    Assertions.assertNotNull(byPostCode);
    Assertions.assertEquals(0, byPostCode.size());
  }

  @Test
  public void testGetByPostCodeWithStreet() {
    Set<PostCodeDetails> byPostCode = postCodeService.getByPostCode("43-300", Optional.of(Year.of(2021)));
    Assertions.assertNotNull(byPostCode);
    Assertions.assertEquals(90, byPostCode.size());
  }

  @Test
  public void testGetByPostCodeWithStreetBoleslawiec() {
    Set<PostCodeDetails> byPostCode = postCodeService.getByPostCode("59-700", Optional.of(Year.of(2021)));
    Assertions.assertNotNull(byPostCode);
    Assertions.assertEquals(10, byPostCode.size());
  }
}

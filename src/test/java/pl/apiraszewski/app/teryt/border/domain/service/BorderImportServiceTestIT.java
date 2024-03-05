package pl.apiraszewski.app.teryt.border.domain.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pl.apiraszewski.app.teryt.BaseIT;

import java.time.Year;

@SpringBootTest
@ActiveProfiles("test")
class BorderImportServiceTestIT extends BaseIT {

  @Autowired
  private BorderImportService borderImportService;

  @Test
  void testImportVoivodeshipBorder() throws JsonProcessingException {
    borderImportService.importVoivodeshipBorder(Year.of(2021));
  }

}

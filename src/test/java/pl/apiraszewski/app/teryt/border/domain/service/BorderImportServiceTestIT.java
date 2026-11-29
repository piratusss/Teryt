package pl.apiraszewski.app.teryt.border.domain.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.border.domain.model.repository.BorderRepository;

import java.time.Year;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BorderImportServiceTestIT extends BaseIT {

  @Autowired
  private BorderImportService borderImportService;

  @Autowired
  private BorderRepository borderRepository;

  @Test
  void testImportVoivodeshipBorder() throws JsonProcessingException {
    borderRepository.deleteAllInBatch();
    borderImportService.importVoivodeshipBorder(Year.of(2021));
    assertTrue(borderRepository.count() > 0);
  }

}

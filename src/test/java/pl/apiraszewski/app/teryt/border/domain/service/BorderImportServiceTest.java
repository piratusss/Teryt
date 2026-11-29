package pl.apiraszewski.app.teryt.border.domain.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.border.domain.model.entity.BorderEntity;
import pl.apiraszewski.app.teryt.border.domain.model.repository.BorderRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.time.Year;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BorderImportServiceTest {

  @InjectMocks
  private BorderImportService borderImportService;

  @Mock
  private TercService tercService;

  @Mock
  private BorderRepository borderRepository;

  @Spy
  private ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void testImportVoivodeshipBorder() throws JsonProcessingException {
    when(tercService.getByTercCode(any(), any())).thenReturn(new TercDetails(new TercCode("0123456"), "Test", TercLevel.VOIVODESHIP));
    when(borderRepository.save(any())).thenReturn(new BorderEntity());
    borderImportService.importVoivodeshipBorder(Year.of(2021));
    verify(borderRepository, atLeastOnce()).save(any());
  }

  @Test
  void testImportDistrictsBorder() throws JsonProcessingException {
    when(tercService.getByTercCode(any(), any())).thenReturn(new TercDetails(new TercCode("0123456"), "Test", TercLevel.VOIVODESHIP));
    when(borderRepository.save(any())).thenReturn(new BorderEntity());
    borderImportService.importDistrictsBorder(Year.of(2021));
    verify(borderRepository, atLeastOnce()).save(any());
  }

  @Test
  void testImportCommunesBorder() throws JsonProcessingException {
    when(tercService.getByTercCode(any(), any())).thenReturn(new TercDetails(new TercCode("0123456"), "Test", TercLevel.VOIVODESHIP));
    when(borderRepository.save(any())).thenReturn(new BorderEntity());
    borderImportService.importCommunesBorder(Year.of(2021));
    verify(borderRepository, atLeastOnce()).save(any());
  }
}

package pl.apiraszewski.app.teryt.terc.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TercV2ControllerTest {

  private MockMvc mockMvc;

  @Mock
  private TercService tercService;

  @InjectMocks
  private TercV2Controller controller;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
  }

  @Test
  void testGetVoivodeships() throws Exception {
    TercDetails voivodeship = new TercDetails(new TercCode("02"), "DOLNOŚLĄSKIE", TercLevel.VOIVODESHIP);
    when(tercService.voivodeships(any())).thenReturn(Set.of(voivodeship));

    mockMvc.perform(get("/v2/terc/voivodeships").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].id").value("02"))
        .andExpect(jsonPath("$.items[0].name").value("Dolnośląskie"));
  }

  @Test
  void testGetByCodeFound() throws Exception {
    TercDetails details = new TercDetails(new TercCode("02"), "DOLNOŚLĄSKIE", TercLevel.VOIVODESHIP);
    when(tercService.getByTercCode(eq(new TercCode("02")), any())).thenReturn(details);

    mockMvc.perform(get("/v2/terc/02").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value("02"))
        .andExpect(jsonPath("$.name").value("Dolnośląskie"));
  }

  @Test
  void testGetByCodeNotFound() throws Exception {
    when(tercService.getByTercCode(any(), any())).thenReturn(null);

    mockMvc.perform(get("/v2/terc/99").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound());
  }
}

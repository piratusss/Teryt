package pl.apiraszewski.app.teryt.ulic.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.TerytApplication;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
@SpringBootTest(webEnvironment = MOCK, classes = TerytApplication.class)
@ActiveProfiles("test")
public class UlicControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Test()
  public void testStreetsByVoivodeship() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/voivodeship/02/streets")).andExpect(status().isOk()).andReturn();
  }

  @Test()
  public void testStreetsByDistrict() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/voivodeship/02/district/01/streets")).andExpect(status().isOk()).andReturn();
  }

  @Test()
  public void testStreetsByCommunity() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/voivodeship/02/district/01/communes/01/streets")).andExpect(status().isOk()).andReturn();
  }

  @Test()
  public void testtStreetsBySymbolByYea() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/0084468")).andExpect(status().isOk()).andReturn();
  }

}

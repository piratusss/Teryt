package pl.apiraszewski.app.teryt.simc.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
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
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcListResponse;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
@SpringBootTest(webEnvironment = MOCK, classes = TerytApplication.class)
@ActiveProfiles("test")
public class SimcControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Test()
  public void testCitiesByVoivodeships() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/simc/voivodeships/02/cities")).andExpect(status().isOk()).andReturn();
    SimcListResponse simcListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), SimcListResponse.class);
    Assertions.assertNotNull(simcListResponse);
    Assertions.assertNotNull(simcListResponse.getItems());
    Assertions.assertEquals(3568, simcListResponse.getItems().size());
  }

  @Test()
  public void testCitiesByDistricts() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/simc/voivodeships/02/district/0211/cities")).andExpect(status().isOk()).andReturn();
    SimcListResponse simcListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), SimcListResponse.class);
    Assertions.assertNotNull(simcListResponse);
    Assertions.assertNotNull(simcListResponse.getItems());
    Assertions.assertEquals(98, simcListResponse.getItems().size());
  }

  @Test()
  public void testCitiesByCommunity() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/simc/voivodeships/02/district/01/communes/0211022/cities")).andExpect(status().isOk()).andReturn();
    SimcListResponse simcListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), SimcListResponse.class);
    Assertions.assertNotNull(simcListResponse);
    Assertions.assertNotNull(simcListResponse.getItems());
    Assertions.assertEquals(38, simcListResponse.getItems().size());
  }

  @Test()
  public void testCitiesByTercCode() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/simc/0211022")).andExpect(status().isOk()).andReturn();
    SimcListResponse simcListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), SimcListResponse.class);
    Assertions.assertNotNull(simcListResponse);
    Assertions.assertNotNull(simcListResponse.getItems());
    Assertions.assertEquals(38, simcListResponse.getItems().size());
  }

  @Test()
  public void testCitiesSearch() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/simc/search?phrase=waw")).andExpect(status().isOk()).andReturn();
    SimcListResponse simcListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), SimcListResponse.class);
    Assertions.assertNotNull(simcListResponse);
    Assertions.assertNotNull(simcListResponse.getItems());
    Assertions.assertEquals(3, simcListResponse.getItems().size());
  }

}

package pl.apiraszewski.app.teryt.simc.endpoint;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcListResponse;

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

  @Test
  public void testCitiesByVoivodeshipsWithYear() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/simc/voivodeships/02/cities?year=2021"))
        .andExpect(status().isOk())
        .andReturn();
    SimcListResponse simcListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), SimcListResponse.class);
    Assertions.assertNotNull(simcListResponse);
    Assertions.assertNotNull(simcListResponse.getItems());
    Assertions.assertEquals(3568, simcListResponse.getItems().size());
  }

  @Test
  public void testCitiesSearchNotFound() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/simc/search?phrase=nonexistentcityxyz"))
        .andExpect(status().isOk())
        .andReturn();
    SimcListResponse simcListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), SimcListResponse.class);
    Assertions.assertNotNull(simcListResponse);
    Assertions.assertNotNull(simcListResponse.getItems());
    Assertions.assertTrue(simcListResponse.getItems().isEmpty());
  }

}

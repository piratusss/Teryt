package pl.apiraszewski.app.teryt.simc.endpoint;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcListResponse;

public class SimcControllerTestIT extends BaseIT {

  @Autowired
  private JdbcTemplate jdbcTemplate;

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

  @Test
  void localityHasLocationAndInflection() throws Exception {
    jdbcTemplate.update("INSERT INTO simc_geography (symbol, longitude, latitude, genitive, adjective) VALUES ('0191856', 15.7, 51.27, '-wia', 'tomisławski')");

    mockMvc.perform(get("/v1/simc/localities/0191856")).andExpect(status().isOk())
        .andExpect(jsonPath("$.symbol").value("0191856"))
        .andExpect(jsonPath("$.name").value("Tomisław"))
        .andExpect(jsonPath("$.tercCode").value("0201052"))
        .andExpect(jsonPath("$.latitude").value(51.27))
        .andExpect(jsonPath("$.longitude").value(15.7))
        .andExpect(jsonPath("$.genitive").value("-wia"))
        .andExpect(jsonPath("$.adjective").value("tomisławski"));
  }

  @Test
  void localityWithoutLocationHasOnlyRegisterData() throws Exception {
    mockMvc.perform(get("/v1/simc/localities/0191856")).andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Tomisław"))
        .andExpect(jsonPath("$.latitude").doesNotExist());
  }

  @Test
  void unknownLocalityIsNotFound() throws Exception {
    mockMvc.perform(get("/v1/simc/localities/9999999")).andExpect(status().isNotFound());
  }

}

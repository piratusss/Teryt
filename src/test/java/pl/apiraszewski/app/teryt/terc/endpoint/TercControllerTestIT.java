package pl.apiraszewski.app.teryt.terc.endpoint;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercDetailResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercListResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.TercListWithPathResponse;
import pl.apiraszewski.app.teryt.terc.endpoint.model.CommuneDetailListResponse;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


class TercControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Test()
  public void testGetTercByTercCode() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/0202074")).andExpect(status().isOk()).andReturn();
    TercDetailResponse tercDetailResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercDetailResponse.class);
    Assertions.assertNotNull(tercDetailResponse);
    Assertions.assertNotNull(tercDetailResponse.getName());
    Assertions.assertNotNull(tercDetailResponse.getLevel());
    Assertions.assertEquals("Niemcza", tercDetailResponse.getName());
    Assertions.assertEquals("0202074", tercDetailResponse.getId());
    Assertions.assertEquals("miasto", tercDetailResponse.getLevel().getName());

  }

  @Test()
  public void testGetTercByTercCodeNotFoundYear() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/0202074?year=3000")).andExpect(status().isNotFound()).andReturn();
  }

  @Test()
  public void testFindTercByTercCode() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/020207/communes/find")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    List<TercDetailResponse> tercDetailResponses = objectMapper.readValue(contentAsString, new TypeReference<List<TercDetailResponse>>() {
    });
    Assertions.assertNotNull(tercDetailResponses);
    Assertions.assertEquals(3, tercDetailResponses.size());

  }

  @Test()
  public void testVoivodeships() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/voivodeships")).andExpect(status().isOk()).andReturn();
    TercListResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(16, tercListResponse.getItems().size());

  }

  @Test()
  public void testVoivodeshipsDistricts() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/voivodeships/02/districts")).andExpect(status().isOk()).andReturn();
    TercListResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(30, tercListResponse.getItems().size());
  }

  @Test()
  public void testVoivodeshipsDistrictsCommunes() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/voivodeships/02/districts/02/communes")).andExpect(status().isOk()).andReturn();
    TercListResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(232, tercListResponse.getItems().size());
  }

  @Test()
  public void testVoivodeshipsDistrictsCommunes2021() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/voivodeships/02/districts/02/communes?year=2021")).andExpect(status().isOk()).andReturn();
    TercListResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(231, tercListResponse.getItems().size());
  }

  @Test()
  public void testVoivodeshipsCommunes() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/voivodeships/02/communes")).andExpect(status().isOk()).andReturn();
    TercListResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(232, tercListResponse.getItems().size());
  }

  @Test()
  public void testVoivodeshipsCommunes2021() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/voivodeships/02/communes?year=2021")).andExpect(status().isOk()).andReturn();
    TercListResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(231, tercListResponse.getItems().size());
  }

  @Test()
  public void tesCommunesList() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/communes/list")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CommuneDetailListResponse communeDetailListResponse = objectMapper.readValue(contentAsString, CommuneDetailListResponse.class);
    Assertions.assertNotNull(communeDetailListResponse);
    Assertions.assertNotNull(communeDetailListResponse.getItems());
    Assertions.assertEquals(3964, communeDetailListResponse.getItems().size());
  }

  @Test()
  public void tesCommunesList2021() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/communes/list?year=2021")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CommuneDetailListResponse communeDetailListResponse = objectMapper.readValue(contentAsString, CommuneDetailListResponse.class);
    Assertions.assertNotNull(communeDetailListResponse);
    Assertions.assertNotNull(communeDetailListResponse.getItems());
    Assertions.assertEquals(3818, communeDetailListResponse.getItems().size());
  }

  @Test()
  public void testSearch() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/search?phrase=warszawa"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andReturn();
    TercListResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(2, tercListResponse.getItems().size());
  }

  @Test
  public void testSearchPathWarszawa() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/search/details?phrase=warszawa"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andReturn();
    TercListWithPathResponse tercListResponse = objectMapper.readValue(mvcResult.getResponse().getContentAsString(), TercListWithPathResponse.class);
    Assertions.assertNotNull(tercListResponse);
    Assertions.assertNotNull(tercListResponse.getItems());
    Assertions.assertEquals(2, tercListResponse.getItems().size());

    boolean hasCapitalAsDistrict = tercListResponse.getItems().stream()
        .anyMatch(item -> "Warszawa".equals(item.getName())
            && "1465".equals(item.getId())
            && TercLevel.CAPITAL_AS_DISTRICT.getName().equals(item.getLevelName()));
    Assertions.assertTrue(hasCapitalAsDistrict, "Should contain Warszawa as capital district (1465)");

    boolean hasCommuneAsCapital = tercListResponse.getItems().stream()
        .anyMatch(item -> "Warszawa".equals(item.getName())
            && "1465011".equals(item.getId())
            && TercLevel.COMMUNE_AS_CAPITAL.getName().equals(item.getLevelName()));
    Assertions.assertTrue(hasCommuneAsCapital, "Should contain Warszawa as commune (1465011)");
  }

  @Test()
  public void testSearchPathWa() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/search/details?phrase=wa"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    TercListWithPathResponse tercListWithPathResponse = objectMapper.readValue(contentAsString, TercListWithPathResponse.class);
    Assertions.assertNotNull(tercListWithPathResponse);
    Assertions.assertNotNull(tercListWithPathResponse.getItems());
    Assertions.assertEquals(246, tercListWithPathResponse.getItems().size());
  }

  @Test()
  public void testSearchPathWa2021() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/search/details?phrase=wa&year=2021"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    TercListWithPathResponse tercListWithPathResponse = objectMapper.readValue(contentAsString, TercListWithPathResponse.class);
    Assertions.assertNotNull(tercListWithPathResponse);
    Assertions.assertNotNull(tercListWithPathResponse.getItems());
    Assertions.assertEquals(237, tercListWithPathResponse.getItems().size());
  }

  @Test()
  public void testSearchPathWaCommunesLimit() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/search/details?phrase=wa&communesLimit=true"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    TercListWithPathResponse tercListWithPathResponse = objectMapper.readValue(contentAsString, TercListWithPathResponse.class);
    Assertions.assertNotNull(tercListWithPathResponse);
    Assertions.assertNotNull(tercListWithPathResponse.getItems());
    Assertions.assertEquals(164, tercListWithPathResponse.getItems().size());
  }

  @Test()
  public void testSearchPathWaCommunesLimit2021() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/search/details?phrase=wa&communesLimit=true&year=2021"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    TercListWithPathResponse tercListWithPathResponse = objectMapper.readValue(contentAsString, TercListWithPathResponse.class);
    Assertions.assertNotNull(tercListWithPathResponse);
    Assertions.assertNotNull(tercListWithPathResponse.getItems());
    Assertions.assertEquals(163, tercListWithPathResponse.getItems().size());
  }

  @Test
  public void testCommunesListWithParentTercCode() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/terc/communes/list?parentTercCode=02"))
        .andExpect(status().isOk())
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CommuneDetailListResponse response = objectMapper.readValue(contentAsString, CommuneDetailListResponse.class);
    Assertions.assertNotNull(response);
    Assertions.assertNotNull(response.getItems());
    Assertions.assertFalse(response.getItems().isEmpty());
  }

  @Test
  public void testFindTercByInvalidPattern() throws Exception {
    mockMvc.perform(get("/v1/terc/12/communes/find"))
        .andExpect(status().isNotFound());
  }
}

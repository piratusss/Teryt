package pl.apiraszewski.app.teryt.country.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.country.endpoint.model.CountryListResponse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CountryControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Test()
  void testGetAllCountries() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/countries")).
        andExpect(status().isOk()).
        andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CountryListResponse postCodeListResponse = objectMapper.readValue(contentAsString, CountryListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(249, postCodeListResponse.getItems().size());
  }

  @Test()
  void testSearchCountryPl() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/countries/search?phrase=Polska&lang=pl")).
        andExpect(status().isOk()).
        andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CountryListResponse postCodeListResponse = objectMapper.readValue(contentAsString, CountryListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(1, postCodeListResponse.getItems().size());
    Assertions.assertEquals("Polska", postCodeListResponse.getItems().get(0).getPolishName());
  }

  @Test()
  void testSearchCountryEn() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/countries/search?phrase=Poland&lang=en")).
        andExpect(status().isOk()).
        andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CountryListResponse postCodeListResponse = objectMapper.readValue(contentAsString, CountryListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(1, postCodeListResponse.getItems().size());
    Assertions.assertEquals("Polska", postCodeListResponse.getItems().get(0).getPolishName());
    Assertions.assertEquals("Poland", postCodeListResponse.getItems().get(0).getEnglishName());
  }

  @Test
  void testSearchCountryNotFound() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/countries/search?phrase=AtlantisNotFound&lang=en"))
        .andExpect(status().isOk())
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CountryListResponse response = objectMapper.readValue(contentAsString, CountryListResponse.class);
    Assertions.assertNotNull(response);
    Assertions.assertNotNull(response.getItems());
    Assertions.assertTrue(response.getItems().isEmpty());
  }

  @Test
  void testSearchCountryMissingLangBadRequest() throws Exception {
    mockMvc.perform(get("/v1/countries/search?phrase=Polska"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void testSearchCountryInvalidLangBadRequest() throws Exception {
    mockMvc.perform(get("/v1/countries/search?phrase=Polska&lang=de"))
        .andExpect(status().isBadRequest());
  }
}
